package campaigns

import (
	"errors"

	"telefam.company/backend/internal/stars"
)

const (
	MaxCampaignItems = 50
	MinTierKesMinor  = 1000      // KES 10 floor for admin configuration
	MaxTierKesMinor  = 100000000 // KES 1,000,000 ceiling
	MaxDurationDays  = 90
	IntentTTLMs      = 30 * 60 * 1000 // 30 minutes
)

var (
	ErrNotFound            = errors.New("not found")
	ErrForbidden           = errors.New("forbidden")
	ErrInvalidInput        = errors.New("invalid campaign input")
	ErrTierConflict        = errors.New("campaign tier price changed; please review updated quote")
	ErrInvalidStatus       = errors.New("invalid campaign status for this action")
	ErrUnsupportedProvider = errors.New("unsupported payment provider")
	ErrInvalidSignature    = errors.New("invalid webhook signature")
	ErrAmountMismatch      = errors.New("payment amount or currency mismatch")
	ErrGatewayUnavailable  = errors.New("payment gateway unavailable")
)

type GoalType string

const (
	GoalVideoViews        GoalType = "video_views"
	GoalLikesComments     GoalType = "likes_comments"
	GoalFollowers         GoalType = "followers"
	GoalSeriesFollowers   GoalType = "series_followers"
	GoalGetSales          GoalType = "get_sales"
	GoalAppInstalls       GoalType = "app_installs"
	GoalWebsiteTraffic    GoalType = "website_traffic"
	GoalBookings          GoalType = "bookings"
	GoalApplicationsForms GoalType = "applications_forms"
	GoalWhatsAppCall      GoalType = "whatsapp_call"
)

func IsValidGoalType(g string) bool {
	switch GoalType(g) {
	case GoalVideoViews, GoalLikesComments, GoalFollowers, GoalSeriesFollowers,
		GoalGetSales, GoalAppInstalls, GoalWebsiteTraffic, GoalBookings,
		GoalApplicationsForms, GoalWhatsAppCall:
		return true
	default:
		return false
	}
}

type ContentSource string

const (
	SourcePosts     ContentSource = "posts"
	SourceSeries    ContentSource = "series"
	SourcePasteLink ContentSource = "paste_link"
)

type CampaignStatus string

const (
	StatusDraft           CampaignStatus = "draft"
	StatusAwaitingPayment CampaignStatus = "awaiting_payment"
	StatusUnderReview     CampaignStatus = "under_review"
	StatusApproved        CampaignStatus = "approved"
	StatusPaused          CampaignStatus = "paused"
	StatusRejected        CampaignStatus = "rejected"
	StatusExpired         CampaignStatus = "expired"
)

// ---------- Series ----------

type CreatorSeries struct {
	SeriesID      string   `json:"series_id"`
	CreatorID     string   `json:"creator_id"`
	Title         string   `json:"title"`
	Description   string   `json:"description"`
	CoverMediaID  string   `json:"cover_media_id"`
	CoverURL      string   `json:"cover_url"`
	PostIDs       []string `json:"post_ids"`
	EpisodeCount  int      `json:"episode_count"`
	FollowerCount int64    `json:"follower_count"`
	CreatedAtMs   int64    `json:"created_at_ms"`
	UpdatedAtMs   int64    `json:"updated_at_ms"`
}

type CreateSeriesRequest struct {
	Title        string   `json:"title"`
	Description  string   `json:"description,omitempty"`
	CoverMediaID string   `json:"cover_media_id,omitempty"`
	PostIDs      []string `json:"post_ids,omitempty"`
}

type AddSeriesItemsRequest struct {
	PostIDs []string `json:"post_ids"`
}

// ---------- Tiers ----------

