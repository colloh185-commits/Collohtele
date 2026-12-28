package telefam.company.core

enum class SubscriptionOwnerTab(val label: String) {
  SUBSCRIBERS("Subscribers"),
  GOALS("Goals"),
  ANALYTICS("Analytics"),
}

enum class SubscriptionPlanCycle(val apiKey: String, val label: String) {
  MONTHLY("monthly", "Monthly Subscription"),
  ANNUAL("annual", "Annual Subscription"),
}

enum class SubscriptionAnalyticsRange(val apiKey: String, val label: String) {
  DAYS_7("7d", "7D"),
  DAYS_30("30d", "30D"),
  DAYS_90("90d", "90D"),
  ALL("all", "All"),
}

object SubscriptionDefaults {
  const val DEFAULT_MONTHLY_KES_MINOR: Long = 9_900L     // KES 99
  const val DEFAULT_ANNUAL_KES_MINOR: Long = 99_900L     // KES 999
  const val MIN_PRICE_KES_MINOR: Long = 5_000L           // KES 50
  const val MAX_PRICE_KES_MINOR: Long = 5_000_000L       // KES 50,000
  val PRESET_MONTHLY_KES_AMOUNTS: List<Int> = listOf(50, 100, 299)
}

data class SubscriptionUserInfo(
  val userId: String = "",
  val fullName: String = "",
  val username: String = "",
  val bio: String = "",
  val avatarUrl: String = "",
  val countryIso: String = "KE",
  val isVerified: Boolean = false,
)

data class SubscriptionPlanPrice(
  val cycle: SubscriptionPlanCycle = SubscriptionPlanCycle.MONTHLY,
  val baseKesMinor: Long = SubscriptionDefaults.DEFAULT_MONTHLY_KES_MINOR,
  val displayCurrency: String = "KES",
  val currencySymbol: String = "Ksh",
  val displayMinor: Long = SubscriptionDefaults.DEFAULT_MONTHLY_KES_MINOR,
  val displayDecimals: Int = 0,
  val displayFormatted: String = "Ksh 99",
  val paystackCurrency: String = "KES",
  val paystackMinor: Long = SubscriptionDefaults.DEFAULT_MONTHLY_KES_MINOR,
  val paystackFormatted: String = "Ksh 99",
  val payPalCurrency: String = "USD",
  val payPalMinor: Long = 99L,
  val payPalFormatted: String = "$0.99",
  val savingsPercent: Int = 0,
  val isPopular: Boolean = true,
  val isDefaultPricing: Boolean = true,
)

data class CreatorSubscriptionGoal(
  val creatorId: String = "",
  val monthlyAmountKesMinor: Long = SubscriptionDefaults.DEFAULT_MONTHLY_KES_MINOR,
  val annualAmountKesMinor: Long = SubscriptionDefaults.DEFAULT_ANNUAL_KES_MINOR,
  val subscriberGoal: Long = 0L,
  val isCustomGoal: Boolean = false,
  val isActive: Boolean = true,
  val updatedAtMs: Long = 0L,
)

data class ActiveCreatorSubscription(
  val subscriptionId: String = "",
  val creatorId: String = "",
  val creatorName: String = "",
  val creatorUsername: String = "",
  val creatorAvatarUrl: String = "",
  val creatorVerified: Boolean = false,
  val subscriberId: String = "",
  val planCycle: SubscriptionPlanCycle = SubscriptionPlanCycle.MONTHLY,
  val status: String = "active", // active | cancelling | expired | refunded
  val priceKesMinor: Long = SubscriptionDefaults.DEFAULT_MONTHLY_KES_MINOR,
  val displayCurrency: String = "KES",
  val displayFormatted: String = "Ksh 99",
  val paidCurrency: String = "KES",
  val paidMinor: Long = SubscriptionDefaults.DEFAULT_MONTHLY_KES_MINOR,
  val startedAtMs: Long = 0L,
  val expiresAtMs: Long = 0L,
  val autoRenew: Boolean = true,
)

data class CreatorSubscriberRow(
  val subscriptionId: String = "",
  val subscriberId: String = "",
  val fullName: String = "",
  val username: String = "",
  val avatarUrl: String = "",
  val isVerified: Boolean = false,
  val planCycle: SubscriptionPlanCycle = SubscriptionPlanCycle.MONTHLY,
  val status: String = "active",
  val paidFormatted: String = "",
  val startedAtMs: Long = 0L,
  val expiresAtMs: Long = 0L,
  val autoRenew: Boolean = true,
)

data class SubscriptionOwnerHub(
  val goal: CreatorSubscriptionGoal = CreatorSubscriptionGoal(),
  val monthlyPlan: SubscriptionPlanPrice = SubscriptionPlanPrice(),
  val annualPlan: SubscriptionPlanPrice = SubscriptionPlanPrice(
    cycle = SubscriptionPlanCycle.ANNUAL,
    baseKesMinor = SubscriptionDefaults.DEFAULT_ANNUAL_KES_MINOR,
    displayMinor = SubscriptionDefaults.DEFAULT_ANNUAL_KES_MINOR,
    displayFormatted = "Ksh 999",
    paystackMinor = SubscriptionDefaults.DEFAULT_ANNUAL_KES_MINOR,
    paystackFormatted = "Ksh 999",
    payPalMinor = 999L,
    payPalFormatted = "$9.99",
    savingsPercent = 16,
    isPopular = false,
  ),
  val subscribersCount: Long = 0L,
  val starsEarned: Long = 0L,
  val totalEarningsKesMinor: Long = 0L,
  val totalEarningsCurrency: String = "KES",
  val totalEarningsFormatted: String = "Ksh 0",
  val goalProgressPercent: Int = 0,
  val viewerCountryIso: String = "KE",
  val mySubscriptionsCount: Long = 0L,
)

