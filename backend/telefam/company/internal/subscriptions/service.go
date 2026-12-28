package subscriptions

import (
	"crypto/rand"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"math"
	"net/http"
	"sort"
	"strconv"
	"strings"
	"sync"
	"time"

	"telefam.company/backend/internal/stars"
)

type HostHooks struct {
	ResolveUser      func(userID string) (UserView, bool)
	IsBlocked        func(a, b string) bool
	IsFollowing      func(viewerID, creatorID string) bool
	StarsEarnedFor   func(userID string) int64
	AuditRecord      func(userID, event, deviceFP, ipFP string, meta map[string]string)
	OnSubscriptionWS func(creatorID, subscriberID string, eventType string, payload map[string]any)
	PublicBaseURL    string
	Gateways         *stars.PaymentGateways
}

type storedIntent struct {
	IntentID           string
	Reference          string
	IdempotencyKey     string
	SubscriberID       string
	CreatorID          string
	PlanCycle          string
	ExpectedKesMinor   int64
	DisplayCurrency    string
	DisplayMinor       int64
	SettlementCurrency string
	SettlementMinor    int64
	SettlementFormatted string
	FxRateBps          int64
	Provider           string
	ProviderOrderID    string
	CheckoutURL        string
	Status             string
	WebhookEventID     string
	CreatedAtMs        int64
	ExpiresAtMs        int64
	SettledAtMs        int64
}

type storedSubscription struct {
	SubscriptionID string
	CreatorID      string
	SubscriberID   string
	PlanCycle      string
	Status         string
	PriceKesMinor  int64
	PaidMinor      int64
	PaidCurrency   string
	StartedAtMs    int64
	ExpiresAtMs    int64
	AutoRenew      bool
	LastIntentID   string
	UpdatedAtMs    int64
}

type ledgerEntry struct {
	EntryID             string
	CreatorID           string
	SubscriberID        string
	SubscriptionID      string
	IntentID            string
	PlanCycle           string
	GrossKesMinor       int64
	PlatformFeeKesMinor int64
	NetKesMinor         int64
	SettlementCurrency  string
	SettlementMinor     int64
	IsRenewal           bool
	CreatedAtMs         int64
}

type Service struct {
	mu            sync.Mutex
	hooks         HostHooks
	gateways      *stars.PaymentGateways
	plans         map[string]CreatorGoalDTO
	subsByPair    map[string]*storedSubscription
	subsByID      map[string]*storedSubscription
	intentsByID   map[string]*storedIntent
	intentsByRef  map[string]*storedIntent
	intentsByIdem map[string]*storedIntent
	webhooksSeen  map[string]string
	ledger        []ledgerEntry
	ledgerByInt   map[string]struct{}
	nowFn         func() time.Time
}

func NewService(hooks HostHooks) *Service {
	gw := hooks.Gateways
	if gw == nil {
		gw = stars.NewPaymentGateways(stars.LoadGatewayConfigFromEnv())
	}
	return &Service{
		hooks:         hooks,
		gateways:      gw,
		plans:         make(map[string]CreatorGoalDTO),
		subsByPair:    make(map[string]*storedSubscription),
		subsByID:      make(map[string]*storedSubscription),
		intentsByID:   make(map[string]*storedIntent),
		intentsByRef:  make(map[string]*storedIntent),
		intentsByIdem: make(map[string]*storedIntent),
		webhooksSeen:  make(map[string]string),
		ledgerByInt:   make(map[string]struct{}),
		nowFn:         time.Now,
	}
}

func (s *Service) SetGatewaysForTest(gw *stars.PaymentGateways) {
	s.mu.Lock()
	s.gateways = gw
	s.mu.Unlock()
}

func pairKey(creatorID, subscriberID string) string {
	return creatorID + "|" + subscriberID
}

func newOpaqueID(prefix string) string {
	b := make([]byte, 12)
	_, _ = rand.Read(b)
	return prefix + "_" + hex.EncodeToString(b)
}

func (s *Service) effectiveGoalLocked(creatorID string) CreatorGoalDTO {
	if g, ok := s.plans[creatorID]; ok {
		return g
	}
	return CreatorGoalDTO{
		CreatorID:             creatorID,
		MonthlyAmountKesMinor: DefaultMonthlyKesMinor,
		AnnualAmountKesMinor:  DefaultAnnualKesMinor,
		SubscriberGoal:        0,
		IsCustomGoal:          false,
		IsActive:              true,
		UpdatedAtMs:           0,
	}
}

func (s *Service) resolveCountry(userID, countryOverride string) string {
	if c := strings.ToUpper(strings.TrimSpace(countryOverride)); len(c) == 2 {
		return c
	}
	if s.hooks.ResolveUser != nil {
		if u, ok := s.hooks.ResolveUser(userID); ok && len(strings.TrimSpace(u.CountryISO)) == 2 {
			return strings.ToUpper(strings.TrimSpace(u.CountryISO))
		}
	}
	return "KE"
}

