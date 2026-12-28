package telefam.company.core

enum class CampaignGoalType(
  val apiValue: String,
  val label: String,
  val defaultCta: String,
) {
  VIDEO_VIEWS("video_views", "Video Views", "Watch More"),
  LIKES_COMMENTS("likes_comments", "Likes &\nComments", "Like"),
  FOLLOWERS("followers", "Followers", "Follow"),
  SERIES_FOLLOWERS("series_followers", "Series Followers", "Follow Series"),
  GET_SALES("get_sales", "Get Sales", "Shop Now"),
  APP_INSTALLS("app_installs", "App Installs", "Install"),
  WEBSITE_TRAFFIC("website_traffic", "Website Traffic", "Learn More"),
  BOOKINGS("bookings", "Bookings", "Book Now"),
  APPLICATIONS_FORMS("applications_forms", "Applications/\nForms", "Apply Now"),
  WHATSAPP_CALL("whatsapp_call", "WhatsApp/Call", "WhatsApp");

  val displaySingleLine: String
    get() = label.replace("\n", " ")

  companion object {
    fun fromApi(raw: String): CampaignGoalType =
      entries.firstOrNull { it.apiValue.equals(raw.trim(), ignoreCase = true) } ?: VIDEO_VIEWS
  }
}

enum class CampaignContentSource(val apiValue: String, val label: String) {
  POSTS("posts", "Your Posts"),
  SERIES("series", "Series"),
  PASTE_LINK("paste_link", "Paste Link");

  companion object {
    fun fromApi(raw: String): CampaignContentSource =
      entries.firstOrNull { it.apiValue.equals(raw.trim(), ignoreCase = true) } ?: POSTS
  }
}

enum class CampaignStatus(val apiValue: String, val label: String) {
  DRAFT("draft", "Draft"),
  AWAITING_PAYMENT("awaiting_payment", "Awaiting Payment"),
  UNDER_REVIEW("under_review", "Under Review"),
  APPROVED("approved", "Approved"),
  PAUSED("paused", "Paused"),
  REJECTED("rejected", "Rejected"),
  EXPIRED("expired", "Expired");

  companion object {
    fun fromApi(raw: String): CampaignStatus =
      entries.firstOrNull { it.apiValue.equals(raw.trim(), ignoreCase = true) } ?: DRAFT
  }
}

enum class CampaignAnalyticsRange(val apiValue: String, val label: String) {
  H24("24h", "24h"),
  D7("7d", "7d"),
  ALL("all", "All"),
}

enum class CampaignScreenStep {
  MAIN,
  GOAL_CONFIG,
  CHECKOUT_REVIEW,
  MY_CAMPAIGNS,
  ANALYTICS,
}

data class CreatorSeriesModel(
  val seriesId: String = "",
  val creatorId: String = "",
  val title: String = "",
  val description: String = "",
  val coverUrl: String = "",
  val postIds: List<String> = emptyList(),
  val episodeCount: Int = 0,
  val followerCount: Long = 0L,
)

data class CampaignTierModel(
  val code: String,
  val label: String,
  val sortOrder: Int,
  val unitAmountKesMinor: Long,
  val displayCurrency: String = "KES",
  val displaySymbol: String = "KSh",
  val displayMinor: Long = unitAmountKesMinor,
  val displayFormatted: String,
  val targetViewsMin: Long,
  val targetViewsMax: Long,
  val targetImpressionsMin: Long,
  val targetImpressionsMax: Long,
  val targetEngagementMin: Long,
  val targetEngagementMax: Long,
  val defaultDurationDays: Int,
  val isActive: Boolean = true,
  val version: Long = 1L,
) {
  companion object {
    // Initial loading placeholders matching backend seed (always replaced by live GET /v1/campaigns/tiers).
    val seededDefaults: List<CampaignTierModel> = listOf(
      CampaignTierModel("A", "Starter", 1, 10_000L, "KES", "KSh", 10_000L, "KSh 100", 1_500L, 2_500L, 2_200L, 3_800L, 120L, 240L, 3),
      CampaignTierModel("B", "Growth", 2, 25_000L, "KES", "KSh", 25_000L, "KSh 250", 3_000L, 4_500L, 4_800L, 7_200L, 300L, 520L, 5),
      CampaignTierModel("C", "Boost", 3, 50_000L, "KES", "KSh", 50_000L, "KSh 500", 6_000L, 9_500L, 9_500L, 15_000L, 650L, 1_100L, 7),
      CampaignTierModel("D", "Pro", 4, 100_000L, "KES", "KSh", 100_000L, "KSh 1,000", 13_000L, 20_000L, 20_000L, 32_000L, 1_400L, 2_400L, 10),
      CampaignTierModel("E", "Max", 5, 200_000L, "KES", "KSh", 200_000L, "KSh 2,000", 28_000L, 45_000L, 42_000L, 68_000L, 3_000L, 5_200L, 14),
    )
  }
}

