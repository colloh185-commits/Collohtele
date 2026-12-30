package auth

import (
	"crypto/hmac"
	"crypto/rand"
	"crypto/sha256"
	"crypto/subtle"
	"encoding/base64"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"math/big"
	"net/http"
	"net/url"
	"sort"
	"strings"
	"time"

	sanitizer "telefam.company/backend/internal/errors"
	"telefam.company/backend/internal/moderation"
	"telefam.company/backend/internal/security"
)

const (
	deviceLinkChallengeTTL      = 10 * time.Minute
	deviceLinkCodeLength        = 8
	deviceLinkCodeAlphabet      = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
	deviceLinkOnlineWindow      = 5 * time.Minute
	deviceLinkRateWindow        = 1 * time.Minute
	deviceLinkMaxChallengeBurst = 12
	deviceLinkMaxPreviewBurst   = 15
	deviceLinkModeHubQR         = "hub_qr"
	deviceLinkModeNewDeviceQR   = "new_device_qr"
)

// DeviceLinkChallenge stores only salted SHA-256 hashes of QR tokens, link codes, and poll tokens.
type DeviceLinkChallenge struct {
	ChallengeID          string
	OwnerUserID          string
	OwnerEmail           string
	Mode                 string // "hub_qr" | "new_device_qr"
	CreatorDeviceFP      string
	CreatorDeviceName    string
	CreatorPlatform      string
	CreatorIPMasked      string
	CreatorLocation      string
	CreatorCountryISO    string
	QRTokenHash          string
	LinkCodeHash         string
	PollTokenHash        []byte
	RequestingDeviceFP   string
	RequestingDeviceName string
	RequestingPlatform   string
	RequestingIPMasked   string
	RequestingLocation   string
	RequestingCountryISO string
	RequestPollTokenHash []byte
	Status               string // "pending" | "pending_confirmation" | "approved" | "syncing" | "synced" | "denied" | "expired" | "consumed"
	IssuedFamilyID       string
	LinkedVia            string
	CreatedAt            time.Time
	ExpiresAt            time.Time
	RespondedAt          time.Time
	RespondedByDeviceFP  string
	SyncedAt             time.Time
}

type CreateDeviceLinkChallengeRequest struct {
	Mode string `json:"mode,omitempty"` // "hub_qr" (default when authenticated) or "new_device_qr"
}

type CreateDeviceLinkChallengeResponse struct {
	Success      bool   `json:"success"`
	ChallengeID  string `json:"challenge_id"`
	Mode         string `json:"mode"`
	QRPayload    string `json:"qr_payload"`
	LinkCode     string `json:"link_code"`
	PollToken    string `json:"poll_token"`
	Status       string `json:"status"`
	TTLSeconds   int64  `json:"ttl_seconds"`
	ExpiresAtMs  int64  `json:"expires_at_ms"`
	ServerTimeMs int64  `json:"server_time_ms"`
}

type DeviceLinkPreviewRequest struct {
	QRPayload string `json:"qr_payload,omitempty"`
	LinkCode  string `json:"link_code,omitempty"`
}

type DeviceLinkDeviceInfoDTO struct {
	DeviceName string `json:"device_name"`
	Platform   string `json:"platform"`
	Location   string `json:"location"`
	IPMasked   string `json:"ip_masked"`
	CountryISO string `json:"country_iso,omitempty"`
}

type DeviceLinkPreviewResponse struct {
	Success                 bool                    `json:"success"`
	ChallengeID             string                  `json:"challenge_id"`
	Mode                    string                  `json:"mode"`
	Status                  string                  `json:"status"`
	RequiresHubConfirmation bool                    `json:"requires_hub_confirmation"`
	RequestPollToken        string                  `json:"request_poll_token,omitempty"`
	TargetDevice            DeviceLinkDeviceInfoDTO `json:"target_device"`
	ExpiresAtMs             int64                   `json:"expires_at_ms"`
	RemainingSeconds        int64                   `json:"remaining_seconds"`
}

type DeviceLinkRespondRequest struct {
	ChallengeID string `json:"challenge_id"`
	Action      string `json:"action"` // "approve" | "deny"
}

type DeviceLinkRespondResponse struct {
	Success          bool                     `json:"success"`
	ChallengeID      string                   `json:"challenge_id"`
	Status           string                   `json:"status"`
	LinkedDeviceName string                   `json:"linked_device_name,omitempty"`
	LinkedLocation   string                   `json:"linked_location,omitempty"`
	LinkedDevice     *DeviceLinkDeviceInfoDTO `json:"linked_device,omitempty"`
	ServerTimeMs     int64                    `json:"server_time_ms"`
}