func buildPlanPriceDTO(cycle string, kesMinor int64, monthlyKesMinor int64, countryISO string, isDefault bool) PlanPriceDTO {
	dispCurr, dispSym, dispMinor, dispDec, dispFmt, _ := stars.ConvertKesMinorDisplay(countryISO, kesMinor)
	psCurr, psMinor, psFmt, _, _ := stars.ConvertKesMinorForGateway(countryISO, "paystack", kesMinor)
	ppCurr, ppMinor, ppFmt, _, _ := stars.ConvertKesMinorForGateway(countryISO, "paypal", kesMinor)
	savings := 0
	if cycle == "annual" && monthlyKesMinor > 0 {
		yearlyAtMonthly := monthlyKesMinor * 12
		if kesMinor < yearlyAtMonthly {
			savings = int(math.Round((float64(yearlyAtMonthly-kesMinor) / float64(yearlyAtMonthly)) * 100.0))
		}
	}
	return PlanPriceDTO{
		Cycle:             cycle,
		BaseKesMinor:      kesMinor,
		DisplayCurrency:   dispCurr,
		CurrencySymbol:    dispSym,
		DisplayMinor:      dispMinor,
		DisplayDecimals:   dispDec,
		DisplayFormatted:  dispFmt,
		PaystackCurrency:  psCurr,
		PaystackMinor:     psMinor,
		PaystackFormatted: psFmt,
		PayPalCurrency:    ppCurr,
		PayPalMinor:       ppMinor,
		PayPalFormatted:   ppFmt,
		SavingsPercent:    savings,
		IsPopular:         cycle == "monthly",
		IsDefaultPricing:  isDefault,
	}
}

func (s *Service) syncExpiryLocked(sub *storedSubscription, nowMs int64) {
	if sub.Status == "refunded" {
		return
	}
	if sub.ExpiresAtMs <= nowMs {
		sub.Status = "expired"
		sub.AutoRenew = false
	}
}

func (s *Service) activeSubscribersCountLocked(creatorID string, nowMs int64) int64 {
	var count int64
	for _, sub := range s.subsByID {
		if sub.CreatorID != creatorID {
			continue
		}
		s.syncExpiryLocked(sub, nowMs)
		if sub.Status == "active" || sub.Status == "cancelling" {
			count++
		}
	}
	return count
}

func (s *Service) myActiveSubsCountLocked(subscriberID string, nowMs int64) int64 {
	var count int64
	for _, sub := range s.subsByID {
		if sub.SubscriberID != subscriberID {
			continue
		}
		s.syncExpiryLocked(sub, nowMs)
		if sub.Status == "active" || sub.Status == "cancelling" {
			count++
		}
	}
	return count
}

func (s *Service) toActiveSubDTO(sub *storedSubscription, countryISO string) ActiveSubscriptionDTO {
	creator := UserView{UserID: sub.CreatorID}
	if s.hooks.ResolveUser != nil {
		if u, ok := s.hooks.ResolveUser(sub.CreatorID); ok {
			creator = u
		}
	}
	dispCurr, _, _, _, dispFmt, _ := stars.ConvertKesMinorDisplay(countryISO, sub.PriceKesMinor)
	return ActiveSubscriptionDTO{
		SubscriptionID:   sub.SubscriptionID,
		CreatorID:        sub.CreatorID,
		CreatorName:      creator.FullName,
		CreatorUsername:  creator.Username,
		CreatorAvatarURL: creator.AvatarURL,
		CreatorVerified:  creator.IsVerified,
		SubscriberID:     sub.SubscriberID,
		PlanCycle:        sub.PlanCycle,
		Status:           sub.Status,
		PriceKesMinor:    sub.PriceKesMinor,
		DisplayCurrency:  dispCurr,
		DisplayFormatted: dispFmt,
		PaidCurrency:     sub.PaidCurrency,
		PaidMinor:        sub.PaidMinor,
		StartedAtMs:      sub.StartedAtMs,
		ExpiresAtMs:      sub.ExpiresAtMs,
		AutoRenew:        sub.AutoRenew,
	}
}

func (s *Service) GetOwnerHub(ownerID, countryOverride string) OwnerHubResponse {
	nowMs := s.nowFn().UnixMilli()
	countryISO := s.resolveCountry(ownerID, countryOverride)

	s.mu.Lock()
	goal := s.effectiveGoalLocked(ownerID)
	subCount := s.activeSubscribersCountLocked(ownerID, nowMs)
	mySubsCount := s.myActiveSubsCountLocked(ownerID, nowMs)
	var totalKesMinor int64
	for _, e := range s.ledger {
		if e.CreatorID == ownerID {
			totalKesMinor += e.NetKesMinor
		}
	}
	s.mu.Unlock()

	var starsEarned int64
	if s.hooks.StarsEarnedFor != nil {
		starsEarned = s.hooks.StarsEarnedFor(ownerID)
	}
	dispCurr, _, _, _, earnFmt, _ := stars.ConvertKesMinorDisplay(countryISO, totalKesMinor)
	if totalKesMinor == 0 {
		rule := stars.RuleForCountry(countryISO)
		earnFmt = stars.FormatCurrencyAmount(rule, 0)
	}
	progress := 0
	if goal.SubscriberGoal > 0 {
		pct := int(math.Round((float64(subCount) / float64(goal.SubscriberGoal)) * 100.0))
		if pct > 100 {
			pct = 100
		}
		progress = pct
	}
	isDefault := !goal.IsCustomGoal
	return OwnerHubResponse{
		Goal:                   goal,
		MonthlyPlan:            buildPlanPriceDTO("monthly", goal.MonthlyAmountKesMinor, goal.MonthlyAmountKesMinor, countryISO, isDefault),
		AnnualPlan:             buildPlanPriceDTO("annual", goal.AnnualAmountKesMinor, goal.MonthlyAmountKesMinor, countryISO, isDefault),
		SubscribersCount:       subCount,
		StarsEarned:            starsEarned,
		TotalEarningsKesMinor:  totalKesMinor,
		TotalEarningsCurrency:  dispCurr,
		TotalEarningsFormatted: earnFmt,
		GoalProgressPercent:    progress,
		ViewerCountryISO:       countryISO,
		MySubscriptionsCount:   mySubsCount,
	}
}

