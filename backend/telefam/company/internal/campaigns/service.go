package campaigns

import (
	"crypto/rand"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"math"
	"net/http"
	"sort"
	"strings"
	"sync"
	"time"

	"telefam.company/backend/internal/security"
	"telefam.company/backend/internal/stars"
)

type Service struct {
	mu          sync.Mutex
	hooks       HostHooks
	tiers       map[string]TierConfig
	tierAudits  []TierAuditLog
	series      map[string]CreatorSeries
	campaigns   map[string]Campaign
	intents     map[string]PaymentIntent
	intentByRef map[string]string
	intentByPP  map[string]string
	intentByKey map[string]string
	webhooks    map[string]struct{}
	metrics     map[string]map[string]MetricPoint
	submissions map[string][]FormSubmission
	reviewLogs  []ReviewLog
	nowFn       func() time.Time
}

func NewService(hooks HostHooks) *Service {
	s := &Service{
		hooks:       hooks,
		tiers:       make(map[string]TierConfig, 5),
		series:      make(map[string]CreatorSeries),
		campaigns:   make(map[string]Campaign),
		intents:     make(map[string]PaymentIntent),
		intentByRef: make(map[string]string),
		intentByPP:  make(map[string]string),
		intentByKey: make(map[string]string),
		webhooks:    make(map[string]struct{}),
		metrics:     make(map[string]map[string]MetricPoint),
		submissions: make(map[string][]FormSubmission),
		nowFn:       time.Now,
	}
	nowMs := s.nowFn().UnixMilli()
	s.tiers["A"] = TierConfig{
		Code: "A", Label: "Starter", SortOrder: 1, UnitAmountKesMinor: 10000,
		TargetViewsMin: 1500, TargetViewsMax: 2500,
		TargetImpressionsMin: 2200, TargetImpressionsMax: 3800,
		TargetEngagementMin: 120, TargetEngagementMax: 240,
		DefaultDurationDays: 3, IsActive: true, Version: 1, UpdatedByAdminID: "system_seed", UpdatedAtMs: nowMs,
	}
	s.tiers["B"] = TierConfig{
		Code: "B", Label: "Growth", SortOrder: 2, UnitAmountKesMinor: 25000,
		TargetViewsMin: 3000, TargetViewsMax: 4500,
		TargetImpressionsMin: 4800, TargetImpressionsMax: 7200,
		TargetEngagementMin: 300, TargetEngagementMax: 520,
		DefaultDurationDays: 5, IsActive: true, Version: 1, UpdatedByAdminID: "system_seed", UpdatedAtMs: nowMs,
	}
	s.tiers["C"] = TierConfig{
		Code: "C", Label: "Boost", SortOrder: 3, UnitAmountKesMinor: 50000,
		TargetViewsMin: 6000, TargetViewsMax: 9500,
		TargetImpressionsMin: 9500, TargetImpressionsMax: 15000,
		TargetEngagementMin: 650, TargetEngagementMax: 1100,
		DefaultDurationDays: 7, IsActive: true, Version: 1, UpdatedByAdminID: "system_seed", UpdatedAtMs: nowMs,
	}
	s.tiers["D"] = TierConfig{
		Code: "D", Label: "Pro", SortOrder: 4, UnitAmountKesMinor: 100000,
		TargetViewsMin: 13000, TargetViewsMax: 20000,
		TargetImpressionsMin: 20000, TargetImpressionsMax: 32000,
		TargetEngagementMin: 1400, TargetEngagementMax: 2400,
		DefaultDurationDays: 10, IsActive: true, Version: 1, UpdatedByAdminID: "system_seed", UpdatedAtMs: nowMs,
	}
	s.tiers["E"] = TierConfig{
		Code: "E", Label: "Max", SortOrder: 5, UnitAmountKesMinor: 200000,
		TargetViewsMin: 28000, TargetViewsMax: 45000,
		TargetImpressionsMin: 42000, TargetImpressionsMax: 68000,
		TargetEngagementMin: 3000, TargetEngagementMax: 5200,
		DefaultDurationDays: 14, IsActive: true, Version: 1, UpdatedByAdminID: "system_seed", UpdatedAtMs: nowMs,
	}
	return s
}

func (s *Service) SetNowForTest(fn func() time.Time) {
	s.mu.Lock()
	s.nowFn = fn
	s.mu.Unlock()
}

func genID(prefix string) string {
	b := make([]byte, 8)
	_, _ = rand.Read(b)
	return prefix + "_" + hex.EncodeToString(b)
}

func (s *Service) nowMs() int64 {
	return s.nowFn().UnixMilli()
}

// ---------- Series ----------

func (s *Service) CreateSeries(creatorID string, req CreateSeriesRequest) (CreatorSeries, error) {
	title := security.SanitizeText(req.Title, 80, false)
	if title == "" {
		return CreatorSeries{}, fmt.Errorf("%w: series title is required", ErrInvalidInput)
	}
	desc := security.SanitizeText(req.Description, 400, false)
	coverID := security.SanitizeText(req.CoverMediaID, 128, false)
	postIDs := s.dedupOwnedPosts(creatorID, req.PostIDs)

	now := s.nowMs()
	ser := CreatorSeries{
		SeriesID:      genID("ser"),
		CreatorID:     creatorID,
		Title:         title,
		Description:   desc,
		CoverMediaID:  coverID,
		CoverURL:      "",
		PostIDs:       postIDs,
		EpisodeCount:  len(postIDs),
		FollowerCount: 0,
		CreatedAtMs:   now,
		UpdatedAtMs:   now,
	}
	if coverID != "" {
		ser.CoverURL = "/v1/media/photo/" + coverID
	}
	s.mu.Lock()
	s.series[ser.SeriesID] = ser
	s.mu.Unlock()
	return ser, nil
}

