package notifications

import (
	"bytes"
	"context"
	"crypto/rand"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"errors"
	"net/http"
	"os"
	"strings"
	"sync"
	"time"

	"telefam.company/backend/internal/security"
)

var (
	ErrInvalidPushToken = errors.New("invalid push token")
	ErrTokenNotFound    = errors.New("push token not found")
)

// DevicePushToken stores a registered device push token scoped to one authenticated user.
type DevicePushToken struct {
	TokenID     string `json:"token_id"`
	UserID      string `json:"-"`
	DeviceID    string `json:"device_id"`
	Platform    string `json:"platform"` // android | ios | desktop
	TokenValue  string `json:"-"`
	TokenSHA256 string `json:"-"`
	AppVersion  string `json:"app_version,omitempty"`
	IsActive    bool   `json:"is_active"`
	CreatedAtMs int64  `json:"created_at_ms"`
	UpdatedAtMs int64  `json:"updated_at_ms"`
	RevokedAtMs int64  `json:"revoked_at_ms,omitempty"`
}

// PushPayload is the data payload delivered via FCM HTTP v1 (or queued locally as fallback).
type PushPayload struct {
	NotificationID string            `json:"notification_id"`
	Kind           string            `json:"kind"`
	Title          string            `json:"title"`
	Body           string            `json:"body"`
	DeepLink       string            `json:"deep_link"`
	ImageURL       string            `json:"image_url,omitempty"`
	Data           map[string]string `json:"data,omitempty"`
}

// PushDispatchResult records whether push delivery ran via FCM or fell back safely.
type PushDispatchResult struct {
	Provider      string `json:"provider"` // fcm_v1 | local_fallback
	Delivered     int    `json:"delivered"`
	Failed        int    `json:"failed"`
	FCMConfigured bool   `json:"fcm_configured"`
}

// PushService manages user push token registration, revocation, and FCM HTTP v1 dispatch.
type PushService struct {
	mu          sync.RWMutex
	byUser      map[string]map[string]*DevicePushToken // userID -> deviceID -> token
	httpClient  *http.Client
	fcmProject  string
	fcmBearer   string
}

func NewPushService() *PushService {
	projectID := strings.TrimSpace(os.Getenv("FCM_PROJECT_ID"))
	accessToken := strings.TrimSpace(os.Getenv("FCM_ACCESS_TOKEN"))
	return &PushService{
		byUser: make(map[string]map[string]*DevicePushToken),
		httpClient: &http.Client{
			Timeout: 6 * time.Second,
		},
		fcmProject: projectID,
		fcmBearer:  accessToken,
	}
}

func (p *PushService) IsFCMConfigured() bool {
	return p.fcmProject != "" && p.fcmBearer != ""
}

func randomTokenID() string {
	var b [10]byte
	_, _ = rand.Read(b[:])
	return "ptk_" + hex.EncodeToString(b[:])
}

func hashToken(token string) string {
	sum := sha256.Sum256([]byte(token))
	return hex.EncodeToString(sum[:])
}

// Register stores or rotates a push token strictly scoped to the authenticated user & device.
func (p *PushService) Register(userID, deviceID, platform, tokenValue, appVersion string) (*DevicePushToken, error) {
	uid := strings.TrimSpace(userID)
	did := security.SanitizeText(deviceID, 120, false)
	plat := strings.ToLower(strings.TrimSpace(platform))
	tok := strings.TrimSpace(tokenValue)
	ver := security.SanitizeText(appVersion, 40, false)

	if uid == "" || did == "" || tok == "" || len(tok) < 12 || len(tok) > 4096 {
		return nil, ErrInvalidPushToken
	}
	if plat != "android" && plat != "ios" && plat != "desktop" {
		return nil, ErrInvalidPushToken
	}
	now := time.Now().UTC().UnixMilli()
	p.mu.Lock()
	defer p.mu.Unlock()
	devices := p.byUser[uid]
	if devices == nil {
		devices = make(map[string]*DevicePushToken)
		p.byUser[uid] = devices
	}
	tokenID := randomTokenID()
	createdAt := now
	if prev, ok := devices[did]; ok && prev != nil {
		tokenID = prev.TokenID
		createdAt = prev.CreatedAtMs
	}
	entry := &DevicePushToken{
		TokenID:     tokenID,
		UserID:      uid,
		DeviceID:    did,
		Platform:    plat,
		TokenValue:  tok,
		TokenSHA256: hashToken(tok),
		AppVersion:  ver,
		IsActive:    true,
		CreatedAtMs: createdAt,
		UpdatedAtMs: now,
		RevokedAtMs: 0,
	}
	devices[did] = entry
	cp := *entry
	return &cp, nil
}

