package auth

import (
	"encoding/json"
	"errors"
	"net/http"
	"strconv"
	"strings"

	sanitizer "telefam.company/backend/internal/errors"
	"telefam.company/backend/internal/feeds"
	"telefam.company/backend/internal/media"
	"telefam.company/backend/internal/security"
)

func (h *Handler) ensureCommentsEngine() *feeds.CommentEngine {
	h.mu.Lock()
	if h.comments == nil {
		h.comments = feeds.NewCommentEngine()
	}
	eng := h.comments
	h.mu.Unlock()
	return eng
}

func (h *Handler) buildCommentContext(viewerID, postID string) (feeds.CommentContext, bool) {
	post, ok := h.posts.GetPost(postID)
	if !ok || post == nil {
		return feeds.CommentContext{}, false
	}
	postAuthor := h.resolveAuthorSummary(viewerID, post.AuthorUserID)
	h.mu.Lock()
	priv := h.getUserPrivacyLocked(post.AuthorUserID)
	h.mu.Unlock()

	return feeds.CommentContext{
		Post:                    post,
		PostAuthor:              postAuthor,
		PostAuthorWhoCanComment: priv.WhoCanComment,
		IsBlocked: func(a, b string) bool {
			return h.feeds.IsBlocked(a, b)
		},
		ResolveAuthor: func(vID, aID string) feeds.CommentAuthorDTO {
			s := h.resolveAuthorSummary(vID, aID)
			h.mu.Lock()
			_, hasProf := h.profiles[aID]
			h.mu.Unlock()
			return feeds.CommentAuthorDTO{
				UserID:      s.UserID,
				Username:    s.Username,
				FullName:    s.FullName,
				AvatarURL:   s.AvatarURL,
				IsVerified:  hasProf || s.FollowsYou,
				IsFollowing: s.IsFollowing,
				FollowsYou:  s.FollowsYou,
			}
		},
		UpdateFeedCommentCount: h.feeds.AdjustCommentCount,
	}, true
}

func (h *Handler) handleCommentPhotoUpload(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	asSticker := strings.EqualFold(strings.TrimSpace(r.URL.Query().Get("as_sticker")), "true") ||
		strings.TrimSpace(r.URL.Query().Get("as_sticker")) == "1"

	processed, err := media.SanitizeCompressAndProcessCommentMedia(r.Body, asSticker)
	if err != nil {
		h.audit.Record(claims.UserID, "comment_media_rejected", deviceFP, ipFP, map[string]string{
			"as_sticker": strconv.FormatBool(asSticker),
		})
		status := http.StatusBadRequest
		if errors.Is(err, media.ErrPayloadTooLarge) {
			status = http.StatusRequestEntityTooLarge
		}
		sanitizer.WriteSanitizedError(w, status, "comment_media_process", err, sanitizer.GenericErrorMessage)
		return
	}

	h.mu.Lock()
	h.mediaMeta[processed.MediaID] = processed
	h.mu.Unlock()

	h.audit.Record(claims.UserID, "comment_media_uploaded", deviceFP, ipFP, map[string]string{
		"media_id":   processed.MediaID,
		"as_sticker": strconv.FormatBool(asSticker),
		"mime_type":  processed.MimeType,
	})

	mediaType := "photo"
	if asSticker {
		mediaType = "sticker"
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"success":            true,
		"media_id":           processed.MediaID,
		"media_type":         mediaType,
		"media_url":          "/v1/media/asset/" + processed.MediaID,
		"transparent_bg":     asSticker,
		"sha256_fingerprint": processed.Sha256Fingerprint,
		"dhash_fingerprint":  processed.DHashFingerprint,
		"content_id":         processed.ContentID,
		"mime_type":          processed.MimeType,
		"byte_size":          len(processed.EncodedBytes),
		"width":              processed.Width,
		"height":             processed.Height,
	})
}