type DeviceLinkStatusResponse struct {
	Success             bool                           `json:"success"`
	ChallengeID         string                         `json:"challenge_id"`
	Mode                string                         `json:"mode"`
	Status              string                         `json:"status"`
	RemainingSeconds    int64                          `json:"remaining_seconds"`
	ExpiresAtMs         int64                          `json:"expires_at_ms"`
	ServerTimeMs        int64                          `json:"server_time_ms"`
	PendingDevice       *DeviceLinkDeviceInfoDTO       `json:"pending_device,omitempty"`
	UserID              string                         `json:"user_id,omitempty"`
	Email               string                         `json:"email,omitempty"`
	SessionToken        string                         `json:"session_token,omitempty"`
	RefreshToken        string                         `json:"refresh_token,omitempty"`
	AccessExpiresInSec  int64                          `json:"access_expires_in_seconds,omitempty"`
	RefreshExpiresInSec int64                          `json:"refresh_expires_in_seconds,omitempty"`
	SuggestedFullName   string                         `json:"suggested_full_name,omitempty"`
	SuggestedUsername   string                         `json:"suggested_username,omitempty"`
	ProfileCompleted    bool                           `json:"profile_completed,omitempty"`
	Moderation          *moderation.ModerationSnapshot `json:"moderation,omitempty"`
}

type DeviceLinkSyncAckRequest struct {
	ChallengeID string `json:"challenge_id"`
}

type DeviceLinkSyncAckResponse struct {
	Success     bool   `json:"success"`
	ChallengeID string `json:"challenge_id"`
	Status      string `json:"status"`
	SyncedAtMs  int64  `json:"synced_at_ms"`
}

type ActiveLinkedDeviceDTO struct {
	DeviceID     string `json:"device_id"`
	DeviceName   string `json:"device_name"`
	Platform     string `json:"platform"`
	Location     string `json:"location"`
	CountryISO   string `json:"country_iso"`
	IPMasked     string `json:"ip_masked"`
	Online       bool   `json:"online"`
	IsCurrent    bool   `json:"is_current"`
	LastActiveMs int64  `json:"last_active_ms"`
	LinkedAtMs   int64  `json:"linked_at_ms"`
}

type ActiveLinkedDevicesResponse struct {
	Success      bool                    `json:"success"`
	Devices      []ActiveLinkedDeviceDTO `json:"devices"`
	ServerTimeMs int64                   `json:"server_time_ms"`
}

type RevokeDeviceResponse struct {
	Success           bool   `json:"success"`
	RevokedDeviceID   string `json:"revoked_device_id,omitempty"`
	RevokedCount      int    `json:"revoked_count"`
	RevokedFamilyIDs  int    `json:"revoked_families"`
	Message           string `json:"message"`
}

func (h *Handler) opaqueDeviceID(userID, deviceFP string) string {
	mac := hmac.New(sha256.New, h.tokens.signingSecret)
	_, _ = mac.Write([]byte("devid:" + userID + ":" + deviceFP))
	return "dev_" + hex.EncodeToString(mac.Sum(nil))[:20]
}

func (h *Handler) hashDeviceLinkSecret(kind, raw string) string {
	mac := hmac.New(sha256.New, h.tokens.signingSecret)
	_, _ = mac.Write([]byte("dlink:" + kind + ":" + raw))
	return hex.EncodeToString(mac.Sum(nil))
}

func hashDeviceLinkPollToken(pollToken, deviceFP string) []byte {
	sum := sha256.Sum256([]byte("dlpt:" + pollToken + ":" + deviceFP))
	return sum[:]
}

func generateDeviceLinkCode() (string, error) {
	alphabetLen := big.NewInt(int64(len(deviceLinkCodeAlphabet)))
	out := make([]byte, deviceLinkCodeLength)
	for i := range out {
		n, err := rand.Int(rand.Reader, alphabetLen)
		if err != nil {
			return "", err
		}
		out[i] = deviceLinkCodeAlphabet[n.Int64()]
	}
	return string(out), nil
}

func normalizeDeviceLinkCode(raw string) string {
	var b strings.Builder
	for _, r := range strings.ToUpper(strings.TrimSpace(raw)) {
		if (r >= 'A' && r <= 'Z') || (r >= '2' && r <= '9') {
			b.WriteRune(r)
		}
	}
	return b.String()
}

func extractQRTokenFromPayload(raw string) string {
	trimmed := strings.TrimSpace(raw)
	if trimmed == "" || len(trimmed) > 512 {
		return ""
	}
	if strings.HasPrefix(trimmed, "telefam://") {
		parsed, err := url.Parse(trimmed)
		if err != nil || parsed.Host != "link" {
			return ""
		}
		return strings.TrimSpace(parsed.Query().Get("t"))
	}
	if strings.Contains(trimmed, "://") {
		return ""
	}
	return trimmed
}

func (h *Handler) allowDeviceLinkBurstLocked(bucketKey string, maxCount int, now time.Time) bool {
	if h.deviceLinkRate == nil {
		h.deviceLinkRate = make(map[string][]time.Time)
	}
	cutoff := now.Add(-deviceLinkRateWindow)
	prev := h.deviceLinkRate[bucketKey]
	kept := prev[:0]
	for _, ts := range prev {
		if ts.After(cutoff) {
			kept = append(kept, ts)
		}
	}
	if len(kept) >= maxCount {
		h.deviceLinkRate[bucketKey] = kept
		return false
	}
	h.deviceLinkRate[bucketKey] = append(kept, now)
	return true
}

