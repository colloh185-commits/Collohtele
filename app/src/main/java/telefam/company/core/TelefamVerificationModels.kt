package telefam.company.core

enum class VerificationTier(
  val apiValue: String,
  val label: String,
  val badgeColorKey: String,
) {
  NONE("none", "Regular Account", "none"),
  BASIC("basic", "Basic", "grey"),
  CREATOR("creator", "Creator", "red"),
  PRO("pro", "Pro", "gold");

  val isVerified: Boolean
    get() = this != NONE

  val statusPillLabel: String
    get() = when (this) {
      NONE -> "Regular Account"
      BASIC -> "Basic Verified"
      CREATOR -> "Creator Verified"
      PRO -> "Pro Verified"
    }

  companion object {
    fun fromApi(raw: String?): VerificationTier =
      entries.firstOrNull { it.apiValue.equals(raw?.trim(), ignoreCase = true) } ?: NONE
  }
}

enum class VerificationBillingCycle(val apiValue: String, val label: String) {
  NONE("none", ""),
  MONTHLY("monthly", "Monthly"),
  ANNUAL("annual", "Annual");

  companion object {
    fun fromApi(raw: String?): VerificationBillingCycle =
      entries.firstOrNull { it.apiValue.equals(raw?.trim(), ignoreCase = true) } ?: MONTHLY
  }
}

enum class VerificationStatus(val apiValue: String, val label: String) {
  NONE("none", "Not Verified"),
  DRAFT("draft", "Draft"),
  AWAITING_PAYMENT("awaiting_payment", "Awaiting Payment"),
  AWAITING_DOCUMENTS("awaiting_documents", "Verification Ready"),
  UNDER_REVIEW("under_review", "Under Review"),
  MANUAL_REVIEW("manual_review", "Manual Review"),
  APPROVED("approved", "Approved"),
  REJECTED("rejected", "Rejected"),
  EXPIRED("expired", "Expired"),
  CANCELLED("cancelled", "Cancelled");

  companion object {
    fun fromApi(raw: String?): VerificationStatus =
      entries.firstOrNull { it.apiValue.equals(raw?.trim(), ignoreCase = true) } ?: NONE
  }
}

enum class VerificationScreenStep {
  OVERVIEW,
  PAYMENT_WAIT,
  SELFIE_INTRO,
  SELFIE_CAMERA,
  SELFIE_COMPLETE,
  DOC_SELECT,
  DOC_SCANNER,
  SUBMITTING,
  STATUS_DETAIL,
}

data class VerificationTierQuote(
  val code: VerificationTier,
  val label: String,
  val badgeColor: String,
  val isFree: Boolean,
  val neverExpires: Boolean,
  val isPopular: Boolean,
  val perks: List<String>,
  val version: Long = 1L,
  val displayCurrency: String = "KES",
  val displaySymbol: String = "KSh",
  val monthlyKesMinor: Long = 0L,
  val annualKesMinor: Long = 0L,
  val monthlyFormatted: String = "Free",
  val annualFormatted: String = "Free",
  val annualSavePercent: Int = 0,
  val paystackMonthlyFormatted: String = "",
  val paystackAnnualFormatted: String = "",
  val payPalMonthlyFormatted: String = "",
  val payPalAnnualFormatted: String = "",
) {
  companion object {
    // Matches migration 020 default seeded values (always refreshed by live GET /v1/verification/overview).
    val seededDefaults: List<VerificationTierQuote> = listOf(
      VerificationTierQuote(
        code = VerificationTier.BASIC,
        label = "Basic",
        badgeColor = "grey",
        isFree = true,
        neverExpires = true,
        isPopular = false,
        perks = listOf("Verified Badge", "More Trust", "Profile Protection"),
        monthlyFormatted = "Free",
        annualFormatted = "Free",
      ),
      VerificationTierQuote(
        code = VerificationTier.CREATOR,
        label = "Creator",
        badgeColor = "red",
        isFree = false,
        neverExpires = false,
        isPopular = true,
        perks = listOf("Verified Badge", "Priority Support", "Monetization Access", "Advanced Features"),
        monthlyKesMinor = 49_900L,
        annualKesMinor = 299_900L,
        monthlyFormatted = "KSh 499",
        annualFormatted = "KSh 2,999",
        annualSavePercent = 50,
      ),
      VerificationTierQuote(
        code = VerificationTier.PRO,
        label = "Pro",
        badgeColor = "gold",
        isFree = false,
        neverExpires = false,
        isPopular = false,
        perks = listOf("Verified Badge", "Priority Support", "Monetization Access", "Advanced Features", "Exclusive Perks"),
        monthlyKesMinor = 99_900L,
        annualKesMinor = 599_900L,
        monthlyFormatted = "KSh 999",
        annualFormatted = "KSh 5,999",
        annualSavePercent = 50,
      ),
    )
  }
}