func (s *Service) ListCreatorSeries(creatorID string) []CreatorSeries {
	s.mu.Lock()
	defer s.mu.Unlock()
	out := make([]CreatorSeries, 0)
	for _, ser := range s.series {
		if ser.CreatorID == creatorID {
			out = append(out, ser)
		}
	}
	sort.Slice(out, func(i, j int) bool { return out[i].UpdatedAtMs > out[j].UpdatedAtMs })
	return out
}

func (s *Service) AddSeriesItems(creatorID, seriesID string, req AddSeriesItemsRequest) (CreatorSeries, error) {
	s.mu.Lock()
	ser, ok := s.series[strings.TrimSpace(seriesID)]
	s.mu.Unlock()
	if !ok {
		return CreatorSeries{}, ErrNotFound
	}
	if ser.CreatorID != creatorID {
		return CreatorSeries{}, ErrForbidden
	}
	newIDs := s.dedupOwnedPosts(creatorID, req.PostIDs)
	merged := append([]string{}, ser.PostIDs...)
	seen := make(map[string]struct{}, len(merged))
	for _, p := range merged {
		seen[p] = struct{}{}
	}
	for _, p := range newIDs {
		if len(merged) >= MaxCampaignItems {
			break
		}
		if _, exists := seen[p]; !exists {
			seen[p] = struct{}{}
			merged = append(merged, p)
		}
	}
	ser.PostIDs = merged
	ser.EpisodeCount = len(merged)
	ser.UpdatedAtMs = s.nowMs()
	s.mu.Lock()
	s.series[ser.SeriesID] = ser
	s.mu.Unlock()
	return ser, nil
}

func (s *Service) dedupOwnedPosts(creatorID string, raw []string) []string {
	out := make([]string, 0, len(raw))
	seen := make(map[string]struct{})
	for _, id := range raw {
		pid := strings.TrimSpace(id)
		if pid == "" || len(out) >= MaxCampaignItems {
			continue
		}
		if _, dup := seen[pid]; dup {
			continue
		}
		if s.hooks.ResolvePost != nil {
			info, ok := s.hooks.ResolvePost(pid)
			if !ok || (info.AuthorUserID != "" && info.AuthorUserID != creatorID) {
				continue
			}
		}
		seen[pid] = struct{}{}
		out = append(out, pid)
	}
	return out
}

// ---------- Tiers ----------

func (s *Service) ListTiers(countryISO string, includeInactive bool) []TierView {
	s.mu.Lock()
	raw := make([]TierConfig, 0, len(s.tiers))
	for _, t := range s.tiers {
		if includeInactive || t.IsActive {
			raw = append(raw, t)
		}
	}
	s.mu.Unlock()
	sort.Slice(raw, func(i, j int) bool { return raw[i].SortOrder < raw[j].SortOrder })
	out := make([]TierView, 0, len(raw))
	for _, t := range raw {
		cur, sym, minor, _, fmtStr, _ := stars.ConvertKesMinorDisplay(countryISO, t.UnitAmountKesMinor)
		out = append(out, TierView{
			Code:                 t.Code,
			Label:                t.Label,
			SortOrder:            t.SortOrder,
			UnitAmountKesMinor:   t.UnitAmountKesMinor,
			DisplayCurrency:      cur,
			DisplaySymbol:        sym,
			DisplayMinor:         minor,
			DisplayFormatted:     fmtStr,
			TargetViewsMin:       t.TargetViewsMin,
			TargetViewsMax:       t.TargetViewsMax,
			TargetImpressionsMin: t.TargetImpressionsMin,
			TargetImpressionsMax: t.TargetImpressionsMax,
			TargetEngagementMin:  t.TargetEngagementMin,
			TargetEngagementMax:  t.TargetEngagementMax,
			DefaultDurationDays:  t.DefaultDurationDays,
			IsActive:             t.IsActive,
			Version:              t.Version,
		})
	}
	return out
}

func (s *Service) AdminUpdateTier(adminID, code string, req AdminUpdateTierRequest) (TierConfig, error) {
	norm := strings.ToUpper(strings.TrimSpace(code))
	s.mu.Lock()
	defer s.mu.Unlock()
	tier, ok := s.tiers[norm]
	if !ok {
		return TierConfig{}, ErrNotFound
	}
	oldSnap := tier
	if req.Label != nil {
		lbl := security.SanitizeText(*req.Label, 32, false)
		if lbl == "" {
			return TierConfig{}, fmt.Errorf("%w: label cannot be empty", ErrInvalidInput)
		}
		tier.Label = lbl
	}
	if req.UnitAmountKesMinor != nil {
		if *req.UnitAmountKesMinor < MinTierKesMinor || *req.UnitAmountKesMinor > MaxTierKesMinor {
			return TierConfig{}, fmt.Errorf("%w: tier price out of allowed bounds", ErrInvalidInput)
		}
		tier.UnitAmountKesMinor = *req.UnitAmountKesMinor
	}
	if req.TargetViewsMin != nil {
		if *req.TargetViewsMin < 0 {
			return TierConfig{}, ErrInvalidInput
		}
		tier.TargetViewsMin = *req.TargetViewsMin
	}
	if req.TargetViewsMax != nil {
		tier.TargetViewsMax = *req.TargetViewsMax
	}
	if tier.TargetViewsMax < tier.TargetViewsMin {
		return TierConfig{}, fmt.Errorf("%w: views max must be >= min", ErrInvalidInput)
	}
	if req.TargetImpressionsMin != nil {
		if *req.TargetImpressionsMin < 0 {
			return TierConfig{}, ErrInvalidInput
		}
		tier.TargetImpressionsMin = *req.TargetImpressionsMin
	}
	if req.TargetImpressionsMax != nil {
		tier.TargetImpressionsMax = *req.TargetImpressionsMax
	}
	if tier.TargetImpressionsMax < tier.TargetImpressionsMin {
		return TierConfig{}, fmt.Errorf("%w: impressions max must be >= min", ErrInvalidInput)
	}
	if req.TargetEngagementMin != nil {
		if *req.TargetEngagementMin < 0 {
			return TierConfig{}, ErrInvalidInput
		}
		tier.TargetEngagementMin = *req.TargetEngagementMin
	}
	if req.TargetEngagementMax != nil {
		tier.TargetEngagementMax = *req.TargetEngagementMax
	}
	if tier.TargetEngagementMax < tier.TargetEngagementMin {
		return TierConfig{}, fmt.Errorf("%w: engagement max must be >= min", ErrInvalidInput)
	}
	if req.DefaultDurationDays != nil {
		if *req.DefaultDurationDays < 1 || *req.DefaultDurationDays > MaxDurationDays {
			return TierConfig{}, fmt.Errorf("%w: duration days must be 1..90", ErrInvalidInput)
		}
		tier.DefaultDurationDays = *req.DefaultDurationDays
	}
	if req.IsActive != nil {
		tier.IsActive = *req.IsActive
	}
	tier.Version++
	tier.UpdatedByAdminID = adminID
	tier.UpdatedAtMs = s.nowMs()
	s.tiers[norm] = tier
	s.tierAudits = append(s.tierAudits, TierAuditLog{
		AuditID:     genID("taud"),
		TierCode:    norm,
		AdminID:     adminID,
		OldVersion:  oldSnap.Version,
		NewVersion:  tier.Version,
		OldSnapshot: oldSnap,
		NewSnapshot: tier,
		Reason:      security.SanitizeText(req.Reason, 200, false),
		CreatedAtMs: tier.UpdatedAtMs,
	})
	return tier, nil
}

