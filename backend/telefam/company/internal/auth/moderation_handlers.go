package auth

import (
	"crypto/subtle"
	"encoding/base64"
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"os"
	"strconv"
	"strings"
	"time"

	"telefam.company/backend/internal/errors"
	"telefam.company/backend/internal/moderation"
	"telefam.company/backend/internal/security"
	"telefam.company/backend/internal/sms"
)

type AppealPhoneOtpRequestPayload struct {
	CountryISO  string `json:"country_iso"`
	PhoneNumber string `json:"phone_number"`
}

type AppealPhoneOtpVerifyPayload struct {
	CountryISO  string `json:"country_iso"`
	PhoneNumber string `json:"phone_number"`
	Code        string `json:"code"`
}

type LivenessStartPayload struct {
	PhoneToken string `json:"phone_token"`
}

type LivenessStepPayload struct {
	ChallengeID      string  `json:"challenge_id"`
	StepIndex        int     `json:"step_index"`
	Pose             string  `json:"pose"`
	FaceCount        int     `json:"face_count"`
	YawDeg           float64 `json:"yaw_deg"`
	PitchDeg         float64 `json:"pitch_deg"`
	RollDeg          float64 `json:"roll_deg"`
	HoldMs           int64   `json:"hold_ms"`
	MotionDeltaDeg   float64 `json:"motion_delta_deg"`
	LeftEyeOpenProb  float64 `json:"left_eye_open_prob"`
	RightEyeOpenProb float64 `json:"right_eye_open_prob"`
	Brightness       float64 `json:"brightness"`
	ClientCaptureMs  int64   `json:"client_capture_ms"`
	FrameBase64      string  `json:"frame_base64"`
}

type AdminAppealVerdictPayload struct {
	Decision   string `json:"decision"` // "approved" or "rejected"
	Reason     string `json:"reason,omitempty"`
	ReviewerID string `json:"reviewer_id,omitempty"`
}

func (h *Handler) ensureModerationService() *moderation.Service {
	h.mu.Lock()
	if h.moderation == nil {
		secret := loadModerationSecret(h.tokens)
		h.moderation = moderation.NewService(secret, sms.NewSenderFromEnv(), h.limiter)
	}
	svc := h.moderation
	h.mu.Unlock()
	return svc
}

func loadModerationSecret(tokens *TokenService) []byte {
	if tokens != nil && len(tokens.signingSecret) > 0 {
		return tokens.signingSecret
	}
	if env := strings.TrimSpace(os.Getenv("TELEFAM_HMAC_SECRET")); len(env) >= 32 {
		return []byte(env)
	}
	return nil
}

func (h *Handler) SetSmsSender(sender *sms.Sender) {
	h.ensureModerationService().SetSmsSender(sender)
}

func (h *Handler) ModerationService() *moderation.Service {
	return h.ensureModerationService()
}

func (h *Handler) recordModerationViolation(targetUserID, category, reason string, weight float64, actorID, targetRef string) moderation.ModerationSnapshot {
	snap := h.ensureModerationService().RecordViolation(targetUserID, category, reason, weight, actorID, targetRef)
	h.contacts.SetRiskScore(targetUserID, snap.RiskScore)
	thumbURL, _ := h.resolvePostThumbnailAndMode(targetRef)
	h.emitRichNotification(targetUserID, "telefam_official", feeds.NotificationEmitOptions{
		Kind:              "violation",
		Title:             "Violation notice",
		Body:              security.SanitizeText(reason, 200, true),
		PostID:            targetRef,
		MediaThumbnailURL: thumbURL,
		TargetMode:        "violation",
		ReasonCode:        category,
		ViolationCaseID:   targetRef,
		DeepLink:          "telefam://moderation/appeal/" + targetRef,
		AllowSelf:         true,
	})
	if snap.Status == moderation.StatusSuspended {
		h.audit.Record(targetUserID, "account_auto_suspended", "", "", map[string]string{
			"risk_score": strconv.FormatFloat(snap.RiskScore, 'f', 1, 64),
			"reason":     snap.PrimaryReason,
		})
	}
	return snap
}

