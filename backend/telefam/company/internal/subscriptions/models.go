package subscriptions

import "errors"

const (
	DefaultMonthlyKesMinor int64 = 9900    // KES 99 / month
	DefaultAnnualKesMinor  int64 = 99900   // KES 999 / year
	MinPriceKesMinor       int64 = 5000    // KES 50
	MaxPriceKesMinor       int64 = 5000000 // KES 50,000
	MonthlyDurationMs      int64 = 30 * 24 * 3600 * 1000
	AnnualDurationMs       int64 = 365 * 24 * 3600 * 1000
	IntentTTLMs            int64 = 30 * 60 * 1000
)

var (
	ErrBadRequest          = errors.New("invalid subscription request")
	ErrForbidden           = errors.New("subscription action not permitted")
	ErrNotFound            = errors.New("subscription resource not found")
	ErrIdempotencyConflict = errors.New("idempotency key conflict")
	ErrInvalidAmount       = errors.New("subscription price must be between KES 50 and KES 50,000")
	ErrInvalidSignature    = errors.New("invalid webhook signature")
	ErrAmountMismatch      = errors.New("payment amount or currency mismatch")
	ErrGatewayUnconfigured = errors.New("payment gateway credentials not configured")
	ErrGatewayRejected     = errors.New("payment gateway rejected request")
	ErrSelfSubscribe       = errors.New("cannot subscribe to your own account")
)

type UserView struct {
	UserID     string `json:"user_id"`
	Email      string `json:"-"`
	FullName   string `json:"full_name"`
	Username   string `json:"username"`
	Bio        string `json:"bio"`
	AvatarURL  string `json:"avatar_url"`
	CountryISO string `json:"country_iso"`
	IsVerified bool   `json:"is_verified"`
}

type PlanPriceDTO struct {
	Cycle                string `json:"cycle"`
	BaseKesMinor         int64  `json:"base_kes_minor"`
	DisplayCurrency      string `json:"display_currency"`
	CurrencySymbol       string `json:"currency_symbol"`
	DisplayMinor         int64  `json:"display_minor"`
	DisplayDecimals      int    `json:"display_decimals"`
	DisplayFormatted     string `json:"display_formatted"`
	PaystackCurrency     string `json:"paystack_currency"`
	PaystackMinor        int64  `json:"paystack_minor"`
	PaystackFormatted    string `json:"paystack_formatted"`
	PayPalCurrency       string `json:"paypal_currency"`
	PayPalMinor          int64  `json:"paypal_minor"`
	PayPalFormatted      string `json:"paypal_formatted"`
	SavingsPercent       int    `json:"savings_percent"`
	IsPopular            bool   `json:"is_popular"`
	IsDefaultPricing     bool   `json:"is_default_pricing"`
}

type CreatorGoalDTO struct {
	CreatorID             string `json:"creator_id"`
	MonthlyAmountKesMinor int64  `json:"monthly_amount_kes_minor"`
	AnnualAmountKesMinor  int64  `json:"annual_amount_kes_minor"`
	SubscriberGoal        int64  `json:"subscriber_goal"`
	IsCustomGoal          bool   `json:"is_custom_goal"`
	IsActive              bool   `json:"is_active"`
	UpdatedAtMs           int64  `json:"updated_at_ms"`
}

type ActiveSubscriptionDTO struct {
	SubscriptionID   string `json:"subscription_id"`
	CreatorID        string `json:"creator_id"`
	CreatorName      string `json:"creator_name"`
	CreatorUsername  string `json:"creator_username"`
	CreatorAvatarURL string `json:"creator_avatar_url"`
	CreatorVerified  bool   `json:"creator_verified"`
	SubscriberID     string `json:"subscriber_id"`
	PlanCycle        string `json:"plan_cycle"`
	Status           string `json:"status"`
	PriceKesMinor    int64  `json:"price_kes_minor"`
	DisplayCurrency  string `json:"display_currency"`
	DisplayFormatted string `json:"display_formatted"`
	PaidCurrency     string `json:"paid_currency"`
	PaidMinor        int64  `json:"paid_minor"`
	StartedAtMs      int64  `json:"started_at_ms"`
	ExpiresAtMs      int64  `json:"expires_at_ms"`
	AutoRenew        bool   `json:"auto_renew"`
}

type SubscriberRowDTO struct {
	SubscriptionID string `json:"subscription_id"`
	SubscriberID   string `json:"subscriber_id"`
	FullName       string `json:"full_name"`
	Username       string `json:"username"`
	AvatarURL      string `json:"avatar_url"`
	IsVerified     bool   `json:"is_verified"`
	PlanCycle      string `json:"plan_cycle"`
	Status         string `json:"status"`
	PaidFormatted  string `json:"paid_formatted"`
	StartedAtMs    int64  `json:"started_at_ms"`
	ExpiresAtMs    int64  `json:"expires_at_ms"`
	AutoRenew      bool   `json:"auto_renew"`
}