// ---------- Quote ----------

func (s *Service) BuildQuote(countryISO string, req QuoteRequest) (QuoteResponse, error) {
	norm := strings.ToUpper(strings.TrimSpace(req.TierCode))
	if norm == "" {
		norm = "A"
	}
	count := req.ItemCount
	if count < 1 {
		count = 1
	}
	if count > MaxCampaignItems {
		return QuoteResponse{}, fmt.Errorf("%w: max %d items per campaign", ErrInvalidInput, MaxCampaignItems)
	}
	s.mu.Lock()
	tier, ok := s.tiers[norm]
	s.mu.Unlock()
	if !ok || !tier.IsActive {
		return QuoteResponse{}, fmt.Errorf("%w: tier unavailable", ErrInvalidInput)
	}
	dur := req.DurationDays
	if dur <= 0 {
		dur = tier.DefaultDurationDays
	}
	if dur > MaxDurationDays {
		dur = MaxDurationDays
	}
	totalKes := tier.UnitAmountKesMinor * int64(count)
	dCur, dSym, unitDispMinor, _, unitDispFmt, fxBps := stars.ConvertKesMinorDisplay(countryISO, tier.UnitAmountKesMinor)
	_, _, totalDispMinor, _, totalDispFmt, _ := stars.ConvertKesMinorDisplay(countryISO, totalKes)
	psCur, psMinor, psFmt, _, _ := stars.ConvertKesMinorForGateway(countryISO, "paystack", totalKes)
	ppCur, ppMinor, ppFmt, _, _ := stars.ConvertKesMinorForGateway(countryISO, "paypal", totalKes)

	return QuoteResponse{
		TierCode:             tier.Code,
		TierLabel:            tier.Label,
		TierVersion:          tier.Version,
		ItemCount:            count,
		DurationDays:         dur,
		UnitKesMinor:         tier.UnitAmountKesMinor,
		TotalKesMinor:        totalKes,
		DisplayCurrency:      dCur,
		DisplaySymbol:        dSym,
		UnitDisplayMinor:     unitDispMinor,
		UnitDisplayFormatted: unitDispFmt,
		TotalDisplayMinor:    totalDispMinor,
		TotalDisplayFmt:      totalDispFmt,
		PaystackCurrency:     psCur,
		PaystackMinor:        psMinor,
		PaystackFormatted:    psFmt,
		PayPalCurrency:       ppCur,
		PayPalMinor:          ppMinor,
		PayPalFormatted:      ppFmt,
		TargetViewsMin:       tier.TargetViewsMin * int64(count),
		TargetViewsMax:       tier.TargetViewsMax * int64(count),
		TargetImpressionsMin: tier.TargetImpressionsMin * int64(count),
		TargetImpressionsMax: tier.TargetImpressionsMax * int64(count),
		TargetEngagementMin:  tier.TargetEngagementMin * int64(count),
		TargetEngagementMax:  tier.TargetEngagementMax * int64(count),
		FxRateBps:            fxBps,
	}, nil
}

// ---------- Campaigns CRUD ----------

func (s *Service) resolveCampaignItems(ownerID string, source ContentSource, req SaveCampaignRequest) ([]CampaignItem, error) {
	items := make([]CampaignItem, 0)
	seen := make(map[string]struct{})
	switch source {
	case SourcePosts:
		for _, raw := range req.PostIDs {
			pid := strings.TrimSpace(raw)
			if pid == "" {
				continue
			}
			key := "post:" + pid
			if _, dup := seen[key]; dup {
				continue
			}
			thumb, title := "", "Post"
			if s.hooks.ResolvePost != nil {
				info, ok := s.hooks.ResolvePost(pid)
				if !ok {
					return nil, fmt.Errorf("%w: post not found", ErrInvalidInput)
				}
				if info.AuthorUserID != "" && info.AuthorUserID != ownerID {
					return nil, fmt.Errorf("%w: you can only promote your own posts", ErrForbidden)
				}
				thumb = info.ThumbnailURL
				if info.Title != "" {
					title = info.Title
				}
			}
			seen[key] = struct{}{}
			items = append(items, CampaignItem{
				ItemKey: key, ItemKind: "post", PostID: pid, ThumbnailURL: thumb, Title: title,
			})
		}
	case SourceSeries:
		s.mu.Lock()
		for _, raw := range req.SeriesIDs {
			sid := strings.TrimSpace(raw)
			if sid == "" {
				continue
			}
			ser, ok := s.series[sid]
			if !ok {
				s.mu.Unlock()
				return nil, fmt.Errorf("%w: series not found", ErrInvalidInput)
			}
			if ser.CreatorID != ownerID {
				s.mu.Unlock()
				return nil, fmt.Errorf("%w: you can only promote your own series", ErrForbidden)
			}
			key := "series:" + sid
			if _, dup := seen[key]; dup {
				continue
			}
			seen[key] = struct{}{}
			items = append(items, CampaignItem{
				ItemKey: key, ItemKind: "series", SeriesID: sid, ThumbnailURL: ser.CoverURL, Title: ser.Title,
			})
		}
		s.mu.Unlock()
	case SourcePasteLink:
		for _, raw := range req.ExternalURLs {
			safeURL, err := validateSafeHTTPSURL(raw, nil)
			if err != nil {
				return nil, err
			}
			key := "url:" + safeURL
			if _, dup := seen[key]; dup {
				continue
			}
			seen[key] = struct{}{}
			items = append(items, CampaignItem{
				ItemKey: key, ItemKind: "external_url", ExternalURL: safeURL, Title: safeURL,
			})
		}
	default:
		return nil, fmt.Errorf("%w: invalid content source", ErrInvalidInput)
	}
	if len(items) == 0 {
		return nil, fmt.Errorf("%w: select at least one content item", ErrInvalidInput)
	}
	if len(items) > MaxCampaignItems {
		return nil, fmt.Errorf("%w: maximum %d items per campaign", ErrInvalidInput, MaxCampaignItems)
	}
	return items, nil
}