func (h *Handler) recordDeviceSessionLocked(userID, deviceFP, familyID string) {
	if userID == "" || deviceFP == "" || familyID == "" {
		return
	}
	if h.deviceFamilyIDs == nil {
		h.deviceFamilyIDs = make(map[string]map[string][]string)
	}
	byDev := h.deviceFamilyIDs[userID]
	if byDev == nil {
		byDev = make(map[string][]string)
		h.deviceFamilyIDs[userID] = byDev
	}
	for _, existing := range byDev[deviceFP] {
		if existing == familyID {
			return
		}
	}
	byDev[deviceFP] = append(byDev[deviceFP], familyID)
}

func (h *Handler) revokeDeviceFamiliesLocked(userID, deviceFP string) int {
	if h.deviceFamilyIDs == nil {
		return 0
	}
	byDev := h.deviceFamilyIDs[userID]
	if byDev == nil {
		return 0
	}
	families := byDev[deviceFP]
	for _, fid := range families {
		h.tokens.RevokeFamily(fid)
	}
	delete(byDev, deviceFP)
	return len(families)
}

func (h *Handler) revokeOtherDeviceFamiliesLocked(userID, keepDeviceFP, keepFamilyID string) (revokedDevices int, revokedFamilies int) {
	if devs := h.trustedDevices[userID]; devs != nil {
		for fp, rec := range devs {
			if fp == keepDeviceFP || rec == nil || rec.Revoked {
				continue
			}
			rec.Revoked = true
			revokedDevices++
		}
	}
	if h.deviceFamilyIDs != nil {
		if byDev := h.deviceFamilyIDs[userID]; byDev != nil {
			for fp, fams := range byDev {
				if fp == keepDeviceFP {
					if keepFamilyID != "" {
						kept := fams[:0]
						for _, fid := range fams {
							if fid == keepFamilyID {
								kept = append(kept, fid)
							} else {
								h.tokens.RevokeFamily(fid)
								revokedFamilies++
							}
						}
						byDev[fp] = kept
					}
					continue
				}
				for _, fid := range fams {
					h.tokens.RevokeFamily(fid)
					revokedFamilies++
				}
				delete(byDev, fp)
			}
		}
	}
	return revokedDevices, revokedFamilies
}

func (h *Handler) findLinkChallengeBySecretLocked(qrToken, normCode string) *DeviceLinkChallenge {
	if qrToken != "" {
		qrHash := h.hashDeviceLinkSecret("qr", qrToken)
		for _, ch := range h.deviceLinkChallenges {
			if subtle.ConstantTimeCompare([]byte(ch.QRTokenHash), []byte(qrHash)) == 1 {
				return ch
			}
		}
	}
	if normCode != "" {
		codeHash := h.hashDeviceLinkSecret("code", normCode)
		for _, ch := range h.deviceLinkChallenges {
			if subtle.ConstantTimeCompare([]byte(ch.LinkCodeHash), []byte(codeHash)) == 1 {
				return ch
			}
		}
	}
	return nil
}

func (h *Handler) optionalAuth(r *http.Request) (AccessClaims, string, string, bool) {
	deviceFP, err := h.fp.ExtractDeviceFingerprint(r)
	if err != nil {
		return AccessClaims{}, "", "", false
	}
	ipFP := h.fp.ExtractIPFingerprint(r)
	authHeader := strings.TrimSpace(r.Header.Get("Authorization"))
	if !strings.HasPrefix(authHeader, "Bearer ") {
		return AccessClaims{}, deviceFP, ipFP, false
	}
	token := strings.TrimSpace(strings.TrimPrefix(authHeader, "Bearer "))
	if token == "" {
		return AccessClaims{}, deviceFP, ipFP, false
	}
	claims, err := h.tokens.VerifyAccessToken(token, deviceFP)
	if err != nil {
		return AccessClaims{}, deviceFP, ipFP, false
	}
	return claims, deviceFP, ipFP, true
}

func expireIfNeeded(ch *DeviceLinkChallenge, now time.Time) {
	if ch == nil {
		return
	}
	if now.After(ch.ExpiresAt) && (ch.Status == "pending" || ch.Status == "pending_confirmation") {
		ch.Status = "expired"
	}
}

