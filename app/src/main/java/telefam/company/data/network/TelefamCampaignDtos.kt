package telefam.company.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class CreatorSeriesDto(
  @Json(name = "series_id") val seriesId: String = "",
  @Json(name = "creator_id") val creatorId: String = "",
  val title: String = "",
  val description: String = "",
  @Json(name = "cover_media_id") val coverMediaId: String = "",
  @Json(name = "cover_url") val coverUrl: String = "",
  @Json(name = "post_ids") val postIds: List<String> = emptyList(),
  @Json(name = "episode_count") val episodeCount: Int = 0,
  @Json(name = "follower_count") val followerCount: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class SeriesListResponseDto(
  val items: List<CreatorSeriesDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CreateSeriesRequestDto(
  val title: String,
  val description: String = "",
  @Json(name = "post_ids") val postIds: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CampaignTierDto(
  val code: String = "A",
  val label: String = "Starter",
  @Json(name = "sort_order") val sortOrder: Int = 1,
  @Json(name = "unit_amount_kes_minor") val unitAmountKesMinor: Long = 10_000L,
  @Json(name = "display_currency") val displayCurrency: String = "KES",
  @Json(name = "display_symbol") val displaySymbol: String = "KSh",
  @Json(name = "display_minor") val displayMinor: Long = 10_000L,
  @Json(name = "display_formatted") val displayFormatted: String = "KSh 100",
  @Json(name = "target_views_min") val targetViewsMin: Long = 1_500L,
  @Json(name = "target_views_max") val targetViewsMax: Long = 2_500L,
  @Json(name = "target_impressions_min") val targetImpressionsMin: Long = 2_200L,
  @Json(name = "target_impressions_max") val targetImpressionsMax: Long = 3_800L,
  @Json(name = "target_engagement_min") val targetEngagementMin: Long = 120L,
  @Json(name = "target_engagement_max") val targetEngagementMax: Long = 240L,
  @Json(name = "default_duration_days") val defaultDurationDays: Int = 3,
  @Json(name = "is_active") val isActive: Boolean = true,
  val version: Long = 1L,
)

@JsonClass(generateAdapter = true)
data class CampaignTiersResponseDto(
  val tiers: List<CampaignTierDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CampaignQuoteRequestDto(
  @Json(name = "goal_type") val goalType: String,
  @Json(name = "tier_code") val tierCode: String,
  @Json(name = "item_count") val itemCount: Int,
  @Json(name = "duration_days") val durationDays: Int = 0,
)

@JsonClass(generateAdapter = true)
data class CampaignQuoteResponseDto(
  @Json(name = "tier_code") val tierCode: String = "A",
  @Json(name = "tier_label") val tierLabel: String = "Starter",
  @Json(name = "tier_version") val tierVersion: Long = 1L,
  @Json(name = "item_count") val itemCount: Int = 1,
  @Json(name = "duration_days") val durationDays: Int = 3,
  @Json(name = "unit_kes_minor") val unitKesMinor: Long = 10_000L,
  @Json(name = "total_kes_minor") val totalKesMinor: Long = 10_000L,
  @Json(name = "display_currency") val displayCurrency: String = "KES",
  @Json(name = "display_symbol") val displaySymbol: String = "KSh",
  @Json(name = "unit_display_formatted") val unitDisplayFormatted: String = "KSh 100",
  @Json(name = "total_display_formatted") val totalDisplayFormatted: String = "KSh 100",
  @Json(name = "paystack_currency") val paystackCurrency: String = "KES",
  @Json(name = "paystack_formatted") val paystackFormatted: String = "KSh 100",
  @Json(name = "paypal_currency") val paypalCurrency: String = "USD",
  @Json(name = "paypal_formatted") val paypalFormatted: String = "$0.78",
  @Json(name = "target_views_min") val targetViewsMin: Long = 1_500L,
  @Json(name = "target_views_max") val targetViewsMax: Long = 2_500L,
  @Json(name = "target_impressions_min") val targetImpressionsMin: Long = 2_200L,
  @Json(name = "target_impressions_max") val targetImpressionsMax: Long = 3_800L,
  @Json(name = "target_engagement_min") val targetEngagementMin: Long = 120L,
  @Json(name = "target_engagement_max") val targetEngagementMax: Long = 240L,
)

@JsonClass(generateAdapter = true)
data class CampaignFormFieldDto(
  val key: String = "",
  val label: String = "",
  val type: String = "text",
  val required: Boolean = true,
  val options: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CampaignGoalConfigDto(
  @Json(name = "delivery_pacing") val deliveryPacing: String = "",
  @Json(name = "skip_if_watched") val skipIfWatched: Boolean = false,
  @Json(name = "engagement_focus") val engagementFocus: String = "",
  @Json(name = "pinned_prompt") val pinnedPrompt: String = "",
  @Json(name = "comment_filter") val commentFilter: Boolean = false,
  @Json(name = "highlight_line") val highlightLine: String = "",
  @Json(name = "target_series_id") val targetSeriesId: String = "",
  @Json(name = "start_from_episode_1") val startFromEpisode1: Boolean = false,
  @Json(name = "destination_url") val destinationUrl: String = "",
  @Json(name = "product_name") val productName: String = "",
  @Json(name = "product_price") val productPrice: String = "",
  @Json(name = "promo_code") val promoCode: String = "",
  @Json(name = "enable_utm") val enableUtm: Boolean = false,
  @Json(name = "app_name") val appName: String = "",
  @Json(name = "play_store_url") val playStoreUrl: String = "",
  @Json(name = "app_store_url") val appStoreUrl: String = "",
  @Json(name = "response_mode") val responseMode: String = "",
  @Json(name = "service_title") val serviceTitle: String = "",
  @Json(name = "available_slots") val availableSlots: String = "",
  @Json(name = "form_headline") val formHeadline: String = "",
  @Json(name = "form_fields") val formFields: List<CampaignFormFieldDto> = emptyList(),
  @Json(name = "require_consent") val requireConsent: Boolean = false,
  @Json(name = "contact_mode") val contactMode: String = "",
  @Json(name = "phone_e164") val phoneE164: String = "",
  @Json(name = "whatsapp_message") val whatsAppMessage: String = "",
  @Json(name = "business_hours") val businessHours: String = "",
  @Json(name = "cta_label") val ctaLabel: String = "",
)

@JsonClass(generateAdapter = true)
data class CampaignItemDto(
  @Json(name = "item_key") val itemKey: String = "",
  @Json(name = "item_kind") val itemKind: String = "",
  @Json(name = "post_id") val postId: String = "",
  @Json(name = "series_id") val seriesId: String = "",
  @Json(name = "external_url") val externalUrl: String = "",
  @Json(name = "thumbnail_url") val thumbnailUrl: String = "",
  val title: String = "",
)

@JsonClass(generateAdapter = true)
data class CampaignDto(
  @Json(name = "campaign_id") val campaignId: String = "",
  @Json(name = "owner_user_id") val ownerUserId: String = "",
  @Json(name = "goal_type") val goalType: String = "video_views",
  @Json(name = "content_source") val contentSource: String = "posts",
  val status: String = "draft",
  @Json(name = "tier_code") val tierCode: String = "A",
  @Json(name = "tier_version_snapshot") val tierVersionSnapshot: Long = 1L,
  @Json(name = "unit_kes_minor_snapshot") val unitKesMinorSnapshot: Long = 10_000L,
  @Json(name = "item_count") val itemCount: Int = 1,
  @Json(name = "total_kes_minor_snapshot") val totalKesMinorSnapshot: Long = 10_000L,
  @Json(name = "display_currency") val displayCurrency: String = "KES",
  @Json(name = "display_formatted") val displayFormatted: String = "KSh 100",
  @Json(name = "target_views_min") val targetViewsMin: Long = 1_500L,
  @Json(name = "target_views_max") val targetViewsMax: Long = 2_500L,
  @Json(name = "target_impressions_min") val targetImpressionsMin: Long = 2_200L,
  @Json(name = "target_impressions_max") val targetImpressionsMax: Long = 3_800L,
  @Json(name = "target_engagement_min") val targetEngagementMin: Long = 120L,
  @Json(name = "target_engagement_max") val targetEngagementMax: Long = 240L,
  @Json(name = "duration_days") val durationDays: Int = 3,
  @Json(name = "target_region") val targetRegion: String = "",
  @Json(name = "goal_config") val goalConfig: CampaignGoalConfigDto = CampaignGoalConfigDto(),
  val items: List<CampaignItemDto> = emptyList(),
  @Json(name = "rejection_reason") val rejectionReason: String = "",
  @Json(name = "submitted_for_review_at_ms") val submittedForReviewAtMs: Long = 0L,
  @Json(name = "approved_at_ms") val approvedAtMs: Long = 0L,
  @Json(name = "expires_at_ms") val expiresAtMs: Long = 0L,
  @Json(name = "renewal_count") val renewalCount: Int = 0,
  @Json(name = "updated_at_ms") val updatedAtMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class CampaignListResponseDto(
  val items: List<CampaignDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class SaveCampaignRequestDto(
  @Json(name = "goal_type") val goalType: String,
  @Json(name = "content_source") val contentSource: String,
  @Json(name = "tier_code") val tierCode: String,
  @Json(name = "post_ids") val postIds: List<String> = emptyList(),
  @Json(name = "series_ids") val seriesIds: List<String> = emptyList(),
  @Json(name = "external_urls") val externalUrls: List<String> = emptyList(),
  @Json(name = "duration_days") val durationDays: Int = 0,
  @Json(name = "target_region") val targetRegion: String = "",
  @Json(name = "goal_config") val goalConfig: CampaignGoalConfigDto,
)

@JsonClass(generateAdapter = true)
data class CampaignCheckoutRequestDto(
  val provider: String,
  @Json(name = "idempotency_key") val idempotencyKey: String,
  @Json(name = "expected_tier_version") val expectedTierVersion: Long = 0L,
  @Json(name = "tier_code") val tierCode: String = "",
  @Json(name = "duration_days") val durationDays: Int = 0,
)

@JsonClass(generateAdapter = true)
data class CampaignPaymentIntentDto(
  @Json(name = "intent_id") val intentId: String = "",
  @Json(name = "campaign_id") val campaignId: String = "",
  @Json(name = "intent_kind") val intentKind: String = "initial",
  val reference: String = "",
  @Json(name = "tier_code") val tierCode: String = "A",
  @Json(name = "tier_version") val tierVersion: Long = 1L,
  @Json(name = "duration_days") val durationDays: Int = 3,
  @Json(name = "display_formatted") val displayFormatted: String = "",
  @Json(name = "settlement_currency") val settlementCurrency: String = "KES",
  @Json(name = "settlement_formatted") val settlementFormatted: String = "",
  val provider: String = "paystack",
  @Json(name = "checkout_url") val checkoutUrl: String = "",
  val status: String = "pending",
)

@JsonClass(generateAdapter = true)
data class CampaignIntentStatusResponseDto(
  val intent: CampaignPaymentIntentDto = CampaignPaymentIntentDto(),
  val campaign: CampaignDto = CampaignDto(),
)

@JsonClass(generateAdapter = true)
data class CampaignMetricPointDto(
  @Json(name = "day_key") val dayKey: String = "",
  val impressions: Long = 0L,
  val views: Long = 0L,
  val reach: Long = 0L,
  val likes: Long = 0L,
  val comments: Long = 0L,
  val follows: Long = 0L,
  val clicks: Long = 0L,
  val leads: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class CampaignAnalyticsResponseDto(
  val campaign: CampaignDto = CampaignDto(),
  val range: String = "7d",
  @Json(name = "total_impressions") val totalImpressions: Long = 0L,
  @Json(name = "total_views") val totalViews: Long = 0L,
  @Json(name = "total_reach") val totalReach: Long = 0L,
  @Json(name = "total_likes") val totalLikes: Long = 0L,
  @Json(name = "total_comments") val totalComments: Long = 0L,
  @Json(name = "total_engagement") val totalEngagement: Long = 0L,
  @Json(name = "total_follows") val totalFollows: Long = 0L,
  @Json(name = "total_link_clicks") val totalLinkClicks: Long = 0L,
  @Json(name = "total_store_clicks") val totalStoreClicks: Long = 0L,
  @Json(name = "total_form_submissions") val totalFormSubmissions: Long = 0L,
  @Json(name = "total_whatsapp_taps") val totalWhatsAppTaps: Long = 0L,
  @Json(name = "total_call_taps") val totalCallTaps: Long = 0L,
  @Json(name = "views_progress_pct") val viewsProgressPct: Double = 0.0,
  @Json(name = "impressions_progress_pct") val impressionsProgressPct: Double = 0.0,
  @Json(name = "engagement_progress_pct") val engagementProgressPct: Double = 0.0,
  @Json(name = "remaining_seconds") val remainingSeconds: Long = 0L,
  val series: List<CampaignMetricPointDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CampaignFormSubmissionDto(
  @Json(name = "submission_id") val submissionId: String = "",
  @Json(name = "submission_kind") val submissionKind: String = "application",
  val answers: Map<String, String> = emptyMap(),
  @Json(name = "created_at_ms") val createdAtMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class CampaignSubmissionsResponseDto(
  val items: List<CampaignFormSubmissionDto> = emptyList(),
)