func (s *Service) CreateCampaign(ownerID, countryISO string, req SaveCampaignRequest) (Campaign, error) {
	if !IsValidGoalType(req.GoalType) {
		return Campaign{}, fmt.Errorf("%w: invalid campaign goal", ErrInvalidInput)
	}
	goal := GoalType(req.GoalType)
	source := ContentSource(strings.ToLower(strings.TrimSpace(req.ContentSource)))
	if goal == GoalSeriesFollowers && source != SourceSeries {
		source = SourceSeries
	}
	cfg, err := sanitizeGoalConfig(goal, req.GoalConfig)
	if err != nil {
		return Campaign{}, err
	}
	if goal == GoalSeriesFollowers {
		s.mu.Lock()
		ser, ok := s.series[cfg.TargetSeriesID]
		s.mu.Unlock()
		if !ok || ser.CreatorID != ownerID {
			return Campaign{}, fmt.Errorf("%w: valid owned series required", ErrInvalidInput)
		}
	}
	items, err := s.resolveCampaignItems(ownerID, source, req)
	if err != nil {
		return Campaign{}, err
	}
	quote, err := s.BuildQuote(countryISO, QuoteRequest{
		GoalType:     string(goal),
		TierCode:     req.TierCode,
		ItemCount:    len(items),
		DurationDays: req.DurationDays,
	})
	if err != nil {
		return Campaign{}, err
	}
	now := s.nowMs()
	c := Campaign{
		CampaignID:           genID("cmp"),
		OwnerUserID:          ownerID,
		GoalType:             goal,
		ContentSource:        source,
		Status:               StatusDraft,
		TierCode:             quote.TierCode,
		TierVersionSnapshot:  quote.TierVersion,
		UnitKesMinorSnapshot: quote.UnitKesMinor,
		ItemCount:            len(items),
		TotalKesMinorSnap:    quote.TotalKesMinor,
		DisplayCurrency:      quote.DisplayCurrency,
		DisplayMinorSnapshot: quote.TotalDisplayMinor,
		DisplayFormatted:     quote.TotalDisplayFmt,
		TargetViewsMin:       quote.TargetViewsMin,
		TargetViewsMax:       quote.TargetViewsMax,
		TargetImpressionsMin: quote.TargetImpressionsMin,
		TargetImpressionsMax: quote.TargetImpressionsMax,
		TargetEngagementMin:  quote.TargetEngagementMin,
		TargetEngagementMax:  quote.TargetEngagementMax,
		DurationDays:         quote.DurationDays,
		TargetRegion:         security.SanitizeText(req.TargetRegion, 48, false),
		GoalConfig:           cfg,
		Items:                items,
		CreatedAtMs:          now,
		UpdatedAtMs:          now,
	}
	s.mu.Lock()
	s.campaigns[c.CampaignID] = c
	s.mu.Unlock()
	return c, nil
}

func (s *Service) UpdateCampaignDraft(ownerID, campaignID, countryISO string, req SaveCampaignRequest) (Campaign, error) {
	s.mu.Lock()
	existing, ok := s.campaigns[campaignID]
	s.mu.Unlock()
	if !ok {
		return Campaign{}, ErrNotFound
	}
	if existing.OwnerUserID != ownerID {
		return Campaign{}, ErrForbidden
	}
	if existing.Status != StatusDraft && existing.Status != StatusRejected && existing.Status != StatusAwaitingPayment {
		return Campaign{}, ErrInvalidStatus
	}
	if !IsValidGoalType(req.GoalType) {
		return Campaign{}, fmt.Errorf("%w: invalid campaign goal", ErrInvalidInput)
	}
	goal := GoalType(req.GoalType)
	source := ContentSource(strings.ToLower(strings.TrimSpace(req.ContentSource)))
	cfg, err := sanitizeGoalConfig(goal, req.GoalConfig)
	if err != nil {
		return Campaign{}, err
	}
	items, err := s.resolveCampaignItems(ownerID, source, req)
	if err != nil {
		return Campaign{}, err
	}
	quote, err := s.BuildQuote(countryISO, QuoteRequest{
		GoalType:     string(goal),
		TierCode:     req.TierCode,
		ItemCount:    len(items),
		DurationDays: req.DurationDays,
	})
	if err != nil {
		return Campaign{}, err
	}
	existing.GoalType = goal
	existing.ContentSource = source
	existing.TierCode = quote.TierCode
	existing.TierVersionSnapshot = quote.TierVersion
	existing.UnitKesMinorSnapshot = quote.UnitKesMinor
	existing.ItemCount = len(items)
	existing.TotalKesMinorSnap = quote.TotalKesMinor
	existing.DisplayCurrency = quote.DisplayCurrency
	existing.DisplayMinorSnapshot = quote.TotalDisplayMinor
	existing.DisplayFormatted = quote.TotalDisplayFmt
	existing.TargetViewsMin = quote.TargetViewsMin
	existing.TargetViewsMax = quote.TargetViewsMax
	existing.TargetImpressionsMin = quote.TargetImpressionsMin
	existing.TargetImpressionsMax = quote.TargetImpressionsMax
	existing.TargetEngagementMin = quote.TargetEngagementMin
	existing.TargetEngagementMax = quote.TargetEngagementMax
	existing.DurationDays = quote.DurationDays
	existing.TargetRegion = security.SanitizeText(req.TargetRegion, 48, false)
	existing.GoalConfig = cfg
	existing.Items = items
	existing.RejectionReason = ""
	if existing.Status == StatusRejected {
		existing.Status = StatusDraft
	}
	existing.UpdatedAtMs = s.nowMs()

	s.mu.Lock()
	s.campaigns[existing.CampaignID] = existing
	s.mu.Unlock()
	return existing, nil
}