type TierConfig struct {
	Code                 string `json:"code"`
	Label                string `json:"label"`
	SortOrder            int    `json:"sort_order"`
	UnitAmountKesMinor   int64  `json:"unit_amount_kes_minor"`
	TargetViewsMin       int64  `json:"target_views_min"`
	TargetViewsMax       int64  `json:"target_views_max"`
	TargetImpressionsMin int64  `json:"target_impressions_min"`
	TargetImpressionsMax int64  `json:"target_impressions_max"`
	TargetEngagementMin  int64  `json:"target_engagement_min"`
	TargetEngagementMax  int64  `json:"target_engagement_max"`
	DefaultDurationDays  int    `json:"default_duration_days"`
	IsActive             bool   `json:"is_active"`
	Version              int64  `json:"version"`
	UpdatedByAdminID     string `json:"updated_by_admin_id"`
	UpdatedAtMs          int64  `json:"updated_at_ms"`
}

type TierView struct {
	Code                 string `json:"code"`
	Label                string `json:"label"`
	SortOrder            int    `json:"sort_order"`
	UnitAmountKesMinor   int64  `json:"unit_amount_kes_minor"`
	DisplayCurrency      string `json:"display_currency"`
	DisplaySymbol        string `json:"display_symbol"`
	DisplayMinor         int64  `json:"display_minor"`
	DisplayFormatted     string `json:"display_formatted"`
	TargetViewsMin       int64  `json:"target_views_min"`
	TargetViewsMax       int64  `json:"target_views_max"`
	TargetImpressionsMin int64  `json:"target_impressions_min"`
	TargetImpressionsMax int64  `json:"target_impressions_max"`
	TargetEngagementMin  int64  `json:"target_engagement_min"`
	TargetEngagementMax  int64  `json:"target_engagement_max"`
	DefaultDurationDays  int    `json:"default_duration_days"`
	IsActive             bool   `json:"is_active"`
	Version              int64  `json:"version"`
}

type AdminUpdateTierRequest struct {
	Label                *string `json:"label,omitempty"`
	UnitAmountKesMinor   *int64  `json:"unit_amount_kes_minor,omitempty"`
	TargetViewsMin       *int64  `json:"target_views_min,omitempty"`
	TargetViewsMax       *int64  `json:"target_views_max,omitempty"`
	TargetImpressionsMin *int64  `json:"target_impressions_min,omitempty"`
	TargetImpressionsMax *int64  `json:"target_impressions_max,omitempty"`
	TargetEngagementMin  *int64  `json:"target_engagement_min,omitempty"`
	TargetEngagementMax  *int64  `json:"target_engagement_max,omitempty"`
	DefaultDurationDays  *int    `json:"default_duration_days,omitempty"`
	IsActive             *bool   `json:"is_active,omitempty"`
	Reason               string  `json:"reason,omitempty"`
}

type TierAuditLog struct {
	AuditID     string     `json:"audit_id"`
	TierCode    string     `json:"tier_code"`
	AdminID     string     `json:"admin_id"`
	OldVersion  int64      `json:"old_version"`
	NewVersion  int64      `json:"new_version"`
	OldSnapshot TierConfig `json:"old_snapshot"`
	NewSnapshot TierConfig `json:"new_snapshot"`
	Reason      string     `json:"reason"`
	CreatedAtMs int64      `json:"created_at_ms"`
}

// ---------- Campaigns & Goal Config ----------

type FormFieldDef struct {
	Key      string   `json:"key"`
	Label    string   `json:"label"`
	Type     string   `json:"type"` // text | email | phone | select
	Required bool     `json:"required"`
	Options  []string `json:"options,omitempty"`
}