// requireActiveUser ensures the caller is authenticated AND not restricted by suspension/disablement.
func (h *Handler) requireActiveUser(w http.ResponseWriter, r *http.Request) (AccessClaims, string, string, bool) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return AccessClaims{}, "", "", false
	}
	mod := h.ensureModerationService()
	if mod.IsAccountRestricted(claims.UserID) {
		snap := mod.GetSnapshot(claims.UserID)
		code := "account_suspended"
		msg := "Your account is currently suspended."
		switch snap.Status {
		case moderation.StatusUnderReview:
			code = "appeal_under_review"
			msg = "Your appeal is under review. Actions remain restricted."
		case moderation.StatusPermanentlyDisabled:
			code = "account_disabled"
			msg = "Your account has been permanently disabled."
		}
		writeJSON(w, http.StatusForbidden, map[string]any{
			"success":    false,
			"error":      code,
			"code":       code,
			"message":    msg,
			"moderation": snap,
		})
		return AccessClaims{}, "", "", false
	}
	return claims, deviceFP, ipFP, true
}

func (h *Handler) requireAdminKey(w http.ResponseWriter, r *http.Request) bool {
	expected := strings.TrimSpace(os.Getenv("TELEFAM_ADMIN_API_KEY"))
	if expected == "" {
		sanitizer.WriteSanitizedError(w, http.StatusServiceUnavailable, "admin_key_unconfigured", nil, "Admin verification service is unavailable.")
		return false
	}
	provided := strings.TrimSpace(r.Header.Get("X-Telefam-Admin-Key"))
	if provided == "" {
		authHdr := strings.TrimSpace(r.Header.Get("Authorization"))
		if strings.HasPrefix(authHdr, "Bearer ") {
			provided = strings.TrimSpace(strings.TrimPrefix(authHdr, "Bearer "))
		}
	}
	if len(provided) == 0 || subtle.ConstantTimeCompare([]byte(provided), []byte(expected)) != 1 {
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "admin_unauthorized", nil, "Forbidden.")
		return false
	}
	return true
}

func (h *Handler) handleGetModerationStatus(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	snap := h.ensureModerationService().GetSnapshot(claims.UserID)
	writeJSON(w, http.StatusOK, snap)
}

func (h *Handler) handleAckRestored(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	snap := h.ensureModerationService().AcknowledgeRestored(claims.UserID)
	h.audit.Record(claims.UserID, "account_restored_acknowledged", deviceFP, ipFP, nil)
	writeJSON(w, http.StatusOK, snap)
}

func (h *Handler) handleAppealPhoneRequestOtp(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	var req AppealPhoneOtpRequestPayload
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_appeal_phone_otp", err, sanitizer.GenericErrorMessage)
		return
	}

	cooldownSec, err := h.ensureModerationService().RequestAppealPhoneOtp(
		r.Context(),
		claims.UserID,
		req.PhoneNumber,
		req.CountryISO,
		deviceFP,
		ipFP,
	)
	if err != nil {
		writeModerationErr(w, err, cooldownSec)
		return
	}
	h.audit.Record(claims.UserID, "appeal_phone_otp_sent", deviceFP, ipFP, map[string]string{
		"country_iso": strings.ToUpper(security.SanitizeText(req.CountryISO, 4, false)),
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":          true,
		"cooldown_seconds": cooldownSec,
		"server_epoch_ms":  time.Now().UnixMilli(),
	})
}

func (h *Handler) handleAppealPhoneVerifyOtp(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	var req AppealPhoneOtpVerifyPayload
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_appeal_phone_verify", err, sanitizer.GenericErrorMessage)
		return
	}

	phoneToken, countryISO, err := h.ensureModerationService().VerifyAppealPhoneOtp(
		claims.UserID,
		req.PhoneNumber,
		req.Code,
		deviceFP,
		ipFP,
	)
	if err != nil {
		writeModerationErr(w, err, 0)
		return
	}
	h.audit.Record(claims.UserID, "appeal_phone_verified", deviceFP, ipFP, map[string]string{
		"country_iso": countryISO,
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":         true,
		"phone_token":     phoneToken,
		"country_iso":     countryISO,
		"server_epoch_ms": time.Now().UnixMilli(),
	})
}

