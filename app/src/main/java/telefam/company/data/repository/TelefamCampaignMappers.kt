package telefam.company.data.repository

import telefam.company.core.CampaignAnalyticsModel
import telefam.company.core.CampaignAnalyticsRange
import telefam.company.core.CampaignContentSelectionItem
import telefam.company.core.CampaignContentSource
import telefam.company.core.CampaignFormField
import telefam.company.core.CampaignFormSubmissionModel
import telefam.company.core.CampaignGoalConfig
import telefam.company.core.CampaignGoalType
import telefam.company.core.CampaignMetricPoint
import telefam.company.core.CampaignModel
import telefam.company.core.CampaignPaymentIntentModel
import telefam.company.core.CampaignQuoteModel
import telefam.company.core.CampaignStatus
import telefam.company.core.CampaignTierModel
import telefam.company.core.CreatorSeriesModel
import telefam.company.data.network.CampaignAnalyticsResponseDto
import telefam.company.data.network.CampaignDto
import telefam.company.data.network.CampaignFormFieldDto
import telefam.company.data.network.CampaignFormSubmissionDto
import telefam.company.data.network.CampaignGoalConfigDto
import telefam.company.data.network.CampaignPaymentIntentDto
import telefam.company.data.network.CampaignQuoteResponseDto
import telefam.company.data.network.CampaignTierDto
import telefam.company.data.network.CreatorSeriesDto

internal fun mapCreatorSeriesDto(dto: CreatorSeriesDto, resolveUrl: (String) -> String): CreatorSeriesModel =
  CreatorSeriesModel(
    seriesId = dto.seriesId,
    creatorId = dto.creatorId,
    title = dto.title,
    description = dto.description,
    coverUrl = dto.coverUrl.ifBlank { "" }.let { if (it.isNotBlank()) resolveUrl(it) else "" },
    postIds = dto.postIds,
    episodeCount = dto.episodeCount,
    followerCount = dto.followerCount,
  )

internal fun mapCampaignTierDto(dto: CampaignTierDto): CampaignTierModel =
  CampaignTierModel(
    code = dto.code,
    label = dto.label,
    sortOrder = dto.sortOrder,
    unitAmountKesMinor = dto.unitAmountKesMinor,
    displayCurrency = dto.displayCurrency,
    displaySymbol = dto.displaySymbol,
    displayMinor = dto.displayMinor,
    displayFormatted = dto.displayFormatted,
    targetViewsMin = dto.targetViewsMin,
    targetViewsMax = dto.targetViewsMax,
    targetImpressionsMin = dto.targetImpressionsMin,
    targetImpressionsMax = dto.targetImpressionsMax,
    targetEngagementMin = dto.targetEngagementMin,
    targetEngagementMax = dto.targetEngagementMax,
    defaultDurationDays = dto.defaultDurationDays,
    isActive = dto.isActive,
    version = dto.version,
  )

internal fun mapCampaignQuoteDto(dto: CampaignQuoteResponseDto): CampaignQuoteModel =
  CampaignQuoteModel(
    tierCode = dto.tierCode,
    tierLabel = dto.tierLabel,
    tierVersion = dto.tierVersion,
    itemCount = dto.itemCount,
    durationDays = dto.durationDays,
    unitKesMinor = dto.unitKesMinor,
    totalKesMinor = dto.totalKesMinor,
    displayCurrency = dto.displayCurrency,
    displaySymbol = dto.displaySymbol,
    unitDisplayFormatted = dto.unitDisplayFormatted,
    totalDisplayFormatted = dto.totalDisplayFormatted,
    paystackCurrency = dto.paystackCurrency,
    paystackFormatted = dto.paystackFormatted,
    payPalCurrency = dto.paypalCurrency,
    payPalFormatted = dto.paypalFormatted,
    targetViewsMin = dto.targetViewsMin,
    targetViewsMax = dto.targetViewsMax,
    targetImpressionsMin = dto.targetImpressionsMin,
    targetImpressionsMax = dto.targetImpressionsMax,
    targetEngagementMin = dto.targetEngagementMin,
    targetEngagementMax = dto.targetEngagementMax,
  )

internal fun CampaignGoalConfig.toDto(): CampaignGoalConfigDto = CampaignGoalConfigDto(
  deliveryPacing = deliveryPacing,
  skipIfWatched = skipIfWatched,
  engagementFocus = engagementFocus,
  pinnedPrompt = pinnedPrompt,
  commentFilter = commentFilter,
  highlightLine = highlightLine,
  targetSeriesId = targetSeriesId,
  startFromEpisode1 = startFromEpisode1,
  destinationUrl = destinationUrl,
  productName = productName,
  productPrice = productPrice,
  promoCode = promoCode,
  enableUtm = enableUtm,
  appName = appName,
  playStoreUrl = playStoreUrl,
  appStoreUrl = appStoreUrl,
  responseMode = responseMode,
  serviceTitle = serviceTitle,
  availableSlots = availableSlots,
  formHeadline = formHeadline,
  formFields = formFields.map {
    CampaignFormFieldDto(it.key, it.label, it.type, it.required, it.options)
  },
  requireConsent = requireConsent,
  contactMode = contactMode,
  phoneE164 = phoneE164,
  whatsAppMessage = whatsAppMessage,
  businessHours = businessHours,
  ctaLabel = ctaLabel,
)