func (s *Service) ListOwnerCampaigns(ownerID, statusFilter, countryISO string) []Campaign {
	now := s.nowMs()
	filter := strings.ToLower(strings.TrimSpace(statusFilter))
	s.mu.Lock()
	defer s.mu.Unlock()
	out := make([]Campaign, 0)
	for id, c := range s.campaigns {
		if c.OwnerUserID != ownerID {
			continue
		}
		if c.Status == StatusApproved && c.ExpiresAtMs > 0 && now >= c.ExpiresAtMs {
			c.Status = StatusExpired
			c.UpdatedAtMs = now
			s.campaigns[id] = c
		}
		if filter != "" && filter != "all" && string(c.Status) != filter {
			continue
		}
		_, _, _, _, dispFmt, _ := stars.ConvertKesMinorDisplay(countryISO, c.TotalKesMinorSnap)
		c.DisplayFormatted = dispFmt
		out = append(out, c)
	}
	sort.Slice(out, func(i, j int) bool { return out[i].UpdatedAtMs > out[j].UpdatedAtMs })
	return out
}

func (s *Service) GetOwnerCampaign(ownerID, campaignID, countryISO string) (Campaign, error) {
	now := s.nowMs()
	s.mu.Lock()
	defer s.mu.Unlock()
	c, ok := s.campaigns[campaignID]
	if !ok {
		return Campaign{}, ErrNotFound
	}
	if c.OwnerUserID != ownerID {
		return Campaign{}, ErrForbidden
	}
	if c.Status == StatusApproved && c.ExpiresAtMs > 0 && now >= c.ExpiresAtMs {
		c.Status = StatusExpired
		c.UpdatedAtMs = now
		s.campaigns[campaignID] = c
	}
	_, _, _, _, dispFmt, _ := stars.ConvertKesMinorDisplay(countryISO, c.TotalKesMinorSnap)
	c.DisplayFormatted = dispFmt
	return c, nil
}

// ---------- Checkout & Webhook-Only Settlement ----------

