package auth

import (
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"os"
	"path/filepath"
	"strconv"
	"strings"

	"telefam.company/backend/internal/errors"
	"telefam.company/backend/internal/postpipeline"
	"telefam.company/backend/internal/security"
)

func (h *Handler) ensurePostPipeline() *postpipeline.Service {
	h.mu.Lock()
	defer h.mu.Unlock()
	if h.postPipeline == nil {
		h.postPipeline = postpipeline.NewService("")
	}
	return h.postPipeline
}

type initChunkedUploadRequest struct {
	ClientOpID         string `json:"client_op_id"`
	Mode               string `json:"mode"`
	MediaKind          string `json:"media_kind"`
	MimeType           string `json:"mime_type"`
	Sha256Expected     string `json:"sha256_expected"`
	ExpectedTotalBytes int64  `json:"expected_total_bytes"`
	ChunkSizeBytes     int    `json:"chunk_size_bytes"`
}

func (h *Handler) handleInitChunkedUpload(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	var req initChunkedUploadRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 1<<16)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_upload_init", err, sanitizer.GenericErrorMessage)
		return
	}
	pp := h.ensurePostPipeline()
	sess, err := pp.InitUpload(
		claims.UserID,
		security.SanitizeText(req.ClientOpID, 80, false),
		strings.ToLower(strings.TrimSpace(req.Mode)),
		strings.ToLower(strings.TrimSpace(req.MediaKind)),
		security.SanitizeText(req.MimeType, 64, false),
		req.Sha256Expected,
		req.ExpectedTotalBytes,
		req.ChunkSizeBytes,
	)
	if err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "init_upload", err, sanitizer.GenericErrorMessage)
		return
	}
	h.audit.Record(claims.UserID, "upload_session_init", deviceFP, ipFP, map[string]string{
		"upload_id":  sess.UploadID,
		"media_kind": sess.MediaKind,
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":          true,
		"upload_id":        sess.UploadID,
		"chunk_size_bytes": sess.ChunkSizeBytes,
		"total_chunks":     sess.TotalChunks,
		"stage":            sess.Stage,
		"expires_at_ms":    sess.ExpiresAtMs,
	})
}

func (h *Handler) handleUploadChunk(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	uploadID := security.SanitizeText(r.PathValue("uploadId"), 64, false)
	idx, err := strconv.Atoi(r.PathValue("index"))
	if err != nil || idx < 0 {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "invalid_chunk_index", err, sanitizer.GenericErrorMessage)
		return
	}
	body, err := io.ReadAll(http.MaxBytesReader(w, r.Body, int64(postpipeline.MaxChunkBytes)+1024))
	if err != nil || len(body) == 0 {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "read_chunk", err, sanitizer.GenericErrorMessage)
		return
	}
	pp := h.ensurePostPipeline()
	sess, err := pp.StoreChunk(claims.UserID, uploadID, idx, body, r.Header.Get("X-Telefam-Chunk-Sha256"))
	if err != nil {
		status := http.StatusBadRequest
		if errors.Is(err, postpipeline.ErrUploadNotFound) {
			status = http.StatusNotFound
		} else if errors.Is(err, postpipeline.ErrUploadForbidden) {
			status = http.StatusForbidden
		}
		sanitizer.WriteSanitizedError(w, status, "store_chunk", err, sanitizer.GenericErrorMessage)
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"success":         true,
		"upload_id":       sess.UploadID,
		"received_chunks": len(sess.ReceivedChunks),
		"total_chunks":    sess.TotalChunks,
		"stage":           sess.Stage,
	})
}

type completeUploadRequest struct {
	FrameHashes []string `json:"frame_hashes"`
	Caption     string   `json:"caption"`
	Hashtags    []string `json:"hashtags"`
	SourceWidth int      `json:"source_width"`
	SourceH     int      `json:"source_height"`
}