func (s *Service) UpdateGoal(ownerID, deviceFP, ipFP, countryOverride string, req UpdateGoalRequest) (OwnerHubResponse, error) {
	if req.MonthlyAmountKesMinor < MinPriceKesMinor || req.MonthlyAmountKesMinor > MaxPriceKesMinor {
		return OwnerHubResponse{}, ErrInvalidAmount
	}
	if req.AnnualAmountKesMinor < MinPriceKesMinor || req.AnnualAmountKesMinor > MaxPriceKesMinor {
		return OwnerHubResponse{}, ErrInvalidAmount
	}
	if req.SubscriberGoal < 0 || req.SubscriberGoal > 10_000_000 {
		return OwnerHubResponse{}, ErrBadRequest
	}
	nowMs := s.nowFn().UnixMilli()
	s.mu.Lock()
	s.plans[ownerID] = CreatorGoalDTO{
		CreatorID:             ownerID,
		MonthlyAmountKesMinor: req.MonthlyAmountKesMinor,
		AnnualAmountKesMinor:  req.AnnualAmountKesMinor,
		SubscriberGoal:        req.SubscriberGoal,
		IsCustomGoal:          true,
		IsActive:              true,
		UpdatedAtMs:           nowMs,
	}
	s.mu.Unlock()

	if s.hooks.AuditRecord != nil {
		s.hooks.AuditRecord(ownerID, "subscription_goal_updated", deviceFP, ipFP, map[string]string{
			"monthly_kes_minor": strconv.FormatInt(req.MonthlyAmountKesMinor, 10),
			"annual_kes_minor":  strconv.FormatInt(req.AnnualAmountKesMinor, 10),
			"subscriber_goal":   strconv.FormatInt(req.SubscriberGoal, 10),
		})
	}
	return s.GetOwnerHub(ownerID, countryOverride), nil
}

func (s *Service) ListSubscribers(ownerID, countryOverride, cursor string, limit int) SubscribersPageResponse {
	if limit <= 0 || limit > 100 {
		limit = 20
	}
	offset := 0
	if c, err := strconv.Atoi(strings.TrimSpace(cursor)); err == nil && c >= 0 {
		offset = c
	}
	nowMs := s.nowFn().UnixMilli()
	countryISO := s.resolveCountry(ownerID, countryOverride)

	s.mu.Lock()
	matched := make([]storedSubscription, 0)
	for _, sub := range s.subsByID {
		if sub.CreatorID != ownerID {
			continue
		}
		s.syncExpiryLocked(sub, nowMs)
		matched = append(matched, *sub)
	}
	s.mu.Unlock()

	sort.Slice(matched, func(i, j int) bool {
		return matched[i].UpdatedAtMs > matched[j].UpdatedAtMs
	})
	total := int64(len(matched))
	if offset >= len(matched) {
		return SubscribersPageResponse{Items: []SubscriberRowDTO{}, TotalCount: total}
	}
	end := offset + limit
	nextCursor := ""
	if end < len(matched) {
		nextCursor = strconv.Itoa(end)
	} else {
		end = len(matched)
	}

	items := make([]SubscriberRowDTO, 0, end-offset)
	for _, sub := range matched[offset:end] {
		u := UserView{UserID: sub.SubscriberID}
		if s.hooks.ResolveUser != nil {
			if found, ok := s.hooks.ResolveUser(sub.SubscriberID); ok {
				u = found
			}
		}
		_, _, _, _, dispFmt, _ := stars.ConvertKesMinorDisplay(countryISO, sub.PriceKesMinor)
		items = append(items, SubscriberRowDTO{
			SubscriptionID: sub.SubscriptionID,
			SubscriberID:   sub.SubscriberID,
			FullName:       u.FullName,
			Username:       u.Username,
			AvatarURL:      u.AvatarURL,
			IsVerified:     u.IsVerified,
			PlanCycle:      sub.PlanCycle,
			Status:         sub.Status,
			PaidFormatted:  dispFmt,
			StartedAtMs:    sub.StartedAtMs,
			ExpiresAtMs:    sub.ExpiresAtMs,
			AutoRenew:      sub.AutoRenew,
		})
	}
	return SubscribersPageResponse{
		Items:      items,
		NextCursor: nextCursor,
		TotalCount: total,
	}
}