func (s *Service) CreateCheckoutIntent(ownerID, campaignID, countryISO, intentKind string, req CheckoutRequest) (PaymentIntent, error) {
	provider := strings.ToLower(strings.TrimSpace(req.Provider))
	if provider != "paystack" && provider != "paypal" {
		return PaymentIntent{}, ErrUnsupportedProvider
	}
	idemp := strings.TrimSpace(req.IdempotencyKey)
	if idemp == "" || len(idemp) > 128 {
		return PaymentIntent{}, fmt.Errorf("%w: idempotency key is required", ErrInvalidInput)
	}

	s.mu.Lock()
	if existingID, ok := s.intentByKey[ownerID+"|"+idemp]; ok {
		existing := s.intents[existingID]
		s.mu.Unlock()
		return existing, nil
	}
	c, ok := s.campaigns[campaignID]
	s.mu.Unlock()
	if !ok {
		return PaymentIntent{}, ErrNotFound
	}
	if c.OwnerUserID != ownerID {
		return PaymentIntent{}, ErrForbidden
	}
	if intentKind == "initial" && c.Status != StatusDraft && c.Status != StatusAwaitingPayment && c.Status != StatusRejected {
		return PaymentIntent{}, ErrInvalidStatus
	}
	if intentKind == "renew" && c.Status != StatusApproved && c.Status != StatusExpired && c.Status != StatusPaused {
		return PaymentIntent{}, ErrInvalidStatus
	}

	tierCode := strings.ToUpper(strings.TrimSpace(req.TierCode))
	if tierCode == "" {
		tierCode = c.TierCode
	}
	dur := req.DurationDays
	if dur <= 0 {
		dur = c.DurationDays
	}
	quote, err := s.BuildQuote(countryISO, QuoteRequest{
		GoalType:     string(c.GoalType),
		TierCode:     tierCode,
		ItemCount:    c.ItemCount,
		DurationDays: dur,
	})
	if err != nil {
		return PaymentIntent{}, err
	}
	if req.ExpectedTierVersion > 0 && req.ExpectedTierVersion != quote.TierVersion {
		return PaymentIntent{}, ErrTierConflict
	}

	settleCur, settleMinor, settleFmt, ppDecimal, fxBps := stars.ConvertKesMinorForGateway(countryISO, provider, quote.TotalKesMinor)
	ref := "cmp_" + strings.TrimPrefix(genID("tx"), "tx_")
	intentID := genID("cint")
	now := s.nowMs()

	var checkoutURL, orderID string
	if s.hooks.Gateways != nil {
		email := ""
		if s.hooks.ResolveEmail != nil {
			email = s.hooks.ResolveEmail(ownerID)
		}
		if provider == "paystack" {
			_, urlStr, gErr := s.hooks.Gateways.InitializePaystack(
				email,
				ref,
				settleMinor,
				settleCur,
				"",
				map[string]any{
					"intent_id":   intentID,
					"campaign_id": c.CampaignID,
					"intent_kind": intentKind,
					"tier_code":   quote.TierCode,
					"item_count":  c.ItemCount,
				},
			)
			if gErr != nil {
				return PaymentIntent{}, fmt.Errorf("%w: %v", ErrGatewayUnavailable, gErr)
			}
			checkoutURL = urlStr
		} else {
			customID := "cmp|" + intentID
			oid, urlStr, gErr := s.hooks.Gateways.CreatePayPalSubscriptionOrder(
				idemp,
				fmt.Sprintf("Telefam Campaign %s (%d items)", quote.TierCode, c.ItemCount),
				settleCur,
				ppDecimal,
				"",
				"",
				customID,
			)
			if gErr != nil {
				return PaymentIntent{}, fmt.Errorf("%w: %v", ErrGatewayUnavailable, gErr)
			}
			orderID = oid
			checkoutURL = urlStr
		}
	}

	if checkoutURL != "" && !strings.HasPrefix(checkoutURL, "https://") {
		checkoutURL = ""
	}

	intent := PaymentIntent{
		IntentID:           intentID,
		CampaignID:         c.CampaignID,
		OwnerUserID:        ownerID,
		IntentKind:         intentKind,
		Reference:          ref,
		IdempotencyKey:     idemp,
		TierCode:           quote.TierCode,
		TierVersion:        quote.TierVersion,
		ItemCount:          c.ItemCount,
		DurationDays:       quote.DurationDays,
		ExpectedKesMinor:   quote.TotalKesMinor,
		DisplayCurrency:    quote.DisplayCurrency,
		DisplayMinor:       quote.TotalDisplayMinor,
		DisplayFormatted:   quote.TotalDisplayFmt,
		SettlementCurrency: settleCur,
		SettlementMinor:    settleMinor,
		SettlementFmt:      settleFmt,
		FxRateBps:          fxBps,
		Provider:           provider,
		ProviderOrderID:    orderID,
		CheckoutURL:        checkoutURL,
		Status:             "pending",
		CreatedAtMs:        now,
		UpdatedAtMs:        now,
		ExpiresAtMs:        now + IntentTTLMs,
	}

	s.mu.Lock()
	s.intents[intentID] = intent
	s.intentByRef[ref] = intentID
	if orderID != "" {
		s.intentByPP[orderID] = intentID
	}
	s.intentByKey[ownerID+"|"+idemp] = intentID
	if intentKind == "initial" {
		c.Status = StatusAwaitingPayment
		c.TierCode = quote.TierCode
		c.TierVersionSnapshot = quote.TierVersion
		c.UnitKesMinorSnapshot = quote.UnitKesMinor
		c.TotalKesMinorSnap = quote.TotalKesMinor
		c.DisplayCurrency = quote.DisplayCurrency
		c.DisplayMinorSnapshot = quote.TotalDisplayMinor
		c.DisplayFormatted = quote.TotalDisplayFmt
		c.TargetViewsMin = quote.TargetViewsMin
		c.TargetViewsMax = quote.TargetViewsMax
		c.TargetImpressionsMin = quote.TargetImpressionsMin
		c.TargetImpressionsMax = quote.TargetImpressionsMax
		c.TargetEngagementMin = quote.TargetEngagementMin
		c.TargetEngagementMax = quote.TargetEngagementMax
		c.DurationDays = quote.DurationDays
		c.UpdatedAtMs = now
		s.campaigns[c.CampaignID] = c
	}
	s.mu.Unlock()
	return intent, nil
}

func (s *Service) GetIntentStatus(ownerID, intentID, countryISO string) (IntentStatusResponse, error) {
	s.mu.Lock()
	intent, ok := s.intents[intentID]
	if !ok {
		s.mu.Unlock()
		return IntentStatusResponse{}, ErrNotFound
	}
	if intent.OwnerUserID != ownerID {
		s.mu.Unlock()
		return IntentStatusResponse{}, ErrForbidden
	}
	c := s.campaigns[intent.CampaignID]
	s.mu.Unlock()
	_, _, _, _, dispFmt, _ := stars.ConvertKesMinorDisplay(countryISO, c.TotalKesMinorSnap)
	c.DisplayFormatted = dispFmt
	return IntentStatusResponse{Intent: intent, Campaign: c}, nil
}

func (s *Service) OwnsPaystackReference(ref string) bool {
	ref = strings.TrimSpace(ref)
	if strings.HasPrefix(ref, "cmp_") {
		return true
	}
	s.mu.Lock()
	_, ok := s.intentByRef[ref]
	s.mu.Unlock()
	return ok
}

func (s *Service) OwnsPayPalOrder(orderID string) bool {
	orderID = strings.TrimSpace(orderID)
	if orderID == "" {
		return false
	}
	s.mu.Lock()
	_, ok := s.intentByPP[orderID]
	s.mu.Unlock()
	return ok
}

func (s *Service) HandlePaystackWebhook(rawBody []byte, sigHeader string) error {
	if s.hooks.Gateways == nil || !s.hooks.Gateways.VerifyPaystackSignature(rawBody, sigHeader) {
		return ErrInvalidSignature
	}
	var payload struct {
		Event string `json:"event"`
		Data  struct {
			ID        int64  `json:"id"`
			Status    string `json:"status"`
			Reference string `json:"reference"`
			Amount    int64  `json:"amount"`
			Currency  string `json:"currency"`
		} `json:"data"`
	}
	if err := json.Unmarshal(rawBody, &payload); err != nil {
		return ErrInvalidInput
	}
	if payload.Event != "charge.success" || !strings.EqualFold(payload.Data.Status, "success") {
		return nil
	}
	eventID := fmt.Sprintf("ps_%d_%s", payload.Data.ID, payload.Data.Reference)
	return s.settleVerifiedIntent("paystack", eventID, payload.Data.Reference, "", payload.Data.Amount, payload.Data.Currency)
}

