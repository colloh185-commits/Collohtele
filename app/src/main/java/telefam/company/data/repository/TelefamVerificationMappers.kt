package telefam.company.data.repository

import telefam.company.core.UserVerificationStateModel
import telefam.company.core.VerificationApplicationModel
import telefam.company.core.VerificationBillingCycle
import telefam.company.core.VerificationPaymentIntentModel
import telefam.company.core.VerificationStatus
import telefam.company.core.VerificationTier
import telefam.company.core.VerificationTierQuote
import telefam.company.data.network.UserVerificationStateDto
import telefam.company.data.network.VerificationApplicationDto
import telefam.company.data.network.VerificationPaymentIntentDto
import telefam.company.data.network.VerificationTierQuoteDto

internal fun mapVerificationTierDto(dto: VerificationTierQuoteDto): VerificationTierQuote =
  VerificationTierQuote(
    code = VerificationTier.fromApi(dto.code),
    label = dto.label,
    badgeColor = dto.badgeColor,
    isFree = dto.isFree,
    neverExpires = dto.neverExpires,
    isPopular = dto.isPopular,
    perks = dto.perks,
    version = dto.version,
    displayCurrency = dto.displayCurrency,
    displaySymbol = dto.displaySymbol,
    monthlyKesMinor = dto.monthlyKesMinor,
    annualKesMinor = dto.annualKesMinor,
    monthlyFormatted = dto.monthlyFormatted,
    annualFormatted = dto.annualFormatted,
    annualSavePercent = dto.annualSavePercent,
    paystackMonthlyFormatted = dto.paystackMonthlyFormatted,
    paystackAnnualFormatted = dto.paystackAnnualFormatted,
    payPalMonthlyFormatted = dto.payPalMonthlyFormatted,
    payPalAnnualFormatted = dto.payPalAnnualFormatted,
  )

internal fun mapUserVerificationStateDto(dto: UserVerificationStateDto): UserVerificationStateModel =
  UserVerificationStateModel(
    userId = dto.userId,
    tier = VerificationTier.fromApi(dto.verificationTier),
    badgeColor = dto.badgeColor,
    applicationId = dto.applicationId,
    billingCycle = VerificationBillingCycle.fromApi(dto.billingCycle),
    autoRenew = dto.autoRenew,
    neverExpires = dto.neverExpires,
    approvedAtMs = dto.approvedAtMs,
    expiresAtMs = dto.expiresAtMs,
  )

internal fun mapVerificationApplicationDto(dto: VerificationApplicationDto): VerificationApplicationModel =
  VerificationApplicationModel(
    applicationId = dto.applicationId,
    tier = VerificationTier.fromApi(dto.tierCode),
    badgeColor = dto.badgeColor,
    billingCycle = VerificationBillingCycle.fromApi(dto.billingCycle),
    status = VerificationStatus.fromApi(dto.status),
    paymentSettled = dto.paymentSettled,
    tierVersionSnap = dto.tierVersionSnap,
    displayCurrency = dto.displayCurrency,
    displayFormatted = dto.displayFormatted,
    docType = dto.docType,
    aiDecision = dto.aiDecision,
    aiSummary = dto.aiSummary,
    rejectionReason = dto.rejectionReason,
    retryCount = dto.retryCount,
    autoRenew = dto.autoRenew,
    submittedAtMs = dto.submittedAtMs,
    approvedAtMs = dto.approvedAtMs,
    expiresAtMs = dto.expiresAtMs,
  )

internal fun mapVerificationIntentDto(dto: VerificationPaymentIntentDto): VerificationPaymentIntentModel =
  VerificationPaymentIntentModel(
    intentId = dto.intentId,
    applicationId = dto.applicationId,
    intentKind = dto.intentKind,
    tier = VerificationTier.fromApi(dto.tierCode),
    billingCycle = VerificationBillingCycle.fromApi(dto.billingCycle),
    reference = dto.reference,
    displayFormatted = dto.displayFormatted,
    settlementCurrency = dto.settlementCurrency,
    settlementFormatted = dto.settlementFormatted,
    provider = dto.provider,
    checkoutUrl = dto.checkoutUrl,
    status = dto.status,
  )