func (s *Service) GetAnalytics(ownerID, rangeKey, countryOverride string) AnalyticsResponse {
	rangeKey = strings.ToLower(strings.TrimSpace(rangeKey))
	days := 30
	switch rangeKey {
	case "7d":
		days = 7
	case "30d":
		days = 30
	case "90d":
		days = 90
	case "all":
		days = 90
	default:
		rangeKey = "30d"
		days = 30
	}
	now := s.nowFn().UTC()
	nowMs := now.UnixMilli()
	cutoffMs := int64(0)
	if rangeKey != "all" {
		cutoffMs = now.AddDate(0, 0, -(days - 1)).Truncate(24 * time.Hour).UnixMilli()
	}
	countryISO := s.resolveCountry(ownerID, countryOverride)
	rule := stars.RuleForCountry(countryISO)

	s.mu.Lock()
	var activeCount, cancellingCount, expiredCount, monthlySubs, annualSubs int64
	for _, sub := range s.subsByID {
		if sub.CreatorID != ownerID {
			continue
		}
		s.syncExpiryLocked(sub, nowMs)
		switch sub.Status {
		case "active":
			activeCount++
			if sub.PlanCycle == "annual" {
				annualSubs++
			} else {
				monthlySubs++
			}
		case "cancelling":
			cancellingCount++
			if sub.PlanCycle == "annual" {
				annualSubs++
			} else {
				monthlySubs++
			}
		case "expired":
			expiredCount++
		}
	}
	var totalKes, monthlyKes, annualKes, renewals int64
	bucketKes := make(map[string]int64)
	bucketNew := make(map[string]int64)
	for _, e := range s.ledger {
		if e.CreatorID != ownerID {
			continue
		}
		if e.CreatedAtMs < cutoffMs {
			continue
		}
		totalKes += e.NetKesMinor
		if e.PlanCycle == "annual" {
			annualKes += e.NetKesMinor
		} else {
			monthlyKes += e.NetKesMinor
		}
		if e.IsRenewal {
			renewals++
		}
		dayKey := time.UnixMilli(e.CreatedAtMs).UTC().Format("2006-01-02")
		bucketKes[dayKey] += e.NetKesMinor
		if !e.IsRenewal {
			bucketNew[dayKey]++
		}
	}
	s.mu.Unlock()

	fmtKes := func(kesMinor int64) string {
		if kesMinor == 0 {
			return stars.FormatCurrencyAmount(rule, 0)
		}
		_, _, _, _, f, _ := stars.ConvertKesMinorDisplay(countryISO, kesMinor)
		return f
	}

	series := make([]AnalyticsPointDTO, 0, days)
	startDay := now.AddDate(0, 0, -(days - 1)).Truncate(24 * time.Hour)
	for i := 0; i < days; i++ {
		d := startDay.AddDate(0, 0, i)
		key := d.Format("2006-01-02")
		km := bucketKes[key]
		_, _, locMinor, _, locFmt, _ := stars.ConvertKesMinorDisplay(countryISO, km)
		if km == 0 {
			locMinor = 0
			locFmt = stars.FormatCurrencyAmount(rule, 0)
		}
		series = append(series, AnalyticsPointDTO{
			DayUTC:            key,
			Label:             d.Format("Jan 2"),
			EarningsKesMinor:  km,
			EarningsMinor:     locMinor,
			EarningsFormatted: locFmt,
			NewSubscribers:    bucketNew[key],
		})
	}

	return AnalyticsResponse{
		Range:                    rangeKey,
		DisplayCurrency:          rule.Currency,
		TotalEarningsFormatted:   fmtKes(totalKes),
		MonthlyEarningsFormatted: fmtKes(monthlyKes),
		AnnualEarningsFormatted:  fmtKes(annualKes),
		ActiveCount:              activeCount,
		CancellingCount:          cancellingCount,
		ExpiredCount:             expiredCount,
		MonthlySubscribers:       monthlySubs,
		AnnualSubscribers:        annualSubs,
		RenewalsCount:            renewals,
		Series:                   series,
	}
}

func (s *Service) GetCreatorPlans(viewerID, creatorID, countryOverride string) (CreatorPublicPlansResponse, error) {
	creatorID = strings.TrimSpace(creatorID)
	if creatorID == "" {
		return CreatorPublicPlansResponse{}, ErrBadRequest
	}
	if s.hooks.IsBlocked != nil && (s.hooks.IsBlocked(viewerID, creatorID) || s.hooks.IsBlocked(creatorID, viewerID)) {
		return CreatorPublicPlansResponse{}, ErrForbidden
	}
	creator := UserView{UserID: creatorID}
	if s.hooks.ResolveUser != nil {
		u, ok := s.hooks.ResolveUser(creatorID)
		if !ok {
			return CreatorPublicPlansResponse{}, ErrNotFound
		}
		creator = u
	}
	isFollowing := false
	if s.hooks.IsFollowing != nil {
		isFollowing = s.hooks.IsFollowing(viewerID, creatorID)
	}
	countryISO := s.resolveCountry(viewerID, countryOverride)
	nowMs := s.nowFn().UnixMilli()

	s.mu.Lock()
	goal := s.effectiveGoalLocked(creatorID)
	subCount := s.activeSubscribersCountLocked(creatorID, nowMs)
	var activeSub *ActiveSubscriptionDTO
	if sub := s.subsByPair[pairKey(creatorID, viewerID)]; sub != nil {
		s.syncExpiryLocked(sub, nowMs)
		if sub.Status == "active" || sub.Status == "cancelling" {
			dto := s.toActiveSubDTO(sub, countryISO)
			activeSub = &dto
		}
	}
	s.mu.Unlock()

	isDefault := !goal.IsCustomGoal
	return CreatorPublicPlansResponse{
		Creator:            creator,
		IsFollowing:        isFollowing,
		IsDefaultPricing:   isDefault,
		SubscriberGoal:     goal.SubscriberGoal,
		SubscribersCount:   subCount,
		MonthlyPlan:        buildPlanPriceDTO("monthly", goal.MonthlyAmountKesMinor, goal.MonthlyAmountKesMinor, countryISO, isDefault),
		AnnualPlan:         buildPlanPriceDTO("annual", goal.AnnualAmountKesMinor, goal.MonthlyAmountKesMinor, countryISO, isDefault),
		ActiveSubscription: activeSub,
		ViewerCountryISO:   countryISO,
		PaystackAvailable:  true,
		PayPalAvailable:    true,
	}, nil
}

