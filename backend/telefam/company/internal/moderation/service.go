package moderation

import (
	"bytes"
	"context"
	"crypto/hmac"
	"crypto/rand"
	"crypto/sha256"
	"crypto/subtle"
	"encoding/base64"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"image"
	_ "image/jpeg"
	_ "image/png"
	"math"
	"math/big"
	"sort"
	"strings"
	"sync"
	"time"

	"telefam.company/backend/internal/ratelimit"
	"telefam.company/backend/internal/security"
	"telefam.company/backend/internal/sms"
)

const (
	MaxLivenessFrameBytes   = 2 * 1024 * 1024
	MaxIDImageBytes         = 6 * 1024 * 1024
	SuspensionRiskThreshold = 75.0
	MaxAppealsPerSuspension = 2
	otpTTL                  = 10 * time.Minute
	stepTokenTTL            = 20 * time.Minute
	livenessChallengeTTL    = 5 * time.Minute
)

type AccountStatus string

const (
	StatusActive              AccountStatus = "active"
	StatusSuspended           AccountStatus = "suspended"
	StatusUnderReview         AccountStatus = "under_review"
	StatusRestored            AccountStatus = "restored"
	StatusPermanentlyDisabled AccountStatus = "permanently_disabled"
)

type LivenessPose string

const (
	PoseTurnRight LivenessPose = "turn_right"
	PoseTurnLeft  LivenessPose = "turn_left"
	PoseLookUp    LivenessPose = "look_up"
)

type IdentityDocumentType string

const (
	DocNationalID      IdentityDocumentType = "national_id"
	DocPassport        IdentityDocumentType = "passport"
	DocDriversLicense  IdentityDocumentType = "drivers_license"
	DocResidencePermit IdentityDocumentType = "residence_permit"
)

var (
	ErrSmsUnavailable       = errors.New("sms provider unavailable")
	ErrRateLimited          = errors.New("rate limited")
	ErrInvalidPhone         = errors.New("invalid phone number")
	ErrInvalidOtp           = errors.New("invalid otp")
	ErrInvalidStepToken     = errors.New("invalid verification step token")
	ErrLivenessFailed       = errors.New("liveness check failed")
	ErrInvalidDocument      = errors.New("invalid identity document")
	ErrPermanentlyDisabled  = errors.New("account permanently disabled")
	ErrAppealUnderReview    = errors.New("appeal already under review")
	ErrMaxAppealsReached    = errors.New("max appeals reached")
	ErrNotSuspended         = errors.New("account is not suspended")
	ErrAppealNotFound       = errors.New("appeal not found")
	ErrAppealAlreadyDecided = errors.New("appeal already decided")
)

type ViolationRecord struct {
	ID             string  `json:"id"`
	Category       string  `json:"category"`
	Reason         string  `json:"reason"`
	SeverityWeight float64 `json:"severity_weight"`
	CreatedAtMs    int64   `json:"created_at_ms"`
}

type ModerationSnapshot struct {
	Success             bool              `json:"success"`
	UserID              string            `json:"user_id"`
	Status              AccountStatus     `json:"status"`
	RiskScore           float64           `json:"risk_score"`
	Threshold           float64           `json:"threshold"`
	IsRestricted        bool              `json:"is_restricted"`
	SuspendedAtMs       int64             `json:"suspended_at_ms"`
	PrimaryReason       string            `json:"primary_reason"`
	ViolationSummary    []ViolationRecord `json:"violation_summary"`
	AppealsUsed         int               `json:"appeals_used"`
	MaxAppeals          int               `json:"max_appeals"`
	CanAppeal           bool              `json:"can_appeal"`
	CanRetryFinal       bool              `json:"can_retry_final"`
	LastRejectionReason string            `json:"last_rejection_reason"`
	ActiveAppealID      string            `json:"active_appeal_id"`
	AppealSubmittedAtMs int64             `json:"appeal_submitted_at_ms"`
	RestoredAtMs        int64             `json:"restored_at_ms"`
	DisabledAtMs        int64             `json:"disabled_at_ms"`
	ShowRestoredWelcome bool              `json:"show_restored_welcome"`
	Version             int64             `json:"version"`
	UpdatedAtMs         int64             `json:"updated_at_ms"`
	ServerEpochMs       int64             `json:"server_epoch_ms"`
	Signature           string            `json:"signature"`
}

type LivenessChallengeStep struct {
	StepIndex   int          `json:"step_index"`
	Pose        LivenessPose `json:"pose"`
	MinHoldMs   int64        `json:"min_hold_ms"`
	MinYawDeg   float64      `json:"min_yaw_deg"`
	MinPitchDeg float64      `json:"min_pitch_deg"`
	Completed   bool         `json:"completed"`
}

type LivenessChallengeResponse struct {
	Success       bool                    `json:"success"`
	ChallengeID   string                  `json:"challenge_id"`
	Steps         []LivenessChallengeStep `json:"steps"`
	ExpiresAtMs   int64                   `json:"expires_at_ms"`
	ServerEpochMs int64                   `json:"server_epoch_ms"`
}

