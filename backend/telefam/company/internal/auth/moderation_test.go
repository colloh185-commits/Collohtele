package auth

import (
	"bytes"
	"encoding/base64"
	"encoding/json"
	"image"
	"image/color"
	"image/png"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"

	"telefam.company/backend/internal/audit"
	"telefam.company/backend/internal/contacts"
	"telefam.company/backend/internal/fingerprint"
	"telefam.company/backend/internal/mailer"
	"telefam.company/backend/internal/moderation"
	"telefam.company/backend/internal/posts"
	"telefam.company/backend/internal/ratelimit"
	"telefam.company/backend/internal/sms"
)

func makeTestPNG(w, h int, seed byte) []byte {
	img := image.NewRGBA(image.Rect(0, 0, w, h))
	for y := 0; y < h; y++ {
		for x := 0; x < w; x++ {
			img.Set(x, y, color.RGBA{
				R: uint8((x + int(seed)) % 255),
				G: uint8((y + int(seed)*3) % 255),
				B: uint8((x ^ y) % 255),
				A: 255,
			})
		}
	}
	var buf bytes.Buffer
	_ = png.Encode(&buf, img)
	return buf.Bytes()
}

func setupModerationTestMux(t *testing.T, smsSender *sms.Sender) (*Handler, http.Handler) {
	t.Helper()
	secret := []byte("0123456789abcdef0123456789abcdef")
	fp := fingerprint.NewService(secret)
	lim := ratelimit.NewLimiter()
	otpSvc := NewOtpService(secret, "https://telefam.company")
	tokSvc := NewTokenService(secret)
	aud := audit.NewLogger()
	contactsSvc := contacts.NewService()
	h := NewHandler(fp, lim, otpSvc, tokSvc, aud, mailer.NewResendClient("", ""), contactsSvc)
	if smsSender != nil {
		h.SetSmsSender(smsSender)
	}
	mux := http.NewServeMux()
	h.RegisterRoutes(mux)
	return h, mux
}

func authHeaders(token, deviceFP string) map[string]string {
	return map[string]string{
		"Authorization":       "Bearer " + token,
		"X-Telefam-Device-Id": deviceFP,
		"Content-Type":        "application/json",
	}
}

func doJSONReq(t *testing.T, mux http.Handler, method, path string, body any, headers map[string]string) *httptest.ResponseRecorder {
	t.Helper()
	var buf bytes.Buffer
	if body != nil {
		if err := json.NewEncoder(&buf).Encode(body); err != nil {
			t.Fatalf("encode req: %v", err)
		}
	}
	req := httptest.NewRequest(method, path, &buf)
	req.RemoteAddr = "203.0.113.10:44321"
	for k, v := range headers {
		req.Header.Set(k, v)
	}
	rec := httptest.NewRecorder()
	mux.ServeHTTP(rec, req)
	return rec
}