func (s *Service) ListMySubscriptions(subscriberID, countryOverride string) MySubscriptionsResponse {
	nowMs := s.nowFn().UnixMilli()
	countryISO := s.resolveCountry(subscriberID, countryOverride)

	s.mu.Lock()
	matched := make([]storedSubscription, 0)
	for _, sub := range s.subsByID {
		if sub.SubscriberID != subscriberID {
			continue
		}
		s.syncExpiryLocked(sub, nowMs)
		matched = append(matched, *sub)
	}
	s.mu.Unlock()

	sort.Slice(matched, func(i, j int) bool {
		return matched[i].ExpiresAtMs > matched[j].ExpiresAtMs
	})
	items := make([]ActiveSubscriptionDTO, 0, len(matched))
	for i := range matched {
		items = append(items, s.toActiveSubDTO(&matched[i], countryISO))
	}
	return MySubscriptionsResponse{Items: items}
}

func (s *Service) CreateCheckout(subscriberID, deviceFP, ipFP, countryOverride string, req CreateCheckoutRequest) (CheckoutIntentResponse, error) {
	creatorID := strings.TrimSpace(req.CreatorID)
	planCycle := strings.ToLower(strings.TrimSpace(req.PlanCycle))
	provider := strings.ToLower(strings.TrimSpace(req.Provider))
	idempKey := strings.TrimSpace(req.IdempotencyKey)

	if creatorID == "" || idempKey == "" {
		return CheckoutIntentResponse{}, ErrBadRequest
	}
	if len(idempKey) > 128 {
		return CheckoutIntentResponse{}, ErrBadRequest
	}
	if creatorID == subscriberID {
		return CheckoutIntentResponse{}, ErrSelfSubscribe
	}
	if planCycle != "monthly" && planCycle != "annual" {
		return CheckoutIntentResponse{}, ErrBadRequest
	}
	if provider != "paystack" && provider != "paypal" {
		return CheckoutIntentResponse{}, ErrBadRequest
	}
	if s.hooks.IsBlocked != nil && (s.hooks.IsBlocked(subscriberID, creatorID) || s.hooks.IsBlocked(creatorID, subscriberID)) {
		return CheckoutIntentResponse{}, ErrForbidden
	}

	buyerEmail := "subscriber@telefam.company"
	if s.hooks.ResolveUser != nil {
		if _, ok := s.hooks.ResolveUser(creatorID); !ok {
			return CheckoutIntentResponse{}, ErrNotFound
		}
		if buyer, ok := s.hooks.ResolveUser(subscriberID); ok && strings.TrimSpace(buyer.Email) != "" {
			buyerEmail = strings.TrimSpace(buyer.Email)
		}
	}

	idemLookup := subscriberID + "|" + idempKey
	s.mu.Lock()
	if existing := s.intentsByIdem[idemLookup]; existing != nil {
		if existing.CreatorID != creatorID || existing.PlanCycle != planCycle || existing.Provider != provider {
			s.mu.Unlock()
			return CheckoutIntentResponse{}, ErrIdempotencyConflict
		}
		resp := intentToCheckoutResp(existing)
		s.mu.Unlock()
		return resp, nil
	}
	goal := s.effectiveGoalLocked(creatorID)
	s.mu.Unlock()

	expectedKesMinor := goal.MonthlyAmountKesMinor
	cycleDesc := "Monthly"
	if planCycle == "annual" {
		expectedKesMinor = goal.AnnualAmountKesMinor
		cycleDesc = "Annual"
	}
	if expectedKesMinor < MinPriceKesMinor || expectedKesMinor > MaxPriceKesMinor {
		return CheckoutIntentResponse{}, ErrInvalidAmount
	}

	countryISO := s.resolveCountry(subscriberID, countryOverride)
	dispCurr, _, dispMinor, _, dispFmt, _ := stars.ConvertKesMinorDisplay(countryISO, expectedKesMinor)
	gwCurr, gwMinor, gwFmt, paypalDec, fxRateBps := stars.ConvertKesMinorForGateway(countryISO, provider, expectedKesMinor)

	intentID := newOpaqueID("si")
	reference := newOpaqueID("sub")
	providerOrderID := reference
	checkoutURL := ""

	var gwErr error
	switch provider {
	case "paystack":
		// Zero hardcoded client deeplinks: rely strictly on signed Paystack webhook verification.
		meta := map[string]any{
			"kind":            "creator_subscription",
			"intent_id":       intentID,
			"reference":       reference,
			"subscriber_id":   subscriberID,
			"creator_id":      creatorID,
			"plan_cycle":      planCycle,
			"idempotency_key": idempKey,
		}
		var psRef string
		psRef, checkoutURL, gwErr = s.gateways.InitializePaystack(buyerEmail, reference, gwMinor, gwCurr, "", meta)
		if gwErr == nil && psRef != "" {
			providerOrderID = psRef
			reference = psRef
		}
	case "paypal":
		customID := "sub|" + subscriberID + "|" + idempKey
		desc := fmt.Sprintf("Telefam %s Creator Subscription", cycleDesc)
		returnURL := ""
		cancelURL := ""
		if strings.HasPrefix(strings.ToLower(strings.TrimSpace(s.hooks.PublicBaseURL)), "https://") {
			base := strings.TrimRight(strings.TrimSpace(s.hooks.PublicBaseURL), "/")
			returnURL = base + "/v1/subscriptions/status-window?state=pending"
			cancelURL = base + "/v1/subscriptions/status-window?state=cancelled"
		}
		providerOrderID, checkoutURL, gwErr = s.gateways.CreatePayPalSubscriptionOrder(idempKey, desc, gwCurr, paypalDec, returnURL, cancelURL, customID)
	}
	if gwErr != nil {
		if errors.Is(gwErr, stars.ErrGatewayUnconfigured) {
			return CheckoutIntentResponse{}, ErrGatewayUnconfigured
		}
		return CheckoutIntentResponse{}, ErrGatewayRejected
	}

	nowMs := s.nowFn().UnixMilli()
	intent := &storedIntent{
		IntentID:            intentID,
		Reference:           reference,
		IdempotencyKey:      idempKey,
		SubscriberID:        subscriberID,
		CreatorID:           creatorID,
		PlanCycle:           planCycle,
		ExpectedKesMinor:    expectedKesMinor,
		DisplayCurrency:     dispCurr,
		DisplayMinor:        dispMinor,
		SettlementCurrency:  gwCurr,
		SettlementMinor:     gwMinor,
		SettlementFormatted: gwFmt,
		FxRateBps:           fxRateBps,
		Provider:            provider,
		ProviderOrderID:     providerOrderID,
		CheckoutURL:         checkoutURL,
		Status:              "pending",
		CreatedAtMs:         nowMs,
		ExpiresAtMs:         nowMs + IntentTTLMs,
	}
	_ = dispFmt

	s.mu.Lock()
	s.intentsByID[intentID] = intent
	s.intentsByRef[reference] = intent
	s.intentsByRef[providerOrderID] = intent
	s.intentsByIdem[idemLookup] = intent
	s.mu.Unlock()

	if s.hooks.AuditRecord != nil {
		s.hooks.AuditRecord(subscriberID, "subscription_checkout_created", deviceFP, ipFP, map[string]string{
			"intent_id":  intentID,
			"creator_id": creatorID,
			"provider":   provider,
			"plan_cycle": planCycle,
			"currency":   gwCurr,
			"minor":      strconv.FormatInt(gwMinor, 10),
		})
	}
	return intentToCheckoutResp(intent), nil
}