func (h *Handler) handleCreateDeviceLinkChallenge(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, isAuthed := h.optionalAuth(r)
	if deviceFP == "" {
		sanitizer.WriteSanitizedError(w, http.StatusUnauthorized, "device_link_missing_fp", nil, "Missing device identifier.")
		return
	}

	var req CreateDeviceLinkChallengeRequest
	if r.Body != nil {
		_ = json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&req)
	}
	mode := strings.ToLower(strings.TrimSpace(req.Mode))
	if mode == "" {
		if isAuthed {
			mode = deviceLinkModeHubQR
		} else {
			mode = deviceLinkModeNewDeviceQR
		}
	}
	if mode != deviceLinkModeHubQR && mode != deviceLinkModeNewDeviceQR {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "device_link_invalid_mode", nil, "Invalid linking mode.")
		return
	}
	if mode == deviceLinkModeHubQR && !isAuthed {
		sanitizer.WriteSanitizedError(w, http.StatusUnauthorized, "device_link_auth_required", nil, "Sign in to generate a link code.")
		return
	}

	rawTokenBytes := make([]byte, 24)
	if _, err := rand.Read(rawTokenBytes); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusInternalServerError, "device_link_entropy", err, sanitizer.GenericErrorMessage)
		return
	}
	rawQRToken := base64.RawURLEncoding.EncodeToString(rawTokenBytes)
	qrPayload := "telefam://link?t=" + url.QueryEscape(rawQRToken)

	now := time.Now().UTC()
	devName, platform, loc, ipMasked, countryISO := extractRequestDeviceContext(r)
	if devName == "" {
		devName = "Telefam Device"
	}
	if loc == "" {
		loc = "Unknown location"
	}

	h.mu.Lock()
	if !h.allowDeviceLinkBurstLocked("create:"+deviceFP, deviceLinkMaxChallengeBurst, now) {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusTooManyRequests, "device_link_rate_limited", nil, "Too many requests. Try again shortly.")
		return
	}
	if h.deviceLinkChallenges == nil {
		h.deviceLinkChallenges = make(map[string]*DeviceLinkChallenge)
	}

	// Expire any older pending challenge issued by the same device & mode to keep active set minimal.
	for _, prev := range h.deviceLinkChallenges {
		if prev.CreatorDeviceFP == deviceFP && prev.Mode == mode && (prev.Status == "pending" || prev.Status == "pending_confirmation") {
			prev.Status = "expired"
		}
	}

	// Generate a unique 8-character human-friendly code.
	var rawCode string
	for attempt := 0; attempt < 8; attempt++ {
		cand, err := generateDeviceLinkCode()
		if err != nil {
			h.mu.Unlock()
			sanitizer.WriteSanitizedError(w, http.StatusInternalServerError, "device_link_code_gen", err, sanitizer.GenericErrorMessage)
			return
		}
		if h.findLinkChallengeBySecretLocked("", cand) == nil {
			rawCode = cand
			break
		}
	}
	if rawCode == "" {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusInternalServerError, "device_link_code_collision", nil, sanitizer.GenericErrorMessage)
		return
	}

	challengeID := "dl_" + randomHex(12)
	pollToken := "dlpt_" + randomHex(24)
	ch := &DeviceLinkChallenge{
		ChallengeID:       challengeID,
		Mode:              mode,
		CreatorDeviceFP:   deviceFP,
		CreatorDeviceName: devName,
		CreatorPlatform:   platform,
		CreatorIPMasked:   ipMasked,
		CreatorLocation:   loc,
		CreatorCountryISO: countryISO,
		QRTokenHash:       h.hashDeviceLinkSecret("qr", rawQRToken),
		LinkCodeHash:      h.hashDeviceLinkSecret("code", rawCode),
		PollTokenHash:     hashDeviceLinkPollToken(pollToken, deviceFP),
		Status:            "pending",
		CreatedAt:         now,
		ExpiresAt:         now.Add(deviceLinkChallengeTTL),
	}
	if isAuthed {
		ch.OwnerUserID = claims.UserID
		ch.OwnerEmail = claims.Email
		h.touchDeviceLastSeenLocked(claims.UserID, deviceFP, r)
	}
	h.deviceLinkChallenges[challengeID] = ch
	h.mu.Unlock()

	if isAuthed {
		h.audit.Record(claims.UserID, "device_link_challenge_created", deviceFP, ipFP, map[string]string{
			"challenge_id": challengeID,
			"mode":         mode,
		})
	}

	writeJSON(w, http.StatusOK, CreateDeviceLinkChallengeResponse{
		Success:      true,
		ChallengeID:  challengeID,
		Mode:         mode,
		QRPayload:    qrPayload,
		LinkCode:     rawCode,
		PollToken:    pollToken,
		Status:       ch.Status,
		TTLSeconds:   int64(deviceLinkChallengeTTL.Seconds()),
		ExpiresAtMs:  ch.ExpiresAt.UnixMilli(),
		ServerTimeMs: now.UnixMilli(),
	})
}