func (s *Service) HandlePayPalWebhook(headers http.Header, rawBody []byte) error {
	if s.hooks.Gateways == nil {
		return ErrInvalidSignature
	}
	ok, err := s.hooks.Gateways.VerifyPayPalWebhookSignature(headers, rawBody)
	if err != nil || !ok {
		return ErrInvalidSignature
	}
	var payload struct {
		ID        string `json:"id"`
		EventType string `json:"event_type"`
		Resource  struct {
			ID       string `json:"id"`
			Status   string `json:"status"`
			CustomID string `json:"custom_id"`
			Amount   struct {
				Value        string `json:"value"`
				CurrencyCode string `json:"currency_code"`
			} `json:"amount"`
			Supplementary struct {
				RelatedIDs struct {
					OrderID string `json:"order_id"`
				} `json:"related_ids"`
			} `json:"supplementary_data"`
		} `json:"resource"`
	}
	if err := json.Unmarshal(rawBody, &payload); err != nil {
		return ErrInvalidInput
	}
	if payload.EventType != "PAYMENT.CAPTURE.COMPLETED" && payload.EventType != "CHECKOUT.ORDER.APPROVED" {
		return nil
	}
	orderID := strings.TrimSpace(payload.Resource.Supplementary.RelatedIDs.OrderID)
	if orderID == "" && payload.EventType == "CHECKOUT.ORDER.APPROVED" {
		orderID = strings.TrimSpace(payload.Resource.ID)
	}
	paidMinor := stars.ParseGatewayAmountToMinor(payload.Resource.Amount.Value, payload.Resource.Amount.CurrencyCode)
	return s.settleVerifiedIntent("paypal", "pp_"+payload.ID, "", orderID, paidMinor, payload.Resource.Amount.CurrencyCode)
}

func (s *Service) settleVerifiedIntent(provider, eventID, ref, orderID string, paidMinor int64, paidCurrency string) error {
	hash := sha256.Sum256([]byte(eventID + "|" + ref + "|" + orderID))
	_ = hash

	s.mu.Lock()
	defer s.mu.Unlock()
	if _, seen := s.webhooks[eventID]; seen {
		return nil
	}
	var intentID string
	var ok bool
	if ref != "" {
		intentID, ok = s.intentByRef[ref]
	}
	if !ok && orderID != "" {
		intentID, ok = s.intentByPP[orderID]
	}
	if !ok {
		return ErrNotFound
	}
	intent := s.intents[intentID]
	if intent.Status == "completed" {
		s.webhooks[eventID] = struct{}{}
		return nil
	}
	if !strings.EqualFold(paidCurrency, intent.SettlementCurrency) || paidMinor < intent.SettlementMinor {
		intent.Status = "failed"
		intent.UpdatedAtMs = s.nowMs()
		s.intents[intentID] = intent
		return ErrAmountMismatch
	}
	now := s.nowMs()
	intent.Status = "completed"
	intent.UpdatedAtMs = now
	s.intents[intentID] = intent
	s.webhooks[eventID] = struct{}{}

	c := s.campaigns[intent.CampaignID]
	if intent.IntentKind == "renew" {
		// Extend from max(now, current expires_at) if already approved; otherwise submit for review.
		baseMs := now
		if c.ExpiresAtMs > baseMs {
			baseMs = c.ExpiresAtMs
		}
		c.ExpiresAtMs = baseMs + int64(intent.DurationDays)*24*60*60*1000
		c.Status = StatusApproved
		if c.ApprovedAtMs == 0 {
			c.ApprovedAtMs = now
		}
		c.RenewalCount++
	} else {
		// Initial paid campaign enters Under Review; expiry timer starts ONLY upon approval.
		c.Status = StatusUnderReview
		c.SubmittedForReviewMs = now
		c.RejectionReason = ""
	}
	c.UpdatedAtMs = now
	s.campaigns[c.CampaignID] = c

	if s.hooks.NotifyUser != nil {
		title := "Campaign under review"
		body := "Payment verified. Your campaign is now under review."
		if intent.IntentKind == "renew" {
			title = "Campaign renewed"
			body = "Your campaign has been extended."
		}
		go s.hooks.NotifyUser(c.OwnerUserID, title, body, c.CampaignID)
	}
	return nil
}

// ---------- Admin Review ----------

func (s *Service) AdminListPendingReviews() []Campaign {
	s.mu.Lock()
	defer s.mu.Unlock()
	out := make([]Campaign, 0)
	for _, c := range s.campaigns {
		if c.Status == StatusUnderReview {
			out = append(out, c)
		}
	}
	sort.Slice(out, func(i, j int) bool { return out[i].SubmittedForReviewMs < out[j].SubmittedForReviewMs })
	return out
}

func (s *Service) AdminApplyVerdict(adminID, campaignID string, req AdminVerdictRequest) (Campaign, error) {
	verdict := strings.ToLower(strings.TrimSpace(req.Verdict))
	if verdict != "approved" && verdict != "rejected" && verdict != "paused" {
		return Campaign{}, fmt.Errorf("%w: verdict must be approved, rejected, or paused", ErrInvalidInput)
	}
	reason := security.SanitizeText(req.Reason, 240, false)
	now := s.nowMs()

	s.mu.Lock()
	defer s.mu.Unlock()
	c, ok := s.campaigns[campaignID]
	if !ok {
		return Campaign{}, ErrNotFound
	}
	switch verdict {
	case "approved":
		c.Status = StatusApproved
		c.ApprovedAtMs = now
		c.ExpiresAtMs = now + int64(c.DurationDays)*24*60*60*1000
		c.RejectionReason = ""
	case "rejected":
		if reason == "" {
			reason = "Campaign did not meet Telefam promotion guidelines."
		}
		c.Status = StatusRejected
		c.RejectionReason = reason
	case "paused":
		c.Status = StatusPaused
	}
	c.UpdatedAtMs = now
	s.campaigns[campaignID] = c
	s.reviewLogs = append(s.reviewLogs, ReviewLog{
		ReviewID:    genID("rev"),
		CampaignID:  campaignID,
		AdminID:     adminID,
		Verdict:     verdict,
		Reason:      reason,
		CreatedAtMs: now,
	})
	if s.hooks.NotifyUser != nil {
		title := "Campaign " + verdict
		body := "Your campaign status changed to " + verdict + "."
		if verdict == "approved" {
			body = "Your campaign is live and running."
		} else if verdict == "rejected" {
			body = reason
		}
		go s.hooks.NotifyUser(c.OwnerUserID, title, body, c.CampaignID)
	}
	return c, nil
}

