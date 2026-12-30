package telefam.company.data.repository

import telefam.company.core.ActiveLinkedDevice
import telefam.company.core.DeviceLinkChallengeModel
import telefam.company.core.DeviceLinkDeviceInfo
import telefam.company.core.DeviceLinkPreviewModel
import telefam.company.core.DeviceLinkStatusModel
import telefam.company.data.network.ActiveLinkedDeviceDto
import telefam.company.data.network.CreateDeviceLinkChallengeResponseDto
import telefam.company.data.network.DeviceLinkDeviceInfoDto
import telefam.company.data.network.DeviceLinkPreviewResponseDto
import telefam.company.data.network.DeviceLinkStatusResponseDto

internal fun DeviceLinkDeviceInfoDto.toDomain(): DeviceLinkDeviceInfo = DeviceLinkDeviceInfo(
  deviceName = deviceName,
  platform = platform,
  location = location,
  ipMasked = ipMasked,
  countryIso = countryIso,
)

internal fun CreateDeviceLinkChallengeResponseDto.toDomain(): DeviceLinkChallengeModel = DeviceLinkChallengeModel(
  challengeId = challengeId,
  mode = mode,
  qrPayload = qrPayload,
  linkCode = linkCode,
  pollToken = pollToken,
  status = status,
  ttlSeconds = ttlSeconds,
  expiresAtMs = expiresAtMs,
  serverTimeMs = serverTimeMs,
)

internal fun DeviceLinkPreviewResponseDto.toDomain(): DeviceLinkPreviewModel = DeviceLinkPreviewModel(
  challengeId = challengeId,
  mode = mode,
  status = status,
  requiresHubConfirmation = requiresHubConfirmation,
  requestPollToken = requestPollToken,
  targetDevice = targetDevice.toDomain(),
  expiresAtMs = expiresAtMs,
  remainingSeconds = remainingSeconds,
)

internal fun DeviceLinkStatusResponseDto.toDomain(): DeviceLinkStatusModel = DeviceLinkStatusModel(
  challengeId = challengeId,
  mode = mode,
  status = status,
  remainingSeconds = remainingSeconds,
  expiresAtMs = expiresAtMs,
  serverTimeMs = serverTimeMs,
  pendingDevice = pendingDevice?.toDomain(),
)

internal fun ActiveLinkedDeviceDto.toDomain(): ActiveLinkedDevice = ActiveLinkedDevice(
  deviceId = deviceId,
  deviceName = deviceName,
  platform = platform,
  location = location,
  countryIso = countryIso,
  ipMasked = ipMasked,
  online = online,
  isCurrent = isCurrent,
  lastActiveMs = lastActiveMs,
  linkedAtMs = linkedAtMs,
)
