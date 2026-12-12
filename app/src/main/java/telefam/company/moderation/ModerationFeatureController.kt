package telefam.company.moderation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import telefam.company.data.model.CountryDialOption
import telefam.company.data.repository.TelefamRepository

class ModerationFeatureController(
  private val scope: CoroutineScope,
  private val repository: TelefamRepository,
  private val uiState: MutableStateFlow<telefam.company.ui.viewmodel.TelefamUiState>,
) {
  private var cooldownJob: Job? = null
  private var reviewPollJob: Job? = null
  private var livenessAdvanceJob: Job? = null

  init {
    scope.launch {
      repository.moderationUpdates.collect { updated ->
        if (updated != null) {
          applySnapshot(updated)
        }
      }
    }
  }

  fun applySnapshot(snapshot: ModerationStatusSnapshot) {
    uiState.update { root ->
      val cur = root.moderationState
      val nextStep = when (snapshot.status) {
        ModerationAccountStatus.UNDER_REVIEW -> AppealFlowStep.UNDER_REVIEW
        ModerationAccountStatus.RESTORED,
        ModerationAccountStatus.ACTIVE,
        ModerationAccountStatus.PERMANENTLY_DISABLED,
        -> AppealFlowStep.NONE
        ModerationAccountStatus.SUSPENDED -> {
          if (cur.appealStep == AppealFlowStep.UNDER_REVIEW || cur.appealStep == AppealFlowStep.SUBMITTING) {
            AppealFlowStep.NONE
          } else {
            cur.appealStep
          }
        }
      }
      val cleaned = if (nextStep != cur.appealStep && nextStep == AppealFlowStep.NONE) {
        cur.scrubbedDocCopy()
      } else {
        cur
      }
      root.copy(
        moderationState = cleaned.copy(
          snapshot = snapshot,
          isSyncingStatus = false,
          appealStep = nextStep,
          isSubmittingAppeal = false,
        ),
      )
    }
    if (snapshot.status == ModerationAccountStatus.UNDER_REVIEW) {
      startUnderReviewPolling()
    } else {
      reviewPollJob?.cancel()
    }
  }

  suspend fun loadOfflineAndSync(userId: String, hasNetwork: Boolean) {
    val cached = repository.loadCachedModerationState(userId)
    if (cached != null) {
      applySnapshot(cached)
    }
    if (hasNetwork) {
      syncStatusInBackground(userId)
    }
  }

  fun syncStatusInBackground(userIdHint: String? = null) {
    scope.launch {
      val current = uiState.value
      val uid = userIdHint?.takeIf { it.isNotBlank() } ?: current.userId
      if (uid.isBlank() || !current.isAuthenticated) return@launch
      val latest = repository.syncModerationStatusFromServer(uid)
      if (latest != null) {
        applySnapshot(latest)
      }
    }
  }

  fun toggleViolationDetails() {
    uiState.update { root ->
      root.copy(
        moderationState = root.moderationState.copy(
          showViolationDetails = !root.moderationState.showViolationDetails,
        ),
      )
    }
  }

  fun startAppealFlow() {
    val snap = uiState.value.moderationState.snapshot
    if (!snap.canAppeal || snap.status == ModerationAccountStatus.PERMANENTLY_DISABLED) {
      return
    }
    if (snap.status == ModerationAccountStatus.UNDER_REVIEW) {
      uiState.update {
        it.copy(moderationState = it.moderationState.copy(appealStep = AppealFlowStep.UNDER_REVIEW))
      }
      return
    }
    val detectedCountry = repository.detectDeviceCountryOption()
    uiState.update { root ->
      val scrubbed = root.moderationState.scrubbedDocCopy()
      root.copy(
        moderationState = scrubbed.copy(
          appealStep = AppealFlowStep.PHONE_VERIFY,
          selectedCountry = detectedCountry,
          countrySearchQuery = "",
          phoneDigits = "",
          phoneOtpCode = "",
          phoneOtpSent = false,
          phoneCooldownSec = 0L,
          verifiedPhoneToken = "",
          livenessChallengeId = "",
          livenessSteps = emptyList(),
          currentLivenessStepIndex = 0,
          livenessToken = "",
          selectedDocType = IdentityDocumentChoice.NATIONAL_ID,
          docExplanation = "",
          errorMessage = null,
          statusMessage = null,
        ),
      )
    }
  }

  fun selectCountry(country: CountryDialOption) {
    uiState.update { root ->
      root.copy(
        moderationState = root.moderationState.copy(
          selectedCountry = country,
          errorMessage = null,
        ),
      )
    }
  }

  fun onCountrySearchChanged(query: String) {
    uiState.update { root ->
      root.copy(
        moderationState = root.moderationState.copy(
          countrySearchQuery = query.take(48),
        ),
      )
    }
  }

  fun onPhoneDigitsChanged(raw: String) {
    val digits = raw.filter { it.isDigit() }.take(15)
    uiState.update { root ->
      root.copy(
        moderationState = root.moderationState.copy(
          phoneDigits = digits,
          errorMessage = null,
        ),
      )
    }
  }

  fun onPhoneOtpChanged(raw: String) {
    val code = raw.filter { it.isDigit() }.take(6)
    uiState.update { root ->
      root.copy(
        moderationState = root.moderationState.copy(
          phoneOtpCode = code,
          errorMessage = null,
        ),
      )
    }
  }

  fun requestPhoneOtp() {
    val state = uiState.value.moderationState
    if (state.isSendingPhoneOtp || state.phoneCooldownSec > 0L) return
    val cleanDigits = state.phoneDigits.trimStart('0').ifBlank { state.phoneDigits }
    if (cleanDigits.length !in 6..15) {
      uiState.update {
        it.copy(moderationState = it.moderationState.copy(errorMessage = "Enter a valid mobile number."))
      }
      return
    }
    val e164 = "${state.selectedCountry.dialCode}$cleanDigits"
    uiState.update {
      it.copy(moderationState = it.moderationState.copy(isSendingPhoneOtp = true, errorMessage = null))
    }
    scope.launch {
      when (val res = repository.requestAppealPhoneOtp(state.selectedCountry.iso, e164)) {
        is ModerationActionResult.Success -> {
          uiState.update {
            it.copy(
              moderationState = it.moderationState.copy(
                isSendingPhoneOtp = false,
                phoneOtpSent = true,
                phoneCooldownSec = res.data,
                errorMessage = null,
              ),
            )
          }
          startCooldown(res.data)
        }
        is ModerationActionResult.Failure -> {
          uiState.update {
            it.copy(
              moderationState = it.moderationState.copy(
                isSendingPhoneOtp = false,
                phoneCooldownSec = maxOf(it.moderationState.phoneCooldownSec, res.cooldownSeconds),
                errorMessage = res.message,
              ),
            )
          }
          if (res.cooldownSeconds > 0L) {
            startCooldown(res.cooldownSeconds)
          }
        }
      }
    }
  }

  fun verifyPhoneOtp() {
    val state = uiState.value.moderationState
    if (state.isVerifyingPhoneOtp) return
    if (state.phoneOtpCode.length != 6) {
      uiState.update {
        it.copy(moderationState = it.moderationState.copy(errorMessage = "Enter the 6-digit SMS verification code."))
      }
      return
    }
    val cleanDigits = state.phoneDigits.trimStart('0').ifBlank { state.phoneDigits }
    val e164 = "${state.selectedCountry.dialCode}$cleanDigits"
    uiState.update {
      it.copy(moderationState = it.moderationState.copy(isVerifyingPhoneOtp = true, errorMessage = null))
    }
    scope.launch {
      when (val res = repository.verifyAppealPhoneOtp(state.selectedCountry.iso, e164, state.phoneOtpCode)) {
        is ModerationActionResult.Success -> {
          cooldownJob?.cancel()
          uiState.update {
            it.copy(
              moderationState = it.moderationState.copy(
                isVerifyingPhoneOtp = false,
                verifiedPhoneToken = res.data,
                phoneCooldownSec = 0L,
                appealStep = AppealFlowStep.LIVENESS_INTRO,
                errorMessage = null,
              ),
            )
          }
        }
        is ModerationActionResult.Failure -> {
          uiState.update {
            it.copy(
              moderationState = it.moderationState.copy(
                isVerifyingPhoneOtp = false,
                errorMessage = res.message,
              ),
            )
          }
        }
      }
    }
  }

  fun beginLivenessChallenge() {
    val state = uiState.value.moderationState
    if (state.isStartingLiveness) return
    val phoneTok = state.verifiedPhoneToken
    if (phoneTok.isBlank()) {
      uiState.update {
        it.copy(moderationState = it.moderationState.copy(appealStep = AppealFlowStep.PHONE_VERIFY))
      }
      return
    }
    uiState.update {
      it.copy(moderationState = it.moderationState.copy(isStartingLiveness = true, errorMessage = null))
    }
    scope.launch {
      when (val res = repository.startAppealLiveness(phoneTok)) {
        is ModerationActionResult.Success -> {
          val steps = res.data.steps.map { dto ->
            val pose = LivenessPoseTarget.fromApi(dto.pose)
            LivenessStepSpec(
              stepIndex = dto.stepIndex,
              pose = pose,
              minHoldMs = dto.minHoldMs.coerceAtLeast(500L),
              minYawDeg = dto.minYawDeg.toFloat().takeIf { it > 0f } ?: pose.minYawDeg,
              minPitchDeg = dto.minPitchDeg.toFloat().takeIf { it > 0f } ?: pose.minPitchDeg,
              completed = dto.completed,
            )
          }
          uiState.update {
            it.copy(
              moderationState = it.moderationState.copy(
                isStartingLiveness = false,
                livenessChallengeId = res.data.challengeId,
                livenessSteps = steps,
                currentLivenessStepIndex = 0,
                livenessToken = "",
                appealStep = AppealFlowStep.LIVENESS_CAMERA,
                errorMessage = null,
              ),
            )
          }
        }
        is ModerationActionResult.Failure -> {
          val fallbackStep = if (res.code == "invalid_step_token") AppealFlowStep.PHONE_VERIFY else state.appealStep
          uiState.update {
            it.copy(
              moderationState = it.moderationState.copy(
                isStartingLiveness = false,
                appealStep = fallbackStep,
                errorMessage = res.message,
              ),
            )
          }
        }
      }
    }
  }

  fun submitLivenessStepFrame(
    faceCount: Int,
    yawDeg: Float,
    pitchDeg: Float,
    rollDeg: Float,
    holdMs: Long,
    motionDeltaDeg: Float,
    leftEyeOpenProb: Float,
    rightEyeOpenProb: Float,
    brightness: Float,
    jpegBytes: ByteArray,
  ) {
    val state = uiState.value.moderationState
    val activeStep = state.activeLivenessStep
    if (state.isUploadingLivenessStep || activeStep == null || state.livenessChallengeId.isBlank()) {
      jpegBytes.fill(0)
      return
    }
    uiState.update {
      it.copy(moderationState = it.moderationState.copy(isUploadingLivenessStep = true, errorMessage = null))
    }
    scope.launch {
      val res = repository.submitAppealLivenessStep(
        challengeId = state.livenessChallengeId,
        stepIndex = activeStep.stepIndex,
        poseApi = activeStep.pose.apiValue,
        faceCount = faceCount,
        yawDeg = yawDeg,
        pitchDeg = pitchDeg,
        rollDeg = rollDeg,
        holdMs = holdMs,
        motionDeltaDeg = motionDeltaDeg,
        leftEyeOpenProb = leftEyeOpenProb,
        rightEyeOpenProb = rightEyeOpenProb,
        brightness = brightness,
        clientCaptureMs = System.currentTimeMillis(),
        jpegBytes = jpegBytes,
      )
      when (res) {
        is ModerationActionResult.Success -> {
          val body = res.data
          uiState.update { root ->
            val mod = root.moderationState
            val updatedSteps = mod.livenessSteps.map { step ->
              if (step.stepIndex == activeStep.stepIndex) step.copy(completed = true) else step
            }
            if (body.allCompleted && body.livenessToken.isNotBlank()) {
              root.copy(
                moderationState = mod.copy(
                  isUploadingLivenessStep = false,
                  livenessSteps = updatedSteps,
                  currentLivenessStepIndex = updatedSteps.size,
                  livenessToken = body.livenessToken,
                  appealStep = AppealFlowStep.LIVENESS_COMPLETE,
                  errorMessage = null,
                ),
              )
            } else {
              root.copy(
                moderationState = mod.copy(
                  isUploadingLivenessStep = false,
                  livenessSteps = updatedSteps,
                  currentLivenessStepIndex = body.completedSteps.coerceAtMost(updatedSteps.lastIndex),
                  errorMessage = null,
                ),
              )
            }
          }
          if (body.allCompleted && body.livenessToken.isNotBlank()) {
            livenessAdvanceJob?.cancel()
            livenessAdvanceJob = scope.launch {
              delay(1350L)
              continueFromLivenessComplete()
            }
          }
        }
        is ModerationActionResult.Failure -> {
          uiState.update { root ->
            val restartIntro = res.code == "invalid_step_token"
            root.copy(
              moderationState = root.moderationState.copy(
                isUploadingLivenessStep = false,
                appealStep = if (restartIntro) AppealFlowStep.LIVENESS_INTRO else AppealFlowStep.LIVENESS_CAMERA,
                errorMessage = res.message,
              ),
            )
          }
        }
      }
    }
  }

  fun continueFromLivenessComplete() {
    livenessAdvanceJob?.cancel()
    uiState.update { root ->
      if (root.moderationState.appealStep == AppealFlowStep.LIVENESS_COMPLETE) {
        root.copy(
          moderationState = root.moderationState.copy(
            appealStep = AppealFlowStep.DOC_SELECT,
            errorMessage = null,
          ),
        )
      } else {
        root
      }
    }
  }

  fun selectDocumentType(docType: IdentityDocumentChoice) {
    uiState.update { root ->
      root.copy(
        moderationState = root.moderationState.copy(
          selectedDocType = docType,
          errorMessage = null,
        ),
      )
    }
  }

  fun openDocumentScanner() {
    uiState.update { root ->
      val scrubbed = root.moderationState.scrubbedDocCopy()
      root.copy(
        moderationState = scrubbed.copy(
          appealStep = AppealFlowStep.DOC_CAMERA,
          scanningBackSide = false,
          errorMessage = null,
        ),
      )
    }
  }

  fun toggleDocFlash() {
    uiState.update { root ->
      root.copy(
        moderationState = root.moderationState.copy(isFlashEnabled = !root.moderationState.isFlashEnabled),
      )
    }
  }

  fun toggleDocCameraLens() {
    uiState.update { root ->
      root.copy(
        moderationState = root.moderationState.copy(useFrontDocCamera = !root.moderationState.useFrontDocCamera),
      )
    }
  }

  fun onDocExplanationChanged(text: String) {
    uiState.update { root ->
      root.copy(
        moderationState = root.moderationState.copy(docExplanation = text.take(500)),
      )
    }
  }

  fun onDocumentSideCaptured(jpegBytes: ByteArray) {
    uiState.update { root ->
      val mod = root.moderationState
      if (mod.scanningBackSide) {
        mod.docBackBytes?.fill(0)
        root.copy(moderationState = mod.copy(docBackBytes = jpegBytes, errorMessage = null))
      } else {
        mod.docFrontBytes?.fill(0)
        root.copy(moderationState = mod.copy(docFrontBytes = jpegBytes, errorMessage = null))
      }
    }
  }

  fun retakeCurrentDocumentSide() {
    uiState.update { root ->
      val mod = root.moderationState
      if (mod.scanningBackSide) {
        mod.docBackBytes?.fill(0)
        root.copy(moderationState = mod.copy(docBackBytes = null, errorMessage = null))
      } else {
        mod.docFrontBytes?.fill(0)
        root.copy(moderationState = mod.copy(docFrontBytes = null, errorMessage = null))
      }
    }
  }

  fun confirmCurrentDocumentSide() {
    val mod = uiState.value.moderationState
    if (!mod.scanningBackSide) {
      if (mod.docFrontBytes == null) return
      if (mod.selectedDocType.requiresBackSide) {
        uiState.update {
          it.copy(moderationState = it.moderationState.copy(scanningBackSide = true, errorMessage = null))
        }
        return
      }
      submitAppealPackage()
    } else {
      if (mod.docBackBytes == null) return
      submitAppealPackage()
    }
  }

  fun submitAppealPackage() {
    val mod = uiState.value.moderationState
    val front = mod.docFrontBytes ?: return
    if (mod.isSubmittingAppeal) return
    val back = mod.docBackBytes
    uiState.update {
      it.copy(
        moderationState = it.moderationState.copy(
          isSubmittingAppeal = true,
          appealStep = AppealFlowStep.SUBMITTING,
          errorMessage = null,
        ),
      )
    }
    scope.launch {
      val res = repository.submitAppealPackage(
        phoneToken = mod.verifiedPhoneToken,
        livenessToken = mod.livenessToken,
        challengeId = mod.livenessChallengeId,
        documentTypeApi = mod.selectedDocType.apiValue,
        explanation = mod.docExplanation,
        frontBytes = front,
        backBytes = back,
      )
      when (res) {
        is ModerationActionResult.Success -> {
          uiState.update { root ->
            val scrubbed = root.moderationState.scrubbedDocCopy()
            root.copy(
              moderationState = scrubbed.copy(
                snapshot = res.data,
                isSubmittingAppeal = false,
                appealStep = AppealFlowStep.UNDER_REVIEW,
                errorMessage = null,
              ),
            )
          }
          startUnderReviewPolling()
        }
        is ModerationActionResult.Failure -> {
          uiState.update { root ->
            val scrubbed = root.moderationState.scrubbedDocCopy()
            val targetStep = when (res.code) {
              "invalid_step_token" -> AppealFlowStep.PHONE_VERIFY
              "appeal_under_review" -> AppealFlowStep.UNDER_REVIEW
              "account_disabled" -> AppealFlowStep.NONE
              else -> AppealFlowStep.DOC_CAMERA
            }
            root.copy(
              moderationState = scrubbed.copy(
                isSubmittingAppeal = false,
                appealStep = targetStep,
                errorMessage = res.message,
              ),
            )
          }
        }
      }
    }
  }

  fun acknowledgeRestoredAndEnterAccount() {
    val state = uiState.value.moderationState
    if (state.isAcknowledgingRestore) return
    uiState.update {
      it.copy(moderationState = it.moderationState.copy(isAcknowledgingRestore = true))
    }
    scope.launch {
      val updated = repository.acknowledgeRestoredAccount()
      uiState.update { root ->
        val nextSnap = updated ?: root.moderationState.snapshot.copy(
          status = ModerationAccountStatus.ACTIVE,
          isRestricted = false,
          showRestoredWelcome = false,
        )
        root.copy(
          moderationState = root.moderationState.copy(
            snapshot = nextSnap,
            isAcknowledgingRestore = false,
            appealStep = AppealFlowStep.NONE,
          ),
        )
      }
    }
  }

  fun navigateBackInAppeal() {
    livenessAdvanceJob?.cancel()
    uiState.update { root ->
      val mod = root.moderationState
      val prevStep = when (mod.appealStep) {
        AppealFlowStep.PHONE_VERIFY -> AppealFlowStep.NONE
        AppealFlowStep.LIVENESS_INTRO -> AppealFlowStep.PHONE_VERIFY
        AppealFlowStep.LIVENESS_CAMERA -> AppealFlowStep.LIVENESS_INTRO
        AppealFlowStep.LIVENESS_COMPLETE -> AppealFlowStep.DOC_SELECT
        AppealFlowStep.DOC_SELECT -> AppealFlowStep.LIVENESS_INTRO
        AppealFlowStep.DOC_CAMERA -> {
          if (mod.scanningBackSide) {
            AppealFlowStep.DOC_CAMERA
          } else {
            AppealFlowStep.DOC_SELECT
          }
        }
        AppealFlowStep.SUBMITTING -> return@update root
        AppealFlowStep.UNDER_REVIEW -> AppealFlowStep.UNDER_REVIEW
        AppealFlowStep.NONE -> AppealFlowStep.NONE
      }
      if (mod.appealStep == AppealFlowStep.DOC_CAMERA && mod.scanningBackSide) {
        mod.docBackBytes?.fill(0)
        return@update root.copy(
          moderationState = mod.copy(
            docBackBytes = null,
            scanningBackSide = false,
            errorMessage = null,
          ),
        )
      }
      val base = if (mod.appealStep == AppealFlowStep.DOC_CAMERA || prevStep == AppealFlowStep.NONE) {
        mod.scrubbedDocCopy()
      } else {
        mod
      }
      root.copy(
        moderationState = base.copy(
          appealStep = prevStep,
          errorMessage = null,
        ),
      )
    }
  }

  fun clearError() {
    uiState.update { root ->
      root.copy(moderationState = root.moderationState.copy(errorMessage = null))
    }
  }

  fun resetForSignOut() {
    cooldownJob?.cancel()
    reviewPollJob?.cancel()
    livenessAdvanceJob?.cancel()
    uiState.update { root ->
      root.copy(moderationState = root.moderationState.scrubbedDocCopy().let { ModerationUiState() })
    }
  }

  private fun startCooldown(seconds: Long) {
    cooldownJob?.cancel()
    if (seconds <= 0L) return
    cooldownJob = scope.launch {
      var remaining = seconds
      while (remaining > 0L && isActive) {
        uiState.update { root ->
          root.copy(moderationState = root.moderationState.copy(phoneCooldownSec = remaining))
        }
        delay(1000L)
        remaining--
      }
      uiState.update { root ->
        root.copy(moderationState = root.moderationState.copy(phoneCooldownSec = 0L))
      }
    }
  }

  private fun startUnderReviewPolling() {
    reviewPollJob?.cancel()
    reviewPollJob = scope.launch {
      while (isActive) {
        delay(12_000L)
        val root = uiState.value
        if (!root.isAuthenticated) break
        val latest = repository.syncModerationStatusFromServer(root.userId)
        if (latest != null && latest.status != ModerationAccountStatus.UNDER_REVIEW) {
          applySnapshot(latest)
          break
        }
      }
    }
  }
}