data class SubscriptionAnalyticsPoint(
  val dayUtc: String = "",
  val label: String = "",
  val earningsKesMinor: Long = 0L,
  val earningsMinor: Long = 0L,
  val earningsFormatted: String = "",
  val newSubscribers: Long = 0L,
)

data class SubscriptionAnalyticsData(
  val range: SubscriptionAnalyticsRange = SubscriptionAnalyticsRange.DAYS_30,
  val displayCurrency: String = "KES",
  val totalEarningsFormatted: String = "Ksh 0",
  val monthlyEarningsFormatted: String = "Ksh 0",
  val annualEarningsFormatted: String = "Ksh 0",
  val activeCount: Long = 0L,
  val cancellingCount: Long = 0L,
  val expiredCount: Long = 0L,
  val monthlySubscribers: Long = 0L,
  val annualSubscribers: Long = 0L,
  val renewalsCount: Long = 0L,
  val series: List<SubscriptionAnalyticsPoint> = emptyList(),
)

data class CreatorPublicPlans(
  val creator: SubscriptionUserInfo = SubscriptionUserInfo(),
  val isFollowing: Boolean = false,
  val isDefaultPricing: Boolean = true,
  val subscriberGoal: Long = 0L,
  val subscribersCount: Long = 0L,
  val monthlyPlan: SubscriptionPlanPrice = SubscriptionPlanPrice(),
  val annualPlan: SubscriptionPlanPrice = SubscriptionPlanPrice(
    cycle = SubscriptionPlanCycle.ANNUAL,
    baseKesMinor = SubscriptionDefaults.DEFAULT_ANNUAL_KES_MINOR,
    displayMinor = SubscriptionDefaults.DEFAULT_ANNUAL_KES_MINOR,
    displayFormatted = "Ksh 999",
    paystackMinor = SubscriptionDefaults.DEFAULT_ANNUAL_KES_MINOR,
    paystackFormatted = "Ksh 999",
    payPalMinor = 999L,
    payPalFormatted = "$9.99",
    savingsPercent = 16,
    isPopular = false,
  ),
  val activeSubscription: ActiveCreatorSubscription? = null,
  val viewerCountryIso: String = "KE",
  val paystackAvailable: Boolean = true,
  val payPalAvailable: Boolean = true,
)

data class SubscriptionCheckoutIntent(
  val intentId: String = "",
  val reference: String = "",
  val creatorId: String = "",
  val planCycle: SubscriptionPlanCycle = SubscriptionPlanCycle.MONTHLY,
  val provider: String = "paystack",
  val status: String = "pending",
  val checkoutUrl: String = "",
  val displayCurrency: String = "KES",
  val displayFormatted: String = "",
  val settlementCurrency: String = "KES",
  val settlementMinor: Long = 0L,
  val settlementFormatted: String = "",
  val expiresAtMs: Long = 0L,
)

data class SubscriptionIntentStatus(
  val intentId: String = "",
  val reference: String = "",
  val status: String = "pending",
  val provider: String = "paystack",
  val planCycle: SubscriptionPlanCycle = SubscriptionPlanCycle.MONTHLY,
  val settlementCurrency: String = "KES",
  val settlementFormatted: String = "",
  val settledAtMs: Long = 0L,
  val activeSubscription: ActiveCreatorSubscription? = null,
)

sealed interface SubscriptionResult<out T> {
  data class Success<T>(val data: T) : SubscriptionResult<T>
  data class Error(val message: String, val offline: Boolean = false) : SubscriptionResult<Nothing>
}

data class OwnerSubscriptionUiState(
  val isLoading: Boolean = false,
  val isSavingGoal: Boolean = false,
  val selectedTab: SubscriptionOwnerTab = SubscriptionOwnerTab.SUBSCRIBERS,
  val hub: SubscriptionOwnerHub = SubscriptionOwnerHub(),
  val subscribers: List<CreatorSubscriberRow> = emptyList(),
  val subscribersNextCursor: String = "",
  val isLoadingSubscribers: Boolean = false,
  val analyticsRange: SubscriptionAnalyticsRange = SubscriptionAnalyticsRange.DAYS_30,
  val analytics: SubscriptionAnalyticsData? = null,
  val isLoadingAnalytics: Boolean = false,
  val showMySubscriptionsSheet: Boolean = false,
  val mySubscriptions: List<ActiveCreatorSubscription> = emptyList(),
  val isLoadingMySubscriptions: Boolean = false,
  val errorMessage: String? = null,
  val statusMessage: String? = null,
)

data class VisitorSubscribeUiState(
  val isLoading: Boolean = false,
  val isCheckingOut: Boolean = false,
  val isUnsubscribing: Boolean = false,
  val creatorId: String = "",
  val plans: CreatorPublicPlans? = null,
  val selectedCycle: SubscriptionPlanCycle = SubscriptionPlanCycle.MONTHLY,
  val showProviderSheet: Boolean = false,
  val activeCheckoutIntent: SubscriptionCheckoutIntent? = null,
  val isAwaitingWebhook: Boolean = false,
  val errorMessage: String? = null,
  val statusMessage: String? = null,
)