type LivenessStepTelemetry struct {
	ChallengeID      string       `json:"challenge_id"`
	StepIndex        int          `json:"step_index"`
	Pose             LivenessPose `json:"pose"`
	FaceCount        int          `json:"face_count"`
	YawDeg           float64      `json:"yaw_deg"`
	PitchDeg         float64      `json:"pitch_deg"`
	RollDeg          float64      `json:"roll_deg"`
	HoldMs           int64        `json:"hold_ms"`
	MotionDeltaDeg   float64      `json:"motion_delta_deg"`
	LeftEyeOpenProb  float64      `json:"left_eye_open_prob"`
	RightEyeOpenProb float64      `json:"right_eye_open_prob"`
	Brightness       float64      `json:"brightness"`
	ClientCaptureMs  int64        `json:"client_capture_ms"`
}

type LivenessStepResult struct {
	Success        bool          `json:"success"`
	ChallengeID    string        `json:"challenge_id"`
	StepIndex      int           `json:"step_index"`
	CompletedSteps int           `json:"completed_steps"`
	TotalSteps     int           `json:"total_steps"`
	AllCompleted   bool          `json:"all_completed"`
	LivenessToken  string        `json:"liveness_token,omitempty"`
	NextPose       *LivenessPose `json:"next_pose,omitempty"`
	ServerEpochMs  int64         `json:"server_epoch_ms"`
}

type AppealCase struct {
	AppealID         string               `json:"appeal_id"`
	UserID           string               `json:"user_id"`
	AttemptNumber    int                  `json:"attempt_number"`
	Status           string               `json:"status"` // "pending_review", "approved", "rejected"
	DocumentType     IdentityDocumentType `json:"document_type"`
	PhoneCountryISO  string               `json:"phone_country_iso"`
	PhoneHash        string               `json:"phone_hash"`
	Explanation      string               `json:"explanation"`
	SubmittedAtMs    int64                `json:"submitted_at_ms"`
	ReviewedAtMs     int64                `json:"reviewed_at_ms,omitempty"`
	DecisionReason   string               `json:"decision_reason,omitempty"`
	ReviewerID       string               `json:"reviewer_id,omitempty"`
	ChallengeID      string               `json:"challenge_id"`
	FrontImageSha256 string               `json:"front_image_sha256"`
	BackImageSha256  string               `json:"back_image_sha256,omitempty"`
}

type accountModerationState struct {
	UserID              string
	Status              AccountStatus
	RiskScore           float64
	SuspendedAtMs       int64
	PrimaryReason       string
	Violations          []ViolationRecord
	AppealsUsed         int
	LastRejectionReason string
	ActiveAppealID      string
	AppealSubmittedAtMs int64
	RestoredAtMs        int64
	DisabledAtMs        int64
	ShowRestoredWelcome bool
	Version             int64
	UpdatedAtMs         int64
}

type pendingPhoneOtp struct {
	UserID     string
	DeviceFP   string
	PhoneHash  string
	CountryISO string
	CodeHMAC   []byte
	ExpiresAt  time.Time
	Attempts   int
	Used       bool
}

type livenessSession struct {
	ChallengeID string
	UserID      string
	DeviceFP    string
	PhoneToken  string
	Steps       []LivenessChallengeStep
	NextIndex   int
	FrameHashes map[string]struct{}
	StepYaws    map[LivenessPose]float64
	ExpiresAt   time.Time
	Completed   bool
}

type stepTokenClaims struct {
	Kind       string `json:"kind"`
	TokenID    string `json:"jti"`
	UserID     string `json:"uid"`
	DeviceFP   string `json:"dfp"`
	PhoneHash  string `json:"ph,omitempty"`
	CountryISO string `json:"ci,omitempty"`
	Challenge  string `json:"cid,omitempty"`
	ExpiresMs  int64  `json:"exp"`
}

type Service struct {
	mu                 sync.Mutex
	secret             []byte
	sender             *sms.Sender
	limiter            *ratelimit.Limiter
	nowFunc            func() time.Time
	accounts           map[string]*accountModerationState
	pendingOtps        map[string]*pendingPhoneOtp
	livenessChallenges map[string]*livenessSession
	usedStepTokens     map[string]int64
	appeals            map[string]*AppealCase
}

func NewService(secret []byte, sender *sms.Sender, limiter *ratelimit.Limiter) *Service {
	key := append([]byte(nil), secret...)
	if len(key) < 32 {
		fallback := make([]byte, 32)
		if _, err := rand.Read(fallback); err == nil {
			key = fallback
		}
	}
	if limiter == nil {
		limiter = ratelimit.NewLimiter()
	}
	return &Service{
		secret:             key,
		sender:             sender,
		limiter:            limiter,
		nowFunc:            time.Now,
		accounts:           make(map[string]*accountModerationState),
		pendingOtps:        make(map[string]*pendingPhoneOtp),
		livenessChallenges: make(map[string]*livenessSession),
		usedStepTokens:     make(map[string]int64),
		appeals:            make(map[string]*AppealCase),
	}
}