data class UserVerificationStateModel(
  val userId: String = "",
  val tier: VerificationTier = VerificationTier.NONE,
  val badgeColor: String = "none",
  val applicationId: String = "",
  val billingCycle: VerificationBillingCycle = VerificationBillingCycle.NONE,
  val autoRenew: Boolean = false,
  val neverExpires: Boolean = false,
  val approvedAtMs: Long = 0L,
  val expiresAtMs: Long = 0L,
)

data class VerificationApplicationModel(
  val applicationId: String = "",
  val tier: VerificationTier = VerificationTier.BASIC,
  val badgeColor: String = "grey",
  val billingCycle: VerificationBillingCycle = VerificationBillingCycle.NONE,
  val status: VerificationStatus = VerificationStatus.NONE,
  val paymentSettled: Boolean = false,
  val tierVersionSnap: Long = 1L,
  val displayCurrency: String = "KES",
  val displayFormatted: String = "Free",
  val docType: String = "",
  val aiDecision: String = "",
  val aiSummary: String = "",
  val rejectionReason: String = "",
  val retryCount: Int = 0,
  val autoRenew: Boolean = false,
  val submittedAtMs: Long = 0L,
  val approvedAtMs: Long = 0L,
  val expiresAtMs: Long = 0L,
)

data class VerificationPaymentIntentModel(
  val intentId: String = "",
  val applicationId: String = "",
  val intentKind: String = "initial",
  val tier: VerificationTier = VerificationTier.CREATOR,
  val billingCycle: VerificationBillingCycle = VerificationBillingCycle.MONTHLY,
  val reference: String = "",
  val displayFormatted: String = "",
  val settlementCurrency: String = "KES",
  val settlementFormatted: String = "",
  val provider: String = "paystack",
  val checkoutUrl: String = "",
  val status: String = "pending",
)

data class VerificationFlowUiState(
  val step: VerificationScreenStep = VerificationScreenStep.OVERVIEW,
  val isLoading: Boolean = false,
  val isSubmitting: Boolean = false,
  val isCheckingOut: Boolean = false,
  val isAwaitingWebhook: Boolean = false,
  val isCancelling: Boolean = false,
  val selectedTier: VerificationTier = VerificationTier.CREATOR,
  val selectedCycle: VerificationBillingCycle = VerificationBillingCycle.MONTHLY,
  val tiers: List<VerificationTierQuote> = VerificationTierQuote.seededDefaults,
  val userState: UserVerificationStateModel = UserVerificationStateModel(),
  val activeApplication: VerificationApplicationModel? = null,
  val activeIntent: VerificationPaymentIntentModel? = null,
  val isRenewMode: Boolean = false,
  val showProviderSheet: Boolean = false,
  val showCancelDialog: Boolean = false,
  val capturedSelfieBytes: ByteArray? = null,
  val selectedDocType: String = "national_id",
  val capturedIdFrontBytes: ByteArray? = null,
  val capturedIdBackBytes: ByteArray? = null,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
) {
  val selectedTierQuote: VerificationTierQuote
    get() = tiers.firstOrNull { it.code == selectedTier }
      ?: tiers.firstOrNull()
      ?: VerificationTierQuote.seededDefaults.first()

  val maxAnnualSavePercent: Int
    get() = tiers.filter { !it.isFree }.maxOfOrNull { it.annualSavePercent } ?: 0
}

sealed interface VerificationResult<out T> {
  data class Success<T>(val data: T) : VerificationResult<T>
  data class Error(val message: String, val conflict: Boolean = false, val offline: Boolean = false) : VerificationResult<Nothing>
}