func (h *Handler) handleCompleteChunkedUpload(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	uploadID := security.SanitizeText(r.PathValue("uploadId"), 64, false)
	var req completeUploadRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 1<<17)).Decode(&req); err != nil && !errors.Is(err, io.EOF) {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_upload_complete", err, sanitizer.GenericErrorMessage)
		return
	}
	pp := h.ensurePostPipeline()
	sandboxDir, sess, err := pp.AssembleUpload(claims.UserID, uploadID)
	if err != nil {
		status := http.StatusBadRequest
		if errors.Is(err, postpipeline.ErrUploadNotFound) {
			status = http.StatusNotFound
		} else if errors.Is(err, postpipeline.ErrUploadForbidden) {
			status = http.StatusForbidden
		}
		sanitizer.WriteSanitizedError(w, status, "assemble_upload", err, sanitizer.GenericErrorMessage)
		return
	}
	defer func() { _ = os.RemoveAll(sandboxDir) }()

	sourcePath := filepath.Join(sandboxDir, "source.bin")
	var extractedAudioPath string
	var transcript string
	if sess.MediaKind == "video" {
		audioPath, _, procErr := pp.ProcessVideoInSandbox(r.Context(), sandboxDir, sourcePath, req.SourceWidth, req.SourceH)
		if procErr == nil && audioPath != "" {
			extractedAudioPath = audioPath
			if txt, tErr := pp.TranscribeAudio(r.Context(), audioPath); tErr == nil {
				transcript = txt
			}
		}
	}

	// Check cross-user perceptual fingerprint collisions before finalizing.
	claim := pp.CheckDuplicateMatch(sess.UploadID, claims.UserID, req.FrameHashes, sess.Sha256Expected)
	if claim != nil {
		h.audit.Record(claims.UserID, "duplicate_claim_created", deviceFP, ipFP, map[string]string{
			"upload_id": sess.UploadID,
			"claim_id":  claim.ClaimID,
			"original":  claim.OriginalPostID,
		})
		h.emitMatchedVideoNotification(
			claim.OriginalOwnerID,
			claims.UserID,
			claim.ClaimID,
			claim.OriginalPostID,
			claim.MatchKind,
			claim.OriginalPreviewURL,
		)
		writeJSON(w, http.StatusOK, map[string]any{
			"success":         true,
			"upload_id":       sess.UploadID,
			"stage":           "duplicate_found",
			"duplicate_claim": claim,
		})
		return
	}

	// Low-cost profanity filter + batched Omni Moderation (fail-open silent pending).
	cleanCaption, profChanged := postpipeline.FilterBadWords(req.Caption)
	combinedText := strings.TrimSpace(cleanCaption + "\n" + transcript)
	modRes := pp.ModerateOmni(r.Context(), combinedText, nil, profChanged)
	if modRes.IllegalContent {
		h.audit.Record(claims.UserID, "upload_blocked_illegal", deviceFP, ipFP, map[string]string{
			"upload_id": sess.UploadID,
		})
		writeJSON(w, http.StatusUnprocessableEntity, map[string]any{
			"success":    false,
			"upload_id":  sess.UploadID,
			"stage":      "blocked",
			"can_appeal": true,
			"message":    "Content violates safety guidelines",
		})
		return
	}

	topics := postpipeline.ExtractTopics(cleanCaption, req.Hashtags, transcript)
	audioKey := ""
	if extractedAudioPath != "" {
		audioKey = "audio/" + sess.UploadID + ".m4a"
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"success":             true,
		"upload_id":           sess.UploadID,
		"stage":               "ready",
		"media_id":            "med_" + sess.UploadID,
		"extracted_audio_key": audioKey,
		"topics":              topics,
	})
}

func (h *Handler) handleGetUploadStatus(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	uploadID := security.SanitizeText(r.PathValue("uploadId"), 64, false)
	sess, err := h.ensurePostPipeline().GetUpload(claims.UserID, uploadID)
	if err != nil {
		status := http.StatusNotFound
		if errors.Is(err, postpipeline.ErrUploadForbidden) {
			status = http.StatusForbidden
		}
		sanitizer.WriteSanitizedError(w, status, "upload_status", err, sanitizer.GenericErrorMessage)
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"success":            true,
		"upload_id":          sess.UploadID,
		"stage":              sess.Stage,
		"received_chunks":    len(sess.ReceivedChunks),
		"total_chunks":       sess.TotalChunks,
		"result_media_id":    sess.ResultMediaID,
		"result_post_id":     sess.ResultPostID,
		"duplicate_claim_id": sess.DuplicateClaimID,
	})
}

func (h *Handler) handleCancelUpload(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	uploadID := security.SanitizeText(r.PathValue("uploadId"), 64, false)
	if err := h.ensurePostPipeline().CancelUpload(claims.UserID, uploadID); err != nil {
		status := http.StatusNotFound
		if errors.Is(err, postpipeline.ErrUploadForbidden) {
			status = http.StatusForbidden
		}
		sanitizer.WriteSanitizedError(w, status, "cancel_upload", err, sanitizer.GenericErrorMessage)
		return
	}
	writeJSON(w, http.StatusOK, map[string]bool{"success": true})
}