func (s *Service) SetSmsSender(sender *sms.Sender) {
	s.mu.Lock()
	s.sender = sender
	s.mu.Unlock()
}

func (s *Service) SetNowFunc(fn func() time.Time) {
	if fn == nil {
		return
	}
	s.mu.Lock()
	s.nowFunc = fn
	s.mu.Unlock()
}

func (s *Service) getOrInitStateLocked(userID string, nowMs int64) *accountModerationState {
	st, ok := s.accounts[userID]
	if !ok {
		st = &accountModerationState{
			UserID:      userID,
			Status:      StatusActive,
			Version:     1,
			UpdatedAtMs: nowMs,
		}
		s.accounts[userID] = st
	}
	return st
}

func (s *Service) buildSnapshotLocked(st *accountModerationState, nowMs int64) ModerationSnapshot {
	isRestricted := st.Status == StatusSuspended ||
		st.Status == StatusUnderReview ||
		st.Status == StatusPermanentlyDisabled
	canAppeal := st.Status == StatusSuspended && st.AppealsUsed < MaxAppealsPerSuspension
	canRetryFinal := canAppeal && st.AppealsUsed == 1

	violCopy := make([]ViolationRecord, len(st.Violations))
	copy(violCopy, st.Violations)

	snap := ModerationSnapshot{
		Success:             true,
		UserID:              st.UserID,
		Status:              st.Status,
		RiskScore:           math.Round(st.RiskScore*10) / 10,
		Threshold:           SuspensionRiskThreshold,
		IsRestricted:        isRestricted,
		SuspendedAtMs:       st.SuspendedAtMs,
		PrimaryReason:       st.PrimaryReason,
		ViolationSummary:    violCopy,
		AppealsUsed:         st.AppealsUsed,
		MaxAppeals:          MaxAppealsPerSuspension,
		CanAppeal:           canAppeal,
		CanRetryFinal:       canRetryFinal,
		LastRejectionReason: st.LastRejectionReason,
		ActiveAppealID:      st.ActiveAppealID,
		AppealSubmittedAtMs: st.AppealSubmittedAtMs,
		RestoredAtMs:        st.RestoredAtMs,
		DisabledAtMs:        st.DisabledAtMs,
		ShowRestoredWelcome: st.ShowRestoredWelcome,
		Version:             st.Version,
		UpdatedAtMs:         st.UpdatedAtMs,
		ServerEpochMs:       nowMs,
	}
	snap.Signature = s.signSnapshotLocked(snap)
	return snap
}

func (s *Service) signSnapshotLocked(snap ModerationSnapshot) string {
	canonical := fmt.Sprintf(
		"%s|%s|%.1f|%t|%d|%t|%t|%d|%d",
		snap.UserID,
		snap.Status,
		snap.RiskScore,
		snap.IsRestricted,
		snap.AppealsUsed,
		snap.CanAppeal,
		snap.CanRetryFinal,
		snap.Version,
		snap.UpdatedAtMs,
	)
	mac := hmac.New(sha256.New, s.secret)
	mac.Write([]byte(canonical))
	return hex.EncodeToString(mac.Sum(nil))
}

func (s *Service) VerifySnapshotSignature(snap ModerationSnapshot) bool {
	if snap.Signature == "" || snap.UserID == "" {
		return false
	}
	s.mu.Lock()
	expected := s.signSnapshotLocked(snap)
	s.mu.Unlock()
	return subtle.ConstantTimeCompare([]byte(strings.ToLower(snap.Signature)), []byte(expected)) == 1
}