type OwnerHubResponse struct {
	Goal                  CreatorGoalDTO `json:"goal"`
	MonthlyPlan           PlanPriceDTO   `json:"monthly_plan"`
	AnnualPlan            PlanPriceDTO   `json:"annual_plan"`
	SubscribersCount      int64          `json:"subscribers_count"`
	StarsEarned           int64          `json:"stars_earned"`
	TotalEarningsKesMinor int64          `json:"total_earnings_kes_minor"`
	TotalEarningsCurrency string         `json:"total_earnings_currency"`
	TotalEarningsFormatted string        `json:"total_earnings_formatted"`
	GoalProgressPercent   int            `json:"goal_progress_percent"`
	ViewerCountryISO      string         `json:"viewer_country_iso"`
	MySubscriptionsCount  int64          `json:"my_subscriptions_count"`
}

type UpdateGoalRequest struct {
	MonthlyAmountKesMinor int64 `json:"monthly_amount_kes_minor"`
	AnnualAmountKesMinor  int64 `json:"annual_amount_kes_minor"`
	SubscriberGoal        int64 `json:"subscriber_goal"`
}

type SubscribersPageResponse struct {
	Items      []SubscriberRowDTO `json:"items"`
	NextCursor string             `json:"next_cursor"`
	TotalCount int64              `json:"total_count"`
}

type AnalyticsPointDTO struct {
	DayUTC           string `json:"day_utc"`
	Label            string `json:"label"`
	EarningsKesMinor int64  `json:"earnings_kes_minor"`
	EarningsMinor    int64  `json:"earnings_minor"`
	EarningsFormatted string `json:"earnings_formatted"`
	NewSubscribers   int64  `json:"new_subscribers"`
}

type AnalyticsResponse struct {
	Range                  string              `json:"range"`
	DisplayCurrency        string              `json:"display_currency"`
	TotalEarningsFormatted string              `json:"total_earnings_formatted"`
	MonthlyEarningsFormatted string            `json:"monthly_earnings_formatted"`
	AnnualEarningsFormatted  string            `json:"annual_earnings_formatted"`
	ActiveCount            int64               `json:"active_count"`
	CancellingCount        int64               `json:"cancelling_count"`
	ExpiredCount           int64               `json:"expired_count"`
	MonthlySubscribers     int64               `json:"monthly_subscribers"`
	AnnualSubscribers      int64               `json:"annual_subscribers"`
	RenewalsCount          int64               `json:"renewals_count"`
	Series                 []AnalyticsPointDTO `json:"series"`
}

type CreatorPublicPlansResponse struct {
	Creator            UserView               `json:"creator"`
	IsFollowing        bool                   `json:"is_following"`
	IsDefaultPricing   bool                   `json:"is_default_pricing"`
	SubscriberGoal     int64                  `json:"subscriber_goal"`
	SubscribersCount   int64                  `json:"subscribers_count"`
	MonthlyPlan        PlanPriceDTO           `json:"monthly_plan"`
	AnnualPlan         PlanPriceDTO           `json:"annual_plan"`
	ActiveSubscription *ActiveSubscriptionDTO `json:"active_subscription"`
	ViewerCountryISO   string                 `json:"viewer_country_iso"`
	PaystackAvailable  bool                   `json:"paystack_available"`
	PayPalAvailable    bool                   `json:"paypal_available"`
}

type CreateCheckoutRequest struct {
	CreatorID      string `json:"creator_id"`
	PlanCycle      string `json:"plan_cycle"`
	Provider       string `json:"provider"`
	IdempotencyKey string `json:"idempotency_key"`
}

type CheckoutIntentResponse struct {
	IntentID           string `json:"intent_id"`
	Reference          string `json:"reference"`
	CreatorID          string `json:"creator_id"`
	PlanCycle          string `json:"plan_cycle"`
	Provider           string `json:"provider"`
	Status             string `json:"status"`
	CheckoutURL        string `json:"checkout_url"`
	DisplayCurrency    string `json:"display_currency"`
	DisplayFormatted   string `json:"display_formatted"`
	SettlementCurrency string `json:"settlement_currency"`
	SettlementMinor    int64  `json:"settlement_minor"`
	SettlementFormatted string `json:"settlement_formatted"`
	ExpiresAtMs        int64  `json:"expires_at_ms"`
}

type IntentStatusResponse struct {
	IntentID           string                 `json:"intent_id"`
	Reference          string                 `json:"reference"`
	Status             string                 `json:"status"`
	Provider           string                 `json:"provider"`
	PlanCycle          string                 `json:"plan_cycle"`
	SettlementCurrency string                 `json:"settlement_currency"`
	SettlementFormatted string                `json:"settlement_formatted"`
	SettledAtMs        int64                  `json:"settled_at_ms"`
	ActiveSubscription *ActiveSubscriptionDTO `json:"active_subscription"`
}

type MySubscriptionsResponse struct {
	Items []ActiveSubscriptionDTO `json:"items"`
}
