package telefam.company.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class SubscriptionUserDto(
  @param:Json(name = "user_id") val userId: String = "",
  @param:Json(name = "full_name") val fullName: String = "",
  val username: String = "",
  val bio: String = "",
  @param:Json(name = "avatar_url") val avatarUrl: String = "",
  @param:Json(name = "country_iso") val countryIso: String = "KE",
  @param:Json(name = "is_verified") val isVerified: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class SubscriptionPlanPriceDto(
  val cycle: String = "monthly",
  @param:Json(name = "base_kes_minor") val baseKesMinor: Long = 9900L,
  @param:Json(name = "display_currency") val displayCurrency: String = "KES",
  @param:Json(name = "currency_symbol") val currencySymbol: String = "Ksh",
  @param:Json(name = "display_minor") val displayMinor: Long = 9900L,
  @param:Json(name = "display_decimals") val displayDecimals: Int = 0,
  @param:Json(name = "display_formatted") val displayFormatted: String = "Ksh 99",
  @param:Json(name = "paystack_currency") val paystackCurrency: String = "KES",
  @param:Json(name = "paystack_minor") val paystackMinor: Long = 9900L,
  @param:Json(name = "paystack_formatted") val paystackFormatted: String = "Ksh 99",
  @param:Json(name = "paypal_currency") val payPalCurrency: String = "USD",
  @param:Json(name = "paypal_minor") val payPalMinor: Long = 99L,
  @param:Json(name = "paypal_formatted") val payPalFormatted: String = "$0.99",
  @param:Json(name = "savings_percent") val savingsPercent: Int = 0,
  @param:Json(name = "is_popular") val isPopular: Boolean = false,
  @param:Json(name = "is_default_pricing") val isDefaultPricing: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class CreatorGoalDto(
  @param:Json(name = "creator_id") val creatorId: String = "",
  @param:Json(name = "monthly_amount_kes_minor") val monthlyAmountKesMinor: Long = 9900L,
  @param:Json(name = "annual_amount_kes_minor") val annualAmountKesMinor: Long = 99900L,
  @param:Json(name = "subscriber_goal") val subscriberGoal: Long = 0L,
  @param:Json(name = "is_custom_goal") val isCustomGoal: Boolean = false,
  @param:Json(name = "is_active") val isActive: Boolean = true,
  @param:Json(name = "updated_at_ms") val updatedAtMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class ActiveSubscriptionDto(
  @param:Json(name = "subscription_id") val subscriptionId: String = "",
  @param:Json(name = "creator_id") val creatorId: String = "",
  @param:Json(name = "creator_name") val creatorName: String = "",
  @param:Json(name = "creator_username") val creatorUsername: String = "",
  @param:Json(name = "creator_avatar_url") val creatorAvatarUrl: String = "",
  @param:Json(name = "creator_verified") val creatorVerified: Boolean = false,
  @param:Json(name = "subscriber_id") val subscriberId: String = "",
  @param:Json(name = "plan_cycle") val planCycle: String = "monthly",
  val status: String = "active",
  @param:Json(name = "price_kes_minor") val priceKesMinor: Long = 9900L,
  @param:Json(name = "display_currency") val displayCurrency: String = "KES",
  @param:Json(name = "display_formatted") val displayFormatted: String = "Ksh 99",
  @param:Json(name = "paid_currency") val paidCurrency: String = "KES",
  @param:Json(name = "paid_minor") val paidMinor: Long = 9900L,
  @param:Json(name = "started_at_ms") val startedAtMs: Long = 0L,
  @param:Json(name = "expires_at_ms") val expiresAtMs: Long = 0L,
  @param:Json(name = "auto_renew") val autoRenew: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class SubscriberRowDto(
  @param:Json(name = "subscription_id") val subscriptionId: String = "",
  @param:Json(name = "subscriber_id") val subscriberId: String = "",
  @param:Json(name = "full_name") val fullName: String = "",
  val username: String = "",
  @param:Json(name = "avatar_url") val avatarUrl: String = "",
  @param:Json(name = "is_verified") val isVerified: Boolean = false,
  @param:Json(name = "plan_cycle") val planCycle: String = "monthly",
  val status: String = "active",
  @param:Json(name = "paid_formatted") val paidFormatted: String = "",
  @param:Json(name = "started_at_ms") val startedAtMs: Long = 0L,
  @param:Json(name = "expires_at_ms") val expiresAtMs: Long = 0L,
  @param:Json(name = "auto_renew") val autoRenew: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class SubscriptionOwnerHubResponseDto(
  val goal: CreatorGoalDto = CreatorGoalDto(),
  @param:Json(name = "monthly_plan") val monthlyPlan: SubscriptionPlanPriceDto = SubscriptionPlanPriceDto(),
  @param:Json(name = "annual_plan") val annualPlan: SubscriptionPlanPriceDto = SubscriptionPlanPriceDto(cycle = "annual", baseKesMinor = 99900L, displayMinor = 99900L, displayFormatted = "Ksh 999"),
  @param:Json(name = "subscribers_count") val subscribersCount: Long = 0L,
  @param:Json(name = "stars_earned") val starsEarned: Long = 0L,
  @param:Json(name = "total_earnings_kes_minor") val totalEarningsKesMinor: Long = 0L,
  @param:Json(name = "total_earnings_currency") val totalEarningsCurrency: String = "KES",
  @param:Json(name = "total_earnings_formatted") val totalEarningsFormatted: String = "Ksh 0",
  @param:Json(name = "goal_progress_percent") val goalProgressPercent: Int = 0,
  @param:Json(name = "viewer_country_iso") val viewerCountryIso: String = "KE",
  @param:Json(name = "my_subscriptions_count") val mySubscriptionsCount: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class UpdateSubscriptionGoalRequestDto(
  @param:Json(name = "monthly_amount_kes_minor") val monthlyAmountKesMinor: Long,
  @param:Json(name = "annual_amount_kes_minor") val annualAmountKesMinor: Long,
  @param:Json(name = "subscriber_goal") val subscriberGoal: Long,
)

@JsonClass(generateAdapter = true)
data class SubscribersPageResponseDto(
  val items: List<SubscriberRowDto> = emptyList(),
  @param:Json(name = "next_cursor") val nextCursor: String = "",
  @param:Json(name = "total_count") val totalCount: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class SubscriptionAnalyticsPointDto(
  @param:Json(name = "day_utc") val dayUtc: String = "",
  val label: String = "",
  @param:Json(name = "earnings_kes_minor") val earningsKesMinor: Long = 0L,
  @param:Json(name = "earnings_minor") val earningsMinor: Long = 0L,
  @param:Json(name = "earnings_formatted") val earningsFormatted: String = "",
  @param:Json(name = "new_subscribers") val newSubscribers: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class SubscriptionAnalyticsResponseDto(
  val range: String = "30d",
  @param:Json(name = "display_currency") val displayCurrency: String = "KES",
  @param:Json(name = "total_earnings_formatted") val totalEarningsFormatted: String = "Ksh 0",
  @param:Json(name = "monthly_earnings_formatted") val monthlyEarningsFormatted: String = "Ksh 0",
  @param:Json(name = "annual_earnings_formatted") val annualEarningsFormatted: String = "Ksh 0",
  @param:Json(name = "active_count") val activeCount: Long = 0L,
  @param:Json(name = "cancelling_count") val cancellingCount: Long = 0L,
  @param:Json(name = "expired_count") val expiredCount: Long = 0L,
  @param:Json(name = "monthly_subscribers") val monthlySubscribers: Long = 0L,
  @param:Json(name = "annual_subscribers") val annualSubscribers: Long = 0L,
  @param:Json(name = "renewals_count") val renewalsCount: Long = 0L,
  val series: List<SubscriptionAnalyticsPointDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CreatorPublicPlansResponseDto(
  val creator: SubscriptionUserDto = SubscriptionUserDto(),
  @param:Json(name = "is_following") val isFollowing: Boolean = false,
  @param:Json(name = "is_default_pricing") val isDefaultPricing: Boolean = true,
  @param:Json(name = "subscriber_goal") val subscriberGoal: Long = 0L,
  @param:Json(name = "subscribers_count") val subscribersCount: Long = 0L,
  @param:Json(name = "monthly_plan") val monthlyPlan: SubscriptionPlanPriceDto = SubscriptionPlanPriceDto(),
  @param:Json(name = "annual_plan") val annualPlan: SubscriptionPlanPriceDto = SubscriptionPlanPriceDto(cycle = "annual", baseKesMinor = 99900L, displayMinor = 99900L, displayFormatted = "Ksh 999"),
  @param:Json(name = "active_subscription") val activeSubscription: ActiveSubscriptionDto? = null,
  @param:Json(name = "viewer_country_iso") val viewerCountryIso: String = "KE",
  @param:Json(name = "paystack_available") val paystackAvailable: Boolean = true,
  @param:Json(name = "paypal_available") val payPalAvailable: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class CreateSubscriptionCheckoutRequestDto(
  @param:Json(name = "creator_id") val creatorId: String,
  @param:Json(name = "plan_cycle") val planCycle: String,
  val provider: String,
  @param:Json(name = "idempotency_key") val idempotencyKey: String,
)

@JsonClass(generateAdapter = true)
data class SubscriptionCheckoutIntentResponseDto(
  @param:Json(name = "intent_id") val intentId: String = "",
  val reference: String = "",
  @param:Json(name = "creator_id") val creatorId: String = "",
  @param:Json(name = "plan_cycle") val planCycle: String = "monthly",
  val provider: String = "paystack",
  val status: String = "pending",
  @param:Json(name = "checkout_url") val checkoutUrl: String = "",
  @param:Json(name = "display_currency") val displayCurrency: String = "KES",
  @param:Json(name = "display_formatted") val displayFormatted: String = "",
  @param:Json(name = "settlement_currency") val settlementCurrency: String = "KES",
  @param:Json(name = "settlement_minor") val settlementMinor: Long = 0L,
  @param:Json(name = "settlement_formatted") val settlementFormatted: String = "",
  @param:Json(name = "expires_at_ms") val expiresAtMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class SubscriptionIntentStatusResponseDto(
  @param:Json(name = "intent_id") val intentId: String = "",
  val reference: String = "",
  val status: String = "pending",
  val provider: String = "paystack",
  @param:Json(name = "plan_cycle") val planCycle: String = "monthly",
  @param:Json(name = "settlement_currency") val settlementCurrency: String = "KES",
  @param:Json(name = "settlement_formatted") val settlementFormatted: String = "",
  @param:Json(name = "settled_at_ms") val settledAtMs: Long = 0L,
  @param:Json(name = "active_subscription") val activeSubscription: ActiveSubscriptionDto? = null,
)

@JsonClass(generateAdapter = true)
data class MySubscriptionsResponseDto(
  val items: List<ActiveSubscriptionDto> = emptyList(),
)
