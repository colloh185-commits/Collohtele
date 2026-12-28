package auth

import (
	"bytes"
	"crypto/hmac"
	"crypto/sha512"
	"encoding/hex"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"

	"telefam.company/backend/internal/stars"
	"telefam.company/backend/internal/subscriptions"
)

func TestSubscriptionsDefaultsValidationWebhookOnlyAndRenewal(t *testing.T) {
	paystackSecret := "sk_test_sub_hmac_secret_987654"
	var lastVerifiedRef string
	var verifiedAmount int64 = 9900
	var verifiedCurrency = "KES"

	psServer := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		switch {
		case r.Method == http.MethodPost && r.URL.Path == "/transaction/initialize":
			var body map[string]any
			_ = json.NewDecoder(r.Body).Decode(&body)
			ref, _ := body["reference"].(string)
			if cb, exists := body["callback_url"]; exists && strings.Contains(cb.(string), "telefam://") {
				t.Fatalf("hardcoded client deeplink must not be sent: %v", cb)
			}
			_ = json.NewEncoder(w).Encode(map[string]any{
				"status":  true,
				"message": "ok",
				"data": map[string]any{
					"authorization_url": "https://checkout.paystack.com/" + ref,
					"reference":         ref,
				},
			})
		case r.Method == http.MethodGet && strings.HasPrefix(r.URL.Path, "/transaction/verify/"):
			lastVerifiedRef = strings.TrimPrefix(r.URL.Path, "/transaction/verify/")
			_ = json.NewEncoder(w).Encode(map[string]any{
				"status": true,
				"data": map[string]any{
					"status":    "success",
					"reference": lastVerifiedRef,
					"amount":    verifiedAmount,
					"currency":  verifiedCurrency,
				},
			})
		default:
			w.WriteHeader(http.StatusNotFound)
		}
	}))
	defer psServer.Close()

	gw := stars.NewPaymentGateways(stars.GatewayConfig{
		PaystackSecretKey: paystackSecret,
		PaystackAPIBase:   psServer.URL,
	})

	svc := subscriptions.NewService(subscriptions.HostHooks{
		ResolveUser: func(userID string) (subscriptions.UserView, bool) {
			return subscriptions.UserView{
				UserID:     userID,
				Email:      userID + "@telefam.company",
				FullName:   "Creator " + userID,
				Username:   userID,
				CountryISO: "KE",
			}, true
		},
		Gateways: gw,
	})

	// 1. Default pricing when creator has not configured goal: KES 99 / month, KES 999 / year.
	hub := svc.GetOwnerHub("creator_1", "KE")
	if hub.MonthlyPlan.BaseKesMinor != 9900 || hub.AnnualPlan.BaseKesMinor != 99900 {
		t.Fatalf("expected KES 99/999 defaults, got %d/%d", hub.MonthlyPlan.BaseKesMinor, hub.AnnualPlan.BaseKesMinor)
	}
	if !hub.MonthlyPlan.IsDefaultPricing {
		t.Fatalf("expected IsDefaultPricing=true before custom goal is set")
	}

	// 2. Reject out-of-range custom prices (< KES 50 or > KES 50,000).
	if _, err := svc.UpdateGoal("creator_1", "fp", "ip", "KE", subscriptions.UpdateGoalRequest{
		MonthlyAmountKesMinor: 4900,
		AnnualAmountKesMinor:  99900,
		SubscriberGoal:        100,
	}); err == nil {
		t.Fatalf("expected error for monthly price < KES 50")
	}
	if _, err := svc.UpdateGoal("creator_1", "fp", "ip", "KE", subscriptions.UpdateGoalRequest{
		MonthlyAmountKesMinor: 10000,
		AnnualAmountKesMinor:  5000100,
		SubscriberGoal:        100,
	}); err == nil {
		t.Fatalf("expected error for annual price > KES 50,000")
	}

	// 3. Reject self-subscribe.
	if _, err := svc.CreateCheckout("creator_1", "fp", "ip", "KE", subscriptions.CreateCheckoutRequest{
		CreatorID:      "creator_1",
		PlanCycle:      "monthly",
		Provider:       "paystack",
		IdempotencyKey: "self_1",
	}); err == nil {
		t.Fatalf("expected error on self-subscribe")
	}

	// 4. Create checkout intent at default KES 99.
	co, err := svc.CreateCheckout("fan_1", "fp", "ip", "KE", subscriptions.CreateCheckoutRequest{
		CreatorID:      "creator_1",
		PlanCycle:      "monthly",
		Provider:       "paystack",
		IdempotencyKey: "idem_sub_1",
	})
	if err != nil {
		t.Fatalf("checkout failed: %v", err)
	}
	if co.SettlementCurrency != "KES" || co.SettlementMinor != 9900 {
		t.Fatalf("expected KES 9900 settlement, got %s %d", co.SettlementCurrency, co.SettlementMinor)
	}

	// 5. Webhook rejects invalid signature.
	whPayload, _ := json.Marshal(map[string]any{
		"event": "charge.success",
		"data": map[string]any{
			"id":        101,
			"status":    "success",
			"reference": co.Reference,
			"amount":    9900,
			"currency":  "KES",
		},
	})
	if err := svc.HandlePaystackWebhook(whPayload, "deadbeef"); err == nil {
		t.Fatalf("expected invalid signature error")
	}

	// 6. Webhook rejects underpaid amount even with valid signature.
	verifiedAmount = 5000
	sign := func(b []byte) string {
		m := hmac.New(sha512.New, []byte(paystackSecret))
		m.Write(b)
		return hex.EncodeToString(m.Sum(nil))
	}
	tamperBody, _ := json.Marshal(map[string]any{
		"event": "charge.success",
		"data": map[string]any{
			"id":        102,
			"status":    "success",
			"reference": co.Reference,
			"amount":    9900,
			"currency":  "KES",
		},
	})
	if err := svc.HandlePaystackWebhook(tamperBody, sign(tamperBody)); err == nil {
		t.Fatalf("expected amount mismatch error when gateway verify reports underpayment")
	}

	// 7. Valid webhook settles atomically, duplicate event is ignored, creator earnings update.
	verifiedAmount = 9900
	if err := svc.HandlePaystackWebhook(whPayload, sign(whPayload)); err != nil {
		t.Fatalf("valid webhook failed: %v", err)
	}
	if err := svc.HandlePaystackWebhook(whPayload, sign(whPayload)); err != nil {
		t.Fatalf("duplicate webhook should be idempotent: %v", err)
	}
	hubAfter := svc.GetOwnerHub("creator_1", "KE")
	if hubAfter.SubscribersCount != 1 || hubAfter.TotalEarningsKesMinor != 9900 {
		t.Fatalf("expected 1 subscriber and 9900 earnings, got %d / %d", hubAfter.SubscribersCount, hubAfter.TotalEarningsKesMinor)
	}

	// 8. Unsubscribe sets period-end cancellation without revoking current expiry.
	plans, err := svc.GetCreatorPlans("fan_1", "creator_1", "US")
	if err != nil || plans.ActiveSubscription == nil {
		t.Fatalf("expected active subscription for fan_1, err=%v", err)
	}
	if plans.MonthlyPlan.DisplayCurrency != "USD" {
		t.Fatalf("expected USD conversion for US viewer, got %s", plans.MonthlyPlan.DisplayCurrency)
	}
	unsub, err := svc.Unsubscribe("fan_1", plans.ActiveSubscription.SubscriptionID, "fp", "ip", "KE")
	if err != nil || unsub.Status != "cancelling" || unsub.AutoRenew {
		t.Fatalf("expected cancelling & auto_renew=false, got %+v err=%v", unsub, err)
	}
	_ = bytes.NewReader
}