func TestSuspensionThresholdPublicRemovalAndActionGating(t *testing.T) {
	h, mux := setupModerationTestMux(t, nil)

	const devA = "device-fp-alpha-0001"
	const devB = "device-fp-beta-0002"
	pairA, _, err := h.tokens.IssueInitialPair("usr_alpha", "alpha@telefam.test", devA)
	if err != nil {
		t.Fatalf("issue alpha: %v", err)
	}
	pairB, _, err := h.tokens.IssueInitialPair("usr_beta", "beta@telefam.test", devB)
	if err != nil {
		t.Fatalf("issue beta: %v", err)
	}

	// Register both in directory and publish a public post by Alpha
	h.contacts.RegisterOrUpdateUser(contacts.DirectoryUser{
		UserID:     "usr_alpha",
		FullName:   "Alpha Creator",
		Username:   "alpha",
		Country:    "Kenya",
		CountryISO: "KE",
		CreatedAt:  time.Now().UTC(),
	}, devA)
	h.contacts.RegisterOrUpdateUser(contacts.DirectoryUser{
		UserID:     "usr_beta",
		FullName:   "Beta Viewer",
		Username:   "beta",
		Country:    "Kenya",
		CountryISO: "KE",
		CreatedAt:  time.Now().UTC(),
	}, devB)

	created, err := h.posts.CreatePost("usr_alpha", posts.CreatePostRequest{
		ClientOpID:  "op_alpha_1",
		Mode:        posts.ModeText,
		Privacy:     posts.PrivacyPublic,
		TextContent: "Hello public Telefam!",
	}, nil)
	if err != nil {
		t.Fatalf("create post: %v", err)
	}

	// Before suspension: Beta sees Alpha in feeds & contacts
	feedRec := doJSONReq(t, mux, http.MethodGet, "/v1/feeds?mode_group=home", nil, authHeaders(pairB.AccessToken, devB))
	if feedRec.Code != http.StatusOK {
		t.Fatalf("feeds status = %d", feedRec.Code)
	}
	if !strings.Contains(feedRec.Body.String(), created.PostID) {
		t.Fatalf("expected beta to see alpha post before suspension")
	}
	contactsRec := doJSONReq(t, mux, http.MethodGet, "/v1/contacts?filter=all", nil, authHeaders(pairB.AccessToken, devB))
	if !strings.Contains(contactsRec.Body.String(), "usr_alpha") {
		t.Fatalf("expected beta to see alpha in contacts before suspension")
	}

	// Push Alpha across 75% risk via multiple server-side violations
	for i := 0; i < 4; i++ {
		h.recordModerationViolation("usr_alpha", "community_report", "Spam and misleading content", 15.0, "usr_mod", "")
	}
	snap := h.ModerationService().GetSnapshot("usr_alpha")
	if snap.Status != moderation.StatusActive {
		t.Fatalf("expected active below 75%% (at 60%%), got %s (risk=%.1f)", snap.Status, snap.RiskScore)
	}
	snap = h.recordModerationViolation("usr_alpha", "community_report", "Harassment report", 15.0, "usr_mod2", "")
	if snap.RiskScore < 75.0 || snap.Status != moderation.StatusSuspended {
		t.Fatalf("expected auto-suspension at >=75%%, got status=%s risk=%.1f", snap.Status, snap.RiskScore)
	}
	if !h.ModerationService().VerifySnapshotSignature(snap) {
		t.Fatalf("expected valid HMAC signature on moderation snapshot")
	}

	// After suspension: Alpha's posts disappear from public feed, search, and contacts!
	feedAfter := doJSONReq(t, mux, http.MethodGet, "/v1/feeds?mode_group=home", nil, authHeaders(pairB.AccessToken, devB))
	if strings.Contains(feedAfter.Body.String(), created.PostID) {
		t.Fatalf("suspended user post still visible in public feed")
	}
	searchAfter := doJSONReq(t, mux, http.MethodGet, "/v1/feeds/search?q=Hello", nil, authHeaders(pairB.AccessToken, devB))
	if strings.Contains(searchAfter.Body.String(), created.PostID) {
		t.Fatalf("suspended user post still visible in search")
	}
	contactsAfter := doJSONReq(t, mux, http.MethodGet, "/v1/contacts?filter=all", nil, authHeaders(pairB.AccessToken, devB))
	if strings.Contains(contactsAfter.Body.String(), "usr_alpha") {
		t.Fatalf("suspended user still listed in contacts")
	}
	profAfter := doJSONReq(t, mux, http.MethodGet, "/v1/users/usr_alpha/profile", nil, authHeaders(pairB.AccessToken, devB))
	if profAfter.Code != http.StatusNotFound {
		t.Fatalf("expected non-owner profile view for suspended account to fail, got %d", profAfter.Code)
	}

	// Protected mutations for Alpha must return 403 Forbidden
	createWhileSusp := doJSONReq(t, mux, http.MethodPost, "/v1/posts", map[string]any{
		"client_op_id": "op_blocked",
		"mode":         "text",
		"text_content": "bypass attempt",
	}, authHeaders(pairA.AccessToken, devA))
	if createWhileSusp.Code != http.StatusForbidden {
		t.Fatalf("expected suspended post creation 403, got %d", createWhileSusp.Code)
	}
}

