package telefam.company.data.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class CreateDeviceLinkChallengeRequestDto(
  val mode: String = "hub_qr",
)

@JsonClass(generateAdapter = true)
data class CreateDeviceLinkChallengeResponseDto(
  val success: Boolean = false,
  @Json(name = "challenge_id") val challengeId: String = "",
  val mode: String = "hub_qr",
  @Json(name = "qr_payload") val qrPayload: String = "",
  @Json(name = "link_code") val linkCode: String = "",
  @Json(name = "poll_token") val pollToken: String = "",
  val status: String = "pending",
  @Json(name = "ttl_seconds") val ttlSeconds: Long = 600L,
  @Json(name = "expires_at_ms") val expiresAtMs: Long = 0L,
  @Json(name = "server_time_ms") val serverTimeMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class DeviceLinkDeviceInfoDto(
  @Json(name = "device_name") val deviceName: String = "",
  val platform: String = "unknown",
  val location: String = "",
  @Json(name = "ip_masked") val ipMasked: String = "",
  @Json(name = "country_iso") val countryIso: String = "",
)

@JsonClass(generateAdapter = true)
data class DeviceLinkPreviewRequestDto(
  @Json(name = "qr_payload") val qrPayload: String = "",
  @Json(name = "link_code") val linkCode: String = "",
)

@JsonClass(generateAdapter = true)
data class DeviceLinkPreviewResponseDto(
  val success: Boolean = false,
  @Json(name = "challenge_id") val challengeId: String = "",
  val mode: String = "new_device_qr",
  val status: String = "pending_confirmation",
  @Json(name = "requires_hub_confirmation") val requiresHubConfirmation: Boolean = false,
  @Json(name = "request_poll_token") val requestPollToken: String = "",
  @Json(name = "target_device") val targetDevice: DeviceLinkDeviceInfoDto = DeviceLinkDeviceInfoDto(),
  @Json(name = "expires_at_ms") val expiresAtMs: Long = 0L,
  @Json(name = "remaining_seconds") val remainingSeconds: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class DeviceLinkRespondRequestDto(
  @Json(name = "challenge_id") val challengeId: String,
  val action: String,
)

@JsonClass(generateAdapter = true)
data class DeviceLinkRespondResponseDto(
  val success: Boolean = false,
  @Json(name = "challenge_id") val challengeId: String = "",
  val status: String = "",
  @Json(name = "linked_device_name") val linkedDeviceName: String = "",
  @Json(name = "linked_location") val linkedLocation: String = "",
  @Json(name = "linked_device") val linkedDevice: DeviceLinkDeviceInfoDto? = null,
  @Json(name = "server_time_ms") val serverTimeMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class DeviceLinkStatusResponseDto(
  val success: Boolean = false,
  @Json(name = "challenge_id") val challengeId: String = "",
  val mode: String = "hub_qr",
  val status: String = "pending",
  @Json(name = "remaining_seconds") val remainingSeconds: Long = 0L,
  @Json(name = "expires_at_ms") val expiresAtMs: Long = 0L,
  @Json(name = "server_time_ms") val serverTimeMs: Long = 0L,
  @Json(name = "pending_device") val pendingDevice: DeviceLinkDeviceInfoDto? = null,
)

@JsonClass(generateAdapter = true)
data class DeviceLinkSyncAckRequestDto(
  @Json(name = "challenge_id") val challengeId: String,
)

@JsonClass(generateAdapter = true)
data class DeviceLinkSyncAckResponseDto(
  val success: Boolean = false,
  @Json(name = "challenge_id") val challengeId: String = "",
  val status: String = "",
  @Json(name = "synced_at_ms") val syncedAtMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class ActiveLinkedDeviceDto(
  @Json(name = "device_id") val deviceId: String = "",
  @Json(name = "device_name") val deviceName: String = "",
  val platform: String = "unknown",
  val location: String = "",
  @Json(name = "country_iso") val countryIso: String = "",
  @Json(name = "ip_masked") val ipMasked: String = "",
  val online: Boolean = false,
  @Json(name = "is_current") val isCurrent: Boolean = false,
  @Json(name = "last_active_ms") val lastActiveMs: Long = 0L,
  @Json(name = "linked_at_ms") val linkedAtMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class ActiveLinkedDevicesResponseDto(
  val success: Boolean = false,
  val devices: List<ActiveLinkedDeviceDto> = emptyList(),
  @Json(name = "server_time_ms") val serverTimeMs: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class RevokeDeviceResponseDto(
  val success: Boolean = false,
  @Json(name = "revoked_device_id") val revokedDeviceId: String = "",
  @Json(name = "revoked_count") val revokedCount: Int = 0,
  @Json(name = "revoked_families") val revokedFamilies: Int = 0,
  val message: String = "",
)