func intentToCheckoutResp(it *storedIntent) CheckoutIntentResponse {
	dispRule := stars.RuleForCountry("KE")
	if it.DisplayCurrency == "USD" {
		dispRule = stars.RuleForCountry("US")
	} else if it.DisplayCurrency == "NGN" {
		dispRule = stars.RuleForCountry("NG")
	} else if it.DisplayCurrency == "GBP" {
		dispRule = stars.RuleForCountry("GB")
	} else if it.DisplayCurrency == "EUR" {
		dispRule = stars.RuleForCountry("DE")
	} else if it.DisplayCurrency == "GHS" {
		dispRule = stars.RuleForCountry("GH")
	} else if it.DisplayCurrency == "ZAR" {
		dispRule = stars.RuleForCountry("ZA")
	}
	dispFmt := stars.FormatCurrencyAmount(dispRule, float64(it.DisplayMinor)/float64(dispRule.MinorFactor))
	return CheckoutIntentResponse{
		IntentID:            it.IntentID,
		Reference:           it.Reference,
		CreatorID:           it.CreatorID,
		PlanCycle:           it.PlanCycle,
		Provider:            it.Provider,
		Status:              it.Status,
		CheckoutURL:         it.CheckoutURL,
		DisplayCurrency:     it.DisplayCurrency,
		DisplayFormatted:    dispFmt,
		SettlementCurrency:  it.SettlementCurrency,
		SettlementMinor:     it.SettlementMinor,
		SettlementFormatted: it.SettlementFormatted,
		ExpiresAtMs:         it.ExpiresAtMs,
	}
}

func (s *Service) GetIntentStatus(viewerID, intentID, countryOverride string) (IntentStatusResponse, error) {
	nowMs := s.nowFn().UnixMilli()
	s.mu.Lock()
	it := s.intentsByID[strings.TrimSpace(intentID)]
	if it == nil {
		s.mu.Unlock()
		return IntentStatusResponse{}, ErrNotFound
	}
	if it.SubscriberID != viewerID {
		s.mu.Unlock()
		return IntentStatusResponse{}, ErrForbidden
	}
	if it.Status == "pending" && nowMs > it.ExpiresAtMs {
		it.Status = "expired"
	}
	resp := IntentStatusResponse{
		IntentID:            it.IntentID,
		Reference:           it.Reference,
		Status:              it.Status,
		Provider:            it.Provider,
		PlanCycle:           it.PlanCycle,
		SettlementCurrency:  it.SettlementCurrency,
		SettlementFormatted: it.SettlementFormatted,
		SettledAtMs:         it.SettledAtMs,
	}
	var activeSubCopy *storedSubscription
	if it.Status == "completed" {
		if sub := s.subsByPair[pairKey(it.CreatorID, it.SubscriberID)]; sub != nil {
			s.syncExpiryLocked(sub, nowMs)
			cp := *sub
			activeSubCopy = &cp
		}
	}
	s.mu.Unlock()

	if activeSubCopy != nil {
		countryISO := s.resolveCountry(viewerID, countryOverride)
		dto := s.toActiveSubDTO(activeSubCopy, countryISO)
		resp.ActiveSubscription = &dto
	}
	return resp, nil
}