func (h *Handler) handlePreviewDeviceLink(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, isAuthed := h.optionalAuth(r)
	if deviceFP == "" {
		sanitizer.WriteSanitizedError(w, http.StatusUnauthorized, "device_link_missing_fp", nil, "Missing device identifier.")
		return
	}

	var req DeviceLinkPreviewRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "device_link_bad_payload", err, "Invalid link payload.")
		return
	}
	qrToken := extractQRTokenFromPayload(req.QRPayload)
	normCode := normalizeDeviceLinkCode(req.LinkCode)
	if qrToken == "" && len(normCode) != deviceLinkCodeLength {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "device_link_invalid_code", nil, "Enter a valid 8-character code.")
		return
	}

	now := time.Now().UTC()
	devName, platform, loc, ipMasked, countryISO := extractRequestDeviceContext(r)
	if devName == "" {
		devName = "New Device"
	}
	if loc == "" {
		loc = "Unknown location"
	}

	h.mu.Lock()
	if !h.allowDeviceLinkBurstLocked("preview:"+deviceFP, deviceLinkMaxPreviewBurst, now) &&
		!h.allowDeviceLinkBurstLocked("preview_ip:"+ipFP, deviceLinkMaxPreviewBurst, now) {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusTooManyRequests, "device_link_preview_rate_limit", nil, "Too many attempts. Wait a minute.")
		return
	}

	ch := h.findLinkChallengeBySecretLocked(qrToken, normCode)
	if ch == nil {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "device_link_not_found", nil, "Code not found or expired.")
		return
	}
	expireIfNeeded(ch, now)
	if ch.Status == "expired" {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusGone, "device_link_expired", nil, "Code expired. Refresh and try again.")
		return
	}
	if ch.Status != "pending" && ch.Status != "pending_confirmation" {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusConflict, "device_link_already_used", nil, "Code was already used.")
		return
	}
	if ch.CreatorDeviceFP == deviceFP {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusConflict, "cannot_link_same_device", nil, "Use a second device to scan or enter this code.")
		return
	}

	linkedVia := "code_link"
	if qrToken != "" {
		linkedVia = "qr_link"
	}
	remaining := int64(ch.ExpiresAt.Sub(now).Seconds())
	if remaining < 0 {
		remaining = 0
	}

	if ch.Mode == deviceLinkModeHubQR {
		// A new device scanned/entered the signed-in Hub's code.
		// Require the signed-in Hub to confirm before issuing any session tokens.
		reqPollToken := "dlrq_" + randomHex(24)
		ch.RequestingDeviceFP = deviceFP
		ch.RequestingDeviceName = devName
		ch.RequestingPlatform = platform
		ch.RequestingIPMasked = ipMasked
		ch.RequestingLocation = loc
		ch.RequestingCountryISO = countryISO
		ch.RequestPollTokenHash = hashDeviceLinkPollToken(reqPollToken, deviceFP)
		ch.LinkedVia = linkedVia
		ch.Status = "pending_confirmation"
		targetInfo := DeviceLinkDeviceInfoDTO{
			DeviceName: ch.CreatorDeviceName,
			Platform:   ch.CreatorPlatform,
			Location:   ch.CreatorLocation,
			IPMasked:   ch.CreatorIPMasked,
			CountryISO: ch.CreatorCountryISO,
		}
		challengeID := ch.ChallengeID
		ownerUserID := ch.OwnerUserID
		expMs := ch.ExpiresAt.UnixMilli()
		h.mu.Unlock()

		h.audit.Record(ownerUserID, "device_link_confirmation_requested", deviceFP, ipFP, map[string]string{
			"challenge_id": challengeID,
			"device_name":  devName,
			"location":     loc,
		})

		writeJSON(w, http.StatusOK, DeviceLinkPreviewResponse{
			Success:                 true,
			ChallengeID:             challengeID,
			Mode:                    deviceLinkModeHubQR,
			Status:                  "pending_confirmation",
			RequiresHubConfirmation: true,
			RequestPollToken:        reqPollToken,
			TargetDevice:            targetInfo,
			ExpiresAtMs:             expMs,
			RemainingSeconds:        remaining,
		})
		return
	}

	// Mode == new_device_qr: the signed-in Hub scanned/entered the new device's code.
	if !isAuthed {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusUnauthorized, "device_link_auth_required", nil, "Sign in on this device to approve linking.")
		return
	}
	ch.OwnerUserID = claims.UserID
	ch.OwnerEmail = claims.Email
	ch.LinkedVia = linkedVia
	ch.Status = "pending_confirmation"
	ch.RequestingDeviceFP = ch.CreatorDeviceFP
	ch.RequestingDeviceName = ch.CreatorDeviceName
	ch.RequestingPlatform = ch.CreatorPlatform
	ch.RequestingIPMasked = ch.CreatorIPMasked
	ch.RequestingLocation = ch.CreatorLocation
	ch.RequestingCountryISO = ch.CreatorCountryISO
	targetInfo := DeviceLinkDeviceInfoDTO{
		DeviceName: ch.CreatorDeviceName,
		Platform:   ch.CreatorPlatform,
		Location:   ch.CreatorLocation,
		IPMasked:   ch.CreatorIPMasked,
		CountryISO: ch.CreatorCountryISO,
	}
	challengeID := ch.ChallengeID
	expMs := ch.ExpiresAt.UnixMilli()
	h.mu.Unlock()

	writeJSON(w, http.StatusOK, DeviceLinkPreviewResponse{
		Success:                 true,
		ChallengeID:             challengeID,
		Mode:                    deviceLinkModeNewDeviceQR,
		Status:                  "pending_confirmation",
		RequiresHubConfirmation: false,
		TargetDevice:            targetInfo,
		ExpiresAtMs:             expMs,
		RemainingSeconds:        remaining,
	})
}

