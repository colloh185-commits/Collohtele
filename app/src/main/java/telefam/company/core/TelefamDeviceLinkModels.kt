package telefam.company.core

enum class DeviceLinkStep {
  HUB,
  SCANNER,
  ENTER_CODE,
  CONFIRM_DEVICE,
  LOGIN_PROGRESS,
  SYNCING,
  SUCCESS,
}

data class DeviceLinkDeviceInfo(
  val deviceName: String = "",
  val platform: String = "unknown",
  val location: String = "",
  val ipMasked: String = "",
  val countryIso: String = "",
)

data class DeviceLinkChallengeModel(
  val challengeId: String = "",
  val mode: String = "hub_qr",
  val qrPayload: String = "",
  val linkCode: String = "",
  val pollToken: String = "",
  val status: String = "pending",
  val ttlSeconds: Long = 600L,
  val expiresAtMs: Long = 0L,
  val serverTimeMs: Long = 0L,
)

data class DeviceLinkPreviewModel(
  val challengeId: String = "",
  val mode: String = "new_device_qr",
  val status: String = "pending_confirmation",
  val requiresHubConfirmation: Boolean = false,
  val requestPollToken: String = "",
  val targetDevice: DeviceLinkDeviceInfo = DeviceLinkDeviceInfo(),
  val expiresAtMs: Long = 0L,
  val remainingSeconds: Long = 0L,
)

data class DeviceLinkStatusModel(
  val challengeId: String = "",
  val mode: String = "hub_qr",
  val status: String = "pending",
  val remainingSeconds: Long = 0L,
  val expiresAtMs: Long = 0L,
  val serverTimeMs: Long = 0L,
  val pendingDevice: DeviceLinkDeviceInfo? = null,
)

data class ActiveLinkedDevice(
  val deviceId: String = "",
  val deviceName: String = "",
  val platform: String = "unknown",
  val location: String = "",
  val countryIso: String = "",
  val ipMasked: String = "",
  val online: Boolean = false,
  val isCurrent: Boolean = false,
  val lastActiveMs: Long = 0L,
  val linkedAtMs: Long = 0L,
)

sealed interface DeviceLinkResult<out T> {
  data class Success<T>(val data: T) : DeviceLinkResult<T>
  data class Error(
    val message: String,
    val offline: Boolean = false,
    val unauthorized: Boolean = false,
    val statusCode: Int = 0,
  ) : DeviceLinkResult<Nothing>
}

data class DeviceLinkUiState(
  val step: DeviceLinkStep = DeviceLinkStep.HUB,
  val isLoading: Boolean = false,
  val isRotatingChallenge: Boolean = false,
  val isSubmitting: Boolean = false,
  val challenge: DeviceLinkChallengeModel? = null,
  val remainingSeconds: Long = 600L,
  val activeDevices: List<ActiveLinkedDevice> = emptyList(),
  val codeInput: String = "",
  val codeError: String? = null,
  val codeCopied: Boolean = false,
  val confirmChallengeId: String? = null,
  val confirmDevice: DeviceLinkDeviceInfo? = null,
  val pendingDeviceForHub: DeviceLinkDeviceInfo? = null,
  val linkedDeviceSummary: DeviceLinkDeviceInfo? = null,
  val syncProgress: Float = 0f,
  val syncStageLabel: String = "Securing session",
  val selectedDeviceForDetail: ActiveLinkedDevice? = null,
  val showLogoutAllConfirm: Boolean = false,
  val revokingDeviceId: String? = null,
  val isLoggingOutOthers: Boolean = false,
  val bannerError: String? = null,
  val bannerSuccess: String? = null,
  val offline: Boolean = false,
) {
  val formattedCountdown: String
    get() {
      val clamped = remainingSeconds.coerceAtLeast(0L)
      val mins = clamped / 60L
      val secs = clamped % 60L
      return if (mins == 10L && secs == 0L) "10 minutes"
      else "%02d:%02d".format(mins, secs)
    }

  val spacedLinkCode: String
    get() = challenge?.linkCode
      ?.uppercase()
      ?.filter { it.isLetterOrDigit() }
      ?.toCharArray()
      ?.joinToString(" ")
      .orEmpty()
}

object TelefamDeviceLinkRules {
  const val CODE_LENGTH = 8
  private val ALLOWED_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toSet()

  fun normalizeCode(raw: String): String =
    raw.uppercase().filter { it.isLetterOrDigit() }.take(CODE_LENGTH)

  fun isValidCode(raw: String): Boolean {
    val norm = normalizeCode(raw)
    return norm.length == CODE_LENGTH && norm.all { it in ALLOWED_CHARS }
  }

  fun isValidQrPayload(raw: String): Boolean {
    val trimmed = raw.trim()
    return trimmed.startsWith("telefam://link?t=") && trimmed.length in 24..512
  }
}