func (s *Service) IsAccountRestricted(userID string) bool {
	if strings.TrimSpace(userID) == "" {
		return false
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	st, ok := s.accounts[userID]
	if !ok {
		return false
	}
	return st.Status == StatusSuspended ||
		st.Status == StatusUnderReview ||
		st.Status == StatusPermanentlyDisabled
}

func (s *Service) GetAccountStatus(userID string) AccountStatus {
	if strings.TrimSpace(userID) == "" {
		return StatusActive
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	st, ok := s.accounts[userID]
	if !ok {
		return StatusActive
	}
	return st.Status
}

func (s *Service) GetSnapshot(userID string) ModerationSnapshot {
	s.mu.Lock()
	defer s.mu.Unlock()
	nowMs := s.nowFunc().UTC().UnixMilli()
	st := s.getOrInitStateLocked(userID, nowMs)
	return s.buildSnapshotLocked(st, nowMs)
}

func (s *Service) AcknowledgeRestored(userID string) ModerationSnapshot {
	s.mu.Lock()
	defer s.mu.Unlock()
	nowMs := s.nowFunc().UTC().UnixMilli()
	st := s.getOrInitStateLocked(userID, nowMs)
	if st.Status == StatusRestored {
		st.Status = StatusActive
		st.ShowRestoredWelcome = false
		st.Version++
		st.UpdatedAtMs = nowMs
	} else if st.ShowRestoredWelcome {
		st.ShowRestoredWelcome = false
		st.Version++
		st.UpdatedAtMs = nowMs
	}
	return s.buildSnapshotLocked(st, nowMs)
}

func (s *Service) RecordViolation(userID, category, reason string, weight float64, actorID, targetRef string) ModerationSnapshot {
	s.mu.Lock()
	defer s.mu.Unlock()
	nowMs := s.nowFunc().UTC().UnixMilli()
	st := s.getOrInitStateLocked(userID, nowMs)

	cleanCat := security.SanitizeText(category, 48, false)
	if cleanCat == "" {
		cleanCat = "policy_violation"
	}
	cleanReason := security.SanitizeText(reason, 180, false)
	if cleanReason == "" {
		cleanReason = "Violation of Community Guidelines"
	}
	if weight < 0 {
		weight = 0
	}
	rec := ViolationRecord{
		ID:             "viol_" + randomHex(8),
		Category:       cleanCat,
		Reason:         cleanReason,
		SeverityWeight: math.Round(weight*10) / 10,
		CreatedAtMs:    nowMs,
	}
	st.Violations = append(st.Violations, rec)
	if len(st.Violations) > 25 {
		st.Violations = st.Violations[len(st.Violations)-25:]
	}
	st.RiskScore = math.Min(100.0, st.RiskScore+weight)
	if cleanReason != "" {
		st.PrimaryReason = cleanReason
	}
	s.evaluateAutoSuspendLocked(st, cleanReason, nowMs)
	st.Version++
	st.UpdatedAtMs = nowMs
	return s.buildSnapshotLocked(st, nowMs)
}

func (s *Service) SyncRiskFromScore(userID string, score float64, category, reason string) {
	if strings.TrimSpace(userID) == "" {
		return
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	nowMs := s.nowFunc().UTC().UnixMilli()
	st := s.getOrInitStateLocked(userID, nowMs)
	// Never downgrade or revive a suspended/disabled account via external risk signals,
	// and do not re-trigger when an approved restoration lowers contacts risk score below threshold.
	if score <= st.RiskScore {
		return
	}
	st.RiskScore = math.Min(100.0, score)
	if st.RiskScore >= SuspensionRiskThreshold && (st.Status == StatusActive || st.Status == StatusRestored) {
		cleanReason := security.SanitizeText(reason, 180, false)
		if cleanReason == "" {
			cleanReason = "Multiple Community Guidelines violations"
		}
		cleanCat := security.SanitizeText(category, 48, false)
		if cleanCat == "" {
			cleanCat = "automated_abuse"
		}
		st.Violations = append(st.Violations, ViolationRecord{
			ID:             "viol_" + randomHex(8),
			Category:       cleanCat,
			Reason:         cleanReason,
			SeverityWeight: math.Round(st.RiskScore*10) / 10,
			CreatedAtMs:    nowMs,
		})
		st.PrimaryReason = cleanReason
		s.evaluateAutoSuspendLocked(st, cleanReason, nowMs)
		st.Version++
		st.UpdatedAtMs = nowMs
	}
}

func (s *Service) evaluateAutoSuspendLocked(st *accountModerationState, reason string, nowMs int64) {
	if st.RiskScore >= SuspensionRiskThreshold && (st.Status == StatusActive || st.Status == StatusRestored) {
		st.Status = StatusSuspended
		st.SuspendedAtMs = nowMs
		st.ShowRestoredWelcome = false
		if st.PrimaryReason == "" {
			st.PrimaryReason = reason
		}
	}
}

func (s *Service) checkAppealEligibilityLocked(st *accountModerationState) error {
	switch st.Status {
	case StatusPermanentlyDisabled:
		return ErrPermanentlyDisabled
	case StatusUnderReview:
		return ErrAppealUnderReview
	case StatusSuspended:
		if st.AppealsUsed >= MaxAppealsPerSuspension {
			return ErrMaxAppealsReached
		}
		return nil
	default:
		return ErrNotSuspended
	}
}

func (s *Service) RequestAppealPhoneOtp(ctx context.Context, userID, phone, countryISO, deviceFP, ipFP string) (int64, error) {
	phoneE164, cleanISO, err := security.SanitizePhoneE164(phone, countryISO)
	if err != nil {
		return 0, ErrInvalidPhone
	}
	phoneHash := hashString(phoneE164)

	s.mu.Lock()
	now := s.nowFunc().UTC()
	st := s.getOrInitStateLocked(userID, now.UnixMilli())
	if eligErr := s.checkAppealEligibilityLocked(st); eligErr != nil {
		s.mu.Unlock()
		return 0, eligErr
	}
	sender := s.sender
	if sender == nil || !sender.IsConfigured() {
		s.mu.Unlock()
		return 0, ErrSmsUnavailable
	}
	decision := s.limiter.CheckOtpAllowed("sms:"+phoneHash, deviceFP, ipFP)
	if !decision.Allowed {
		s.mu.Unlock()
		return decision.CooldownSeconds, ErrRateLimited
	}
	acctDecision := s.limiter.CheckOtpAllowed("smsacct:"+userID, deviceFP, ipFP)
	if !acctDecision.Allowed {
		s.mu.Unlock()
		return acctDecision.CooldownSeconds, ErrRateLimited
	}

	code, err := generateNumericOTP(6)
	if err != nil {
		s.mu.Unlock()
		return 0, err
	}
	s.mu.Unlock()

	msg := fmt.Sprintf("Your Telefam appeal verification code is %s. It expires in 10 minutes.", code)
	if sendErr := sender.SendSMS(ctx, phoneE164, msg); sendErr != nil {
		return 0, ErrSmsUnavailable
	}

	s.mu.Lock()
	commitPhone := s.limiter.CommitOtpSent("sms:"+phoneHash, deviceFP, ipFP)
	_ = s.limiter.CommitOtpSent("smsacct:"+userID, deviceFP, ipFP)
	key := userID + "|" + phoneHash
	s.pendingOtps[key] = &pendingPhoneOtp{
		UserID:     userID,
		DeviceFP:   deviceFP,
		PhoneHash:  phoneHash,
		CountryISO: cleanISO,
		CodeHMAC:   s.hmacValue("otp|" + userID + "|" + phoneHash + "|" + code),
		ExpiresAt:  s.nowFunc().UTC().Add(otpTTL),
	}
	s.mu.Unlock()

	return commitPhone.CooldownSeconds, nil
}

func (s *Service) VerifyAppealPhoneOtp(userID, phone, code, deviceFP, ipFP string) (string, string, error) {
	phoneE164, _, err := security.SanitizePhoneE164(phone, "ZZ")
	if err != nil {
		return "", "", ErrInvalidPhone
	}
	cleanCode := strings.TrimSpace(code)
	if len(cleanCode) != 6 {
		return "", "", ErrInvalidOtp
	}
	phoneHash := hashString(phoneE164)

	if !s.limiter.CheckVerifyAttempt("sms:"+phoneHash, deviceFP, ipFP) {
		return "", "", ErrRateLimited
	}

	s.mu.Lock()
	defer s.mu.Unlock()
	now := s.nowFunc().UTC()
	st := s.getOrInitStateLocked(userID, now.UnixMilli())
	if eligErr := s.checkAppealEligibilityLocked(st); eligErr != nil {
		return "", "", eligErr
	}

	key := userID + "|" + phoneHash
	pending, ok := s.pendingOtps[key]
	if !ok || pending.Used || now.After(pending.ExpiresAt) || pending.Attempts >= 5 {
		return "", "", ErrInvalidOtp
	}
	pending.Attempts++
	candidateMAC := s.hmacValue("otp|" + userID + "|" + phoneHash + "|" + cleanCode)
	if subtle.ConstantTimeCompare(candidateMAC, pending.CodeHMAC) != 1 {
		return "", "", ErrInvalidOtp
	}
	pending.Used = true

	token, err := s.mintStepTokenLocked(stepTokenClaims{
		Kind:       "phone",
		TokenID:    "ptok_" + randomHex(10),
		UserID:     userID,
		DeviceFP:   deviceFP,
		PhoneHash:  phoneHash,
		CountryISO: pending.CountryISO,
		ExpiresMs:  now.Add(stepTokenTTL).UnixMilli(),
	})
	if err != nil {
		return "", "", err
	}
	return token, pending.CountryISO, nil
}

func (s *Service) StartLivenessChallenge(userID, deviceFP, phoneToken string) (LivenessChallengeResponse, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	now := s.nowFunc().UTC()
	nowMs := now.UnixMilli()
	st := s.getOrInitStateLocked(userID, nowMs)
	if eligErr := s.checkAppealEligibilityLocked(st); eligErr != nil {
		return LivenessChallengeResponse{}, eligErr
	}

	claims, err := s.verifyStepTokenLocked(phoneToken, "phone", userID, deviceFP, nowMs)
	if err != nil {
		return LivenessChallengeResponse{}, ErrInvalidStepToken
	}
	if _, consumed := s.usedStepTokens[claims.TokenID]; consumed {
		return LivenessChallengeResponse{}, ErrInvalidStepToken
	}

	poses := randomizedPoses()
	steps := make([]LivenessChallengeStep, 0, len(poses))
	for i, pose := range poses {
		minYaw := 14.0
		minPitch := 0.0
		if pose == PoseLookUp {
			minYaw = 0.0
			minPitch = 10.0
		}
		steps = append(steps, LivenessChallengeStep{
			StepIndex:   i,
			Pose:        pose,
			MinHoldMs:   600,
			MinYawDeg:   minYaw,
			MinPitchDeg: minPitch,
			Completed:   false,
		})
	}

	challengeID := "liv_" + randomHex(12)
	exp := now.Add(livenessChallengeTTL)
	s.livenessChallenges[challengeID] = &livenessSession{
		ChallengeID: challengeID,
		UserID:      userID,
		DeviceFP:    deviceFP,
		PhoneToken:  phoneToken,
		Steps:       steps,
		NextIndex:   0,
		FrameHashes: make(map[string]struct{}),
		StepYaws:    make(map[LivenessPose]float64),
		ExpiresAt:   exp,
	}

	return LivenessChallengeResponse{
		Success:       true,
		ChallengeID:   challengeID,
		Steps:         steps,
		ExpiresAtMs:   exp.UnixMilli(),
		ServerEpochMs: nowMs,
	}, nil
}

func (s *Service) SubmitLivenessStep(userID, deviceFP string, telemetry LivenessStepTelemetry, frameBytes []byte) (LivenessStepResult, error) {
	if len(frameBytes) < 128 || len(frameBytes) > MaxLivenessFrameBytes {
		return LivenessStepResult{}, ErrLivenessFailed
	}
	if _, _, imgErr := image.DecodeConfig(bytes.NewReader(frameBytes)); imgErr != nil {
		return LivenessStepResult{}, ErrLivenessFailed
	}
	frameSum := sha256.Sum256(frameBytes)
	frameHashHex := hex.EncodeToString(frameSum[:])

	s.mu.Lock()
	defer s.mu.Unlock()
	now := s.nowFunc().UTC()
	nowMs := now.UnixMilli()

	sess, ok := s.livenessChallenges[telemetry.ChallengeID]
	if !ok || sess.UserID != userID || sess.DeviceFP != deviceFP || now.After(sess.ExpiresAt) || sess.Completed {
		return LivenessStepResult{}, ErrInvalidStepToken
	}
	if telemetry.StepIndex != sess.NextIndex || telemetry.StepIndex < 0 || telemetry.StepIndex >= len(sess.Steps) {
		return LivenessStepResult{}, ErrLivenessFailed
	}
	expected := sess.Steps[telemetry.StepIndex]
	if telemetry.Pose != expected.Pose {
		return LivenessStepResult{}, ErrLivenessFailed
	}
	if _, dup := sess.FrameHashes[frameHashHex]; dup {
		return LivenessStepResult{}, ErrLivenessFailed
	}
	if telemetry.FaceCount != 1 || telemetry.HoldMs < 500 || telemetry.MotionDeltaDeg < 4.0 {
		return LivenessStepResult{}, ErrLivenessFailed
	}
	switch expected.Pose {
	case PoseTurnRight:
		if telemetry.YawDeg < 12.0 {
			return LivenessStepResult{}, ErrLivenessFailed
		}
		if leftYaw, hasLeft := sess.StepYaws[PoseTurnLeft]; hasLeft && math.Abs(telemetry.YawDeg-leftYaw) < 22.0 {
			return LivenessStepResult{}, ErrLivenessFailed
		}
	case PoseTurnLeft:
		if telemetry.YawDeg > -12.0 {
			return LivenessStepResult{}, ErrLivenessFailed
		}
		if rightYaw, hasRight := sess.StepYaws[PoseTurnRight]; hasRight && math.Abs(rightYaw-telemetry.YawDeg) < 22.0 {
			return LivenessStepResult{}, ErrLivenessFailed
		}
	case PoseLookUp:
		if telemetry.PitchDeg < 8.0 {
			return LivenessStepResult{}, ErrLivenessFailed
		}
	default:
		return LivenessStepResult{}, ErrLivenessFailed
	}

	sess.FrameHashes[frameHashHex] = struct{}{}
	sess.StepYaws[expected.Pose] = telemetry.YawDeg
	sess.Steps[telemetry.StepIndex].Completed = true
	sess.NextIndex++

	total := len(sess.Steps)
	allCompleted := sess.NextIndex >= total
	var livenessToken string
	var nextPose *LivenessPose
	if !allCompleted {
		np := sess.Steps[sess.NextIndex].Pose
		nextPose = &np
	} else {
		sess.Completed = true
		tok, tokErr := s.mintStepTokenLocked(stepTokenClaims{
			Kind:      "liveness",
			TokenID:   "ltok_" + randomHex(10),
			UserID:    userID,
			DeviceFP:  deviceFP,
			Challenge: sess.ChallengeID,
			ExpiresMs: now.Add(stepTokenTTL).UnixMilli(),
		})
		if tokErr != nil {
			return LivenessStepResult{}, tokErr
		}
		livenessToken = tok
	}

	return LivenessStepResult{
		Success:        true,
		ChallengeID:    sess.ChallengeID,
		StepIndex:      telemetry.StepIndex,
		CompletedSteps: sess.NextIndex,
		TotalSteps:     total,
		AllCompleted:   allCompleted,
		LivenessToken:  livenessToken,
		NextPose:       nextPose,
		ServerEpochMs:  nowMs,
	}, nil
}

func (s *Service) SubmitAppeal(
	userID, deviceFP, phoneToken, livenessToken, challengeID string,
	docType IdentityDocumentType,
	explanation string,
	frontBytes, backBytes []byte,
) (ModerationSnapshot, AppealCase, error) {
	defer zeroBytes(frontBytes)
	defer zeroBytes(backBytes)

	if !isValidDocType(docType) {
		return ModerationSnapshot{}, AppealCase{}, ErrInvalidDocument
	}
	if len(frontBytes) < 128 || len(frontBytes) > MaxIDImageBytes {
		return ModerationSnapshot{}, AppealCase{}, ErrInvalidDocument
	}
	if _, _, err := image.DecodeConfig(bytes.NewReader(frontBytes)); err != nil {
		return ModerationSnapshot{}, AppealCase{}, ErrInvalidDocument
	}
	var backHash string
	if len(backBytes) > 0 {
		if len(backBytes) > MaxIDImageBytes {
			return ModerationSnapshot{}, AppealCase{}, ErrInvalidDocument
		}
		if _, _, err := image.DecodeConfig(bytes.NewReader(backBytes)); err != nil {
			return ModerationSnapshot{}, AppealCase{}, ErrInvalidDocument
		}
		bsum := sha256.Sum256(backBytes)
		backHash = hex.EncodeToString(bsum[:])
	}
	fsum := sha256.Sum256(frontBytes)
	frontHash := hex.EncodeToString(fsum[:])

	s.mu.Lock()
	defer s.mu.Unlock()
	now := s.nowFunc().UTC()
	nowMs := now.UnixMilli()

	st := s.getOrInitStateLocked(userID, nowMs)
	if eligErr := s.checkAppealEligibilityLocked(st); eligErr != nil {
		return ModerationSnapshot{}, AppealCase{}, eligErr
	}

	phoneClaims, pErr := s.verifyStepTokenLocked(phoneToken, "phone", userID, deviceFP, nowMs)
	if pErr != nil {
		return ModerationSnapshot{}, AppealCase{}, ErrInvalidStepToken
	}
	liveClaims, lErr := s.verifyStepTokenLocked(livenessToken, "liveness", userID, deviceFP, nowMs)
	if lErr != nil || (challengeID != "" && liveClaims.Challenge != challengeID) {
		return ModerationSnapshot{}, AppealCase{}, ErrInvalidStepToken
	}
	if _, usedP := s.usedStepTokens[phoneClaims.TokenID]; usedP {
		return ModerationSnapshot{}, AppealCase{}, ErrInvalidStepToken
	}
	if _, usedL := s.usedStepTokens[liveClaims.TokenID]; usedL {
		return ModerationSnapshot{}, AppealCase{}, ErrInvalidStepToken
	}
	s.usedStepTokens[phoneClaims.TokenID] = nowMs
	s.usedStepTokens[liveClaims.TokenID] = nowMs

	st.AppealsUsed++
	st.Status = StatusUnderReview
	st.AppealSubmittedAtMs = nowMs

	appealID := "apl_" + randomHex(10)
	st.ActiveAppealID = appealID
	st.Version++
	st.UpdatedAtMs = nowMs

	appeal := &AppealCase{
		AppealID:         appealID,
		UserID:           userID,
		AttemptNumber:    st.AppealsUsed,
		Status:           "pending_review",
		DocumentType:     docType,
		PhoneCountryISO:  phoneClaims.CountryISO,
		PhoneHash:        phoneClaims.PhoneHash,
		Explanation:      security.SanitizeText(explanation, 600, true),
		SubmittedAtMs:    nowMs,
		ChallengeID:      liveClaims.Challenge,
		FrontImageSha256: frontHash,
		BackImageSha256:  backHash,
	}
	s.appeals[appealID] = appeal

	return s.buildSnapshotLocked(st, nowMs), *appeal, nil
}

func (s *Service) ListPendingAppeals() []AppealCase {
	s.mu.Lock()
	defer s.mu.Unlock()
	out := make([]AppealCase, 0)
	for _, a := range s.appeals {
		if a.Status == "pending_review" {
			out = append(out, *a)
		}
	}
	sort.Slice(out, func(i, j int) bool {
		return out[i].SubmittedAtMs < out[j].SubmittedAtMs
	})
	return out
}

func (s *Service) ResolveAppealVerdict(appealID, decision, reason, reviewerID string) (ModerationSnapshot, AppealCase, error) {
	cleanDecision := strings.ToLower(strings.TrimSpace(decision))
	if cleanDecision != "approved" && cleanDecision != "rejected" {
		return ModerationSnapshot{}, AppealCase{}, errors.New("invalid verdict decision")
	}

	s.mu.Lock()
	defer s.mu.Unlock()
	nowMs := s.nowFunc().UTC().UnixMilli()

	appeal, ok := s.appeals[strings.TrimSpace(appealID)]
	if !ok {
		return ModerationSnapshot{}, AppealCase{}, ErrAppealNotFound
	}
	if appeal.Status != "pending_review" {
		return ModerationSnapshot{}, AppealCase{}, ErrAppealAlreadyDecided
	}

	cleanReason := security.SanitizeText(reason, 240, false)
	cleanReviewer := security.SanitizeText(reviewerID, 64, false)
	if cleanReviewer == "" {
		cleanReviewer = "trust_safety"
	}

	appeal.Status = cleanDecision
	appeal.ReviewedAtMs = nowMs
	appeal.DecisionReason = cleanReason
	appeal.ReviewerID = cleanReviewer

	st := s.getOrInitStateLocked(appeal.UserID, nowMs)
	st.ActiveAppealID = ""
	st.Version++
	st.UpdatedAtMs = nowMs

	if cleanDecision == "approved" {
		st.Status = StatusRestored
		st.RestoredAtMs = nowMs
		st.ShowRestoredWelcome = true
		st.LastRejectionReason = ""
		st.RiskScore = 15.0
	} else {
		st.LastRejectionReason = cleanReason
		if st.AppealsUsed < MaxAppealsPerSuspension {
			st.Status = StatusSuspended
		} else {
			st.Status = StatusPermanentlyDisabled
			st.DisabledAtMs = nowMs
		}
	}

	return s.buildSnapshotLocked(st, nowMs), *appeal, nil
}

func (s *Service) mintStepTokenLocked(claims stepTokenClaims) (string, error) {
	raw, err := json.Marshal(claims)
	if err != nil {
		return "", err
	}
	payloadB64 := base64.RawURLEncoding.EncodeToString(raw)
	sig := s.hmacValue("step|" + payloadB64)
	sigB64 := base64.RawURLEncoding.EncodeToString(sig)
	return payloadB64 + "." + sigB64, nil
}

func (s *Service) verifyStepTokenLocked(token, expectedKind, userID, deviceFP string, nowMs int64) (stepTokenClaims, error) {
	parts := strings.Split(strings.TrimSpace(token), ".")
	if len(parts) != 2 {
		return stepTokenClaims{}, ErrInvalidStepToken
	}
	providedSig, err := base64.RawURLEncoding.DecodeString(parts[1])
	if err != nil {
		return stepTokenClaims{}, ErrInvalidStepToken
	}
	expectedSig := s.hmacValue("step|" + parts[0])
	if subtle.ConstantTimeCompare(providedSig, expectedSig) != 1 {
		return stepTokenClaims{}, ErrInvalidStepToken
	}
	raw, err := base64.RawURLEncoding.DecodeString(parts[0])
	if err != nil {
		return stepTokenClaims{}, ErrInvalidStepToken
	}
	var claims stepTokenClaims
	if err := json.Unmarshal(raw, &claims); err != nil {
		return stepTokenClaims{}, ErrInvalidStepToken
	}
	if claims.Kind != expectedKind || claims.UserID != userID || claims.DeviceFP != deviceFP || nowMs > claims.ExpiresMs {
		return stepTokenClaims{}, ErrInvalidStepToken
	}
	return claims, nil
}

func (s *Service) hmacValue(msg string) []byte {
	mac := hmac.New(sha256.New, s.secret)
	mac.Write([]byte(msg))
	return mac.Sum(nil)
}

func isValidDocType(dt IdentityDocumentType) bool {
	switch dt {
	case DocNationalID, DocPassport, DocDriversLicense, DocResidencePermit:
		return true
	default:
		return false
	}
}

func randomizedPoses() []LivenessPose {
	poses := []LivenessPose{PoseTurnRight, PoseTurnLeft, PoseLookUp}
	for i := len(poses) - 1; i > 0; i-- {
		n, err := rand.Int(rand.Reader, big.NewInt(int64(i+1)))
		if err != nil {
			continue
		}
		j := int(n.Int64())
		poses[i], poses[j] = poses[j], poses[i]
	}
	return poses
}

func generateNumericOTP(digits int) (string, error) {
	max := new(big.Int)
	max.Exp(big.NewInt(10), big.NewInt(int64(digits)), nil)
	n, err := rand.Int(rand.Reader, max)
	if err != nil {
		return "", err
	}
	return fmt.Sprintf("%0*d", digits, n.Int64()), nil
}

func hashString(v string) string {
	sum := sha256.Sum256([]byte(v))
	return hex.EncodeToString(sum[:])
}

func randomHex(byteLen int) string {
	b := make([]byte, byteLen)
	_, _ = rand.Read(b)
	return hex.EncodeToString(b)
}

func zeroBytes(b []byte) {
	for i := range b {
		b[i] = 0
	}
}