func TestStrictSmsLivenessAntiSpoofAndAdminVerdictLifecycle(t *testing.T) {
	t.Setenv("TELEFAM_ADMIN_API_KEY", "test-admin-secret-9988")

	// 1. Without SMS provider configured, request OTP must fail cleanly with 503 and never leak code
	hNoSms, muxNoSms := setupModerationTestMux(t, sms.NewGatewayTestSender("", "", "Telefam"))
	const dev = "device-appeal-0001"
	pairNoSms, _, _ := hNoSms.tokens.IssueInitialPair("usr_unconf", "u@telefam.test", dev)
	hNoSms.recordModerationViolation("usr_unconf", "safety", "Multiple guidelines violations", 80.0, "sys", "")
	unconfRec := doJSONReq(t, muxNoSms, http.MethodPost, "/v1/appeals/phone/request-otp", map[string]string{
		"country_iso":  "KE",
		"phone_number": "+254712345678",
	}, authHeaders(pairNoSms.AccessToken, dev))
	if unconfRec.Code != http.StatusServiceUnavailable {
		t.Fatalf("expected 503 when SMS secrets unconfigured, got %d (%s)", unconfRec.Code, unconfRec.Body.String())
	}

	// 2. With mock SMS provider configured, capture sent code securely from provider wire
	var lastSmsCode string
	smsSrv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		var p struct {
			To      string `json:"to"`
			Message string `json:"message"`
		}
		_ = json.NewDecoder(r.Body).Decode(&p)
		for _, tok := range strings.Fields(p.Message) {
			clean := strings.TrimRight(tok, ".")
			if len(clean) == 6 {
				lastSmsCode = clean
			}
		}
		w.WriteHeader(http.StatusOK)
	}))
	defer smsSrv.Close()

	h, mux := setupModerationTestMux(t, sms.NewGatewayTestSender(smsSrv.URL, "secret-gw-key", "Telefam"))
	pair, _, err := h.tokens.IssueInitialPair("usr_appeal", "appeal@telefam.test", dev)
	if err != nil {
		t.Fatalf("issue token: %v", err)
	}
	h.contacts.RegisterOrUpdateUser(contacts.DirectoryUser{
		UserID:     "usr_appeal",
		FullName:   "Appeal Member",
		Username:   "appealmember",
		Country:    "Kenya",
		CountryISO: "KE",
		CreatedAt:  time.Now().UTC(),
	}, dev)
	h.recordModerationViolation("usr_appeal", "spam", "Automated spam reports", 78.0, "sys", "")

	// Helper running a complete appeal attempt
	runAppealAttempt := func(attemptSeed byte, expectSuccess bool) string {
		otpReq := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/phone/request-otp", map[string]string{
			"country_iso":  "KE",
			"phone_number": "+254712345678",
		}, authHeaders(pair.AccessToken, dev))
		if otpReq.Code != http.StatusOK {
			t.Fatalf("sms otp req failed: %d %s", otpReq.Code, otpReq.Body.String())
		}
		if strings.Contains(otpReq.Body.String(), lastSmsCode) {
			t.Fatalf("OTP leaked in HTTP response!")
		}
		// Immediate retry must trigger rate limit
		rateRec := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/phone/request-otp", map[string]string{
			"country_iso":  "KE",
			"phone_number": "+254712345678",
		}, authHeaders(pair.AccessToken, dev))
		if rateRec.Code != http.StatusTooManyRequests {
			t.Fatalf("expected 429 cooldown on immediate SMS resend, got %d", rateRec.Code)
		}

		verifyRec := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/phone/verify-otp", map[string]string{
			"country_iso":  "KE",
			"phone_number": "+254712345678",
			"code":         lastSmsCode,
		}, authHeaders(pair.AccessToken, dev))
		if verifyRec.Code != http.StatusOK {
			t.Fatalf("verify sms failed: %d %s", verifyRec.Code, verifyRec.Body.String())
		}
		var verifyBody struct {
			PhoneToken string `json:"phone_token"`
		}
		_ = json.Unmarshal(verifyRec.Body.Bytes(), &verifyBody)
		if verifyBody.PhoneToken == "" {
			t.Fatalf("missing phone_token")
		}

		startRec := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/liveness/start", map[string]string{
			"phone_token": verifyBody.PhoneToken,
		}, authHeaders(pair.AccessToken, dev))
		if startRec.Code != http.StatusOK {
			t.Fatalf("liveness start failed: %d %s", startRec.Code, startRec.Body.String())
		}
		var chal moderation.LivenessChallengeResponse
		_ = json.Unmarshal(startRec.Body.Bytes(), &chal)
		if len(chal.Steps) != 3 {
			t.Fatalf("expected 3 liveness steps, got %d", len(chal.Steps))
		}

		// Anti-spoof check: identical/static frame or flat angle must be rejected
		badRec := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/liveness/step", LivenessStepPayload{
			ChallengeID:    chal.ChallengeID,
			StepIndex:      0,
			Pose:           string(chal.Steps[0].Pose),
			FaceCount:      1,
			YawDeg:         0.5,
			PitchDeg:       0.5,
			HoldMs:         700,
			MotionDeltaDeg: 0.2,
			FrameBase64:    base64.StdEncoding.EncodeToString(makeTestPNG(220, 220, attemptSeed)),
		}, authHeaders(pair.AccessToken, dev))
		if badRec.Code == http.StatusOK {
			t.Fatalf("expected static spoof liveness step to be rejected")
		}

		var livenessToken string
		for idx, st := range chal.Steps {
			yaw, pitch := 0.0, 0.0
			switch st.Pose {
			case moderation.PoseTurnRight:
				yaw = 24.0
			case moderation.PoseTurnLeft:
				yaw = -24.0
			case moderation.PoseLookUp:
				pitch = 16.0
			}
			stepRec := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/liveness/step", LivenessStepPayload{
				ChallengeID:      chal.ChallengeID,
				StepIndex:        idx,
				Pose:             string(st.Pose),
				FaceCount:        1,
				YawDeg:           yaw,
				PitchDeg:         pitch,
				HoldMs:           650,
				MotionDeltaDeg:   11.5,
				LeftEyeOpenProb:  0.9,
				RightEyeOpenProb: 0.9,
				FrameBase64:      base64.StdEncoding.EncodeToString(makeTestPNG(240, 240, attemptSeed+byte(idx*7+1))),
			}, authHeaders(pair.AccessToken, dev))
			if stepRec.Code != http.StatusOK {
				t.Fatalf("step %d (%s) failed: %d %s", idx, st.Pose, stepRec.Code, stepRec.Body.String())
			}
			var stepRes moderation.LivenessStepResult
			_ = json.Unmarshal(stepRec.Body.Bytes(), &stepRes)
			if stepRes.AllCompleted {
				livenessToken = stepRes.LivenessToken
			}
		}
		if livenessToken == "" {
			t.Fatalf("missing liveness_token after all 3 steps")
		}

		submitRec := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/submit", map[string]any{
			"phone_token":           verifyBody.PhoneToken,
			"liveness_token":        livenessToken,
			"challenge_id":          chal.ChallengeID,
			"document_type":         "national_id",
			"explanation":           "Account activity was misunderstood.",
			"front_document_base64": base64.StdEncoding.EncodeToString(makeTestPNG(480, 300, attemptSeed+50)),
		}, authHeaders(pair.AccessToken, dev))
		if expectSuccess && submitRec.Code != http.StatusOK {
			t.Fatalf("appeal submit failed: %d %s", submitRec.Code, submitRec.Body.String())
		}
		var subBody struct {
			Appeal     moderation.AppealCase        `json:"appeal"`
			Moderation moderation.ModerationSnapshot `json:"moderation"`
		}
		_ = json.Unmarshal(submitRec.Body.Bytes(), &subBody)
		if subBody.Moderation.Status != moderation.StatusUnderReview {
			t.Fatalf("expected under_review status after submit, got %s", subBody.Moderation.Status)
		}
		return subBody.Appeal.AppealID
	}

	// Reset cooldown between test runs helper when needed; run attempt 1
	appeal1 := runAppealAttempt(1, true)

	// Admin rejects attempt 1 -> User returns to suspended with CanRetryFinal = true
	unauthVerdict := doJSONReq(t, mux, http.MethodPost, "/v1/admin/appeals/"+appeal1+"/verdict", AdminAppealVerdictPayload{
		Decision: "rejected",
		Reason:   "ID glare detected",
	}, map[string]string{"Content-Type": "application/json", "X-Telefam-Admin-Key": "wrong-key"})
	if unauthVerdict.Code != http.StatusForbidden {
		t.Fatalf("expected 403 for invalid admin key, got %d", unauthVerdict.Code)
	}

	reject1 := doJSONReq(t, mux, http.MethodPost, "/v1/admin/appeals/"+appeal1+"/verdict", AdminAppealVerdictPayload{
		Decision:   "rejected",
		Reason:     "ID glare detected",
		ReviewerID: "trust_safety_1",
	}, map[string]string{"Content-Type": "application/json", "X-Telefam-Admin-Key": "test-admin-secret-9988"})
	if reject1.Code != http.StatusOK {
		t.Fatalf("admin verdict reject 1 failed: %d", reject1.Code)
	}
	snapAfterReject1 := h.ModerationService().GetSnapshot("usr_appeal")
	if snapAfterReject1.Status != moderation.StatusSuspended || !snapAfterReject1.CanRetryFinal || !snapAfterReject1.CanAppeal {
		t.Fatalf("expected suspended + can_retry_final after 1st reject, got %+v", snapAfterReject1)
	}

	// Clear SMS cooldown in limiter for deterministic 2nd attempt
	h.limiter = ratelimit.NewLimiter()
	h.ModerationService().SetNowFunc(func() time.Time { return time.Now().Add(2 * time.Hour) })
	// Re-init limiter in moderation by updating its rate limiter via fresh test user scenario OR approve/disable check on 2nd attempt:
	// Notice h.moderation holds pointer to initial limiter; reset cooldown via ResetAccountCooldown:
	// Wait: rateKey uses sha256 of phone; let's use secondary phone "+254799887766" for final attempt!
	otpReq2 := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/phone/request-otp", map[string]string{
		"country_iso":  "KE",
		"phone_number": "+254799887766",
	}, authHeaders(pair.AccessToken, dev))
	if otpReq2.Code != http.StatusOK {
		t.Fatalf("2nd attempt sms otp failed: %d %s", otpReq2.Code, otpReq2.Body.String())
	}
	v2 := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/phone/verify-otp", map[string]string{
		"country_iso":  "KE",
		"phone_number": "+254799887766",
		"code":         lastSmsCode,
	}, authHeaders(pair.AccessToken, dev))
	var v2b struct {
		PhoneToken string `json:"phone_token"`
	}
	_ = json.Unmarshal(v2.Body.Bytes(), &v2b)
	st2 := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/liveness/start", map[string]string{
		"phone_token": v2b.PhoneToken,
	}, authHeaders(pair.AccessToken, dev))
	var ch2 moderation.LivenessChallengeResponse
	_ = json.Unmarshal(st2.Body.Bytes(), &ch2)
	var liv2 string
	for idx, st := range ch2.Steps {
		yaw, pitch := 0.0, 0.0
		if st.Pose == moderation.PoseTurnRight {
			yaw = 25.0
		} else if st.Pose == moderation.PoseTurnLeft {
			yaw = -25.0
		} else {
			pitch = 16.0
		}
		sr := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/liveness/step", LivenessStepPayload{
			ChallengeID:      ch2.ChallengeID,
			StepIndex:        idx,
			Pose:             string(st.Pose),
			FaceCount:        1,
			YawDeg:           yaw,
			PitchDeg:         pitch,
			HoldMs:           700,
			MotionDeltaDeg:   12.0,
			LeftEyeOpenProb:  0.9,
			RightEyeOpenProb: 0.9,
			FrameBase64:      base64.StdEncoding.EncodeToString(makeTestPNG(240, 240, byte(90+idx))),
		}, authHeaders(pair.AccessToken, dev))
		var sres moderation.LivenessStepResult
		_ = json.Unmarshal(sr.Body.Bytes(), &sres)
		if sres.AllCompleted {
			liv2 = sres.LivenessToken
		}
	}
	sub2 := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/submit", map[string]any{
		"phone_token":           v2b.PhoneToken,
		"liveness_token":        liv2,
		"challenge_id":          ch2.ChallengeID,
		"document_type":         "passport",
		"explanation":           "Final appeal submission.",
		"front_document_base64": base64.StdEncoding.EncodeToString(makeTestPNG(500, 320, 140)),
	}, authHeaders(pair.AccessToken, dev))
	if sub2.Code != http.StatusOK {
		t.Fatalf("2nd attempt submit failed: %d %s", sub2.Code, sub2.Body.String())
	}
	var sub2Body struct {
		Appeal moderation.AppealCase `json:"appeal"`
	}
	_ = json.Unmarshal(sub2.Body.Bytes(), &sub2Body)

	// Approve on separate user test or test both approval & disablement:
	// First test rejecting 2nd appeal -> Permanently Disabled!
	reject2 := doJSONReq(t, mux, http.MethodPost, "/v1/admin/appeals/"+sub2Body.Appeal.AppealID+"/verdict", AdminAppealVerdictPayload{
		Decision:   "rejected",
		Reason:     "Document mismatch",
		ReviewerID: "trust_safety_lead",
	}, map[string]string{"Content-Type": "application/json", "X-Telefam-Admin-Key": "test-admin-secret-9988"})
	if reject2.Code != http.StatusOK {
		t.Fatalf("reject 2 failed: %d", reject2.Code)
	}
	finalSnap := h.ModerationService().GetSnapshot("usr_appeal")
	if finalSnap.Status != moderation.StatusPermanentlyDisabled || finalSnap.CanAppeal {
		t.Fatalf("expected permanently_disabled after 2nd rejection, got %+v", finalSnap)
	}

	// Test approval -> Restored + ShowRestoredWelcome + contacts/feed visibility restored
	h.recordModerationViolation("usr_restore", "spam", "False positive spam flag", 85.0, "sys", "")
	pairR, _, _ := h.tokens.IssueInitialPair("usr_restore", "restore@telefam.test", "dev-r")
	r1 := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/phone/request-otp", map[string]string{
		"country_iso":  "KE",
		"phone_number": "+254700112233",
	}, authHeaders(pairR.AccessToken, "dev-r"))
	if r1.Code != http.StatusOK {
		t.Fatalf("restore user sms failed: %d", r1.Code)
	}
	rv := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/phone/verify-otp", map[string]string{
		"country_iso":  "KE",
		"phone_number": "+254700112233",
		"code":         lastSmsCode,
	}, authHeaders(pairR.AccessToken, "dev-r"))
	var rvb struct {
		PhoneToken string `json:"phone_token"`
	}
	_ = json.Unmarshal(rv.Body.Bytes(), &rvb)
	rs := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/liveness/start", map[string]string{
		"phone_token": rvb.PhoneToken,
	}, authHeaders(pairR.AccessToken, "dev-r"))
	var rch moderation.LivenessChallengeResponse
	_ = json.Unmarshal(rs.Body.Bytes(), &rch)
	var rliv string
	for idx, st := range rch.Steps {
		yaw, pitch := 0.0, 0.0
		if st.Pose == moderation.PoseTurnRight {
			yaw = 24.0
		} else if st.Pose == moderation.PoseTurnLeft {
			yaw = -24.0
		} else {
			pitch = 15.0
		}
		sr := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/liveness/step", LivenessStepPayload{
			ChallengeID:      rch.ChallengeID,
			StepIndex:        idx,
			Pose:             string(st.Pose),
			FaceCount:        1,
			YawDeg:           yaw,
			PitchDeg:         pitch,
			HoldMs:           600,
			MotionDeltaDeg:   9.0,
			LeftEyeOpenProb:  0.88,
			RightEyeOpenProb: 0.91,
			FrameBase64:      base64.StdEncoding.EncodeToString(makeTestPNG(220, 220, byte(200+idx))),
		}, authHeaders(pairR.AccessToken, "dev-r"))
		var sres moderation.LivenessStepResult
		_ = json.Unmarshal(sr.Body.Bytes(), &sres)
		if sres.AllCompleted {
			rliv = sres.LivenessToken
		}
	}
	rsub := doJSONReq(t, mux, http.MethodPost, "/v1/appeals/submit", map[string]any{
		"phone_token":           rvb.PhoneToken,
		"liveness_token":        rliv,
		"challenge_id":          rch.ChallengeID,
		"document_type":         "drivers_license",
		"front_document_base64": base64.StdEncoding.EncodeToString(makeTestPNG(480, 300, 230)),
	}, authHeaders(pairR.AccessToken, "dev-r"))
	var rsubBody struct {
		Appeal moderation.AppealCase `json:"appeal"`
	}
	_ = json.Unmarshal(rsub.Body.Bytes(), &rsubBody)
	appr := doJSONReq(t, mux, http.MethodPost, "/v1/admin/appeals/"+rsubBody.Appeal.AppealID+"/verdict", AdminAppealVerdictPayload{
		Decision:   "approved",
		Reason:     "Verified identity",
		ReviewerID: "trust_safety_lead",
	}, map[string]string{"Content-Type": "application/json", "X-Telefam-Admin-Key": "test-admin-secret-9988"})
	if appr.Code != http.StatusOK {
		t.Fatalf("admin approve failed: %d", appr.Code)
	}
	restoredSnap := h.ModerationService().GetSnapshot("usr_restore")
	if restoredSnap.Status != moderation.StatusRestored || !restoredSnap.ShowRestoredWelcome || restoredSnap.IsRestricted || restoredSnap.RiskScore >= 25.0 {
		t.Fatalf("expected restored status & lowered risk score, got %+v", restoredSnap)
	}
	// Acknowledge Restored Welcome -> transitions to active
	ack := doJSONReq(t, mux, http.MethodPost, "/v1/account/moderation/ack-restored", map[string]any{}, authHeaders(pairR.AccessToken, "dev-r"))
	if ack.Code != http.StatusOK {
		t.Fatalf("ack-restored failed: %d", ack.Code)
	}
	if st := h.ModerationService().GetAccountStatus("usr_restore"); st != moderation.StatusActive {
		t.Fatalf("expected active after ack-restored, got %s", st)
	}
}