func (h *Handler) handleAppealLivenessStart(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	var req LivenessStartPayload
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_liveness_start", err, sanitizer.GenericErrorMessage)
		return
	}

	resp, err := h.ensureModerationService().StartLivenessChallenge(claims.UserID, deviceFP, req.PhoneToken)
	if err != nil {
		writeModerationErr(w, err, 0)
		return
	}
	h.audit.Record(claims.UserID, "appeal_liveness_started", deviceFP, ipFP, map[string]string{
		"challenge_id": resp.ChallengeID,
	})
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleAppealLivenessStep(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}

	var telemetry moderation.LivenessStepTelemetry
	var frameBytes []byte

	ct := strings.ToLower(strings.TrimSpace(r.Header.Get("Content-Type")))
	if strings.HasPrefix(ct, "multipart/form-data") {
		r.Body = http.MaxBytesReader(w, r.Body, moderation.MaxLivenessFrameBytes+64*1024)
		mr, err := r.MultipartReader()
		if err != nil {
			sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "liveness_multipart", err, "Invalid liveness upload.")
			return
		}
		for {
			part, pErr := mr.NextPart()
			if pErr != nil {
				break
			}
			name := part.FormName()
			switch name {
			case "frame":
				raw, rErr := io.ReadAll(io.LimitReader(part, moderation.MaxLivenessFrameBytes+1))
				if rErr == nil {
					frameBytes = raw
				}
			case "challenge_id":
				b, _ := io.ReadAll(io.LimitReader(part, 128))
				telemetry.ChallengeID = strings.TrimSpace(string(b))
			case "step_index":
				b, _ := io.ReadAll(io.LimitReader(part, 32))
				telemetry.StepIndex, _ = strconv.Atoi(strings.TrimSpace(string(b)))
			case "pose":
				b, _ := io.ReadAll(io.LimitReader(part, 32))
				telemetry.Pose = moderation.LivenessPose(strings.TrimSpace(string(b)))
			case "face_count":
				b, _ := io.ReadAll(io.LimitReader(part, 16))
				telemetry.FaceCount, _ = strconv.Atoi(strings.TrimSpace(string(b)))
			case "yaw_deg":
				b, _ := io.ReadAll(io.LimitReader(part, 32))
				telemetry.YawDeg, _ = strconv.ParseFloat(strings.TrimSpace(string(b)), 64)
			case "pitch_deg":
				b, _ := io.ReadAll(io.LimitReader(part, 32))
				telemetry.PitchDeg, _ = strconv.ParseFloat(strings.TrimSpace(string(b)), 64)
			case "roll_deg":
				b, _ := io.ReadAll(io.LimitReader(part, 32))
				telemetry.RollDeg, _ = strconv.ParseFloat(strings.TrimSpace(string(b)), 64)
			case "hold_ms":
				b, _ := io.ReadAll(io.LimitReader(part, 32))
				telemetry.HoldMs, _ = strconv.ParseInt(strings.TrimSpace(string(b)), 10, 64)
			case "motion_delta_deg":
				b, _ := io.ReadAll(io.LimitReader(part, 32))
				telemetry.MotionDeltaDeg, _ = strconv.ParseFloat(strings.TrimSpace(string(b)), 64)
			case "left_eye_open_prob":
				b, _ := io.ReadAll(io.LimitReader(part, 32))
				telemetry.LeftEyeOpenProb, _ = strconv.ParseFloat(strings.TrimSpace(string(b)), 64)
			case "right_eye_open_prob":
				b, _ := io.ReadAll(io.LimitReader(part, 32))
				telemetry.RightEyeOpenProb, _ = strconv.ParseFloat(strings.TrimSpace(string(b)), 64)
			case "brightness":
				b, _ := io.ReadAll(io.LimitReader(part, 32))
				telemetry.Brightness, _ = strconv.ParseFloat(strings.TrimSpace(string(b)), 64)
			case "client_capture_ms":
				b, _ := io.ReadAll(io.LimitReader(part, 32))
				telemetry.ClientCaptureMs, _ = strconv.ParseInt(strings.TrimSpace(string(b)), 10, 64)
			}
			_ = part.Close()
		}
	} else {
		var req LivenessStepPayload
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, moderation.MaxLivenessFrameBytes*2)).Decode(&req); err != nil {
			sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_liveness_step", err, sanitizer.GenericErrorMessage)
			return
		}
		telemetry = moderation.LivenessStepTelemetry{
			ChallengeID:      req.ChallengeID,
			StepIndex:        req.StepIndex,
			Pose:             moderation.LivenessPose(strings.TrimSpace(req.Pose)),
			FaceCount:        req.FaceCount,
			YawDeg:           req.YawDeg,
			PitchDeg:         req.PitchDeg,
			RollDeg:          req.RollDeg,
			HoldMs:           req.HoldMs,
			MotionDeltaDeg:   req.MotionDeltaDeg,
			LeftEyeOpenProb:  req.LeftEyeOpenProb,
			RightEyeOpenProb: req.RightEyeOpenProb,
			Brightness:       req.Brightness,
			ClientCaptureMs:  req.ClientCaptureMs,
		}
		if decoded, dErr := base64.StdEncoding.DecodeString(strings.TrimSpace(req.FrameBase64)); dErr == nil {
			frameBytes = decoded
		}
	}

	res, err := h.ensureModerationService().SubmitLivenessStep(claims.UserID, deviceFP, telemetry, frameBytes)
	// Clear captured selfie buffer immediately
	for i := range frameBytes {
		frameBytes[i] = 0
	}
	if err != nil {
		h.audit.Record(claims.UserID, "appeal_liveness_step_rejected", deviceFP, ipFP, map[string]string{
			"challenge_id": telemetry.ChallengeID,
			"pose":         string(telemetry.Pose),
		})
		writeModerationErr(w, err, 0)
		return
	}

	h.audit.Record(claims.UserID, "appeal_liveness_step_passed", deviceFP, ipFP, map[string]string{
		"challenge_id": res.ChallengeID,
		"pose":         string(telemetry.Pose),
	})
	writeJSON(w, http.StatusOK, res)
}