func (h *Handler) handleRespondDeviceLink(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	var req DeviceLinkRespondRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "device_link_bad_respond", err, "Invalid request.")
		return
	}
	challengeID := strings.TrimSpace(req.ChallengeID)
	action := strings.ToLower(strings.TrimSpace(req.Action))
	if challengeID == "" || (action != "approve" && action != "deny") {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "device_link_invalid_action", nil, "Invalid action.")
		return
	}

	now := time.Now().UTC()
	h.mu.Lock()
	ch, exists := h.deviceLinkChallenges[challengeID]
	if !exists {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "device_link_not_found", nil, "Link request not found.")
		return
	}
	expireIfNeeded(ch, now)
	if ch.OwnerUserID != claims.UserID {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "device_link_forbidden", nil, "Not authorized for this link request.")
		return
	}
	if ch.Status == "expired" {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusGone, "device_link_expired", nil, "Link request expired.")
		return
	}
	if ch.Status != "pending_confirmation" {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusConflict, "device_link_not_confirmable", nil, "Link request cannot be updated.")
		return
	}
	if ch.RequestingDeviceFP == "" || ch.RequestingDeviceFP == deviceFP {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusConflict, "device_link_self_approve", nil, "A different signed-in device must approve.")
		return
	}

	ch.RespondedAt = now
	ch.RespondedByDeviceFP = deviceFP
	if action == "deny" {
		ch.Status = "denied"
		h.mu.Unlock()
		h.audit.Record(claims.UserID, "device_link_denied", deviceFP, ipFP, map[string]string{
			"challenge_id": challengeID,
		})
		writeJSON(w, http.StatusOK, DeviceLinkRespondResponse{
			Success:      true,
			ChallengeID:  challengeID,
			Status:       "denied",
			ServerTimeMs: now.UnixMilli(),
		})
		return
	}

	ch.Status = "approved"
	info := &DeviceLinkDeviceInfoDTO{
		DeviceName: ch.RequestingDeviceName,
		Platform:   ch.RequestingPlatform,
		Location:   ch.RequestingLocation,
		IPMasked:   ch.RequestingIPMasked,
		CountryISO: ch.RequestingCountryISO,
	}
	h.mu.Unlock()

	h.audit.Record(claims.UserID, "device_link_approved", deviceFP, ipFP, map[string]string{
		"challenge_id": challengeID,
		"device_name":  info.DeviceName,
		"location":     info.Location,
	})

	writeJSON(w, http.StatusOK, DeviceLinkRespondResponse{
		Success:          true,
		ChallengeID:      challengeID,
		Status:           "approved",
		LinkedDeviceName: info.DeviceName,
		LinkedLocation:   info.Location,
		LinkedDevice:     info,
		ServerTimeMs:     now.UnixMilli(),
	})
}

func (h *Handler) handleGetDeviceLinkStatus(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, isAuthed := h.optionalAuth(r)
	if deviceFP == "" {
		sanitizer.WriteSanitizedError(w, http.StatusUnauthorized, "device_link_missing_fp", nil, "Missing device identifier.")
		return
	}
	challengeID := strings.TrimSpace(r.PathValue("id"))
	pollToken := strings.TrimSpace(r.URL.Query().Get("poll_token"))
	if pollToken == "" {
		pollToken = strings.TrimSpace(r.Header.Get("X-Telefam-Poll-Token"))
	}
	if challengeID == "" || pollToken == "" {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "device_link_missing_poll", nil, "Missing challenge poll token.")
		return
	}

	now := time.Now().UTC()
	candHash := hashDeviceLinkPollToken(pollToken, deviceFP)

	h.mu.Lock()
	ch, exists := h.deviceLinkChallenges[challengeID]
	if !exists {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "device_link_not_found", nil, "Link request not found.")
		return
	}
	expireIfNeeded(ch, now)

	isCreator := len(ch.PollTokenHash) > 0 && subtle.ConstantTimeCompare(ch.PollTokenHash, candHash) == 1
	isRequester := len(ch.RequestPollTokenHash) > 0 && subtle.ConstantTimeCompare(ch.RequestPollTokenHash, candHash) == 1
	if !isCreator && !isRequester {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "device_link_bad_poll_token", nil, "Invalid poll token.")
		return
	}
	if isAuthed && ch.Mode == deviceLinkModeHubQR && isCreator && ch.OwnerUserID != claims.UserID {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "device_link_owner_mismatch", nil, "Owner mismatch.")
		return
	}

	remaining := int64(ch.ExpiresAt.Sub(now).Seconds())
	if remaining < 0 {
		remaining = 0
	}

	// Determine whether THIS caller is the new device entitled to claim the session tokens once approved.
	callerIsNewDevice := (ch.Mode == deviceLinkModeHubQR && isRequester && ch.RequestingDeviceFP == deviceFP) ||
		(ch.Mode == deviceLinkModeNewDeviceQR && isCreator && ch.CreatorDeviceFP == deviceFP)

	if ch.Status == "approved" && callerIsNewDevice && ch.IssuedFamilyID == "" {
		userID := ch.OwnerUserID
		email := ch.OwnerEmail
		devName := ch.RequestingDeviceName
		if devName == "" {
			devName = ch.CreatorDeviceName
		}
		h.recordTrustedDeviceAndEmailLocked(userID, email, deviceFP, r)
		if devRec := h.trustedDevices[userID][deviceFP]; devRec != nil {
			if devName != "" && (devRec.DeviceName == "" || devRec.DeviceName == "Telefam Device") {
				devRec.DeviceName = devName
			}
			if ch.RequestingPlatform != "" && devRec.Platform == "" {
				devRec.Platform = ch.RequestingPlatform
			}
			if ch.RequestingLocation != "" && devRec.LastLocation == "" {
				devRec.LastLocation = ch.RequestingLocation
			}
		}
		storedProf, profileDone := h.profiles[userID]
		// Claim slot before unlocking so concurrent polls can never double-issue tokens.
		ch.IssuedFamilyID = "pending"
		ch.Status = "syncing"
		h.mu.Unlock()

		pair, familyID, err := h.tokens.IssueInitialPair(userID, email, deviceFP)
		if err != nil {
			h.mu.Lock()
			ch.IssuedFamilyID = ""
			ch.Status = "approved"
			h.mu.Unlock()
			sanitizer.WriteSanitizedError(w, http.StatusInternalServerError, "device_link_issue_tokens", err, sanitizer.GenericErrorMessage)
			return
		}
		h.mu.Lock()
		ch.IssuedFamilyID = familyID
		h.recordDeviceSessionLocked(userID, deviceFP, familyID)
		h.mu.Unlock()

		fullName, username := security.AutofillFromEmail(email)
		if storedProf.FullName != "" {
			fullName = storedProf.FullName
		}
		if storedProf.Username != "" {
			username = storedProf.Username
		}
		h.audit.Record(userID, "device_link_session_issued", deviceFP, ipFP, map[string]string{
			"challenge_id": challengeID,
			"linked_via":   ch.LinkedVia,
		})
		modSnap := h.ensureModerationService().GetSnapshot(userID)
		writeJSON(w, http.StatusOK, DeviceLinkStatusResponse{
			Success:             true,
			ChallengeID:         challengeID,
			Mode:                ch.Mode,
			Status:              "syncing",
			RemainingSeconds:    remaining,
			ExpiresAtMs:         ch.ExpiresAt.UnixMilli(),
			ServerTimeMs:        now.UnixMilli(),
			UserID:              userID,
			Email:               email,
			SessionToken:        pair.AccessToken,
			RefreshToken:        pair.RefreshToken,
			AccessExpiresInSec:  pair.AccessExpiresInSec,
			RefreshExpiresInSec: pair.RefreshExpiresInSec,
			SuggestedFullName:   fullName,
			SuggestedUsername:   username,
			ProfileCompleted:    profileDone,
			Moderation:          &modSnap,
		})
		return
	}

	var pendingInfo *DeviceLinkDeviceInfoDTO
	if ch.RequestingDeviceName != "" && (ch.Status == "pending_confirmation" || ch.Status == "approved" || ch.Status == "syncing" || ch.Status == "synced") {
		pendingInfo = &DeviceLinkDeviceInfoDTO{
			DeviceName: ch.RequestingDeviceName,
			Platform:   ch.RequestingPlatform,
			Location:   ch.RequestingLocation,
			IPMasked:   ch.RequestingIPMasked,
			CountryISO: ch.RequestingCountryISO,
		}
	}
	status := ch.Status
	mode := ch.Mode
	expMs := ch.ExpiresAt.UnixMilli()
	h.mu.Unlock()

	writeJSON(w, http.StatusOK, DeviceLinkStatusResponse{
		Success:          true,
		ChallengeID:      challengeID,
		Mode:             mode,
		Status:           status,
		RemainingSeconds: remaining,
		ExpiresAtMs:      expMs,
		ServerTimeMs:     now.UnixMilli(),
		PendingDevice:    pendingInfo,
	})
}