// Revoke disables push notifications for a specific device owned by userID.
func (p *PushService) Revoke(userID, deviceID string) error {
	uid := strings.TrimSpace(userID)
	did := security.SanitizeText(deviceID, 120, false)
	p.mu.Lock()
	defer p.mu.Unlock()
	devices := p.byUser[uid]
	if devices == nil {
		return ErrTokenNotFound
	}
	entry, ok := devices[did]
	if !ok || entry == nil {
		return ErrTokenNotFound
	}
	entry.IsActive = false
	entry.RevokedAtMs = time.Now().UTC().UnixMilli()
	entry.UpdatedAtMs = entry.RevokedAtMs
	return nil
}

// DispatchAsync sends a push notification via FCM HTTP v1 when credentials are configured,
// otherwise reports local_fallback cleanly without erroring or exposing secrets.
func (p *PushService) Dispatch(ctx context.Context, recipientUserID string, payload PushPayload) PushDispatchResult {
	p.mu.RLock()
	devices := p.byUser[recipientUserID]
	targets := make([]DevicePushToken, 0, len(devices))
	for _, d := range devices {
		if d != nil && d.IsActive && d.TokenValue != "" {
			targets = append(targets, *d)
		}
	}
	p.mu.RUnlock()

	if !p.IsFCMConfigured() {
		return PushDispatchResult{
			Provider:      "local_fallback",
			Delivered:     0,
			Failed:        0,
			FCMConfigured: false,
		}
	}
	if len(targets) == 0 {
		return PushDispatchResult{
			Provider:      "fcm_v1",
			Delivered:     0,
			Failed:        0,
			FCMConfigured: true,
		}
	}

	endpoint := "https://fcm.googleapis.com/v1/projects/" + p.fcmProject + "/messages:send"
	delivered := 0
	failed := 0
	for _, target := range targets {
		dataMap := map[string]string{
			"notification_id": payload.NotificationID,
			"kind":            payload.Kind,
			"deep_link":       payload.DeepLink,
		}
		for k, v := range payload.Data {
			dataMap[k] = v
		}
		bodyObj := map[string]any{
			"message": map[string]any{
				"token": target.TokenValue,
				"notification": map[string]string{
					"title": payload.Title,
					"body":  payload.Body,
				},
				"data": dataMap,
			},
		}
		if payload.ImageURL != "" {
			msg := bodyObj["message"].(map[string]any)
			notif := msg["notification"].(map[string]string)
			notif["image"] = payload.ImageURL
		}
		raw, err := json.Marshal(bodyObj)
		if err != nil {
			failed++
			continue
		}
		req, err := http.NewRequestWithContext(ctx, http.MethodPost, endpoint, bytes.NewReader(raw))
		if err != nil {
			failed++
			continue
		}
		req.Header.Set("Authorization", "Bearer "+p.fcmBearer)
		req.Header.Set("Content-Type", "application/json")
		resp, err := p.httpClient.Do(req)
		if err != nil {
			failed++
			continue
		}
		_ = resp.Body.Close()
		if resp.StatusCode >= 200 && resp.StatusCode < 300 {
			delivered++
		} else {
			failed++
		}
	}
	return PushDispatchResult{
		Provider:      "fcm_v1",
		Delivered:     delivered,
		Failed:        failed,
		FCMConfigured: true,
	}
}