data class CampaignQuoteModel(
  val tierCode: String = "A",
  val tierLabel: String = "Starter",
  val tierVersion: Long = 1L,
  val itemCount: Int = 1,
  val durationDays: Int = 3,
  val unitKesMinor: Long = 10_000L,
  val totalKesMinor: Long = 10_000L,
  val displayCurrency: String = "KES",
  val displaySymbol: String = "KSh",
  val unitDisplayFormatted: String = "KSh 100",
  val totalDisplayFormatted: String = "KSh 100",
  val paystackCurrency: String = "KES",
  val paystackFormatted: String = "KSh 100",
  val payPalCurrency: String = "USD",
  val payPalFormatted: String = "$0.78",
  val targetViewsMin: Long = 1_500L,
  val targetViewsMax: Long = 2_500L,
  val targetImpressionsMin: Long = 2_200L,
  val targetImpressionsMax: Long = 3_800L,
  val targetEngagementMin: Long = 120L,
  val targetEngagementMax: Long = 240L,
)

data class CampaignFormField(
  val key: String = "",
  val label: String = "",
  val type: String = "text", // text | email | phone | select
  val required: Boolean = true,
  val options: List<String> = emptyList(),
)

data class CampaignGoalConfig(
  val deliveryPacing: String = "standard",
  val skipIfWatched: Boolean = false,
  val engagementFocus: String = "balanced",
  val pinnedPrompt: String = "",
  val commentFilter: Boolean = true,
  val highlightLine: String = "",
  val targetSeriesId: String = "",
  val startFromEpisode1: Boolean = true,
  val destinationUrl: String = "",
  val productName: String = "",
  val productPrice: String = "",
  val promoCode: String = "",
  val enableUtm: Boolean = true,
  val appName: String = "",
  val playStoreUrl: String = "",
  val appStoreUrl: String = "",
  val responseMode: String = "external_link", // external_link | in_app_form
  val serviceTitle: String = "",
  val availableSlots: String = "",
  val formHeadline: String = "",
  val formFields: List<CampaignFormField> = listOf(
    CampaignFormField(key = "full_name", label = "Full Name", type = "text", required = true),
    CampaignFormField(key = "phone", label = "Phone Number", type = "phone", required = true),
  ),
  val requireConsent: Boolean = true,
  val contactMode: String = "whatsapp", // whatsapp | call | both
  val phoneE164: String = "",
  val whatsAppMessage: String = "",
  val businessHours: String = "",
  val ctaLabel: String = "",
  val targetRegion: String = "",
)

data class CampaignContentSelectionItem(
  val itemKey: String,
  val itemKind: String, // post | series | external_url
  val postId: String = "",
  val seriesId: String = "",
  val externalUrl: String = "",
  val thumbnailUrl: String = "",
  val title: String = "",
)

data class CampaignModel(
  val campaignId: String = "",
  val ownerUserId: String = "",
  val goalType: CampaignGoalType = CampaignGoalType.VIDEO_VIEWS,
  val contentSource: CampaignContentSource = CampaignContentSource.POSTS,
  val status: CampaignStatus = CampaignStatus.DRAFT,
  val tierCode: String = "A",
  val tierVersionSnapshot: Long = 1L,
  val unitKesMinorSnapshot: Long = 10_000L,
  val itemCount: Int = 1,
  val totalKesMinorSnapshot: Long = 10_000L,
  val displayCurrency: String = "KES",
  val displayFormatted: String = "KSh 100",
  val targetViewsMin: Long = 1_500L,
  val targetViewsMax: Long = 2_500L,
  val targetImpressionsMin: Long = 2_200L,
  val targetImpressionsMax: Long = 3_800L,
  val targetEngagementMin: Long = 120L,
  val targetEngagementMax: Long = 240L,
  val durationDays: Int = 3,
  val targetRegion: String = "",
  val goalConfig: CampaignGoalConfig = CampaignGoalConfig(),
  val items: List<CampaignContentSelectionItem> = emptyList(),
  val rejectionReason: String = "",
  val submittedForReviewAtMs: Long = 0L,
  val approvedAtMs: Long = 0L,
  val expiresAtMs: Long = 0L,
  val renewalCount: Int = 0,
  val updatedAtMs: Long = 0L,
)

data class CampaignPaymentIntentModel(
  val intentId: String = "",
  val campaignId: String = "",
  val intentKind: String = "initial",
  val reference: String = "",
  val tierCode: String = "A",
  val tierVersion: Long = 1L,
  val durationDays: Int = 3,
  val displayFormatted: String = "",
  val settlementCurrency: String = "KES",
  val settlementFormatted: String = "",
  val provider: String = "paystack",
  val checkoutUrl: String = "",
  val status: String = "pending",
)

data class CampaignMetricPoint(
  val dayKey: String,
  val impressions: Long,
  val views: Long,
  val reach: Long,
  val likes: Long,
  val comments: Long,
  val follows: Long,
  val clicks: Long,
  val leads: Long,
)