func (h *Handler) handleDeviceLinkSyncAck(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	var req DeviceLinkSyncAckRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 2048)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "device_link_bad_sync_ack", err, "Invalid request.")
		return
	}
	challengeID := strings.TrimSpace(req.ChallengeID)
	now := time.Now().UTC()

	h.mu.Lock()
	ch, exists := h.deviceLinkChallenges[challengeID]
	if !exists {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "device_link_not_found", nil, "Link request not found.")
		return
	}
	if ch.OwnerUserID != claims.UserID || ch.RequestingDeviceFP != deviceFP {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "device_link_sync_forbidden", nil, "Not authorized.")
		return
	}
	if ch.Status != "syncing" && ch.Status != "approved" && ch.Status != "synced" {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusConflict, "device_link_invalid_sync_state", nil, "Device is not ready to sync.")
		return
	}
	ch.Status = "synced"
	ch.SyncedAt = now
	h.touchDeviceLastSeenLocked(claims.UserID, deviceFP, r)
	h.mu.Unlock()

	h.audit.Record(claims.UserID, "device_link_synced", deviceFP, ipFP, map[string]string{
		"challenge_id": challengeID,
	})

	writeJSON(w, http.StatusOK, DeviceLinkSyncAckResponse{
		Success:     true,
		ChallengeID: challengeID,
		Status:      "synced",
		SyncedAtMs:  now.UnixMilli(),
	})
}

func (h *Handler) touchDeviceLastSeenLocked(userID, deviceFP string, r *http.Request) {
	if userID == "" || deviceFP == "" {
		return
	}
	devs := h.trustedDevices[userID]
	if devs == nil {
		return
	}
	rec := devs[deviceFP]
	if rec == nil || rec.Revoked {
		return
	}
	now := time.Now().UTC()
	rec.LastSeenAt = now
	if r != nil {
		devName, platform, loc, ipMasked, countryISO := extractRequestDeviceContext(r)
		if devName != "" && (rec.DeviceName == "" || rec.DeviceName == "Telefam Device") {
			rec.DeviceName = devName
		}
		if platform != "" && (rec.Platform == "" || rec.Platform == "unknown") {
			rec.Platform = platform
		}
		if loc != "" && loc != "Unknown location" {
			rec.LastLocation = loc
		}
		if ipMasked != "" {
			rec.LastIPMasked = ipMasked
		}
		if countryISO != "" {
			rec.CountryISO = countryISO
		}
	}
}

