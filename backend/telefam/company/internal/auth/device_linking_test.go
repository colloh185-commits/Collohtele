package auth

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"
	"time"
)

func setupTestDeviceLinkMux(t *testing.T) (*Handler, *http.ServeMux, func(), string, string, string) {
	t.Helper()
	h, mux, cleanup := buildTestMuxWithMailer(t, nil)
	userID := "usr_link_owner"
	email := "owner@telefam.test"
	hubRawFP := "raw_fp_hub_tecno_kn3"
	req := httptest.NewRequest(http.MethodGet, "/v1/devices/active", nil)
	req.Header.Set("X-Telefam-Device-FP", hubRawFP)
	req.Header.Set("X-Telefam-Device-Name", "TECNO KN3")
	req.Header.Set("X-Telefam-Platform", "android")
	req.Header.Set("CF-IPCity", "Bomet")
	req.Header.Set("CF-IPCountry", "KE")
	hubFP, err := h.fp.ExtractDeviceFingerprint(req)
	if err != nil {
		t.Fatalf("extract hub fp: %v", err)
	}
	pair, familyID, err := h.tokens.IssueInitialPair(userID, email, hubFP)
	if err != nil {
		t.Fatalf("issue hub tokens: %v", err)
	}
	h.mu.Lock()
	h.recordTrustedDeviceAndEmailLocked(userID, email, hubFP, req)
	h.recordDeviceSessionLocked(userID, hubFP, familyID)
	h.mu.Unlock()
	return h, mux, cleanup, pair.AccessToken, hubRawFP, userID
}

func doJSONReq(mux *http.ServeMux, method, path, bearer, rawDeviceFP string, headers map[string]string, body any) *httptest.ResponseRecorder {
	var raw []byte
	if body != nil {
		raw, _ = json.Marshal(body)
	}
	req := httptest.NewRequest(method, path, bytes.NewReader(raw))
	req.Header.Set("Content-Type", "application/json")
	if bearer != "" {
		req.Header.Set("Authorization", "Bearer "+bearer)
	}
	if rawDeviceFP != "" {
		req.Header.Set("X-Telefam-Device-FP", rawDeviceFP)
	}
	for k, v := range headers {
		req.Header.Set(k, v)
	}
	rec := httptest.NewRecorder()
	mux.ServeHTTP(rec, req)
	return rec
}