internal fun CampaignGoalConfigDto.toModel(): CampaignGoalConfig = CampaignGoalConfig(
  deliveryPacing = deliveryPacing.ifBlank { "standard" },
  skipIfWatched = skipIfWatched,
  engagementFocus = engagementFocus.ifBlank { "balanced" },
  pinnedPrompt = pinnedPrompt,
  commentFilter = commentFilter,
  highlightLine = highlightLine,
  targetSeriesId = targetSeriesId,
  startFromEpisode1 = startFromEpisode1,
  destinationUrl = destinationUrl,
  productName = productName,
  productPrice = productPrice,
  promoCode = promoCode,
  enableUtm = enableUtm,
  appName = appName,
  playStoreUrl = playStoreUrl,
  appStoreUrl = appStoreUrl,
  responseMode = responseMode.ifBlank { "external_link" },
  serviceTitle = serviceTitle,
  availableSlots = availableSlots,
  formHeadline = formHeadline,
  formFields = formFields.map {
    CampaignFormField(it.key, it.label, it.type, it.required, it.options)
  },
  requireConsent = requireConsent,
  contactMode = contactMode.ifBlank { "whatsapp" },
  phoneE164 = phoneE164,
  whatsAppMessage = whatsAppMessage,
  businessHours = businessHours,
  ctaLabel = ctaLabel,
)

internal fun mapCampaignDto(dto: CampaignDto, resolveUrl: (String) -> String): CampaignModel =
  CampaignModel(
    campaignId = dto.campaignId,
    ownerUserId = dto.ownerUserId,
    goalType = CampaignGoalType.fromApi(dto.goalType),
    contentSource = CampaignContentSource.fromApi(dto.contentSource),
    status = CampaignStatus.fromApi(dto.status),
    tierCode = dto.tierCode,
    tierVersionSnapshot = dto.tierVersionSnapshot,
    unitKesMinorSnapshot = dto.unitKesMinorSnapshot,
    itemCount = dto.itemCount,
    totalKesMinorSnapshot = dto.totalKesMinorSnapshot,
    displayCurrency = dto.displayCurrency,
    displayFormatted = dto.displayFormatted,
    targetViewsMin = dto.targetViewsMin,
    targetViewsMax = dto.targetViewsMax,
    targetImpressionsMin = dto.targetImpressionsMin,
    targetImpressionsMax = dto.targetImpressionsMax,
    targetEngagementMin = dto.targetEngagementMin,
    targetEngagementMax = dto.targetEngagementMax,
    durationDays = dto.durationDays,
    targetRegion = dto.targetRegion,
    goalConfig = dto.goalConfig.toModel(),
    items = dto.items.map {
      CampaignContentSelectionItem(
        itemKey = it.itemKey,
        itemKind = it.itemKind,
        postId = it.postId,
        seriesId = it.seriesId,
        externalUrl = it.externalUrl,
        thumbnailUrl = it.thumbnailUrl.takeIf { u -> u.isNotBlank() }?.let(resolveUrl).orEmpty(),
        title = it.title,
      )
    },
    rejectionReason = dto.rejectionReason,
    submittedForReviewAtMs = dto.submittedForReviewAtMs,
    approvedAtMs = dto.approvedAtMs,
    expiresAtMs = dto.expiresAtMs,
    renewalCount = dto.renewalCount,
    updatedAtMs = dto.updatedAtMs,
  )

internal fun mapCampaignIntentDto(dto: CampaignPaymentIntentDto): CampaignPaymentIntentModel =
  CampaignPaymentIntentModel(
    intentId = dto.intentId,
    campaignId = dto.campaignId,
    intentKind = dto.intentKind,
    reference = dto.reference,
    tierCode = dto.tierCode,
    tierVersion = dto.tierVersion,
    durationDays = dto.durationDays,
    displayFormatted = dto.displayFormatted,
    settlementCurrency = dto.settlementCurrency,
    settlementFormatted = dto.settlementFormatted,
    provider = dto.provider,
    checkoutUrl = dto.checkoutUrl,
    status = dto.status,
  )

internal fun mapCampaignAnalyticsDto(dto: CampaignAnalyticsResponseDto, resolveUrl: (String) -> String): CampaignAnalyticsModel =
  CampaignAnalyticsModel(
    campaign = mapCampaignDto(dto.campaign, resolveUrl),
    range = CampaignAnalyticsRange.entries.firstOrNull { it.apiValue == dto.range } ?: CampaignAnalyticsRange.D7,
    totalImpressions = dto.totalImpressions,
    totalViews = dto.totalViews,
    totalReach = dto.totalReach,
    totalLikes = dto.totalLikes,
    totalComments = dto.totalComments,
    totalEngagement = dto.totalEngagement,
    totalFollows = dto.totalFollows,
    totalLinkClicks = dto.totalLinkClicks,
    totalStoreClicks = dto.totalStoreClicks,
    totalFormSubmissions = dto.totalFormSubmissions,
    totalWhatsAppTaps = dto.totalWhatsAppTaps,
    totalCallTaps = dto.totalCallTaps,
    viewsProgressPct = dto.viewsProgressPct,
    impressionsProgressPct = dto.impressionsProgressPct,
    engagementProgressPct = dto.engagementProgressPct,
    remainingSeconds = dto.remainingSeconds,
    series = dto.series.map {
      CampaignMetricPoint(it.dayKey, it.impressions, it.views, it.reach, it.likes, it.comments, it.follows, it.clicks, it.leads)
    },
  )

internal fun mapCampaignSubmissionDto(dto: CampaignFormSubmissionDto): CampaignFormSubmissionModel =
  CampaignFormSubmissionModel(
    submissionId = dto.submissionId,
    submissionKind = dto.submissionKind,
    answers = dto.answers,
    createdAtMs = dto.createdAtMs,
  )