func (h *Handler) handleListActiveDevices(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	now := time.Now().UTC()

	h.mu.Lock()
	// Ensure caller's current device is tracked & fresh.
	h.recordTrustedDeviceAndEmailLocked(claims.UserID, claims.Email, deviceFP, r)
	h.recordDeviceSessionLocked(claims.UserID, deviceFP, claims.FamilyID)
	devs := h.trustedDevices[claims.UserID]
	items := make([]ActiveLinkedDeviceDTO, 0, len(devs))
	for fp, rec := range devs {
		if rec == nil || rec.Revoked {
			continue
		}
		loc := strings.TrimSpace(rec.LastLocation)
		if loc == "" {
			if rec.CountryISO != "" {
				if cname := isoCountryNames[rec.CountryISO]; cname != "" {
					loc = cname
				} else {
					loc = rec.CountryISO
				}
			} else {
				loc = "Unknown location"
			}
		}
		platform := strings.TrimSpace(rec.Platform)
		if platform == "" {
			platform = "unknown"
		}
		isCurrent := fp == deviceFP
		isOnline := isCurrent || now.Sub(rec.LastSeenAt) <= deviceLinkOnlineWindow
		items = append(items, ActiveLinkedDeviceDTO{
			DeviceID:     h.opaqueDeviceID(claims.UserID, fp),
			DeviceName:   rec.DeviceName,
			Platform:     platform,
			Location:     loc,
			CountryISO:   rec.CountryISO,
			IPMasked:     rec.LastIPMasked,
			Online:       isOnline,
			IsCurrent:    isCurrent,
			LastActiveMs: rec.LastSeenAt.UnixMilli(),
			LinkedAtMs:   rec.CreatedAt.UnixMilli(),
		})
	}
	h.mu.Unlock()

	sort.Slice(items, func(i, j int) bool {
		if items[i].IsCurrent != items[j].IsCurrent {
			return items[i].IsCurrent
		}
		if items[i].Online != items[j].Online {
			return items[i].Online
		}
		return items[i].LastActiveMs > items[j].LastActiveMs
	})

	writeJSON(w, http.StatusOK, ActiveLinkedDevicesResponse{
		Success:      true,
		Devices:      items,
		ServerTimeMs: now.UnixMilli(),
	})
}

func (h *Handler) handleRevokeLinkedDevice(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	targetID := strings.TrimSpace(r.PathValue("deviceId"))
	if targetID == "" || !strings.HasPrefix(targetID, "dev_") {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "device_revoke_bad_id", nil, "Invalid device ID.")
		return
	}

	h.mu.Lock()
	devs := h.trustedDevices[claims.UserID]
	var targetFP string
	var targetName string
	for fp, rec := range devs {
		if rec == nil || rec.Revoked {
			continue
		}
		if h.opaqueDeviceID(claims.UserID, fp) == targetID {
			targetFP = fp
			targetName = rec.DeviceName
			break
		}
	}
	if targetFP == "" {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "device_revoke_not_found", nil, "Device not found.")
		return
	}
	if targetFP == deviceFP {
		h.mu.Unlock()
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "use_logout_for_current_device", nil, "Use Sign Out to log out from this device.")
		return
	}
	h.revokeDeviceLocked(claims.UserID, targetFP)
	revokedFamilies := h.revokeDeviceFamiliesLocked(claims.UserID, targetFP)
	h.mu.Unlock()

	h.audit.Record(claims.UserID, "device_revoked", deviceFP, ipFP, map[string]string{
		"revoked_device_id":   targetID,
		"revoked_device_name": targetName,
		"revoked_families":    fmt.Sprintf("%d", revokedFamilies),
	})

	writeJSON(w, http.StatusOK, RevokeDeviceResponse{
		Success:          true,
		RevokedDeviceID:  targetID,
		RevokedCount:     1,
		RevokedFamilyIDs: revokedFamilies,
		Message:          "Device logged out.",
	})
}

func (h *Handler) handleLogoutOtherDevices(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}

	h.mu.Lock()
	revokedDevices, revokedFamilies := h.revokeOtherDeviceFamiliesLocked(claims.UserID, deviceFP, claims.FamilyID)
	h.touchDeviceLastSeenLocked(claims.UserID, deviceFP, r)
	h.mu.Unlock()

	h.audit.Record(claims.UserID, "devices_logout_others", deviceFP, ipFP, map[string]string{
		"revoked_devices":  fmt.Sprintf("%d", revokedDevices),
		"revoked_families": fmt.Sprintf("%d", revokedFamilies),
	})

	writeJSON(w, http.StatusOK, RevokeDeviceResponse{
		Success:          true,
		RevokedCount:     revokedDevices,
		RevokedFamilyIDs: revokedFamilies,
		Message:          "Logged out from other devices.",
	})
}

// Keep unused error import lint-free? Removed errors if unused.
var _ = errors.New