type GoalConfig struct {
	// Video Views
	DeliveryPacing string `json:"delivery_pacing,omitempty"` // standard | boost
	SkipIfWatched  bool   `json:"skip_if_watched,omitempty"`
	// Likes & Comments
	EngagementFocus string `json:"engagement_focus,omitempty"` // balanced | likes | comments
	PinnedPrompt    string `json:"pinned_prompt,omitempty"`
	CommentFilter   bool   `json:"comment_filter,omitempty"`
	// Followers
	HighlightLine string `json:"highlight_line,omitempty"`
	// Series Followers
	TargetSeriesID    string `json:"target_series_id,omitempty"`
	StartFromEpisode1 bool   `json:"start_from_episode_1,omitempty"`
	// Get Sales / Website Traffic
	DestinationURL string `json:"destination_url,omitempty"`
	ProductName    string `json:"product_name,omitempty"`
	ProductPrice   string `json:"product_price,omitempty"`
	PromoCode      string `json:"promo_code,omitempty"`
	EnableUTM      bool   `json:"enable_utm,omitempty"`
	// App Installs
	AppName         string `json:"app_name,omitempty"`
	PlayStoreURL    string `json:"play_store_url,omitempty"`
	AppStoreURL     string `json:"app_store_url,omitempty"`
	// Bookings & Applications/Forms
	ResponseMode    string         `json:"response_mode,omitempty"` // external_link | in_app_form
	ServiceTitle    string         `json:"service_title,omitempty"`
	AvailableSlots  string         `json:"available_slots,omitempty"`
	FormHeadline    string         `json:"form_headline,omitempty"`
	FormFields      []FormFieldDef `json:"form_fields,omitempty"`
	RequireConsent  bool           `json:"require_consent,omitempty"`
	// WhatsApp / Call
	ContactMode     string `json:"contact_mode,omitempty"` // whatsapp | call | both
	PhoneE164       string `json:"phone_e164,omitempty"`
	WhatsAppMessage string `json:"whatsapp_message,omitempty"`
	BusinessHours   string `json:"business_hours,omitempty"`
	// Common
	CTALabel        string   `json:"cta_label,omitempty"`
	TargetInterests []string `json:"target_interests,omitempty"`
}

type CampaignItem struct {
	ItemKey      string `json:"item_key"`
	ItemKind     string `json:"item_kind"` // post | series | external_url
	PostID       string `json:"post_id,omitempty"`
	SeriesID     string `json:"series_id,omitempty"`
	ExternalURL  string `json:"external_url,omitempty"`
	ThumbnailURL string `json:"thumbnail_url,omitempty"`
	Title        string `json:"title,omitempty"`
}

type QuoteRequest struct {
	GoalType      string `json:"goal_type"`
	TierCode      string `json:"tier_code"`
	ItemCount     int    `json:"item_count"`
	DurationDays  int    `json:"duration_days,omitempty"`
}

type QuoteResponse struct {
	TierCode             string `json:"tier_code"`
	TierLabel            string `json:"tier_label"`
	TierVersion          int64  `json:"tier_version"`
	ItemCount            int    `json:"item_count"`
	DurationDays         int    `json:"duration_days"`
	UnitKesMinor         int64  `json:"unit_kes_minor"`
	TotalKesMinor        int64  `json:"total_kes_minor"`
	DisplayCurrency      string `json:"display_currency"`
	DisplaySymbol        string `json:"display_symbol"`
	UnitDisplayMinor     int64  `json:"unit_display_minor"`
	UnitDisplayFormatted string `json:"unit_display_formatted"`
	TotalDisplayMinor    int64  `json:"total_display_minor"`
	TotalDisplayFmt      string `json:"total_display_formatted"`
	PaystackCurrency     string `json:"paystack_currency"`
	PaystackMinor        int64  `json:"paystack_minor"`
	PaystackFormatted    string `json:"paystack_formatted"`
	PayPalCurrency       string `json:"paypal_currency"`
	PayPalMinor          int64  `json:"paypal_minor"`
	PayPalFormatted      string `json:"paypal_formatted"`
	TargetViewsMin       int64  `json:"target_views_min"`
	TargetViewsMax       int64  `json:"target_views_max"`
	TargetImpressionsMin int64  `json:"target_impressions_min"`
	TargetImpressionsMax int64  `json:"target_impressions_max"`
	TargetEngagementMin  int64  `json:"target_engagement_min"`
	TargetEngagementMax  int64  `json:"target_engagement_max"`
	FxRateBps            int64  `json:"fx_rate_bps"`
}