func (h *Handler) handleAppealSubmit(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}

	var phoneToken, livenessToken, challengeID, docTypeRaw, explanation string
	var frontBytes, backBytes []byte

	ct := strings.ToLower(strings.TrimSpace(r.Header.Get("Content-Type")))
	if strings.HasPrefix(ct, "multipart/form-data") {
		r.Body = http.MaxBytesReader(w, r.Body, moderation.MaxIDImageBytes*2+128*1024)
		mr, err := r.MultipartReader()
		if err != nil {
			sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "appeal_submit_multipart", err, "Invalid appeal submission.")
			return
		}
		for {
			part, pErr := mr.NextPart()
			if pErr != nil {
				break
			}
			switch part.FormName() {
			case "front_document":
				if raw, rErr := io.ReadAll(io.LimitReader(part, moderation.MaxIDImageBytes+1)); rErr == nil {
					frontBytes = raw
				}
			case "back_document":
				if raw, rErr := io.ReadAll(io.LimitReader(part, moderation.MaxIDImageBytes+1)); rErr == nil {
					backBytes = raw
				}
			case "phone_token":
				b, _ := io.ReadAll(io.LimitReader(part, 2048))
				phoneToken = strings.TrimSpace(string(b))
			case "liveness_token":
				b, _ := io.ReadAll(io.LimitReader(part, 2048))
				livenessToken = strings.TrimSpace(string(b))
			case "challenge_id":
				b, _ := io.ReadAll(io.LimitReader(part, 128))
				challengeID = strings.TrimSpace(string(b))
			case "document_type":
				b, _ := io.ReadAll(io.LimitReader(part, 64))
				docTypeRaw = strings.TrimSpace(string(b))
			case "explanation":
				b, _ := io.ReadAll(io.LimitReader(part, 1024))
				explanation = strings.TrimSpace(string(b))
			}
			_ = part.Close()
		}
	} else {
		var payload struct {
			PhoneToken          string `json:"phone_token"`
			LivenessToken       string `json:"liveness_token"`
			ChallengeID         string `json:"challenge_id"`
			DocumentType        string `json:"document_type"`
			Explanation         string `json:"explanation"`
			FrontDocumentBase64 string `json:"front_document_base64"`
			BackDocumentBase64  string `json:"back_document_base64"`
		}
		if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, moderation.MaxIDImageBytes*2)).Decode(&payload); err != nil {
			sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_appeal_submit", err, sanitizer.GenericErrorMessage)
			return
		}
		phoneToken = payload.PhoneToken
		livenessToken = payload.LivenessToken
		challengeID = payload.ChallengeID
		docTypeRaw = payload.DocumentType
		explanation = payload.Explanation
		frontBytes, _ = base64.StdEncoding.DecodeString(strings.TrimSpace(payload.FrontDocumentBase64))
		if strings.TrimSpace(payload.BackDocumentBase64) != "" {
			backBytes, _ = base64.StdEncoding.DecodeString(strings.TrimSpace(payload.BackDocumentBase64))
		}
	}

	snap, appealCase, err := h.ensureModerationService().SubmitAppeal(
		claims.UserID,
		deviceFP,
		phoneToken,
		livenessToken,
		challengeID,
		moderation.IdentityDocumentType(strings.ToLower(strings.TrimSpace(docTypeRaw))),
		explanation,
		frontBytes,
		backBytes,
	)
	if err != nil {
		writeModerationErr(w, err, 0)
		return
	}
	h.audit.Record(claims.UserID, "appeal_submitted", deviceFP, ipFP, map[string]string{
		"appeal_id": appealCase.AppealID,
		"attempt":   strconv.Itoa(appealCase.AttemptNumber),
		"doc_type":  string(appealCase.DocumentType),
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":    true,
		"appeal":     appealCase,
		"moderation": snap,
	})
}

