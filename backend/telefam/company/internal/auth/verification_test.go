package auth

import (
	"errors"
	"testing"
	"time"

	"telefam.company/backend/internal/verification"
)

type stubAIReviewer struct {
	res verification.AIReviewResult
	err error
}

func (s stubAIReviewer) Review(input verification.AIReviewInput) (verification.AIReviewResult, error) {
	return s.res, s.err
}

var testTinyJPEG = []byte{0xFF, 0xD8, 0xFF, 0xE0, 0x00, 0x10, 'J', 'F', 'I', 'F', 0x00, 0x01, 0x01}

func TestVerificationBasicAutoApproveAndNeverExpires(t *testing.T) {
	svc := verification.NewService(verification.HostHooks{
		ResolveUser: func(userID string) (string, string, string) { return "Collins Rono", "collinsrono", "c@example.com" },
		AIReviewer: stubAIReviewer{
			res: verification.AIReviewResult{
				Decision:       "approve",
				Confidence:     0.96,
				FaceMatchScore: 0.94,
				LivenessOk:     true,
				DocReadable:    true,
				NameMatch:      true,
				TamperFlag:     false,
				Summary:        "Clear match",
				ReviewerTag:    "gemini:test",
			},
		},
	})
	app, err := svc.StartApplication("u1", verification.TierBasic, verification.CycleNone, "KE")
	if err != nil {
		t.Fatalf("start basic app: %v", err)
	}
	if !app.PaymentSettled || app.Status != verification.StatusAwaitingDocuments {
		t.Fatalf("basic should skip payment, got settled=%v status=%s", app.PaymentSettled, app.Status)
	}
	submitted, st, err := svc.SubmitDocuments("u1", app.ApplicationID, "national_id", testTinyJPEG, testTinyJPEG, nil)
	if err != nil {
		t.Fatalf("submit docs: %v", err)
	}
	if submitted.Status != verification.StatusApproved || st.VerificationTier != verification.TierBasic || st.BadgeColor != verification.BadgeGrey || !st.NeverExpires {
		t.Fatalf("unexpected state: app=%s tier=%s color=%s never=%v", submitted.Status, st.VerificationTier, st.BadgeColor, st.NeverExpires)
	}
}

func TestVerificationAIFailureAndUnsureRouteToManualReviewAndAdminRetry(t *testing.T) {
	svc := verification.NewService(verification.HostHooks{
		ResolveUser: func(userID string) (string, string, string) { return "Collins Rono", "collinsrono", "c@example.com" },
		AIReviewer:  stubAIReviewer{err: errors.New("timeout")},
	})
	app, err := svc.StartApplication("u2", verification.TierBasic, verification.CycleNone, "KE")
	if err != nil {
		t.Fatalf("start: %v", err)
	}
	sub, st, err := svc.SubmitDocuments("u2", app.ApplicationID, "passport", testTinyJPEG, testTinyJPEG, nil)
	if err != nil {
		t.Fatalf("submit: %v", err)
	}
	if sub.Status != verification.StatusManualReview || st.VerificationTier != verification.TierNone {
		t.Fatalf("expected manual_review fallback, got %s tier=%s", sub.Status, st.VerificationTier)
	}
	rej, _, err := svc.AdminResolveVerdict(app.ApplicationID, "reject", "Glare on passport", "adm1")
	if err != nil || rej.Status != verification.StatusRejected {
		t.Fatalf("expected rejected, got err=%v status=%s", err, rej.Status)
	}
	// Retry moves back through review
	retried, _, err := svc.SubmitDocuments("u2", app.ApplicationID, "passport", testTinyJPEG, testTinyJPEG, nil)
	if err != nil || retried.RetryCount != 1 {
		t.Fatalf("expected retry count 1, got err=%v count=%d", err, retried.RetryCount)
	}
	approved, st2, err := svc.AdminResolveVerdict(app.ApplicationID, "approve", "", "adm1")
	if err != nil || approved.Status != verification.StatusApproved || st2.BadgeColor != verification.BadgeGrey {
		t.Fatalf("expected approved grey, got %v %s %s", err, approved.Status, st2.BadgeColor)
	}
}

func TestVerificationPaidTierRequiresPaymentAndAdminPriceConflict(t *testing.T) {
	now := time.Unix(1700000000, 0)
	svc := verification.NewService(verification.HostHooks{
		ResolveUser: func(userID string) (string, string, string) { return "Alice", "alice", "a@example.com" },
		AIReviewer:  stubAIReviewer{res: verification.AIReviewResult{Decision: "approve", Confidence: 0.95, FaceMatchScore: 0.92, LivenessOk: true, DocReadable: true, NameMatch: true}},
	})
	svc.SetNowFunc(func() time.Time { return now })

	app, err := svc.StartApplication("u3", verification.TierCreator, verification.CycleMonthly, "KE")
	if err != nil {
		t.Fatalf("start creator: %v", err)
	}
	if _, _, err := svc.SubmitDocuments("u3", app.ApplicationID, "national_id", testTinyJPEG, testTinyJPEG, nil); !errors.Is(err, verification.ErrPaymentRequired) {
		t.Fatalf("expected ErrPaymentRequired before webhook settlement, got %v", err)
	}
	// Admin updates price -> stale version must return ErrTierConflict
	if _, err := svc.AdminUpdateTierPricing(verification.TierCreator, 59900, 399900, "admin", "price adjustment"); err != nil {
		t.Fatalf("admin update pricing: %v", err)
	}
	if _, err := svc.CreateCheckoutIntent("u3", app.ApplicationID, "paystack", "k1", "KE", 1, "initial"); !errors.Is(err, verification.ErrTierConflict) {
		t.Fatalf("expected ErrTierConflict on stale version, got %v", err)
	}
}