type Campaign struct {
	CampaignID           string         `json:"campaign_id"`
	OwnerUserID          string         `json:"owner_user_id"`
	GoalType             GoalType       `json:"goal_type"`
	ContentSource        ContentSource  `json:"content_source"`
	Status               CampaignStatus `json:"status"`
	TierCode             string         `json:"tier_code"`
	TierVersionSnapshot  int64          `json:"tier_version_snapshot"`
	UnitKesMinorSnapshot int64          `json:"unit_kes_minor_snapshot"`
	ItemCount            int            `json:"item_count"`
	TotalKesMinorSnap    int64          `json:"total_kes_minor_snapshot"`
	DisplayCurrency      string         `json:"display_currency"`
	DisplayMinorSnapshot int64          `json:"display_minor_snapshot"`
	DisplayFormatted     string         `json:"display_formatted"`
	TargetViewsMin       int64          `json:"target_views_min"`
	TargetViewsMax       int64          `json:"target_views_max"`
	TargetImpressionsMin int64          `json:"target_impressions_min"`
	TargetImpressionsMax int64          `json:"target_impressions_max"`
	TargetEngagementMin  int64          `json:"target_engagement_min"`
	TargetEngagementMax  int64          `json:"target_engagement_max"`
	DurationDays         int            `json:"duration_days"`
	TargetRegion         string         `json:"target_region"`
	GoalConfig           GoalConfig     `json:"goal_config"`
	Items                []CampaignItem `json:"items"`
	RejectionReason      string         `json:"rejection_reason,omitempty"`
	SubmittedForReviewMs int64          `json:"submitted_for_review_at_ms"`
	ApprovedAtMs         int64          `json:"approved_at_ms"`
	ExpiresAtMs          int64          `json:"expires_at_ms"`
	RenewalCount         int            `json:"renewal_count"`
	CreatedAtMs          int64          `json:"created_at_ms"`
	UpdatedAtMs          int64          `json:"updated_at_ms"`
}

type SaveCampaignRequest struct {
	GoalType      string     `json:"goal_type"`
	ContentSource string     `json:"content_source"`
	TierCode      string     `json:"tier_code"`
	PostIDs       []string   `json:"post_ids,omitempty"`
	SeriesIDs     []string   `json:"series_ids,omitempty"`
	ExternalURLs  []string   `json:"external_urls,omitempty"`
	DurationDays  int        `json:"duration_days,omitempty"`
	TargetRegion  string     `json:"target_region,omitempty"`
	GoalConfig    GoalConfig `json:"goal_config"`
}

type CheckoutRequest struct {
	Provider            string `json:"provider"` // paystack | paypal
	IdempotencyKey      string `json:"idempotency_key"`
	ExpectedTierVersion int64  `json:"expected_tier_version,omitempty"`
	TierCode            string `json:"tier_code,omitempty"`
	DurationDays        int    `json:"duration_days,omitempty"`
}

type PaymentIntent struct {
	IntentID           string `json:"intent_id"`
	CampaignID         string `json:"campaign_id"`
	OwnerUserID        string `json:"owner_user_id"`
	IntentKind         string `json:"intent_kind"` // initial | renew
	Reference          string `json:"reference"`
	IdempotencyKey     string `json:"idempotency_key"`
	TierCode           string `json:"tier_code"`
	TierVersion        int64  `json:"tier_version"`
	ItemCount          int    `json:"item_count"`
	DurationDays       int    `json:"duration_days"`
	ExpectedKesMinor   int64  `json:"expected_kes_minor"`
	DisplayCurrency    string `json:"display_currency"`
	DisplayMinor       int64  `json:"display_minor"`
	DisplayFormatted   string `json:"display_formatted"`
	SettlementCurrency string `json:"settlement_currency"`
	SettlementMinor    int64  `json:"settlement_minor"`
	SettlementFmt      string `json:"settlement_formatted"`
	FxRateBps          int64  `json:"fx_rate_bps"`
	Provider           string `json:"provider"`
	ProviderOrderID    string `json:"provider_order_id,omitempty"`
	CheckoutURL        string `json:"checkout_url"`
	Status             string `json:"status"` // pending | completed | failed | expired
	CreatedAtMs        int64  `json:"created_at_ms"`
	UpdatedAtMs        int64  `json:"updated_at_ms"`
	ExpiresAtMs        int64  `json:"expires_at_ms"`
}