func (h *Handler) handleAdminListPendingAppeals(w http.ResponseWriter, r *http.Request) {
	if !h.requireAdminKey(w, r) {
		return
	}
	appeals := h.ensureModerationService().ListPendingAppeals()
	writeJSON(w, http.StatusOK, map[string]any{
		"success": true,
		"items":   appeals,
	})
}

func (h *Handler) handleAdminAppealVerdict(w http.ResponseWriter, r *http.Request) {
	if !h.requireAdminKey(w, r) {
		return
	}
	appealID := security.SanitizeText(r.PathValue("appealId"), 80, false)
	var payload AdminAppealVerdictPayload
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&payload); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_admin_verdict", err, sanitizer.GenericErrorMessage)
		return
	}

	snap, appealCase, err := h.ensureModerationService().ResolveAppealVerdict(
		appealID,
		payload.Decision,
		payload.Reason,
		payload.ReviewerID,
	)
	if err != nil {
		writeModerationErr(w, err, 0)
		return
	}
	if snap.Status == moderation.StatusRestored {
		h.contacts.SetRiskScore(appealCase.UserID, snap.RiskScore)
	}
	h.audit.Record(appealCase.UserID, "appeal_verdict_"+appealCase.Status, "", "", map[string]string{
		"appeal_id": appealCase.AppealID,
		"reviewer":  appealCase.ReviewerID,
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":    true,
		"appeal":     appealCase,
		"moderation": snap,
	})
}

func writeModerationErr(w http.ResponseWriter, err error, cooldownSec int64) {
	switch {
	case errors.Is(err, moderation.ErrSmsUnavailable):
		writeJSON(w, http.StatusServiceUnavailable, map[string]any{
			"success": false,
			"error":   "sms_provider_unavailable",
			"message": "SMS verification service is currently unavailable. Configure server SMS secrets.",
		})
	case errors.Is(err, moderation.ErrRateLimited):
		writeJSON(w, http.StatusTooManyRequests, map[string]any{
			"success":          false,
			"error":            "rate_limited",
			"cooldown_seconds": cooldownSec,
			"message":          "Please wait before requesting another verification code.",
		})
	case errors.Is(err, moderation.ErrInvalidPhone):
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "invalid_phone", err, "Enter a valid phone number.")
	case errors.Is(err, moderation.ErrInvalidOtp):
		sanitizer.WriteSanitizedError(w, http.StatusUnauthorized, "invalid_otp", err, "Incorrect or expired SMS verification code.")
	case errors.Is(err, moderation.ErrInvalidStepToken):
		sanitizer.WriteSanitizedError(w, http.StatusUnauthorized, "invalid_step_token", err, "Verification session expired. Please restart this step.")
	case errors.Is(err, moderation.ErrLivenessFailed):
		sanitizer.WriteSanitizedError(w, http.StatusUnprocessableEntity, "liveness_failed", err, "Live face check failed. Follow the movement prompts clearly.")
	case errors.Is(err, moderation.ErrInvalidDocument):
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "invalid_document", err, "Capture a clear photo of your valid identity document.")
	case errors.Is(err, moderation.ErrPermanentlyDisabled):
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "account_disabled", err, "This account has been permanently disabled.")
	case errors.Is(err, moderation.ErrAppealUnderReview):
		sanitizer.WriteSanitizedError(w, http.StatusConflict, "appeal_under_review", err, "Your appeal is already under review.")
	case errors.Is(err, moderation.ErrMaxAppealsReached):
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "max_appeals_reached", err, "No further appeal attempts remain.")
	case errors.Is(err, moderation.ErrNotSuspended):
		sanitizer.WriteSanitizedError(w, http.StatusConflict, "not_suspended", err, "This account is not suspended.")
	case errors.Is(err, moderation.ErrAppealNotFound):
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "appeal_not_found", err, "Appeal case not found.")
	case errors.Is(err, moderation.ErrAppealAlreadyDecided):
		sanitizer.WriteSanitizedError(w, http.StatusConflict, "appeal_already_decided", err, "Appeal verdict has already been recorded.")
	default:
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "moderation_error", err, sanitizer.GenericErrorMessage)
	}
}
