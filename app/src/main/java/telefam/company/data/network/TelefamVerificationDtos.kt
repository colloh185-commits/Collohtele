package telefam.company.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class VerificationTierQuoteDto(
  val code: String = "basic",
  val label: String = "Basic",
  @Json(name = "badge_color") val badgeColor: String = "grey",
  @Json(name = "is_free") val isFree: Boolean = false,
  @Json(name = "never_expires") val neverExpires: Boolean = false,
  @Json(name = "is_popular") val isPopular: Boolean = false,
  val perks: List<String> = emptyList(),
  val version: Long = 1L,
  @Json(name = "display_currency") val displayCurrency: String = "KES",
  @Json(name = "display_symbol") val displaySymbol: String = "KSh",
  @Json(name = "monthly_kes_minor") val monthlyKesMinor: Long = 0L,
  @Json(name = "annual_kes_minor") val annualKesMinor: Long = 0L,
  @Json(name = "monthly_formatted") val monthlyFormatted: String = "Free",
  @Json(name = "annual_formatted") val annualFormatted: String = "Free",
  @Json(name = "annual_save_percent") val annualSavePercent: Int = 0,
  @Json(name = "paystack_monthly_formatted") val paystackMonthlyFormatted: String = "",
  @Json(name = "paystack_annual_formatted") val paystackAnnualFormatted: String = "",
  @Json(name = "paypal_monthly_formatted") val payPalMonthlyFormatted: String = "",
  @Json(name = "paypal_annual_formatted") val payPalAnnualFormatted: String = "",
)

@JsonClass(generateAdapter = true)
data class UserVerificationStateDto(
  @Json(name = "user_id") val userId: String = "",
  @Json(name = "verification_tier") val verificationTier: String = "none",
  @Json(name = "badge_color") val badgeColor: String = "none",
  @Json(name = "application_id") val applicationId: String = "",
  @Json(name = "billing_cycle") val billingCycle: String = "none",
  @Json(name = "auto_renew") val autoRenew: Boolean = false,
  @Json(name = "never_expires") val neverExpires: Boolean = false,
  @Json(name = "approved_at_ms") val approvedAtMs: Long = 0L,
  @Json(name = "expires_at_ms") val expiresAtMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class VerificationApplicationDto(
  @Json(name = "application_id") val applicationId: String = "",
  @Json(name = "tier_code") val tierCode: String = "basic",
  @Json(name = "badge_color") val badgeColor: String = "grey",
  @Json(name = "billing_cycle") val billingCycle: String = "none",
  val status: String = "none",
  @Json(name = "payment_settled") val paymentSettled: Boolean = false,
  @Json(name = "tier_version_snap") val tierVersionSnap: Long = 1L,
  @Json(name = "display_currency") val displayCurrency: String = "KES",
  @Json(name = "display_formatted") val displayFormatted: String = "Free",
  @Json(name = "doc_type") val docType: String = "",
  @Json(name = "ai_decision") val aiDecision: String = "",
  @Json(name = "ai_summary") val aiSummary: String = "",
  @Json(name = "rejection_reason") val rejectionReason: String = "",
  @Json(name = "retry_count") val retryCount: Int = 0,
  @Json(name = "auto_renew") val autoRenew: Boolean = false,
  @Json(name = "submitted_at_ms") val submittedAtMs: Long = 0L,
  @Json(name = "approved_at_ms") val approvedAtMs: Long = 0L,
  @Json(name = "expires_at_ms") val expiresAtMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class VerificationOverviewResponseDto(
  val state: UserVerificationStateDto = UserVerificationStateDto(),
  val application: VerificationApplicationDto? = null,
  val tiers: List<VerificationTierQuoteDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class StartVerificationRequestDto(
  @Json(name = "tier_code") val tierCode: String,
  @Json(name = "billing_cycle") val billingCycle: String,
  @Json(name = "country_iso") val countryIso: String = "",
)

@JsonClass(generateAdapter = true)
data class VerificationCheckoutRequestDto(
  val provider: String,
  @Json(name = "idempotency_key") val idempotencyKey: String,
  @Json(name = "expected_tier_version") val expectedTierVersion: Long = 0L,
  @Json(name = "country_iso") val countryIso: String = "",
)

@JsonClass(generateAdapter = true)
data class VerificationPaymentIntentDto(
  @Json(name = "intent_id") val intentId: String = "",
  @Json(name = "application_id") val applicationId: String = "",
  @Json(name = "intent_kind") val intentKind: String = "initial",
  @Json(name = "tier_code") val tierCode: String = "creator",
  @Json(name = "billing_cycle") val billingCycle: String = "monthly",
  val reference: String = "",
  @Json(name = "display_formatted") val displayFormatted: String = "",
  @Json(name = "settlement_currency") val settlementCurrency: String = "KES",
  @Json(name = "settlement_formatted") val settlementFormatted: String = "",
  val provider: String = "paystack",
  @Json(name = "checkout_url") val checkoutUrl: String = "",
  val status: String = "pending",
)

@JsonClass(generateAdapter = true)
data class VerificationIntentStatusResponseDto(
  val intent: VerificationPaymentIntentDto = VerificationPaymentIntentDto(),
  val application: VerificationApplicationDto = VerificationApplicationDto(),
  val state: UserVerificationStateDto = UserVerificationStateDto(),
)

@JsonClass(generateAdapter = true)
data class SubmitVerificationDocsRequestDto(
  @Json(name = "doc_type") val docType: String,
  @Json(name = "selfie_base64") val selfieBase64: String,
  @Json(name = "id_front_base64") val idFrontBase64: String,
  @Json(name = "id_back_base64") val idBackBase64: String = "",
)

@JsonClass(generateAdapter = true)
data class SubmitVerificationDocsResponseDto(
  val application: VerificationApplicationDto = VerificationApplicationDto(),
  val state: UserVerificationStateDto = UserVerificationStateDto(),
)

@JsonClass(generateAdapter = true)
data class VerificationBadgeEntryDto(
  val tier: String = "none",
  val color: String = "none",
)

@JsonClass(generateAdapter = true)
data class BatchVerificationBadgesResponseDto(
  val badges: Map<String, VerificationBadgeEntryDto> = emptyMap(),
)