// ---------- Analytics ----------

func (s *Service) GetCampaignAnalytics(ownerID, campaignID, rangeKey, countryISO string) (CampaignAnalyticsResponse, error) {
	c, err := s.GetOwnerCampaign(ownerID, campaignID, countryISO)
	if err != nil {
		return CampaignAnalyticsResponse{}, err
	}
	days := 7
	normRange := strings.ToLower(strings.TrimSpace(rangeKey))
	switch normRange {
	case "24h":
		days = 1
	case "all":
		days = 30
	default:
		normRange = "7d"
	}

	s.mu.Lock()
	byDay := s.metrics[campaignID]
	s.mu.Unlock()

	now := s.nowFn()
	series := make([]MetricPoint, 0, days)
	var totImp, totViews, totReach, totLikes, totComments, totFollows, totLink, totStore, totLeads, totWA, totCall int64

	for i := days - 1; i >= 0; i-- {
		dayKey := now.AddDate(0, 0, -i).Format("2006-01-02")
		pt := MetricPoint{DayKey: dayKey}
		if byDay != nil {
			if m, ok := byDay[dayKey]; ok {
				pt = m
			}
		}
		series = append(series, pt)
		totImp += pt.Impressions
		totViews += pt.Views
		totReach += pt.Reach
		totLikes += pt.Likes
		totComments += pt.Comments
		totFollows += pt.Follows
		totLink += pt.Clicks
		totLeads += pt.Leads
	}
	totEng := totLikes + totComments
	pct := func(val, target int64) float64 {
		if target <= 0 {
			return 0
		}
		p := (float64(val) / float64(target)) * 100.0
		if p > 100 {
			p = 100
		}
		return math.Round(p*10) / 10
	}
	remSec := int64(0)
	if c.Status == StatusApproved && c.ExpiresAtMs > s.nowMs() {
		remSec = (c.ExpiresAtMs - s.nowMs()) / 1000
	}
	return CampaignAnalyticsResponse{
		Campaign:              c,
		Range:                 normRange,
		TotalImpressions:      totImp,
		TotalViews:            totViews,
		TotalReach:            totReach,
		TotalLikes:            totLikes,
		TotalComments:         totComments,
		TotalEngagement:       totEng,
		TotalFollows:          totFollows,
		TotalLinkClicks:       totLink,
		TotalStoreClicks:      totStore,
		TotalFormSubmissions:  totLeads,
		TotalWhatsAppTaps:     totWA,
		TotalCallTaps:         totCall,
		ViewsProgressPct:      pct(totViews, c.TargetViewsMax),
		ImpressionProgressPct: pct(totImp, c.TargetImpressionsMax),
		EngagementProgressPct: pct(totEng, c.TargetEngagementMax),
		RemainingSeconds:      remSec,
		Series:                series,
	}, nil
}

// ---------- Form / Booking Submissions ----------

func (s *Service) SubmitCampaignForm(submitterID, campaignID string, req CreateSubmissionRequest) (FormSubmission, error) {
	s.mu.Lock()
	c, ok := s.campaigns[campaignID]
	s.mu.Unlock()
	if !ok || c.Status != StatusApproved {
		return FormSubmission{}, ErrNotFound
	}
	if c.GoalType != GoalBookings && c.GoalType != GoalApplicationsForms {
		return FormSubmission{}, ErrInvalidInput
	}
	if c.GoalConfig.ResponseMode != "in_app_form" {
		return FormSubmission{}, ErrInvalidInput
	}
	if c.GoalConfig.RequireConsent && !req.ConsentGiven {
		return FormSubmission{}, fmt.Errorf("%w: privacy consent required", ErrInvalidInput)
	}
	cleanAnswers := make(map[string]string)
	for _, field := range c.GoalConfig.FormFields {
		val := security.SanitizeText(req.Answers[field.Key], 240, false)
		if field.Required && val == "" {
			return FormSubmission{}, fmt.Errorf("%w: %s is required", ErrInvalidInput, field.Label)
		}
		if val != "" {
			cleanAnswers[field.Key] = val
		}
	}
	kind := "application"
	if c.GoalType == GoalBookings {
		kind = "booking"
	}
	sub := FormSubmission{
		SubmissionID:   genID("csubm"),
		CampaignID:     campaignID,
		OwnerUserID:    c.OwnerUserID,
		SubmitterID:    submitterID,
		SubmissionKind: kind,
		Answers:        cleanAnswers,
		ConsentGiven:   req.ConsentGiven,
		CreatedAtMs:    s.nowMs(),
	}
	dayKey := s.nowFn().Format("2006-01-02")
	s.mu.Lock()
	s.submissions[campaignID] = append([]FormSubmission{sub}, s.submissions[campaignID]...)
	if s.metrics[campaignID] == nil {
		s.metrics[campaignID] = make(map[string]MetricPoint)
	}
	pt := s.metrics[campaignID][dayKey]
	pt.DayKey = dayKey
	pt.Leads++
	s.metrics[campaignID][dayKey] = pt
	s.mu.Unlock()
	return sub, nil
}

func (s *Service) ListCampaignSubmissions(ownerID, campaignID string) ([]FormSubmission, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	c, ok := s.campaigns[campaignID]
	if !ok {
		return nil, ErrNotFound
	}
	if c.OwnerUserID != ownerID {
		return nil, ErrForbidden
	}
	src := s.submissions[campaignID]
	out := make([]FormSubmission, len(src))
	copy(out, src)
	return out, nil
}