data class CampaignAnalyticsModel(
  val campaign: CampaignModel,
  val range: CampaignAnalyticsRange = CampaignAnalyticsRange.D7,
  val totalImpressions: Long = 0L,
  val totalViews: Long = 0L,
  val totalReach: Long = 0L,
  val totalLikes: Long = 0L,
  val totalComments: Long = 0L,
  val totalEngagement: Long = 0L,
  val totalFollows: Long = 0L,
  val totalLinkClicks: Long = 0L,
  val totalStoreClicks: Long = 0L,
  val totalFormSubmissions: Long = 0L,
  val totalWhatsAppTaps: Long = 0L,
  val totalCallTaps: Long = 0L,
  val viewsProgressPct: Double = 0.0,
  val impressionsProgressPct: Double = 0.0,
  val engagementProgressPct: Double = 0.0,
  val remainingSeconds: Long = 0L,
  val series: List<CampaignMetricPoint> = emptyList(),
)

data class CampaignFormSubmissionModel(
  val submissionId: String,
  val submissionKind: String,
  val answers: Map<String, String>,
  val createdAtMs: Long,
)

data class CampaignFlowUiState(
  val step: CampaignScreenStep = CampaignScreenStep.MAIN,
  val isLoadingTiers: Boolean = false,
  val isLoadingQuote: Boolean = false,
  val isLoadingCampaigns: Boolean = false,
  val isLoadingAnalytics: Boolean = false,
  val isSavingDraft: Boolean = false,
  val isCheckingOut: Boolean = false,
  val isAwaitingWebhook: Boolean = false,
  val isCreatingSeries: Boolean = false,
  val selectedGoal: CampaignGoalType = CampaignGoalType.VIDEO_VIEWS,
  val contentSource: CampaignContentSource = CampaignContentSource.POSTS,
  val selectedTierCode: String = "A",
  val durationDays: Int = 3,
  val tiers: List<CampaignTierModel> = CampaignTierModel.seededDefaults,
  val quote: CampaignQuoteModel? = null,
  val availablePosts: List<CampaignContentSelectionItem> = emptyList(),
  val selectedPostIds: Set<String> = emptySet(),
  val mySeries: List<CreatorSeriesModel> = emptyList(),
  val selectedSeriesIds: Set<String> = emptySet(),
  val pastedUrls: List<String> = emptyList(),
  val pasteUrlDraft: String = "",
  val goalConfig: CampaignGoalConfig = CampaignGoalConfig(),
  val activeDraft: CampaignModel? = null,
  val myCampaigns: List<CampaignModel> = emptyList(),
  val myCampaignsFilter: String = "all",
  val activeAnalytics: CampaignAnalyticsModel? = null,
  val analyticsRange: CampaignAnalyticsRange = CampaignAnalyticsRange.D7,
  val submissions: List<CampaignFormSubmissionModel> = emptyList(),
  val activeIntent: CampaignPaymentIntentModel? = null,
  val isRenewCheckoutMode: Boolean = false,
  val renewCampaignId: String? = null,
  val showContentViewerSheet: Boolean = false,
  val showCreateSeriesSheet: Boolean = false,
  val showProviderSheet: Boolean = false,
  val showSubmissionsSheet: Boolean = false,
  val errorMessage: String? = null,
  val statusMessage: String? = null,
) {
  val selectedItemCount: Int
    get() = when (contentSource) {
      CampaignContentSource.POSTS -> selectedPostIds.size
      CampaignContentSource.SERIES -> selectedSeriesIds.size
      CampaignContentSource.PASTE_LINK -> pastedUrls.size
    }

  val selectedTier: CampaignTierModel
    get() = tiers.firstOrNull { it.code == selectedTierCode } ?: tiers.firstOrNull() ?: CampaignTierModel.seededDefaults.first()

  val selectedPreviewItems: List<CampaignContentSelectionItem>
    get() = when (contentSource) {
      CampaignContentSource.POSTS -> availablePosts.filter { it.postId in selectedPostIds }
      CampaignContentSource.SERIES -> mySeries.filter { it.seriesId in selectedSeriesIds }.map {
        CampaignContentSelectionItem(
          itemKey = "series:${it.seriesId}",
          itemKind = "series",
          seriesId = it.seriesId,
          thumbnailUrl = it.coverUrl,
          title = it.title,
        )
      }
      CampaignContentSource.PASTE_LINK -> pastedUrls.map {
        CampaignContentSelectionItem(
          itemKey = "url:$it",
          itemKind = "external_url",
          externalUrl = it,
          title = it,
        )
      }
    }
}

sealed interface CampaignResult<out T> {
  data class Success<T>(val data: T) : CampaignResult<T>
  data class Error(val message: String, val conflict: Boolean = false, val offline: Boolean = false) : CampaignResult<Nothing>
}
