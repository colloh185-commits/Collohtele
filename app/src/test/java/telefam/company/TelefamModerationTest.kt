package telefam.company

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import retrofit2.Response
import telefam.company.core.NetworkTier
import telefam.company.ui.theme.ThemeMode
import telefam.company.data.local.DeviceIdentityStore
import telefam.company.data.local.TelefamDatabase
import telefam.company.data.model.CountryCatalog
import telefam.company.data.network.AppealPhoneOtpRequestDto
import telefam.company.data.network.AppealPhoneOtpResponseDto
import telefam.company.data.network.AppealPhoneVerifyDto
import telefam.company.data.network.AppealPhoneVerifyResponseDto
import telefam.company.data.network.AppealSubmitResponseDto
import telefam.company.data.network.AuthSessionResponseDto
import telefam.company.data.network.LivenessChallengeResponseDto
import telefam.company.data.network.LivenessChallengeStepDto
import telefam.company.data.network.LivenessStartRequestDto
import telefam.company.data.network.LivenessStepResultDto
import telefam.company.data.network.LogoutRequestDto
import telefam.company.data.network.ModerationSnapshotDto
import telefam.company.data.network.ViolationRecordDto
import telefam.company.data.network.NetworkQualityMonitor
import telefam.company.data.network.VerifyOtpDto
import telefam.company.data.repository.TelefamRepository
import telefam.company.moderation.AppealFlowStep
import telefam.company.moderation.IdentityDocumentChoice
import telefam.company.moderation.ModerationAccountStatus
import telefam.company.moderation.ModerationActionResult
import telefam.company.moderation.ModerationFeatureController
import telefam.company.moderation.ModerationStatusSnapshot
import telefam.company.moderation.ModerationUiState
import telefam.company.moderation.ViolationItem
import telefam.company.ui.screens.TelefamModerationHostScreen
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.viewmodel.TelefamUiState

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TelefamModerationTest {

  @get:Rule
  val composeRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var db: TelefamDatabase
  private lateinit var identityStore: DeviceIdentityStore
  private lateinit var networkMonitor: NetworkQualityMonitor
  private lateinit var fakeApi: FakeModerationApiService
  private lateinit var repository: TelefamRepository

  @Before
  fun setup() = runBlocking {
    context = ApplicationProvider.getApplicationContext()
    setNetworkOnline(true)
    db = Room.inMemoryDatabaseBuilder(context, TelefamDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    identityStore = DeviceIdentityStore(context)
    networkMonitor = NetworkQualityMonitor(context)
    fakeApi = FakeModerationApiService()
    repository = TelefamRepository(
      appContext = context,
      dao = db.telefamDao(),
      identityStore = identityStore,
      networkMonitor = networkMonitor,
      apiService = fakeApi,
    )
    identityStore.saveEncryptedSession(
      userId = "user_suspended_a",
      email = "suspended_a@telefam.test",
      accessToken = "tok_a",
      refreshToken = "ref_a",
      accessExpiresInSec = 900L,
      refreshExpiresInSec = 2_592_000L,
      profileCompleted = true,
    )
  }

  @After
  fun tearDown() {
    shadowOf(Looper.getMainLooper()).idle()
    db.close()
  }

  @Test
  fun `offline cached suspension persists while offline and re-syncs from server when internet returns`() = runTest {
    fakeApi.currentSnapshot = suspendedSnapshotDto(
      userId = "user_suspended_a",
      riskScore = 82.0,
      reason = "Repeated spam & abuse violations",
      canRetryFinal = false,
    )

    val syncedOnline = repository.syncModerationStatusFromServer("user_suspended_a")
    assertNotNull(syncedOnline)
    assertEquals(ModerationAccountStatus.SUSPENDED, syncedOnline?.status)
    assertTrue(syncedOnline?.requiresModerationGate == true)
    assertEquals(82.0, syncedOnline?.riskScore ?: 0.0, 0.01)

    // Drop internet offline: client must still enforce cached suspension
    setNetworkOnline(false)
    assertEquals(NetworkTier.OFFLINE, repository.networkTier.value)

    val offlineSnap = repository.syncModerationStatusFromServer("user_suspended_a")
    assertNotNull(offlineSnap)
    assertEquals(ModerationAccountStatus.SUSPENDED, offlineSnap?.status)
    assertTrue(offlineSnap?.requiresModerationGate == true)
    assertEquals("Repeated spam & abuse violations", offlineSnap?.primaryReason)

    // Server restores account while offline; once internet returns, background sync updates to RESTORED
    fakeApi.currentSnapshot = ModerationSnapshotDto(
      userId = "user_suspended_a",
      status = "restored",
      riskScore = 15.0,
      threshold = 75.0,
      isRestricted = false,
      showRestoredWelcome = true,
      restoredAtMs = System.currentTimeMillis(),
      signature = "sig_restored",
    )
    setNetworkOnline(true)
    val recovered = repository.syncModerationStatusFromServer("user_suspended_a")
    assertNotNull(recovered)
    assertEquals(ModerationAccountStatus.RESTORED, recovered?.status)
    assertTrue(recovered?.showRestoredWelcome == true)
    assertTrue(recovered?.requiresModerationGate == true)

    val acked = repository.acknowledgeRestoredAccount()
    assertNotNull(acked)
    assertEquals(ModerationAccountStatus.ACTIVE, acked?.status)
    assertFalse(acked?.showRestoredWelcome == true)
    assertFalse(acked?.requiresModerationGate == true)
  }

  @Test
  fun `signOut wipes moderation cache so next account B on same device never sees account A suspension`() = runTest {
    fakeApi.currentSnapshot = suspendedSnapshotDto(
      userId = "user_suspended_a",
      riskScore = 90.0,
      reason = "Harassment reports",
      canRetryFinal = false,
    )
    repository.syncModerationStatusFromServer("user_suspended_a")
    assertNotNull(db.telefamDao().getCachedModerationState("user_suspended_a"))

    // Sign out while offline
    setNetworkOnline(false)
    repository.signOut(allDevices = false)
    assertNull(db.telefamDao().getCachedModerationState("user_suspended_a"))
    assertNull(repository.loadCachedModerationState("user_suspended_a"))

    // Reconnect and verify Account B login starts completely clean (active)
    setNetworkOnline(true)
    fakeApi.currentSnapshot = ModerationSnapshotDto(
      userId = "user_clean_b",
      status = "active",
      riskScore = 0.0,
      threshold = 75.0,
      isRestricted = false,
    )
    fakeApi.nextAuthUser = Triple("user_clean_b", "b@telefam.test", "tok_b")
    repository.verifyOtp("b@telefam.test", "123456")

    val bMod = repository.syncModerationStatusFromServer("user_clean_b")
    assertNotNull(bMod)
    assertEquals("user_clean_b", bMod?.userId)
    assertEquals(ModerationAccountStatus.ACTIVE, bMod?.status)
    assertFalse(bMod?.requiresModerationGate == true)
  }

  @Test
  fun `end to end appeal flow scrubs sensitive buffers and enforces 1st retry then permanent disablement`() = runTest {
    // Request SMS OTP -> Verify -> Start Liveness -> 3 poses -> Submit ID -> Under Review
    val otpRes = repository.requestAppealPhoneOtp("KE", "+254712345678")
    assertTrue(otpRes is ModerationActionResult.Success)

    val verifyRes = repository.verifyAppealPhoneOtp("KE", "+254712345678", "654321")
    assertTrue(verifyRes is ModerationActionResult.Success)
    val phoneToken = (verifyRes as ModerationActionResult.Success).data

    val livenessStart = repository.startAppealLiveness(phoneToken)
    assertTrue(livenessStart is ModerationActionResult.Success)
    val challenge = (livenessStart as ModerationActionResult.Success).data
    assertEquals(3, challenge.steps.size)

    var livenessToken = ""
    challenge.steps.forEachIndexed { idx, step ->
      val frameBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x11, 0x22, idx.toByte())
      val stepRes = repository.submitAppealLivenessStep(
        challengeId = challenge.challengeId,
        stepIndex = step.stepIndex,
        poseApi = step.pose,
        faceCount = 1,
        yawDeg = if (step.pose == "turn_right") 18f else if (step.pose == "turn_left") -18f else 0f,
        pitchDeg = if (step.pose == "look_up") 14f else 0f,
        rollDeg = 1f,
        holdMs = 700L,
        motionDeltaDeg = 16f,
        leftEyeOpenProb = 0.95f,
        rightEyeOpenProb = 0.95f,
        brightness = 120f,
        clientCaptureMs = System.currentTimeMillis(),
        jpegBytes = frameBytes,
      )
      assertTrue(stepRes is ModerationActionResult.Success)
      // Verify frame buffer was zero-scrubbed immediately after upload
      assertTrue(frameBytes.all { it == 0.toByte() })
      val body = (stepRes as ModerationActionResult.Success).data
      if (body.allCompleted) {
        livenessToken = body.livenessToken
      }
    }
    assertTrue(livenessToken.isNotBlank())

    // Submit ID front & back and verify both ByteArrays are zero-scrubbed on return
    val frontBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x33, 0x44, 0x55)
    val backBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x66, 0x77, 0x88.toByte())
    val submitRes = repository.submitAppealPackage(
      phoneToken = phoneToken,
      livenessToken = livenessToken,
      challengeId = challenge.challengeId,
      documentTypeApi = IdentityDocumentChoice.NATIONAL_ID.apiValue,
      explanation = "My account was falsely flagged.",
      frontBytes = frontBytes,
      backBytes = backBytes,
    )
    assertTrue(frontBytes.all { it == 0.toByte() })
    assertTrue(backBytes.all { it == 0.toByte() })
    assertTrue(submitRes is ModerationActionResult.Success)
    val underReviewSnap = (submitRes as ModerationActionResult.Success).data
    assertEquals(ModerationAccountStatus.UNDER_REVIEW, underReviewSnap.status)
    assertTrue(underReviewSnap.requiresModerationGate)

    // Simulate 1st rejection -> canRetryFinal == true
    fakeApi.currentSnapshot = suspendedSnapshotDto(
      userId = "user_suspended_a",
      riskScore = 82.0,
      reason = "Violation of Community Guidelines",
      canRetryFinal = true,
      appealsUsed = 1,
      lastRejection = "Front ID glare made text unreadable.",
    )
    val afterFirstReject = repository.syncModerationStatusFromServer("user_suspended_a")
    assertEquals(ModerationAccountStatus.SUSPENDED, afterFirstReject?.status)
    assertTrue(afterFirstReject?.canRetryFinal == true)
    assertTrue(afterFirstReject?.canAppeal == true)

    // Simulate 2nd rejection -> PERMANENTLY_DISABLED
    fakeApi.currentSnapshot = ModerationSnapshotDto(
      userId = "user_suspended_a",
      status = "permanently_disabled",
      riskScore = 82.0,
      threshold = 75.0,
      isRestricted = true,
      appealsUsed = 2,
      maxAppeals = 2,
      canAppeal = false,
      canRetryFinal = false,
      lastRejectionReason = "Identity document could not be verified after final attempt.",
      disabledAtMs = System.currentTimeMillis(),
    )
    val afterSecondReject = repository.syncModerationStatusFromServer("user_suspended_a")
    assertEquals(ModerationAccountStatus.PERMANENTLY_DISABLED, afterSecondReject?.status)
    assertFalse(afterSecondReject?.canAppeal == true)
    assertTrue(afterSecondReject?.requiresModerationGate == true)
  }

  @Test
  fun `device country detection resolves valid option from catalog`() {
    assertTrue(CountryCatalog.allCountries.size > 150)
    assertTrue(CountryCatalog.allCountries.any { it.iso == "KE" && it.dialCode == "+254" })
    assertTrue(CountryCatalog.allCountries.any { it.iso == "US" && it.dialCode == "+1" })
    val detected = repository.detectDeviceCountryOption()
    assertTrue(detected.iso.length == 2)
    assertTrue(detected.dialCode.startsWith("+"))
  }

  @Test
  fun `suspended screen renders match elements, toggles violations, and fires appeal action`() {
    var appealStarted = false
    var supportOpened = false
    var violationsToggled = false
    val snap = ModerationStatusSnapshot(
      userId = "u1",
      status = ModerationAccountStatus.SUSPENDED,
      riskScore = 82.0,
      threshold = 75.0,
      isRestricted = true,
      suspendedAtMs = 1_715_769_000_000L,
      primaryReason = "Violation of Community Guidelines",
      violationSummary = listOf(
        ViolationItem("v1", "spam", "Automated mass messaging", 45.0, 1_715_760_000_000L),
        ViolationItem("v2", "harassment", "Abusive replies", 37.0, 1_715_765_000_000L),
      ),
      canAppeal = true,
      canRetryFinal = false,
    )

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamModerationHostScreen(
          state = ModerationUiState(snapshot = snap, showViolationDetails = false),
          fullName = "Physicist Kiptoo",
          username = "physicist.kiptoo",
          avatarLocalOrUrl = null,
          networkTier = NetworkTier.GOOD,
          onToggleViolations = { violationsToggled = true },
          onStartAppeal = { appealStarted = true },
          onAppealBack = {},
          onSelectCountry = {},
          onCountrySearchChanged = {},
          onPhoneDigitsChanged = {},
          onPhoneOtpChanged = {},
          onRequestPhoneOtp = {},
          onVerifyPhoneOtp = {},
          onBeginLiveness = {},
          onSubmitLivenessStep = { _, _, _, _, _, _, _, _, _, _ -> },
          onContinueFromLivenessComplete = {},
          onSelectDocType = {},
          onDocExplanationChanged = {},
          onOpenDocScanner = {},
          onToggleDocFlash = {},
          onFlipDocCamera = {},
          onCapturedDocSide = {},
          onRetakeDocSide = {},
          onConfirmDocSide = {},
          onRefreshStatus = {},
          onAcknowledgeRestored = {},
          onOpenSupport = { supportOpened = true },
          onOpenTerms = {},
          onSignOut = {},
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithText("Physicist Kiptoo").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("@physicist.kiptoo").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("mod_toggle_violations").performScrollTo().performClick()
    composeRule.waitForIdle()
    assertTrue(violationsToggled)

    composeRule.onNodeWithTag("mod_submit_appeal_button").performScrollTo().performClick()
    composeRule.waitForIdle()
    assertTrue(appealStarted)

    composeRule.onNodeWithTag("mod_need_help_card").performScrollTo().performClick()
    composeRule.waitForIdle()
    assertTrue(supportOpened)
  }

  @Test
  fun `restored welcome screen renders apology, fresh start, terms, and return actions in dark mode`() {
    var returnedToAccount = false
    var openedTerms = false
    val snap = ModerationStatusSnapshot(
      userId = "u1",
      status = ModerationAccountStatus.RESTORED,
      riskScore = 15.0,
      threshold = 75.0,
      isRestricted = false,
      showRestoredWelcome = true,
      restoredAtMs = System.currentTimeMillis(),
    )

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamModerationHostScreen(
          state = ModerationUiState(snapshot = snap),
          fullName = "Physicist Kiptoo",
          username = "physicist.kiptoo",
          avatarLocalOrUrl = null,
          networkTier = NetworkTier.GOOD,
          onToggleViolations = {},
          onStartAppeal = {},
          onAppealBack = {},
          onSelectCountry = {},
          onCountrySearchChanged = {},
          onPhoneDigitsChanged = {},
          onPhoneOtpChanged = {},
          onRequestPhoneOtp = {},
          onVerifyPhoneOtp = {},
          onBeginLiveness = {},
          onSubmitLivenessStep = { _, _, _, _, _, _, _, _, _, _ -> },
          onContinueFromLivenessComplete = {},
          onSelectDocType = {},
          onDocExplanationChanged = {},
          onOpenDocScanner = {},
          onToggleDocFlash = {},
          onFlipDocCamera = {},
          onCapturedDocSide = {},
          onRetakeDocSide = {},
          onConfirmDocSide = {},
          onRefreshStatus = {},
          onAcknowledgeRestored = { returnedToAccount = true },
          onOpenSupport = {},
          onOpenTerms = { openedTerms = true },
          onSignOut = {},
        )
      }
    }
    composeRule.waitForIdle()

    composeRule.onNodeWithText("We Apologize").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("A Fresh Start").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("mod_read_terms_button").performScrollTo().performClick()
    composeRule.waitForIdle()
    assertTrue(openedTerms)

    composeRule.onNodeWithTag("mod_return_to_account_button").performScrollTo().performClick()
    composeRule.waitForIdle()
    assertTrue(returnedToAccount)
  }

  private fun setNetworkOnline(online: Boolean) {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val active = cm.activeNetwork ?: return
    val caps = ShadowNetworkCapabilities.newInstance()
    if (online) {
      shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
      shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
    shadowOf(cm).setNetworkCapabilities(active, caps)
    if (::networkMonitor.isInitialized) {
      networkMonitor.refreshStatus()
    }
  }

  private fun suspendedSnapshotDto(
    userId: String,
    riskScore: Double,
    reason: String,
    canRetryFinal: Boolean,
    appealsUsed: Int = 0,
    lastRejection: String = "",
  ): ModerationSnapshotDto = ModerationSnapshotDto(
    userId = userId,
    status = "suspended",
    riskScore = riskScore,
    threshold = 75.0,
    isRestricted = true,
    suspendedAtMs = 1_715_769_000_000L,
    primaryReason = reason,
    violationSummary = listOf(
      ViolationRecordDto("v1", "spam", reason, riskScore, 1_715_769_000_000L),
    ),
    appealsUsed = appealsUsed,
    maxAppeals = 2,
    canAppeal = true,
    canRetryFinal = canRetryFinal,
    lastRejectionReason = lastRejection,
    signature = "sig_test",
  )

  private class FakeModerationApiService : AbstractTestChatApiStub() {
    var currentSnapshot = ModerationSnapshotDto(status = "active")
    var nextAuthUser = Triple("user_suspended_a", "suspended_a@telefam.test", "tok_a")

    override suspend fun verifyOtp(
      deviceFingerprint: String,
      ipFingerprint: String,
      body: VerifyOtpDto,
    ): Response<AuthSessionResponseDto> = Response.success(
      AuthSessionResponseDto(
        success = true,
        userId = nextAuthUser.first,
        email = nextAuthUser.second,
        sessionToken = nextAuthUser.third,
        refreshToken = "ref_${nextAuthUser.first}",
        profileCompleted = true,
        moderationStatus = currentSnapshot,
      ),
    )

    override suspend fun logout(
      bearer: String,
      deviceFingerprint: String,
      body: LogoutRequestDto,
    ): Response<telefam.company.data.network.GenericSuccessDto> =
      Response.success(telefam.company.data.network.GenericSuccessDto(success = true))

    override suspend fun getModerationStatus(
      bearer: String,
      deviceFingerprint: String,
    ): Response<ModerationSnapshotDto> = Response.success(currentSnapshot)

    override suspend fun acknowledgeRestoredAccount(
      bearer: String,
      deviceFingerprint: String,
    ): Response<ModerationSnapshotDto> {
      currentSnapshot = currentSnapshot.copy(
        status = "active",
        showRestoredWelcome = false,
        isRestricted = false,
      )
      return Response.success(currentSnapshot)
    }

    override suspend fun requestAppealPhoneOtp(
      bearer: String,
      deviceFingerprint: String,
      ipFingerprint: String,
      body: AppealPhoneOtpRequestDto,
    ): Response<AppealPhoneOtpResponseDto> = Response.success(
      AppealPhoneOtpResponseDto(success = true, cooldownSeconds = 60L),
    )

    override suspend fun verifyAppealPhoneOtp(
      bearer: String,
      deviceFingerprint: String,
      ipFingerprint: String,
      body: AppealPhoneVerifyDto,
    ): Response<AppealPhoneVerifyResponseDto> = Response.success(
      AppealPhoneVerifyResponseDto(success = true, phoneToken = "phone_tok_verified", countryIso = body.countryIso),
    )

    override suspend fun startAppealLiveness(
      bearer: String,
      deviceFingerprint: String,
      body: LivenessStartRequestDto,
    ): Response<LivenessChallengeResponseDto> = Response.success(
      LivenessChallengeResponseDto(
        success = true,
        challengeId = "chal_123",
        steps = listOf(
          LivenessChallengeStepDto(0, "turn_right", 600L, 14.0, 0.0, false),
          LivenessChallengeStepDto(1, "turn_left", 600L, 14.0, 0.0, false),
          LivenessChallengeStepDto(2, "look_up", 600L, 0.0, 10.0, false),
        ),
        expiresAtMs = System.currentTimeMillis() + 300_000L,
      ),
    )

    override suspend fun submitAppealLivenessStep(
      bearer: String,
      deviceFingerprint: String,
      challengeId: RequestBody,
      stepIndex: RequestBody,
      pose: RequestBody,
      faceCount: RequestBody,
      yawDeg: RequestBody,
      pitchDeg: RequestBody,
      rollDeg: RequestBody,
      holdMs: RequestBody,
      motionDeltaDeg: RequestBody,
      leftEyeOpenProb: RequestBody,
      rightEyeOpenProb: RequestBody,
      brightness: RequestBody,
      clientCaptureMs: RequestBody,
      frame: MultipartBody.Part,
    ): Response<LivenessStepResultDto> {
      val buf = okio.Buffer()
      stepIndex.writeTo(buf)
      val idx = buf.readUtf8().trim().toIntOrNull() ?: 0
      val done = idx >= 2
      return Response.success(
        LivenessStepResultDto(
          success = true,
          challengeId = "chal_123",
          completedSteps = idx + 1,
          totalSteps = 3,
          allCompleted = done,
          livenessToken = if (done) "live_tok_verified" else "",
        ),
      )
    }

    override suspend fun submitAppealPackage(
      bearer: String,
      deviceFingerprint: String,
      phoneToken: RequestBody,
      livenessToken: RequestBody,
      challengeId: RequestBody,
      documentType: RequestBody,
      explanation: RequestBody,
      frontDocument: MultipartBody.Part,
      backDocument: MultipartBody.Part?,
    ): Response<AppealSubmitResponseDto> {
      currentSnapshot = currentSnapshot.copy(
        status = "under_review",
        isRestricted = true,
        activeAppealId = "apl_test_1",
        appealSubmittedAtMs = System.currentTimeMillis(),
        canAppeal = false,
      )
      return Response.success(
        AppealSubmitResponseDto(
          success = true,
          moderation = currentSnapshot,
        ),
      )
    }
  }
}