func (s *Service) Unsubscribe(subscriberID, subscriptionID, deviceFP, ipFP, countryOverride string) (ActiveSubscriptionDTO, error) {
	nowMs := s.nowFn().UnixMilli()
	s.mu.Lock()
	sub := s.subsByID[strings.TrimSpace(subscriptionID)]
	if sub == nil {
		s.mu.Unlock()
		return ActiveSubscriptionDTO{}, ErrNotFound
	}
	if sub.SubscriberID != subscriberID {
		s.mu.Unlock()
		return ActiveSubscriptionDTO{}, ErrForbidden
	}
	s.syncExpiryLocked(sub, nowMs)
	if sub.Status == "active" {
		sub.Status = "cancelling"
		sub.AutoRenew = false
		sub.UpdatedAtMs = nowMs
	}
	cp := *sub
	s.mu.Unlock()

	if s.hooks.AuditRecord != nil {
		s.hooks.AuditRecord(subscriberID, "subscription_cancelled", deviceFP, ipFP, map[string]string{
			"subscription_id": cp.SubscriptionID,
			"creator_id":      cp.CreatorID,
		})
	}
	if s.hooks.OnSubscriptionWS != nil {
		s.hooks.OnSubscriptionWS(cp.CreatorID, cp.SubscriberID, "subscription.updated", map[string]any{
			"subscription_id": cp.SubscriptionID,
			"creator_id":      cp.CreatorID,
			"status":          cp.Status,
			"expires_at_ms":   cp.ExpiresAtMs,
			"auto_renew":      cp.AutoRenew,
		})
	}
	countryISO := s.resolveCountry(subscriberID, countryOverride)
	return s.toActiveSubDTO(&cp, countryISO), nil
}

func (s *Service) OwnsPaystackReference(ref string) bool {
	ref = strings.TrimSpace(ref)
	if strings.HasPrefix(ref, "sub_") {
		return true
	}
	s.mu.Lock()
	_, ok := s.intentsByRef[ref]
	s.mu.Unlock()
	return ok
}

func (s *Service) OwnsPayPalOrder(orderID string) bool {
	orderID = strings.TrimSpace(orderID)
	if orderID == "" {
		return false
	}
	s.mu.Lock()
	_, ok := s.intentsByRef[orderID]
	s.mu.Unlock()
	return ok
}

// HandlePaystackWebhook verifies HMAC-SHA512 signature + Paystack Verify API + exact amount/currency before settling.
func (s *Service) HandlePaystackWebhook(rawBody []byte, sigHeader string) error {
	if !s.gateways.VerifyPaystackSignature(rawBody, sigHeader) {
		return ErrInvalidSignature
	}
	var payload struct {
		Event string `json:"event"`
		Data  struct {
			ID        int64          `json:"id"`
			Status    string         `json:"status"`
			Reference string         `json:"reference"`
			Amount    int64          `json:"amount"`
			Currency  string         `json:"currency"`
			Metadata  map[string]any `json:"metadata"`
		} `json:"data"`
	}
	if err := json.Unmarshal(rawBody, &payload); err != nil {
		return ErrBadRequest
	}
	if !strings.EqualFold(payload.Event, "charge.success") || !strings.EqualFold(payload.Data.Status, "success") {
		return nil
	}
	eventID := fmt.Sprintf("sub_charge:%d:%s", payload.Data.ID, payload.Data.Reference)

	s.mu.Lock()
	if _, seen := s.webhooksSeen["paystack|"+eventID]; seen {
		s.mu.Unlock()
		return nil
	}
	it := s.intentsByRef[strings.TrimSpace(payload.Data.Reference)]
	if it == nil || it.Status == "completed" {
		s.mu.Unlock()
		return nil
	}
	snap := *it
	s.mu.Unlock()

	paidMinor, gwCurr, gwStatus, _, _, err := s.gateways.VerifyPaystackTransaction(snap.Reference)
	if err != nil {
		if errors.Is(err, stars.ErrGatewayUnconfigured) {
			return ErrGatewayUnconfigured
		}
		return ErrGatewayRejected
	}
	if gwStatus != "success" {
		return nil
	}
	if !strings.EqualFold(gwCurr, snap.SettlementCurrency) || paidMinor < snap.SettlementMinor ||
		!strings.EqualFold(payload.Data.Currency, snap.SettlementCurrency) || payload.Data.Amount < snap.SettlementMinor {
		return ErrAmountMismatch
	}
	sum := sha256.Sum256(rawBody)
	s.settleIntentAtomically(snap.IntentID, "paystack", eventID, hex.EncodeToString(sum[:]), paidMinor, gwCurr)
	return nil
}

// HandlePayPalWebhook verifies official PayPal webhook signature + exact captured amount/currency before settling.
func (s *Service) HandlePayPalWebhook(headers http.Header, rawBody []byte) error {
	valid, err := s.gateways.VerifyPayPalWebhookSignature(headers, rawBody)
	if err != nil {
		if errors.Is(err, stars.ErrGatewayUnconfigured) {
			return ErrGatewayUnconfigured
		}
		return ErrInvalidSignature
	}
	if !valid {
		return ErrInvalidSignature
	}
	var event struct {
		ID        string `json:"id"`
		EventType string `json:"event_type"`
		Resource  struct {
			ID            string `json:"id"`
			Status        string `json:"status"`
			CustomID      string `json:"custom_id"`
			Supplementary struct {
				RelatedIDs struct {
					OrderID string `json:"order_id"`
				} `json:"related_ids"`
			} `json:"supplementary_data"`
		} `json:"resource"`
	}
	if err := json.Unmarshal(rawBody, &event); err != nil {
		return ErrBadRequest
	}
	if event.ID == "" {
		return nil
	}
	if event.EventType != "PAYMENT.CAPTURE.COMPLETED" && event.EventType != "CHECKOUT.ORDER.APPROVED" {
		return nil
	}
	orderID := strings.TrimSpace(event.Resource.Supplementary.RelatedIDs.OrderID)
	if orderID == "" && event.EventType == "CHECKOUT.ORDER.APPROVED" {
		orderID = strings.TrimSpace(event.Resource.ID)
	}
	if orderID == "" {
		return nil
	}

	s.mu.Lock()
	if _, seen := s.webhooksSeen["paypal|"+event.ID]; seen {
		s.mu.Unlock()
		return nil
	}
	it := s.intentsByRef[orderID]
	if it == nil || it.Status == "completed" {
		s.mu.Unlock()
		return nil
	}
	snap := *it
	s.mu.Unlock()

	paidMinor, gwCurr, gwStatus, customID, err := s.gateways.VerifyAndCapturePayPalOrder(orderID, snap.IdempotencyKey)
	if err != nil {
		if errors.Is(err, stars.ErrGatewayUnconfigured) {
			return ErrGatewayUnconfigured
		}
		return ErrGatewayRejected
	}
	if gwStatus != "completed" {
		return nil
	}
	if !strings.EqualFold(gwCurr, snap.SettlementCurrency) || paidMinor < snap.SettlementMinor {
		return ErrAmountMismatch
	}
	expectedCustom := "sub|" + snap.SubscriberID + "|" + snap.IdempotencyKey
	if customID != "" && customID != expectedCustom {
		return ErrAmountMismatch
	}
	sum := sha256.Sum256(rawBody)
	s.settleIntentAtomically(snap.IntentID, "paypal", event.ID, hex.EncodeToString(sum[:]), paidMinor, gwCurr)
	return nil
}