type IntentStatusResponse struct {
	Intent   PaymentIntent `json:"intent"`
	Campaign Campaign      `json:"campaign"`
}

type MetricPoint struct {
	DayKey      string `json:"day_key"`
	Impressions int64  `json:"impressions"`
	Views       int64  `json:"views"`
	Reach       int64  `json:"reach"`
	Likes       int64  `json:"likes"`
	Comments    int64  `json:"comments"`
	Follows     int64  `json:"follows"`
	Clicks      int64  `json:"clicks"`
	Leads       int64  `json:"leads"`
}

type CampaignAnalyticsResponse struct {
	Campaign              Campaign      `json:"campaign"`
	Range                 string        `json:"range"` // 24h | 7d | all
	TotalImpressions      int64         `json:"total_impressions"`
	TotalViews            int64         `json:"total_views"`
	TotalReach            int64         `json:"total_reach"`
	TotalLikes            int64         `json:"total_likes"`
	TotalComments         int64         `json:"total_comments"`
	TotalEngagement       int64         `json:"total_engagement"`
	TotalFollows          int64         `json:"total_follows"`
	TotalLinkClicks       int64         `json:"total_link_clicks"`
	TotalStoreClicks      int64         `json:"total_store_clicks"`
	TotalFormSubmissions  int64         `json:"total_form_submissions"`
	TotalWhatsAppTaps     int64         `json:"total_whatsapp_taps"`
	TotalCallTaps         int64         `json:"total_call_taps"`
	ViewsProgressPct      float64       `json:"views_progress_pct"`
	ImpressionProgressPct float64       `json:"impressions_progress_pct"`
	EngagementProgressPct float64       `json:"engagement_progress_pct"`
	RemainingSeconds      int64         `json:"remaining_seconds"`
	Series                []MetricPoint `json:"series"`
}

type FormSubmission struct {
	SubmissionID   string            `json:"submission_id"`
	CampaignID     string            `json:"campaign_id"`
	OwnerUserID    string            `json:"owner_user_id"`
	SubmitterID    string            `json:"submitter_id,omitempty"`
	SubmissionKind string            `json:"submission_kind"` // booking | application
	Answers        map[string]string `json:"answers"`
	ConsentGiven   bool              `json:"consent_given"`
	CreatedAtMs    int64             `json:"created_at_ms"`
}

type CreateSubmissionRequest struct {
	Answers      map[string]string `json:"answers"`
	ConsentGiven bool              `json:"consent_given"`
}

type AdminVerdictRequest struct {
	Verdict string `json:"verdict"` // approved | rejected | paused
	Reason  string `json:"reason,omitempty"`
}

type ReviewLog struct {
	ReviewID    string `json:"review_id"`
	CampaignID  string `json:"campaign_id"`
	AdminID     string `json:"admin_id"`
	Verdict     string `json:"verdict"`
	Reason      string `json:"reason"`
	CreatedAtMs int64  `json:"created_at_ms"`
}

type PostInfo struct {
	PostID       string
	AuthorUserID string
	Title        string
	ThumbnailURL string
	IsVideo      bool
}

type HostHooks struct {
	ResolvePost  func(postID string) (PostInfo, bool)
	ResolveEmail func(userID string) string
	AuditRecord  func(userID, event, deviceFP, ipFP string, meta map[string]string)
	NotifyUser   func(userID, title, body, refID string)
	PublicBase   string
	Gateways     *stars.PaymentGateways
}