func (h *Handler) handleDuplicateClaimAction(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	claimID := security.SanitizeText(r.PathValue("claimId"), 64, false)
	var req struct {
		Action      string `json:"action"` // remove | appeal | post_anyway
		Explanation string `json:"explanation"`
	}
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 1<<16)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_dup_action", err, sanitizer.GenericErrorMessage)
		return
	}
	claim, appeal, err := h.ensurePostPipeline().HandleDuplicateAction(
		claims.UserID,
		claimID,
		req.Action,
		security.SanitizeText(req.Explanation, 1000, true),
	)
	if err != nil {
		status := http.StatusBadRequest
		if errors.Is(err, postpipeline.ErrClaimNotFound) {
			status = http.StatusNotFound
		} else if errors.Is(err, postpipeline.ErrUploadForbidden) {
			status = http.StatusForbidden
		}
		sanitizer.WriteSanitizedError(w, status, "dup_action", err, sanitizer.GenericErrorMessage)
		return
	}
	h.audit.Record(claims.UserID, "duplicate_claim_"+claim.UserAction, deviceFP, ipFP, map[string]string{
		"claim_id": claim.ClaimID,
	})
	resp := map[string]any{
		"success": true,
		"claim":   claim,
	}
	if appeal != nil {
		resp["appeal"] = appeal
	}
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleSubmitContentAppeal(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	var req struct {
		PostID      string `json:"post_id"`
		MediaID     string `json:"media_id"`
		Explanation string `json:"explanation"`
	}
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 1<<16)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_content_appeal", err, sanitizer.GenericErrorMessage)
		return
	}
	appeal := h.ensurePostPipeline().SubmitModerationAppeal(
		claims.UserID,
		security.SanitizeText(req.PostID, 64, false),
		security.SanitizeText(req.MediaID, 64, false),
		security.SanitizeText(req.Explanation, 1500, true),
	)
	h.audit.Record(claims.UserID, "content_appeal_submitted", deviceFP, ipFP, map[string]string{
		"appeal_id": appeal.AppealID,
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success": true,
		"appeal":  appeal,
	})
}

func (h *Handler) handleGetMatchClaim(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	claimID := security.SanitizeText(r.PathValue("claimId"), 64, false)
	claim, err := h.ensurePostPipeline().GetClaimForUser(claims.UserID, claimID)
	if err != nil {
		status := http.StatusNotFound
		if errors.Is(err, postpipeline.ErrUploadForbidden) {
			status = http.StatusForbidden
		}
		sanitizer.WriteSanitizedError(w, status, "get_match_claim", err, sanitizer.GenericErrorMessage)
		return
	}
	origThumb, _ := h.resolvePostThumbnailAndMode(claim.OriginalPostID)
	reason := "Perceptual frame match detected against your uploaded video."
	if claim.MatchKind == "exact" {
		reason = "Exact video content match detected against your uploaded video."
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"success":                true,
		"claim":                  claim,
		"reason":                 reason,
		"original_thumbnail_url": origThumb,
	})
}

func (h *Handler) handleSubmitMatchAppeal(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	claimID := security.SanitizeText(r.PathValue("claimId"), 64, false)
	var req struct {
		Explanation string `json:"explanation"`
	}
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 1<<16)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_match_appeal", err, sanitizer.GenericErrorMessage)
		return
	}
	explanation := security.SanitizeText(req.Explanation, 1500, true)
	if len(strings.TrimSpace(explanation)) < 5 {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "match_appeal_short", nil, "Please provide a brief appeal reason.")
		return
	}
	claim, appeal, err := h.ensurePostPipeline().SubmitMatchAppeal(claims.UserID, claimID, explanation)
	if err != nil {
		status := http.StatusNotFound
		if errors.Is(err, postpipeline.ErrUploadForbidden) {
			status = http.StatusForbidden
		}
		sanitizer.WriteSanitizedError(w, status, "submit_match_appeal", err, sanitizer.GenericErrorMessage)
		return
	}
	h.audit.Record(claims.UserID, "match_appeal_submitted", deviceFP, ipFP, map[string]string{
		"claim_id":  claim.ClaimID,
		"appeal_id": appeal.AppealID,
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success": true,
		"claim":   claim,
		"appeal":  appeal,
	})
}
