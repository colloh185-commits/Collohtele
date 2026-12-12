package telefam.company.moderation

import telefam.company.data.model.CountryCatalog
import telefam.company.data.model.CountryDialOption

enum class ModerationAccountStatus(val apiValue: String) {
  ACTIVE("active"),
  SUSPENDED("suspended"),
  UNDER_REVIEW("under_review"),
  RESTORED("restored"),
  PERMANENTLY_DISABLED("permanently_disabled"),
  ;

  companion object {
    fun fromApi(raw: String?): ModerationAccountStatus {
      val clean = raw?.trim()?.lowercase().orEmpty()
      return entries.firstOrNull { it.apiValue == clean } ?: ACTIVE
    }
  }
}

enum class LivenessPoseTarget(
  val apiValue: String,
  val minHoldMs: Long,
  val minYawDeg: Float,
  val minPitchDeg: Float,
) {
  TURN_RIGHT("turn_right", 600L, 14f, 0f),
  TURN_LEFT("turn_left", 600L, 14f, 0f),
  LOOK_UP("look_up", 600L, 0f, 10f),
  ;

  companion object {
    fun fromApi(raw: String?): LivenessPoseTarget {
      val clean = raw?.trim()?.lowercase().orEmpty()
      return entries.firstOrNull { it.apiValue == clean } ?: TURN_RIGHT
    }
  }
}

enum class IdentityDocumentChoice(
  val apiValue: String,
  val requiresBackSide: Boolean,
) {
  NATIONAL_ID("national_id", true),
  PASSPORT("passport", false),
  DRIVERS_LICENSE("drivers_license", true),
  RESIDENCE_PERMIT("residence_permit", true),
}

enum class AppealFlowStep {
  NONE,
  PHONE_VERIFY,
  LIVENESS_INTRO,
  LIVENESS_CAMERA,
  LIVENESS_COMPLETE,
  DOC_SELECT,
  DOC_CAMERA,
  SUBMITTING,
  UNDER_REVIEW,
}

data class ViolationItem(
  val id: String,
  val category: String,
  val reason: String,
  val severityWeight: Double,
  val createdAtMs: Long,
)

data class ModerationStatusSnapshot(
  val userId: String = "",
  val status: ModerationAccountStatus = ModerationAccountStatus.ACTIVE,
  val riskScore: Double = 0.0,
  val threshold: Double = 75.0,
  val isRestricted: Boolean = false,
  val suspendedAtMs: Long = 0L,
  val primaryReason: String = "",
  val violationSummary: List<ViolationItem> = emptyList(),
  val appealsUsed: Int = 0,
  val maxAppeals: Int = 2,
  val canAppeal: Boolean = false,
  val canRetryFinal: Boolean = false,
  val lastRejectionReason: String = "",
  val activeAppealId: String = "",
  val appealSubmittedAtMs: Long = 0L,
  val restoredAtMs: Long = 0L,
  val disabledAtMs: Long = 0L,
  val showRestoredWelcome: Boolean = false,
  val version: Long = 0L,
  val updatedAtMs: Long = 0L,
  val signature: String = "",
) {
  val requiresModerationGate: Boolean
    get() = isRestricted ||
      status == ModerationAccountStatus.SUSPENDED ||
      status == ModerationAccountStatus.UNDER_REVIEW ||
      status == ModerationAccountStatus.PERMANENTLY_DISABLED ||
      showRestoredWelcome
}

data class LivenessStepSpec(
  val stepIndex: Int,
  val pose: LivenessPoseTarget,
  val minHoldMs: Long,
  val minYawDeg: Float,
  val minPitchDeg: Float,
  val completed: Boolean,
)

data class ModerationUiState(
  val snapshot: ModerationStatusSnapshot = ModerationStatusSnapshot(),
  val isSyncingStatus: Boolean = false,
  val showViolationDetails: Boolean = false,
  val appealStep: AppealFlowStep = AppealFlowStep.NONE,

  // Step 1: Phone SMS OTP
  val selectedCountry: CountryDialOption = CountryCatalog.defaultCountry,
  val countrySearchQuery: String = "",
  val phoneDigits: String = "",
  val phoneOtpCode: String = "",
  val phoneOtpSent: Boolean = false,
  val phoneCooldownSec: Long = 0L,
  val isSendingPhoneOtp: Boolean = false,
  val isVerifyingPhoneOtp: Boolean = false,
  val verifiedPhoneToken: String = "",

  // Step 2: Live Face Liveness
  val isStartingLiveness: Boolean = false,
  val livenessChallengeId: String = "",
  val livenessSteps: List<LivenessStepSpec> = emptyList(),
  val currentLivenessStepIndex: Int = 0,
  val isUploadingLivenessStep: Boolean = false,
  val livenessToken: String = "",

  // Step 3: Identity Document (volatile in-memory bytes only — scrubbed on exit/submit)
  val selectedDocType: IdentityDocumentChoice = IdentityDocumentChoice.NATIONAL_ID,
  val scanningBackSide: Boolean = false,
  val docFrontBytes: ByteArray? = null,
  val docBackBytes: ByteArray? = null,
  val docExplanation: String = "",
  val isFlashEnabled: Boolean = false,
  val useFrontDocCamera: Boolean = false,

  // Submission & feedback
  val isSubmittingAppeal: Boolean = false,
  val isAcknowledgingRestore: Boolean = false,
  val errorMessage: String? = null,
  val statusMessage: String? = null,
) {
  val activeLivenessStep: LivenessStepSpec?
    get() = livenessSteps.getOrNull(currentLivenessStepIndex)

  fun scrubbedDocCopy(): ModerationUiState {
    docFrontBytes?.fill(0)
    docBackBytes?.fill(0)
    return copy(docFrontBytes = null, docBackBytes = null, scanningBackSide = false)
  }
}

sealed class ModerationActionResult<out T> {
  data class Success<T>(val data: T) : ModerationActionResult<T>()
  data class Failure(
    val message: String,
    val code: String = "",
    val cooldownSeconds: Long = 0L,
  ) : ModerationActionResult<Nothing>()
}