func (s *Service) settleIntentAtomically(intentID, provider, eventID, payloadHash string, paidMinor int64, paidCurrency string) {
	nowMs := s.nowFn().UnixMilli()
	s.mu.Lock()
	if _, seen := s.webhooksSeen[provider+"|"+eventID]; seen {
		s.mu.Unlock()
		return
	}
	it := s.intentsByID[intentID]
	if it == nil || it.Status == "completed" {
		s.mu.Unlock()
		return
	}
	if _, alreadyLedger := s.ledgerByInt[intentID]; alreadyLedger {
		s.mu.Unlock()
		return
	}
	s.webhooksSeen[provider+"|"+eventID] = payloadHash
	it.Status = "completed"
	it.WebhookEventID = eventID
	it.SettledAtMs = nowMs

	duration := MonthlyDurationMs
	if it.PlanCycle == "annual" {
		duration = AnnualDurationMs
	}
	pk := pairKey(it.CreatorID, it.SubscriberID)
	sub := s.subsByPair[pk]
	isRenewal := false
	if sub == nil {
		sub = &storedSubscription{
			SubscriptionID: newOpaqueID("csub"),
			CreatorID:      it.CreatorID,
			SubscriberID:   it.SubscriberID,
			PlanCycle:      it.PlanCycle,
			Status:         "active",
			PriceKesMinor:  it.ExpectedKesMinor,
			PaidMinor:      paidMinor,
			PaidCurrency:   paidCurrency,
			StartedAtMs:    nowMs,
			ExpiresAtMs:    nowMs + duration,
			AutoRenew:      true,
			LastIntentID:   it.IntentID,
			UpdatedAtMs:    nowMs,
		}
		s.subsByPair[pk] = sub
		s.subsByID[sub.SubscriptionID] = sub
	} else {
		isRenewal = true
		baseStart := nowMs
		if sub.ExpiresAtMs > nowMs {
			baseStart = sub.ExpiresAtMs
		}
		sub.PlanCycle = it.PlanCycle
		sub.Status = "active"
		sub.PriceKesMinor = it.ExpectedKesMinor
		sub.PaidMinor = paidMinor
		sub.PaidCurrency = paidCurrency
		sub.ExpiresAtMs = baseStart + duration
		sub.AutoRenew = true
		sub.LastIntentID = it.IntentID
		sub.UpdatedAtMs = nowMs
	}

	s.ledger = append(s.ledger, ledgerEntry{
		EntryID:             newOpaqueID("sled"),
		CreatorID:           it.CreatorID,
		SubscriberID:        it.SubscriberID,
		SubscriptionID:      sub.SubscriptionID,
		IntentID:            it.IntentID,
		PlanCycle:           it.PlanCycle,
		GrossKesMinor:       it.ExpectedKesMinor,
		PlatformFeeKesMinor: 0,
		NetKesMinor:         it.ExpectedKesMinor,
		SettlementCurrency:  paidCurrency,
		SettlementMinor:     paidMinor,
		IsRenewal:           isRenewal,
		CreatedAtMs:         nowMs,
	})
	s.ledgerByInt[intentID] = struct{}{}
	subCopy := *sub
	s.mu.Unlock()

	if s.hooks.AuditRecord != nil {
		s.hooks.AuditRecord(subCopy.SubscriberID, "subscription_webhook_settled", "webhook", provider, map[string]string{
			"intent_id":       intentID,
			"subscription_id": subCopy.SubscriptionID,
			"creator_id":      subCopy.CreatorID,
			"currency":        paidCurrency,
			"minor":           strconv.FormatInt(paidMinor, 10),
			"event_id":        eventID,
		})
	}
	if s.hooks.OnSubscriptionWS != nil {
		s.hooks.OnSubscriptionWS(subCopy.CreatorID, subCopy.SubscriberID, "subscription.activated", map[string]any{
			"intent_id":       intentID,
			"subscription_id": subCopy.SubscriptionID,
			"creator_id":      subCopy.CreatorID,
			"subscriber_id":   subCopy.SubscriberID,
			"plan_cycle":      subCopy.PlanCycle,
			"status":          subCopy.Status,
			"expires_at_ms":   subCopy.ExpiresAtMs,
			"auto_renew":      subCopy.AutoRenew,
		})
	}
}