func (h *Handler) handleListPostComments(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	postID := security.SanitizeText(r.PathValue("id"), 80, false)
	page, _ := strconv.Atoi(r.URL.Query().Get("page"))
	pageSize, _ := strconv.Atoi(r.URL.Query().Get("page_size"))

	ctx, exists := h.buildCommentContext(claims.UserID, postID)
	if !exists {
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "comment_post_not_found", nil, "Post not found.")
		return
	}

	resp, err := h.ensureCommentsEngine().ListComments(claims.UserID, ctx, page, pageSize)
	if err != nil {
		writeCommentErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleListCommentReplies(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	commentID := security.SanitizeText(r.PathValue("commentId"), 80, false)
	page, _ := strconv.Atoi(r.URL.Query().Get("page"))
	pageSize, _ := strconv.Atoi(r.URL.Query().Get("page_size"))

	eng := h.ensureCommentsEngine()
	postID, exists := eng.GetPostIDForComment(commentID)
	if !exists {
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "comment_not_found", nil, "Comment not found.")
		return
	}
	ctx, postExists := h.buildCommentContext(claims.UserID, postID)
	if !postExists {
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "comment_post_not_found", nil, "Post not found.")
		return
	}

	resp, err := eng.ListReplies(claims.UserID, commentID, ctx, page, pageSize)
	if err != nil {
		writeCommentErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleCreatePostComment(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	postID := security.SanitizeText(r.PathValue("id"), 80, false)
	var req feeds.CreateCommentRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16*1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_create_comment", err, sanitizer.GenericErrorMessage)
		return
	}

	ctx, exists := h.buildCommentContext(claims.UserID, postID)
	if !exists {
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "comment_post_not_found", nil, "Post not found.")
		return
	}

	resp, err := h.ensureCommentsEngine().CreateComment(claims.UserID, ctx, req)
	if err != nil {
		writeCommentErr(w, err)
		return
	}

	if ctx.Post != nil && ctx.Post.AuthorUserID != claims.UserID {
		kind := "comment"
		title := "New comment"
		if resp.Comment.ParentCommentID != "" {
			kind = "reply"
			title = "New reply"
		}
		h.emitUserNotification(ctx.Post.AuthorUserID, claims.UserID, kind, title, resp.Comment.Text, postID, resp.Comment.CommentID, "")
		h.ensureAnalyticsService().RecordPostEvent(ctx.Post.AuthorUserID, claims.UserID, postID, "comment", "for_you", 0, 0)
	}

	h.audit.Record(claims.UserID, "post_comment_created", deviceFP, ipFP, map[string]string{
		"post_id":    postID,
		"comment_id": resp.Comment.CommentID,
		"media_type": resp.Comment.MediaType,
	})
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleEditPostComment(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	commentID := security.SanitizeText(r.PathValue("commentId"), 80, false)
	var req feeds.EditCommentRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8192)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_edit_comment", err, sanitizer.GenericErrorMessage)
		return
	}

	resp, err := h.ensureCommentsEngine().EditComment(claims.UserID, commentID, func(postID string) (feeds.CommentContext, bool) {
		return h.buildCommentContext(claims.UserID, postID)
	}, req.Text)
	if err != nil {
		writeCommentErr(w, err)
		return
	}
	h.audit.Record(claims.UserID, "post_comment_edited", deviceFP, ipFP, map[string]string{
		"comment_id": commentID,
		"post_id":    resp.PostID,
	})
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleDeletePostComment(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	commentID := security.SanitizeText(r.PathValue("commentId"), 80, false)
	resp, err := h.ensureCommentsEngine().DeleteComment(claims.UserID, commentID, func(postID string) (feeds.CommentContext, bool) {
		return h.buildCommentContext(claims.UserID, postID)
	})
	if err != nil {
		writeCommentErr(w, err)
		return
	}
	h.audit.Record(claims.UserID, "post_comment_deleted", deviceFP, ipFP, map[string]string{
		"comment_id": commentID,
		"post_id":    resp.PostID,
	})
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleToggleCommentLike(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	commentID := security.SanitizeText(r.PathValue("commentId"), 80, false)
	var body struct {
		Like  *bool `json:"like,omitempty"`
		Value *bool `json:"value,omitempty"`
	}
	if r.Body != nil {
		_ = json.NewDecoder(http.MaxBytesReader(w, r.Body, 1024)).Decode(&body)
	}
	wantLike := body.Like
	if wantLike == nil {
		wantLike = body.Value
	}
	resp, err := h.ensureCommentsEngine().ToggleLikeComment(claims.UserID, commentID, func(postID string) (feeds.CommentContext, bool) {
		return h.buildCommentContext(claims.UserID, postID)
	}, wantLike)
	if err != nil {
		writeCommentErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleToggleCommentPin(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	commentID := security.SanitizeText(r.PathValue("commentId"), 80, false)
	var body struct {
		Pinned *bool `json:"pinned,omitempty"`
		Value  *bool `json:"value,omitempty"`
	}
	if r.Body != nil {
		_ = json.NewDecoder(http.MaxBytesReader(w, r.Body, 1024)).Decode(&body)
	}
	wantPinned := body.Pinned
	if wantPinned == nil {
		wantPinned = body.Value
	}
	resp, err := h.ensureCommentsEngine().TogglePinComment(claims.UserID, commentID, func(postID string) (feeds.CommentContext, bool) {
		return h.buildCommentContext(claims.UserID, postID)
	}, wantPinned)
	if err != nil {
		writeCommentErr(w, err)
		return
	}
	h.audit.Record(claims.UserID, "post_comment_pinned", deviceFP, ipFP, map[string]string{
		"comment_id": commentID,
		"pinned":     strconv.FormatBool(resp.Comment.IsPinned),
	})
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleReportPostComment(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	commentID := security.SanitizeText(r.PathValue("commentId"), 80, false)
	var req feeds.ReportCommentRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_report_comment", err, sanitizer.GenericErrorMessage)
		return
	}
	postID, targetUserID, reason, err := h.ensureCommentsEngine().ReportComment(
		claims.UserID,
		commentID,
		func(pid string) (feeds.CommentContext, bool) {
			return h.buildCommentContext(claims.UserID, pid)
		},
		req.Reason,
		req.Details,
	)
	if err != nil {
		writeCommentErr(w, err)
		return
	}
	if targetUserID != "" {
		h.recordModerationViolation(targetUserID, "comment_violation", "Comment reported: "+reason, 10.0, claims.UserID, commentID)
	}
	h.audit.Record(claims.UserID, "post_comment_reported", deviceFP, ipFP, map[string]string{
		"comment_id": commentID,
		"post_id":    postID,
		"reason":     reason,
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":    true,
		"comment_id": commentID,
		"post_id":    postID,
		"reason":     reason,
	})
}

func (h *Handler) handleTranslatePostComment(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	commentID := security.SanitizeText(r.PathValue("commentId"), 80, false)
	var req feeds.TranslateCommentRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_translate_comment", err, sanitizer.GenericErrorMessage)
		return
	}
	targetLang := strings.TrimSpace(req.TargetLang)
	if targetLang == "" {
		targetLang = strings.TrimSpace(req.TargetLanguage)
	}
	resp, err := h.ensureCommentsEngine().TranslateComment(
		r.Context(),
		claims.UserID,
		commentID,
		targetLang,
		func(postID string) (feeds.CommentContext, bool) {
			return h.buildCommentContext(claims.UserID, postID)
		},
	)
	if err != nil {
		writeCommentErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, resp)
}

func writeCommentErr(w http.ResponseWriter, err error) {
	switch {
	case errors.Is(err, feeds.ErrCommentNotFound):
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "comment_not_found", err, "Comment not found.")
	case errors.Is(err, feeds.ErrCommentPrivacyRestricted):
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "comment_privacy_restricted", err, "Comments are restricted by the creator's privacy settings.")
	case errors.Is(err, feeds.ErrCommentForbidden):
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "comment_forbidden", err, "You are not allowed to perform this comment action.")
	case errors.Is(err, feeds.ErrCommentPinTopLevelOnly):
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "comment_pin_top_only", err, "Only top-level comments can be pinned.")
	case errors.Is(err, feeds.ErrTranslationUnavailable):
		sanitizer.WriteSanitizedError(w, http.StatusServiceUnavailable, "comment_translation_unavailable", err, "Translation service is currently unreachable.")
	default:
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "comment_bad_request", err, "Invalid comment request.")
	}
}
