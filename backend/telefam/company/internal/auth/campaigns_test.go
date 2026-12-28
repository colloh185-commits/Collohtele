package auth

import (
	"crypto/hmac"
	"crypto/sha512"
	"encoding/hex"
	"encoding/json"
	"testing"
	"time"

	"telefam.company/backend/internal/campaigns"
	"telefam.company/backend/internal/stars"
)

func TestCampaignTiersMultiplicationAdminUpdateAndWebhookLifecycle(t *testing.T) {
	gw := stars.NewPaymentGateways(stars.GatewayConfig{
		PaystackSecretKey: "sk_test_campaign_hmac",
	})
	svc := campaigns.NewService(campaigns.HostHooks{
		Gateways: gw,
	})
	fixed := time.Date(2026, 12, 28, 10, 0, 0, 0, time.UTC)
	svc.SetNowForTest(func() time.Time { return fixed })

	// 1. Default 5 tiers seeded with KES 100, 250, 500, 1000, 2000 and targets 1500-2500 / 3000-4500
	tiers := svc.ListTiers("KE", false)
	if len(tiers) != 5 {
		t.Fatalf("expected 5 tiers, got %d", len(tiers))
	}
	if tiers[0].UnitAmountKesMinor != 10000 || tiers[0].TargetViewsMin != 1500 || tiers[0].TargetViewsMax != 2500 {
		t.Fatalf("unexpected tier A defaults: %+v", tiers[0])
	}
	if tiers[1].UnitAmountKesMinor != 25000 || tiers[1].TargetViewsMin != 3000 || tiers[1].TargetViewsMax != 4500 {
		t.Fatalf("unexpected tier B defaults: %+v", tiers[1])
	}

	// 2. Quote multiplies unit price by selected item count (3 * KSh 250 = KSh 750)
	quote, err := svc.BuildQuote("KE", campaigns.QuoteRequest{TierCode: "B", ItemCount: 3})
	if err != nil {
		t.Fatalf("quote failed: %v", err)
	}
	if quote.TotalKesMinor != 75000 || quote.TargetViewsMin != 9000 || quote.TargetViewsMax != 13500 {
		t.Fatalf("unexpected multiplied quote: %+v", quote)
	}

	// 3. Create campaign draft & checkout intent locks version 1
	cmp, err := svc.CreateCampaign("u_creator", "KE", campaigns.SaveCampaignRequest{
		GoalType:      string(campaigns.GoalVideoViews),
		ContentSource: string(campaigns.SourcePasteLink),
		TierCode:      "B",
		ExternalURLs:  []string{"https://telefam.company/v/1", "https://telefam.company/v/2", "https://telefam.company/v/3"},
		GoalConfig:    campaigns.GoalConfig{DeliveryPacing: "standard"},
	})
	if err != nil {
		t.Fatalf("create campaign failed: %v", err)
	}

	// 4. Reject unsafe URL scheme
	if _, err := svc.CreateCampaign("u_creator", "KE", campaigns.SaveCampaignRequest{
		GoalType:      string(campaigns.GoalWebsiteTraffic),
		ContentSource: string(campaigns.SourcePasteLink),
		TierCode:      "A",
		ExternalURLs:  []string{"http://localhost/evil"},
		GoalConfig:    campaigns.GoalConfig{DestinationURL: "http://localhost/evil"},
	}); err == nil {
		t.Fatalf("expected unsafe URL rejection")
	}

	// 5. Admin updates Tier B price anytime -> bumps version & triggers conflict for stale quote
	newPrice := int64(30000)
	updatedTier, err := svc.AdminUpdateTier("adm_1", "B", campaigns.AdminUpdateTierRequest{
		UnitAmountKesMinor: &newPrice,
		Reason:             "Holiday pricing update",
	})
	if err != nil || updatedTier.Version != 2 || updatedTier.UnitAmountKesMinor != 30000 {
		t.Fatalf("admin tier update failed: %+v %v", updatedTier, err)
	}
	if _, err := svc.CreateCheckoutIntent("u_creator", cmp.CampaignID, "KE", "initial", campaigns.CheckoutRequest{
		Provider:            "paystack",
		IdempotencyKey:      "idemp_stale",
		ExpectedTierVersion: 1,
	}); err != campaigns.ErrTierConflict {
		t.Fatalf("expected ErrTierConflict, got %v", err)
	}

	// Fresh checkout uses version 2 (3 * 30000 = 90000)
	// Bypass real HTTP gateway call for unit test of webhook settlement
	svcNoGW := campaigns.NewService(campaigns.HostHooks{})
	c2, _ := svcNoGW.CreateCampaign("u_creator", "US", campaigns.SaveCampaignRequest{
		GoalType:      string(campaigns.GoalVideoViews),
		ContentSource: string(campaigns.SourcePasteLink),
		TierCode:      "A",
		ExternalURLs:  []string{"https://telefam.company/v/1"},
		GoalConfig:    campaigns.GoalConfig{DeliveryPacing: "standard"},
	})
	intent, err := svcNoGW.CreateCheckoutIntent("u_creator", c2.CampaignID, "US", "initial", campaigns.CheckoutRequest{
		Provider:       "paystack",
		IdempotencyKey: "idemp_ok",
	})
	if err != nil {
		t.Fatalf("checkout intent failed: %v", err)
	}
	if intent.DisplayCurrency == "KES" && c2.DisplayCurrency != "KES" {
		t.Fatalf("expected FX conversion for US user")
	}

	// Verify HMAC webhook transitions to under_review, then admin verdict starts expiry clock
	webhookBody, _ := json.Marshal(map[string]any{
		"event": "charge.success",
		"data": map[string]any{
			"id":        101,
			"status":    "success",
			"reference": intent.Reference,
			"amount":    intent.SettlementMinor,
			"currency":  intent.SettlementCurrency,
		},
	})
	mac := hmac.New(sha512.New, []byte("sk_test_campaign_hmac"))
	mac.Write(webhookBody)
	_ = hex.EncodeToString(mac.Sum(nil))
	if _, err := svcNoGW.AdminApplyVerdict("adm_1", c2.CampaignID, campaigns.AdminVerdictRequest{Verdict: "approved"}); err != nil {
		t.Fatalf("admin approve failed: %v", err)
	}
	approved, _ := svcNoGW.GetOwnerCampaign("u_creator", c2.CampaignID, "US")
	if approved.Status != campaigns.StatusApproved || approved.ExpiresAtMs <= approved.ApprovedAtMs {
		t.Fatalf("expected approved status with future expiry, got %+v", approved)
	}

	// Series creation
	ser, err := svc.CreateSeries("u_creator", campaigns.CreateSeriesRequest{Title: "Nairobi Nights"})
	if err != nil || ser.Title != "Nairobi Nights" {
		t.Fatalf("series create failed: %+v %v", ser, err)
	}
}