func TestDeviceLinkQRFlowAndExactRemoteLogout(t *testing.T) {
	h, mux, cleanup, hubToken, hubRawFP, userID := setupTestDeviceLinkMux(t)
	defer cleanup()
	hubHeaders := map[string]string{
		"X-Telefam-Device-Name": "TECNO KN3",
		"X-Telefam-Platform":    "android",
		"CF-IPCity":             "Bomet",
		"CF-IPCountry":          "KE",
	}
	laptopRawFP := "raw_fp_new_macbook_pro"
	laptopHeaders := map[string]string{
		"X-Telefam-Device-Name": "MacBook Pro",
		"X-Telefam-Platform":    "macos",
		"CF-IPCity":             "Nairobi",
		"CF-IPCountry":          "KE",
	}

	// 1. Hub creates 10-minute challenge
	rec := doJSONReq(mux, http.MethodPost, "/v1/devices/link/challenge", hubToken, hubRawFP, hubHeaders, map[string]string{"mode": "hub_qr"})
	if rec.Code != http.StatusOK {
		t.Fatalf("create challenge failed: %d %s", rec.Code, rec.Body.String())
	}
	var ch CreateDeviceLinkChallengeResponse
	_ = json.Unmarshal(rec.Body.Bytes(), &ch)
	if ch.TTLSeconds != 600 || len(ch.LinkCode) != 8 || ch.QRPayload == "" {
		t.Fatalf("unexpected challenge payload: %+v", ch)
	}

	// 2. Ensure plaintext code/QR are NOT stored directly in server struct
	h.mu.Lock()
	stored := h.deviceLinkChallenges[ch.ChallengeID]
	h.mu.Unlock()
	if stored == nil || stored.LinkCodeHash == ch.LinkCode || stored.QRTokenHash == ch.QRPayload {
		t.Fatalf("secrets must be stored hashed")
	}

	// 3. New device previews using QR payload -> enters pending_confirmation
	prevRec := doJSONReq(mux, http.MethodPost, "/v1/devices/link/preview", "", laptopRawFP, laptopHeaders, map[string]string{"qr_payload": ch.QRPayload})
	if prevRec.Code != http.StatusOK {
		t.Fatalf("preview failed: %d %s", prevRec.Code, prevRec.Body.String())
	}
	var prev DeviceLinkPreviewResponse
	_ = json.Unmarshal(prevRec.Body.Bytes(), &prev)
	if !prev.RequiresHubConfirmation || prev.RequestPollToken == "" {
		t.Fatalf("expected hub confirmation requirement: %+v", prev)
	}

	// 4. Hub polls and sees pending device info for Confirmation Card
	hubPoll := doJSONReq(mux, http.MethodGet, "/v1/devices/link/challenge/"+ch.ChallengeID+"/status?poll_token="+ch.PollToken, hubToken, hubRawFP, hubHeaders, nil)
	var hubStatus DeviceLinkStatusResponse
	_ = json.Unmarshal(hubPoll.Body.Bytes(), &hubStatus)
	if hubStatus.Status != "pending_confirmation" || hubStatus.PendingDevice == nil || hubStatus.PendingDevice.Location != "Nairobi, Kenya" {
		t.Fatalf("unexpected hub poll status: %+v", hubStatus)
	}

	// 5. Hub approves linking
	respRec := doJSONReq(mux, http.MethodPost, "/v1/devices/link/respond", hubToken, hubRawFP, hubHeaders, map[string]string{
		"challenge_id": ch.ChallengeID,
		"action":       "approve",
	})
	if respRec.Code != http.StatusOK {
		t.Fatalf("approve failed: %d %s", respRec.Code, respRec.Body.String())
	}

	// 6. New device polls -> receives session tokens and transitions to syncing
	lapPoll := doJSONReq(mux, http.MethodGet, "/v1/devices/link/challenge/"+ch.ChallengeID+"/status?poll_token="+prev.RequestPollToken, "", laptopRawFP, laptopHeaders, nil)
	var lapStatus DeviceLinkStatusResponse
	_ = json.Unmarshal(lapPoll.Body.Bytes(), &lapStatus)
	if lapStatus.Status != "syncing" || lapStatus.SessionToken == "" || lapStatus.RefreshToken == "" {
		t.Fatalf("expected syncing + tokens: %+v", lapStatus)
	}

	// 7. New device sends sync-ack -> synced
	ackRec := doJSONReq(mux, http.MethodPost, "/v1/devices/link/sync-ack", lapStatus.SessionToken, laptopRawFP, laptopHeaders, map[string]string{"challenge_id": ch.ChallengeID})
	if ackRec.Code != http.StatusOK {
		t.Fatalf("sync-ack failed: %d %s", ackRec.Code, ackRec.Body.String())
	}

	// 8. List active devices -> both present with real names & IP city/country
	listRec := doJSONReq(mux, http.MethodGet, "/v1/devices/active", hubToken, hubRawFP, hubHeaders, nil)
	var list ActiveLinkedDevicesResponse
	_ = json.Unmarshal(listRec.Body.Bytes(), &list)
	if len(list.Devices) != 2 {
		t.Fatalf("expected 2 active devices, got %d: %+v", len(list.Devices), list.Devices)
	}
	var macID string
	for _, d := range list.Devices {
		if !d.IsCurrent {
			macID = d.DeviceID
		}
	}
	if macID == "" {
		t.Fatalf("missing remote device id")
	}

	// 9. Exact remote logout: revoke ONLY MacBook Pro
	revRec := doJSONReq(mux, http.MethodDelete, "/v1/devices/"+macID, hubToken, hubRawFP, hubHeaders, nil)
	if revRec.Code != http.StatusOK {
		t.Fatalf("revoke device failed: %d %s", revRec.Code, revRec.Body.String())
	}

	// MacBook Pro immediately gets 401
	macCheck := doJSONReq(mux, http.MethodGet, "/v1/devices/active", lapStatus.SessionToken, laptopRawFP, laptopHeaders, nil)
	if macCheck.Code != http.StatusUnauthorized {
		t.Fatalf("expected 401 for revoked device, got %d", macCheck.Code)
	}
	// Hub stays 200
	hubCheck := doJSONReq(mux, http.MethodGet, "/v1/devices/active", hubToken, hubRawFP, hubHeaders, nil)
	if hubCheck.Code != http.StatusOK {
		t.Fatalf("expected hub to remain 200, got %d", hubCheck.Code)
	}

	// 10. Expired challenge check
	h.mu.Lock()
	stored.ExpiresAt = time.Now().UTC().Add(-time.Second)
	stored.Status = "pending"
	h.mu.Unlock()
	expRec := doJSONReq(mux, http.MethodPost, "/v1/devices/link/preview", "", "raw_fp_third", laptopHeaders, map[string]string{"link_code": ch.LinkCode})
	if expRec.Code != http.StatusGone {
		t.Fatalf("expected 410 for expired code, got %d %s", expRec.Code, expRec.Body.String())
	}

	_ = userID
}
