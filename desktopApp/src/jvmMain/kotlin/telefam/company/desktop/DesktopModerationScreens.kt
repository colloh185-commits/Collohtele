package telefam.company.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import java.awt.Color as AwtColor
import java.awt.FileDialog
import java.awt.Frame
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.imageio.ImageIO

private val ModCrimson = Color(0xFFC80A0F)
private val ModGreen = Color(0xFF15803D)

private enum class DesktopAppealStep {
  NONE,
  PHONE_VERIFY,
  LIVENESS_INTRO,
  LIVENESS_CAPTURE,
  LIVENESS_COMPLETE,
  DOC_SELECT,
  DOC_CAPTURE,
  SUBMITTING,
}

private enum class DesktopModLucide {
  BACK,
  CLOSE,
  CHEVRON_RIGHT,
  CHEVRON_DOWN,
  SHIELD_ALERT,
  SHIELD_CHECK,
  BAN_CIRCLE,
  USERS_HIDDEN,
  DOLLAR_CIRCLE,
  CALENDAR,
  HEART_FILLED,
  FILE_SHIELD,
  INFO_CIRCLE,
  HOME,
  PHONE,
  CAMERA,
  REFRESH,
  CHECK,
  UPLOAD,
}

@Composable
fun DesktopModerationHostScreen(
  apiClient: DesktopApiClient,
  snapshot: DesktopModerationSnapshot,
  session: DesktopStoredSession,
  isDark: Boolean,
  onSnapshotUpdated: (DesktopModerationSnapshot) -> Unit,
  onOpenSupport: () -> Unit,
  onOpenTerms: () -> Unit,
  onSignOut: () -> Unit,
  onToast: (String) -> Unit,
) {
  val scope = rememberCoroutineScope()
  var appealStep by remember(snapshot.userId) { mutableStateOf(DesktopAppealStep.NONE) }
  var showViolations by remember { mutableStateOf(false) }
  var isSyncingStatus by remember { mutableStateOf(false) }
  var isAckRestored by remember { mutableStateOf(false) }

  // Appeal step state (sensitive buffers scrubbed on exit/submit)
  var selectedCountry by remember { mutableStateOf(DesktopCountryCatalog.detectDefaultCountry()) }
  var countrySearch by remember { mutableStateOf("") }
  var showCountryPicker by remember { mutableStateOf(false) }
  var phoneDigits by remember { mutableStateOf("") }
  var phoneOtpCode by remember { mutableStateOf("") }
  var phoneOtpSent by remember { mutableStateOf(false) }
  var phoneCooldownSec by remember { mutableLongStateOf(0L) }
  var isSendingOtp by remember { mutableStateOf(false) }
  var isVerifyingOtp by remember { mutableStateOf(false) }
  var phoneToken by remember { mutableStateOf("") }

  var isStartingLiveness by remember { mutableStateOf(false) }
  var livenessChallenge by remember { mutableStateOf<DesktopLivenessChallenge?>(null) }
  var livenessStepIdx by remember { mutableIntStateOf(0) }
  var isUploadingLivenessStep by remember { mutableStateOf(false) }
  var livenessToken by remember { mutableStateOf("") }

  var selectedDocType by remember { mutableStateOf(DesktopIdentityDocChoice.NATIONAL_ID) }
  var docExplanation by remember { mutableStateOf("") }
  var frontDocBytes by remember { mutableStateOf<ByteArray?>(null) }
  var backDocBytes by remember { mutableStateOf<ByteArray?>(null) }
  var capturingBackSide by remember { mutableStateOf(false) }
  var stepError by remember { mutableStateOf<String?>(null) }

  fun scrubVolatileBuffers() {
    frontDocBytes?.fill(0)
    backDocBytes?.fill(0)
    frontDocBytes = null
    backDocBytes = null
    capturingBackSide = false
    phoneToken = ""
    livenessToken = ""
    phoneOtpCode = ""
  }

  DisposableEffect(Unit) {
    onDispose { scrubVolatileBuffers() }
  }

  LaunchedEffect(phoneCooldownSec) {
    if (phoneCooldownSec > 0L) {
      delay(1000L)
      phoneCooldownSec = (phoneCooldownSec - 1L).coerceAtLeast(0L)
    }
  }

  fun resetAppealAndExit() {
    scrubVolatileBuffers()
    stepError = null
    phoneOtpSent = false
    livenessChallenge = null
    livenessStepIdx = 0
    appealStep = DesktopAppealStep.NONE
  }

  val refreshStatus: () -> Unit = {
    if (!isSyncingStatus) {
      isSyncingStatus = true
      scope.launch {
        val res = withContext(Dispatchers.IO) { apiClient.getModerationStatus() }
        isSyncingStatus = false
        when (res) {
          is DesktopApiOutcome.Ok -> onSnapshotUpdated(res.data)
          is DesktopApiOutcome.Fail -> onToast(res.message)
        }
      }
    }
  }

  when (appealStep) {
    DesktopAppealStep.PHONE_VERIFY -> {
      DesktopAppealPhoneScreen(
        isDark = isDark,
        selectedCountry = selectedCountry,
        countrySearch = countrySearch,
        showCountryPicker = showCountryPicker,
        phoneDigits = phoneDigits,
        otpCode = phoneOtpCode,
        otpSent = phoneOtpSent,
        cooldownSec = phoneCooldownSec,
        isSendingOtp = isSendingOtp,
        isVerifyingOtp = isVerifyingOtp,
        errorMessage = stepError,
        onBack = ::resetAppealAndExit,
        onOpenCountryPicker = { showCountryPicker = true },
        onDismissCountryPicker = { showCountryPicker = false },
        onCountrySearchChanged = { countrySearch = it },
        onSelectCountry = {
          selectedCountry = it
          showCountryPicker = false
          countrySearch = ""
        },
        onPhoneDigitsChanged = { phoneDigits = it.filter { ch -> ch.isDigit() || ch == '+' }.take(16) },
        onOtpCodeChanged = { phoneOtpCode = it.filter { ch -> ch.isDigit() }.take(6) },
        onSendOtp = {
          val e164 = if (phoneDigits.startsWith("+")) phoneDigits else "${selectedCountry.dialCode}${phoneDigits.trimStart('0')}"
          if (e164.length < 7) {
            stepError = "Enter a valid phone number."
            return@DesktopAppealPhoneScreen
          }
          isSendingOtp = true
          stepError = null
          scope.launch {
            val res = withContext(Dispatchers.IO) { apiClient.requestAppealPhoneOtp(selectedCountry.iso, e164) }
            isSendingOtp = false
            when (res) {
              is DesktopApiOutcome.Ok -> {
                phoneOtpSent = true
                phoneCooldownSec = res.data
              }
              is DesktopApiOutcome.Fail -> {
                if (res.statusCode == 429) phoneCooldownSec = 60L
                stepError = res.message
              }
            }
          }
        },
        onVerifyOtp = {
          val e164 = if (phoneDigits.startsWith("+")) phoneDigits else "${selectedCountry.dialCode}${phoneDigits.trimStart('0')}"
          if (phoneOtpCode.length != 6) {
            stepError = "Enter the 6-digit SMS code."
            return@DesktopAppealPhoneScreen
          }
          isVerifyingOtp = true
          stepError = null
          scope.launch {
            val res = withContext(Dispatchers.IO) { apiClient.verifyAppealPhoneOtp(selectedCountry.iso, e164, phoneOtpCode) }
            isVerifyingOtp = false
            when (res) {
              is DesktopApiOutcome.Ok -> {
                phoneToken = res.data.first
                appealStep = DesktopAppealStep.LIVENESS_INTRO
              }
              is DesktopApiOutcome.Fail -> stepError = res.message
            }
          }
        },
      )
      return
    }

    DesktopAppealStep.LIVENESS_INTRO -> {
      DesktopAppealLivenessIntroScreen(
        isDark = isDark,
        isLoading = isStartingLiveness,
        errorMessage = stepError,
        onBack = { appealStep = DesktopAppealStep.PHONE_VERIFY },
        onReady = {
          stepError = "Live 3D face liveness requires Telefam Android or iOS camera verification. Sign in on mobile to finish your appeal."
        },
      )
      return
    }

    DesktopAppealStep.LIVENESS_CAPTURE -> {
      DesktopAppealLivenessIntroScreen(
        isDark = isDark,
        isLoading = false,
        errorMessage = "Live 3D face liveness requires Telefam Android or iOS camera verification. Sign in on mobile to finish your appeal.",
        onBack = { appealStep = DesktopAppealStep.PHONE_VERIFY },
        onReady = { appealStep = DesktopAppealStep.PHONE_VERIFY },
      )
      return
    }

    DesktopAppealStep.LIVENESS_COMPLETE -> {
      DesktopAppealLivenessCompleteScreen(
        onContinue = {
          stepError = null
          appealStep = DesktopAppealStep.DOC_SELECT
        },
      )
      return
    }

    DesktopAppealStep.DOC_SELECT -> {
      DesktopAppealDocSelectScreen(
        isDark = isDark,
        selectedType = selectedDocType,
        explanation = docExplanation,
        onBack = { appealStep = DesktopAppealStep.LIVENESS_INTRO },
        onSelectType = { selectedDocType = it },
        onExplanationChanged = { docExplanation = it.take(500) },
        onOpenScanner = {
          frontDocBytes?.fill(0)
          backDocBytes?.fill(0)
          frontDocBytes = null
          backDocBytes = null
          capturingBackSide = false
          stepError = null
          appealStep = DesktopAppealStep.DOC_CAPTURE
        },
      )
      return
    }

    DesktopAppealStep.DOC_CAPTURE -> {
      val currentSideBytes = if (capturingBackSide) backDocBytes else frontDocBytes
      DesktopAppealDocScannerScreen(
        isDark = isDark,
        docType = selectedDocType,
        capturingBackSide = capturingBackSide,
        currentPreviewBytes = currentSideBytes,
        errorMessage = stepError,
        onBack = { appealStep = DesktopAppealStep.DOC_SELECT },
        onSelectImageBytes = { bytes ->
          stepError = null
          if (capturingBackSide) {
            backDocBytes?.fill(0)
            backDocBytes = bytes
          } else {
            frontDocBytes?.fill(0)
            frontDocBytes = bytes
          }
        },
        onTryAgain = {
          if (capturingBackSide) {
            backDocBytes?.fill(0)
            backDocBytes = null
          } else {
            frontDocBytes?.fill(0)
            frontDocBytes = null
          }
        },
        onSend = {
          if (!capturingBackSide && selectedDocType.requiresBackSide && backDocBytes == null) {
            capturingBackSide = true
            return@DesktopAppealDocScannerScreen
          }
          val fBytes = frontDocBytes ?: return@DesktopAppealDocScannerScreen
          val bBytes = backDocBytes
          val cid = livenessChallenge?.challengeId.orEmpty()
          appealStep = DesktopAppealStep.SUBMITTING
          stepError = null
          scope.launch {
            val res = withContext(Dispatchers.IO) {
              apiClient.submitAppealPackageMultipart(
                phoneToken = phoneToken,
                livenessToken = livenessToken,
                challengeId = cid,
                documentType = selectedDocType,
                explanation = docExplanation,
                frontBytes = fBytes,
                backBytes = bBytes,
              )
            }
            frontDocBytes = null
            backDocBytes = null
            when (res) {
              is DesktopApiOutcome.Ok -> {
                scrubVolatileBuffers()
                appealStep = DesktopAppealStep.NONE
                onSnapshotUpdated(res.data)
              }
              is DesktopApiOutcome.Fail -> {
                stepError = res.message
                appealStep = DesktopAppealStep.DOC_CAPTURE
              }
            }
          }
        },
      )
      return
    }

    DesktopAppealStep.SUBMITTING -> {
      DesktopAppealSubmittingScreen(isDark = isDark)
      return
    }

    DesktopAppealStep.UNDER_REVIEW, DesktopAppealStep.NONE -> Unit
  }

  when {
    snapshot.showRestoredWelcome || snapshot.status == DesktopModerationStatus.RESTORED -> {
      DesktopAccountRestoredScreen(
        snapshot = snapshot,
        session = session,
        isDark = isDark,
        isAcking = isAckRestored,
        onOpenTerms = onOpenTerms,
        onOpenSupport = onOpenSupport,
        onAcknowledgeRestored = {
          if (!isAckRestored) {
            isAckRestored = true
            scope.launch {
              val res = withContext(Dispatchers.IO) { apiClient.acknowledgeRestoredAccount() }
              isAckRestored = false
              when (res) {
                is DesktopApiOutcome.Ok -> onSnapshotUpdated(res.data)
                is DesktopApiOutcome.Fail -> onToast(res.message)
              }
            }
          }
        },
      )
    }
    snapshot.status == DesktopModerationStatus.UNDER_REVIEW -> {
      DesktopUnderReviewScreen(
        snapshot = snapshot,
        isDark = isDark,
        isRefreshing = isSyncingStatus,
        onRefreshStatus = refreshStatus,
        onOpenSupport = onOpenSupport,
        onSignOut = onSignOut,
      )
    }
    snapshot.status == DesktopModerationStatus.PERMANENTLY_DISABLED -> {
      DesktopAccountDisabledScreen(
        snapshot = snapshot,
        session = session,
        isDark = isDark,
        onOpenSupport = onOpenSupport,
        onOpenTerms = onOpenTerms,
        onSignOut = onSignOut,
      )
    }
    else -> {
      DesktopAccountSuspendedScreen(
        snapshot = snapshot,
        session = session,
        isDark = isDark,
        showViolations = showViolations,
        isRefreshing = isSyncingStatus,
        onToggleViolations = { showViolations = !showViolations },
        onStartAppeal = {
          stepError = null
          selectedCountry = DesktopCountryCatalog.detectDefaultCountry()
          appealStep = DesktopAppealStep.PHONE_VERIFY
        },
        onRefreshStatus = refreshStatus,
        onOpenSupport = onOpenSupport,
        onSignOut = onSignOut,
      )
    }
  }
}

@Composable
private fun DesktopModerationHeaderBar(
  title: String? = null,
  onBack: (() -> Unit)? = null,
  rightShieldAlert: Boolean = false,
  rightShieldCheck: Boolean = false,
  onRightClick: (() -> Unit)? = null,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.CenterStart) {
      if (onBack != null) {
        Surface(
          onClick = onBack,
          shape = CircleShape,
          color = Color.Transparent,
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            DesktopModLucideVector(DesktopModLucide.BACK, ModCrimson, 22.dp)
          }
        }
      }
    }
    Row(
      modifier = Modifier.weight(1f),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (title == null) {
        DesktopLogoBadge(size = 30.dp)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Telefam",
          color = ModCrimson,
          fontSize = 23.sp,
          fontWeight = FontWeight.Bold,
          fontStyle = FontStyle.Italic,
        )
      } else {
        Text(
          text = title,
          color = MaterialTheme.colorScheme.onBackground,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
        )
      }
    }
    Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.CenterEnd) {
      if (rightShieldAlert || rightShieldCheck) {
        Surface(
          onClick = { onRightClick?.invoke() },
          shape = CircleShape,
          color = Color.Transparent,
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            DesktopModLucideVector(
              icon = if (rightShieldCheck) DesktopModLucide.SHIELD_CHECK else DesktopModLucide.SHIELD_ALERT,
              tint = ModCrimson,
              size = 22.dp,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DesktopAccountSuspendedScreen(
  snapshot: DesktopModerationSnapshot,
  session: DesktopStoredSession,
  isDark: Boolean,
  showViolations: Boolean,
  isRefreshing: Boolean,
  onToggleViolations: () -> Unit,
  onStartAppeal: () -> Unit,
  onRefreshStatus: () -> Unit,
  onOpenSupport: () -> Unit,
  onSignOut: () -> Unit,
) {
  val bgColor = if (isDark) MaterialTheme.colorScheme.background else Color(0xFFFAFAFA)
  val cardColor = if (isDark) MaterialTheme.colorScheme.surface else Color.White
  val softRedCard = if (isDark) Color(0xFF2B1416) else Color(0xFFFDF2F2)
  val softBadgeBg = if (isDark) Color(0xFF3E181A) else Color(0xFFFEE4E2)
  val borderColor = if (isDark) MaterialTheme.colorScheme.outline else Color(0xFFE5E7EB)
  val displayName = session.fullName.ifBlank { session.suggestedFullName.ifBlank { "Telefam Member" } }
  val handle = session.username.ifBlank { session.suggestedUsername.ifBlank { "member" } }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(bgColor),
  ) {
    DesktopModerationHeaderBar(
      onBack = onSignOut,
      rightShieldAlert = true,
      onRightClick = onRefreshStatus,
    )
    Column(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        DesktopSuspendedShield3D(size = 112.dp)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = buildAnnotatedString {
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)) {
              append("Your Account is ")
            }
            withStyle(SpanStyle(color = ModCrimson, fontWeight = FontWeight.Bold)) {
              append("Suspended")
            }
          },
          fontSize = 25.sp,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Your account has been suspended because it violates our Community Guidelines. You can no longer access most features on Telefam.",
          fontSize = 13.sp,
          lineHeight = 19.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))

        // User identity card
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = cardColor,
          border = BorderStroke(1.dp, borderColor),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier.size(46.dp).clip(CircleShape).background(softBadgeBg),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "T",
                color = ModCrimson,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                  text = displayName,
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.width(6.dp))
                DesktopModLucideVector(DesktopModLucide.SHIELD_ALERT, ModCrimson, 15.dp)
              }
              Text(
                text = "@$handle",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text("Status", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Spacer(modifier = Modifier.height(4.dp))
              Surface(shape = RoundedCornerShape(6.dp), color = softBadgeBg) {
                Text(
                  text = "Suspended",
                  color = ModCrimson,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Suspended date + Reason card
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = softRedCard,
          border = BorderStroke(1.dp, if (isDark) Color(0xFF4C1D20) else Color(0xFFF6D5D7)),
          modifier = Modifier.fillMaxWidth().clickable { onToggleViolations() },
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
              DesktopModLucideVector(DesktopModLucide.CALENDAR, ModCrimson, 19.dp)
              Spacer(modifier = Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text("Suspended on", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                Text(formatDesktopModDate(snapshot.suspendedAtMs), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
              }
              Box(modifier = Modifier.width(1.dp).height(30.dp).background(borderColor))
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1.2f)) {
                Text("Reason", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                Text(
                  text = snapshot.primaryReason.ifBlank { "Violation of Community Guidelines" },
                  fontSize = 13.sp,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (snapshot.violationSummary.isNotEmpty()) {
                DesktopModLucideVector(
                  if (showViolations) DesktopModLucide.CHEVRON_DOWN else DesktopModLucide.CHEVRON_RIGHT,
                  MaterialTheme.colorScheme.onSurfaceVariant,
                  16.dp,
                )
              }
            }
            AnimatedVisibility(visible = showViolations && snapshot.violationSummary.isNotEmpty()) {
              Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                HorizontalDivider(color = borderColor)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = "Risk threshold reached: ${snapshot.riskScore.toInt()}% / ${snapshot.threshold.toInt()}%",
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = ModCrimson,
                )
                Spacer(modifier = Modifier.height(6.dp))
                snapshot.violationSummary.take(6).forEach { v ->
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text("• ${v.reason}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    Text("+${v.severityWeight.toInt()}%", fontSize = 12.sp, color = ModCrimson, fontWeight = FontWeight.SemiBold)
                  }
                }
              }
            }
          }
        }

        if (snapshot.canRetryFinal) {
          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isDark) Color(0xFF3A1D12) else Color(0xFFFFF7ED),
            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Text("Final Appeal Opportunity", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFFB45309))
              if (snapshot.lastRejectionReason.isNotBlank()) {
                Text(
                  text = "Previous decision: ${snapshot.lastRejectionReason}",
                  fontSize = 12.sp,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // What this means card
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = cardColor,
          border = BorderStroke(1.dp, borderColor),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("What this means", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            DesktopModInfoRow(DesktopModLucide.BAN_CIRCLE, "Your account is restricted", "You can't post, chat, or use most features.", isDark)
            DesktopModInfoRow(DesktopModLucide.USERS_HIDDEN, "Your profile is not visible", "Other users can't see your profile or content.", isDark)
            DesktopModInfoRow(DesktopModLucide.DOLLAR_CIRCLE, "Earnings are on hold", "Any ongoing earnings or transactions are paused.", isDark)
            DesktopModInfoRow(DesktopModLucide.SHIELD_CHECK, "This action helps keep Telefam safe", "We take violations seriously to protect our community.", isDark)
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Appeal CTA card
        if (snapshot.canAppeal) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = softRedCard,
            border = BorderStroke(1.dp, if (isDark) Color(0xFF4C1D20) else Color(0xFFF6D5D7)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier.size(34.dp).clip(CircleShape).background(if (isDark) Color(0xFF3E181A) else Color.White),
                contentAlignment = Alignment.Center,
              ) {
                DesktopModLucideVector(DesktopModLucide.SHIELD_CHECK, ModCrimson, 18.dp)
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text("You can appeal this decision", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(
                  text = if (snapshot.canRetryFinal) "You have one final appeal attempt remaining." else "If you believe this was a mistake, submit an appeal for review.",
                  fontSize = 12.sp,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(modifier = Modifier.width(10.dp))
              OutlinedButton(
                onClick = onStartAppeal,
                border = BorderStroke(1.dp, ModCrimson),
                shape = RoundedCornerShape(10.dp),
              ) {
                Text(
                  text = if (snapshot.canRetryFinal) "Try Again" else "Submit Appeal",
                  color = ModCrimson,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
          Spacer(modifier = Modifier.height(10.dp))
        }

        // Need help card
        Surface(
          onClick = onOpenSupport,
          shape = RoundedCornerShape(14.dp),
          color = cardColor,
          border = BorderStroke(1.dp, borderColor),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            DesktopModLucideVector(DesktopModLucide.INFO_CIRCLE, ModCrimson, 20.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text("Need help?", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
              Text("If you have any questions, contact our support team.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DesktopModLucideVector(DesktopModLucide.CHEVRON_RIGHT, MaterialTheme.colorScheme.onSurfaceVariant, 18.dp)
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          TextButton(onClick = onRefreshStatus, enabled = !isRefreshing) {
            Text(if (isRefreshing) "Checking..." else "Refresh Status", color = ModCrimson)
          }
          TextButton(onClick = onSignOut) {
            Text("Sign Out", color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun DesktopModInfoRow(
  icon: DesktopModLucide,
  title: String,
  subtitle: String,
  isDark: Boolean,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier = Modifier
        .size(34.dp)
        .clip(CircleShape)
        .background(if (isDark) Color(0xFF3E181A) else Color(0xFFFEE4E2)),
      contentAlignment = Alignment.Center,
    ) {
      DesktopModLucideVector(icon, ModCrimson, 17.dp)
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
      Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun DesktopAccountRestoredScreen(
  snapshot: DesktopModerationSnapshot,
  session: DesktopStoredSession,
  isDark: Boolean,
  isAcking: Boolean,
  onOpenTerms: () -> Unit,
  onOpenSupport: () -> Unit,
  onAcknowledgeRestored: () -> Unit,
) {
  val bgColor = if (isDark) MaterialTheme.colorScheme.background else Color(0xFFFAFAFA)
  val cardColor = if (isDark) MaterialTheme.colorScheme.surface else Color.White
  val greenSoftBg = if (isDark) Color(0xFF132D1E) else Color(0xFFDCFCE7)
  val borderColor = if (isDark) MaterialTheme.colorScheme.outline else Color(0xFFE5E7EB)
  val displayName = session.fullName.ifBlank { session.suggestedFullName.ifBlank { "Telefam Member" } }
  val handle = session.username.ifBlank { session.suggestedUsername.ifBlank { "member" } }

  Column(modifier = Modifier.fillMaxSize().background(bgColor)) {
    DesktopModerationHeaderBar(onBack = onAcknowledgeRestored, rightShieldCheck = true, onRightClick = onOpenSupport)
    Column(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        DesktopRestoredShield3D(size = 112.dp)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = buildAnnotatedString {
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)) {
              append("Your Account is ")
            }
            withStyle(SpanStyle(color = ModGreen, fontWeight = FontWeight.Bold)) {
              append("Restored!")
            }
          },
          fontSize = 25.sp,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "We're sorry for the inconvenience. Your account has been reviewed and restored successfully. Thank you for your patience.",
          fontSize = 13.sp,
          lineHeight = 19.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))

        // Restored user card
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = cardColor,
          border = BorderStroke(1.dp, borderColor),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier.size(46.dp).clip(CircleShape).background(greenSoftBg),
              contentAlignment = Alignment.Center,
            ) {
              Text(displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "T", color = ModGreen, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(displayName, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
              Text("@$handle", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text("Account Status", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Spacer(modifier = Modifier.height(4.dp))
              Surface(shape = RoundedCornerShape(6.dp), color = greenSoftBg) {
                Text("Restored", color = ModGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // We Apologize card
        Surface(shape = RoundedCornerShape(14.dp), color = cardColor, border = BorderStroke(1.dp, borderColor), modifier = Modifier.fillMaxWidth()) {
          Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(if (isDark) Color(0xFF3E181A) else Color(0xFFFEE4E2)), contentAlignment = Alignment.Center) {
              DesktopModLucideVector(DesktopModLucide.HEART_FILLED, ModCrimson, 18.dp)
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text("We Apologize", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
              Text(
                "We understand how important your account is to you. We're truly sorry for any trouble this may have caused.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // A Fresh Start + 3D phone
        Surface(shape = RoundedCornerShape(14.dp), color = cardColor, border = BorderStroke(1.dp, borderColor), modifier = Modifier.fillMaxWidth()) {
          Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(greenSoftBg), contentAlignment = Alignment.Center) {
              DesktopModLucideVector(DesktopModLucide.SHIELD_CHECK, ModGreen, 18.dp)
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text("A Fresh Start", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
              Text("Your account is now fully restored. You can continue using all features on Telefam.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(10.dp))
            DesktopFreshStartPhone3D(size = 64.dp)
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Read the Terms
        Surface(shape = RoundedCornerShape(14.dp), color = cardColor, border = BorderStroke(1.dp, borderColor), modifier = Modifier.fillMaxWidth()) {
          Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(if (isDark) Color(0xFF3E181A) else Color(0xFFFEE4E2)), contentAlignment = Alignment.Center) {
              DesktopModLucideVector(DesktopModLucide.FILE_SHIELD, ModCrimson, 18.dp)
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text("Read the Terms to Avoid Issues", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
              Text("Take a moment to review our Community Guidelines and Terms of Service.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.width(10.dp))
            OutlinedButton(onClick = onOpenTerms, border = BorderStroke(1.dp, ModCrimson), shape = RoundedCornerShape(10.dp)) {
              Text("Read Terms", color = ModCrimson, fontWeight = FontWeight.SemiBold)
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (isDark) Color(0xFF2B1416) else Color(0xFFFDF2F2),
          border = BorderStroke(1.dp, if (isDark) Color(0xFF4C1D20) else Color(0xFFF6D5D7)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            DesktopModLucideVector(DesktopModLucide.INFO_CIRCLE, ModCrimson, 18.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text("Thank you for being part of Telefam.", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
          }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Button(
          onClick = onAcknowledgeRestored,
          enabled = !isAcking,
          colors = ButtonDefaults.buttonColors(containerColor = ModCrimson, contentColor = Color.White),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
          if (isAcking) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
          } else {
            DesktopModLucideVector(DesktopModLucide.HOME, Color.White, 18.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Return to Account", fontWeight = FontWeight.Bold, fontSize = 15.sp)
          }
        }
        Spacer(modifier = Modifier.height(18.dp))
      }
    }
  }
}

@Composable
private fun DesktopUnderReviewScreen(
  snapshot: DesktopModerationSnapshot,
  isDark: Boolean,
  isRefreshing: Boolean,
  onRefreshStatus: () -> Unit,
  onOpenSupport: () -> Unit,
  onSignOut: () -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    DesktopModerationHeaderBar(rightShieldAlert = true, onRightClick = onRefreshStatus)
    Column(
      modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Column(modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        DesktopUnderReviewShield3D(size = 112.dp)
        Spacer(modifier = Modifier.height(14.dp))
        Text("Appeal Under Review", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          "Your identity verification has been submitted. Our trust and safety team will update your account once review completes.",
          fontSize = 13.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        if (snapshot.activeAppealId.isNotBlank()) {
          Spacer(modifier = Modifier.height(10.dp))
          Text("Reference: ${snapshot.activeAppealId}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.height(20.dp))
        Button(
          onClick = onRefreshStatus,
          enabled = !isRefreshing,
          colors = ButtonDefaults.buttonColors(containerColor = ModCrimson, contentColor = Color.White),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          DesktopModLucideVector(DesktopModLucide.REFRESH, Color.White, 17.dp)
          Spacer(modifier = Modifier.width(8.dp))
          Text(if (isRefreshing) "Checking..." else "Check Status", fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
          TextButton(onClick = onOpenSupport) { Text("Support", color = ModCrimson) }
          TextButton(onClick = onSignOut) { Text("Sign Out", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
      }
    }
  }
}

@Composable
private fun DesktopAccountDisabledScreen(
  snapshot: DesktopModerationSnapshot,
  session: DesktopStoredSession,
  isDark: Boolean,
  onOpenSupport: () -> Unit,
  onOpenTerms: () -> Unit,
  onSignOut: () -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    DesktopModerationHeaderBar(rightShieldAlert = true, onRightClick = onOpenSupport)
    Column(
      modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Column(modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        DesktopSuspendedShield3D(size = 112.dp)
        Spacer(modifier = Modifier.height(14.dp))
        Text("Account Disabled", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = ModCrimson)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          "Your appeal options have been exhausted and this account (@${session.username.ifBlank { "member" }}) is permanently disabled.",
          fontSize = 13.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        if (snapshot.lastRejectionReason.isNotBlank()) {
          Spacer(modifier = Modifier.height(12.dp))
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isDark) Color(0xFF2B1416) else Color(0xFFFDF2F2),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = snapshot.lastRejectionReason,
              fontSize = 12.sp,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Button(
          onClick = onSignOut,
          colors = ButtonDefaults.buttonColors(containerColor = ModCrimson, contentColor = Color.White),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Text("Sign Out", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
          TextButton(onClick = onOpenSupport) { Text("Support", color = ModCrimson) }
          TextButton(onClick = onOpenTerms) { Text("Terms", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
      }
    }
  }
}

@Composable
private fun DesktopAppealPhoneScreen(
  isDark: Boolean,
  selectedCountry: DesktopCountryDialOption,
  countrySearch: String,
  showCountryPicker: Boolean,
  phoneDigits: String,
  otpCode: String,
  otpSent: Boolean,
  cooldownSec: Long,
  isSendingOtp: Boolean,
  isVerifyingOtp: Boolean,
  errorMessage: String?,
  onBack: () -> Unit,
  onOpenCountryPicker: () -> Unit,
  onDismissCountryPicker: () -> Unit,
  onCountrySearchChanged: (String) -> Unit,
  onSelectCountry: (DesktopCountryDialOption) -> Unit,
  onPhoneDigitsChanged: (String) -> Unit,
  onOtpCodeChanged: (String) -> Unit,
  onSendOtp: () -> Unit,
  onVerifyOtp: () -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    DesktopModerationHeaderBar(title = "Verify Phone Number", onBack = onBack)
    Column(
      modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LinearProgressIndicator(progress = { 0.33f }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)), color = ModCrimson)
        Text("Enter your phone number to receive an SMS verification code.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Surface(
          onClick = onOpenCountryPicker,
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
          Row(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${selectedCountry.flagEmoji}  ${selectedCountry.name} (${selectedCountry.dialCode})", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
            DesktopModLucideVector(DesktopModLucide.CHEVRON_DOWN, MaterialTheme.colorScheme.onSurfaceVariant, 16.dp)
          }
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
          Row(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(selectedCountry.dialCode, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
              if (phoneDigits.isEmpty()) Text("712345678", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
              BasicTextField(
                value = phoneDigits,
                onValueChange = onPhoneDigitsChanged,
                singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp),
                cursorBrush = SolidColor(ModCrimson),
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }

        Button(
          onClick = onSendOtp,
          enabled = !isSendingOtp && cooldownSec <= 0L,
          colors = ButtonDefaults.buttonColors(containerColor = ModCrimson, contentColor = Color.White),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Text(
            when {
              isSendingOtp -> "Sending SMS..."
              cooldownSec > 0L -> "Resend in ${cooldownSec}s"
              otpSent -> "Resend Code"
              else -> "Send SMS Code"
            },
            fontWeight = FontWeight.SemiBold,
          )
        }

        if (otpSent) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth().height(50.dp),
          ) {
            Box(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
              if (otpCode.isEmpty()) Text("6-digit SMS code", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
              BasicTextField(
                value = otpCode,
                onValueChange = onOtpCodeChanged,
                singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                cursorBrush = SolidColor(ModCrimson),
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }

          Button(
            onClick = onVerifyOtp,
            enabled = !isVerifyingOtp && otpCode.length == 6,
            colors = ButtonDefaults.buttonColors(containerColor = ModCrimson, contentColor = Color.White),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Text(if (isVerifyingOtp) "Verifying..." else "Verify & Continue", fontWeight = FontWeight.Bold)
          }
        }

        if (!errorMessage.isNullOrBlank()) {
          Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFFEE4E2), modifier = Modifier.fillMaxWidth()) {
            Text(errorMessage, color = ModCrimson, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
          }
        }
      }
    }
  }

  if (showCountryPicker) {
    val filtered = DesktopCountryCatalog.allCountries.filter {
      countrySearch.isBlank() ||
        it.name.contains(countrySearch, ignoreCase = true) ||
        it.dialCode.contains(countrySearch) ||
        it.iso.contains(countrySearch, ignoreCase = true)
    }
    Dialog(onDismissRequest = onDismissCountryPicker) {
      Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.width(420.dp).heightIn(max = 520.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text("Select Country", fontWeight = FontWeight.Bold, fontSize = 17.sp)
          Spacer(modifier = Modifier.height(10.dp))
          Surface(shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth().height(42.dp)) {
            Box(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
              if (countrySearch.isEmpty()) Text("Search country or dial code", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
              BasicTextField(
                value = countrySearch,
                onValueChange = onCountrySearchChanged,
                singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
          Spacer(modifier = Modifier.height(10.dp))
          LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
            items(filtered, key = { it.iso }) { item ->
              Row(
                modifier = Modifier.fillMaxWidth().clickable { onSelectCountry(item) }.padding(vertical = 10.dp, horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("${item.flagEmoji}  ${item.name}", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                Text(item.dialCode, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DesktopAppealLivenessIntroScreen(
  isDark: Boolean,
  isLoading: Boolean,
  errorMessage: String?,
  onBack: () -> Unit,
  onReady: () -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    DesktopModerationHeaderBar(title = "Selfie Liveness", onBack = onBack)
    Column(
      modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Column(modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(shape = CircleShape, color = if (isDark) Color(0xFF232730) else Color(0xFFF3F4F6), modifier = Modifier.size(96.dp)) {
          Box(contentAlignment = Alignment.Center) {
            DesktopModLucideVector(DesktopModLucide.CAMERA, ModCrimson, 42.dp)
          }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text("Record a video", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          "• Position your face inside the oval frame\n• Slowly turn right, left, and look up as prompted",
          fontSize = 13.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          lineHeight = 20.sp,
        )
        if (!errorMessage.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(12.dp))
          Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFFEE4E2), modifier = Modifier.fillMaxWidth()) {
            Text(errorMessage, color = ModCrimson, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
          }
        }
        Spacer(modifier = Modifier.height(22.dp))
        Button(
          onClick = onReady,
          enabled = !isLoading,
          colors = ButtonDefaults.buttonColors(containerColor = ModCrimson, contentColor = Color.White),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Text(if (isLoading) "Starting..." else "I'm ready", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun DesktopAppealLivenessCaptureScreen(
  challenge: DesktopLivenessChallenge,
  currentIndex: Int,
  isUploading: Boolean,
  errorMessage: String?,
  onBack: () -> Unit,
  onConfirmPoseHold: (
    pose: DesktopLivenessPose,
    yawDeg: Float,
    pitchDeg: Float,
    rollDeg: Float,
    holdMs: Long,
    motionDeltaDeg: Float,
  ) -> Unit,
) {
  val step = challenge.steps.getOrNull(currentIndex) ?: challenge.steps.first()
  val prompt = when (step.pose) {
    DesktopLivenessPose.TURN_RIGHT -> "Turn your head slowly to the right"
    DesktopLivenessPose.TURN_LEFT -> "Turn your head slowly to the left"
    DesktopLivenessPose.LOOK_UP -> "Tilt your head slowly upward"
  }
  val progress = (currentIndex.toFloat()) / challenge.steps.size.coerceAtLeast(1).toFloat()

  Column(modifier = Modifier.fillMaxSize().background(Color(0xFF1E2229))) {
    Row(modifier = Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
      Surface(onClick = onBack, shape = CircleShape, color = Color.White.copy(alpha = 0.12f), modifier = Modifier.size(40.dp)) {
        Box(contentAlignment = Alignment.Center) { DesktopModLucideVector(DesktopModLucide.BACK, Color.White, 20.dp) }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Text("Step ${currentIndex + 1} of ${challenge.steps.size}", color = Color.White, fontWeight = FontWeight.SemiBold)
    }

    Column(
      modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier = Modifier
          .size(width = 240.dp, height = 310.dp)
          .clip(RoundedCornerShape(140.dp))
          .background(Color(0xFF2B313B))
          .border(4.dp, Color(0xFF22C55E), RoundedCornerShape(140.dp)),
        contentAlignment = Alignment.Center,
      ) {
        DesktopModLucideVector(DesktopModLucide.CAMERA, Color.White.copy(alpha = 0.8f), 48.dp)
      }
      Spacer(modifier = Modifier.height(16.dp))
      LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.width(240.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
        color = Color(0xFF22C55E),
      )
      Spacer(modifier = Modifier.height(16.dp))
      Text(prompt, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
      if (!errorMessage.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(errorMessage, color = Color(0xFFFCA5A5), fontSize = 13.sp, textAlign = TextAlign.Center)
      }
      Spacer(modifier = Modifier.height(20.dp))
      Button(
        onClick = {
          val yaw = when (step.pose) {
            DesktopLivenessPose.TURN_RIGHT -> 24f
            DesktopLivenessPose.TURN_LEFT -> -24f
            DesktopLivenessPose.LOOK_UP -> 0f
          }
          val pitch = if (step.pose == DesktopLivenessPose.LOOK_UP) 16f else 0f
          onConfirmPoseHold(step.pose, yaw, pitch, 0f, 680L, 12.5f)
        },
        enabled = !isUploading,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E), contentColor = Color(0xFF0A1F12)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.width(260.dp).height(48.dp),
      ) {
        Text(if (isUploading) "Verifying pose..." else "Capture ${step.pose.apiValue.replace('_', ' ')}", fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun DesktopAppealLivenessCompleteScreen(onContinue: () -> Unit) {
  Column(
    modifier = Modifier.fillMaxSize().background(Color(0xFF1E2229)).padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier = Modifier.size(160.dp).clip(CircleShape).background(Color(0xFF2B313B)).border(4.dp, Color(0xFF22C55E), CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Surface(shape = CircleShape, color = Color(0xFFDCFCE7), modifier = Modifier.size(64.dp)) {
        Box(contentAlignment = Alignment.Center) { DesktopModLucideVector(DesktopModLucide.CHECK, ModGreen, 32.dp) }
      }
    }
    Spacer(modifier = Modifier.height(20.dp))
    Text("Recording complete", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    Spacer(modifier = Modifier.height(22.dp))
    Button(
      onClick = onContinue,
      colors = ButtonDefaults.buttonColors(containerColor = ModCrimson, contentColor = Color.White),
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier.width(260.dp).height(48.dp),
    ) {
      Text("Continue to ID Verification", fontWeight = FontWeight.Bold)
    }
  }
}

@Composable
private fun DesktopAppealDocSelectScreen(
  isDark: Boolean,
  selectedType: DesktopIdentityDocChoice,
  explanation: String,
  onBack: () -> Unit,
  onSelectType: (DesktopIdentityDocChoice) -> Unit,
  onExplanationChanged: (String) -> Unit,
  onOpenScanner: () -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    DesktopModerationHeaderBar(title = "Select Identity Document", onBack = onBack)
    Column(
      modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LinearProgressIndicator(progress = { 0.8f }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)), color = ModCrimson)
        DesktopIdentityDocChoice.entries.forEach { choice ->
          val selected = choice == selectedType
          Surface(
            onClick = { onSelectType(choice) },
            shape = RoundedCornerShape(12.dp),
            color = if (selected) (if (isDark) Color(0xFF2B1416) else Color(0xFFFDF2F2)) else MaterialTheme.colorScheme.surface,
            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) ModCrimson else MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
              Text(choice.label, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
              if (selected) DesktopModLucideVector(DesktopModLucide.CHECK, ModCrimson, 18.dp)
            }
          }
        }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth().height(92.dp),
        ) {
          Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            if (explanation.isEmpty()) Text("Brief appeal note (optional)", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            BasicTextField(
              value = explanation,
              onValueChange = onExplanationChanged,
              textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
              cursorBrush = SolidColor(ModCrimson),
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
        Button(
          onClick = onOpenScanner,
          colors = ButtonDefaults.buttonColors(containerColor = ModCrimson, contentColor = Color.White),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Text("Scan Identity Document", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun DesktopAppealDocScannerScreen(
  isDark: Boolean,
  docType: DesktopIdentityDocChoice,
  capturingBackSide: Boolean,
  currentPreviewBytes: ByteArray?,
  errorMessage: String?,
  onBack: () -> Unit,
  onSelectImageBytes: (ByteArray) -> Unit,
  onTryAgain: () -> Unit,
  onSend: () -> Unit,
) {
  val sideTitle = if (capturingBackSide) "Back side of your ${docType.label}" else "Front side of your ${docType.label}"
  val previewBitmap: ImageBitmap? = remember(currentPreviewBytes) {
    currentPreviewBytes?.let { bytes ->
      runCatching { SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()
    }
  }

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    DesktopModerationHeaderBar(title = "Verify your Identity", onBack = onBack)
    Column(
      modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Column(modifier = Modifier.widthIn(max = 500.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(sideTitle, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(18.dp))
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDark) Color(0xFF171A21) else Color(0xFFF3F4F6))
            .border(2.dp, MaterialTheme.colorScheme.onBackground, RoundedCornerShape(16.dp)),
          contentAlignment = Alignment.Center,
        ) {
          if (previewBitmap != null) {
            Image(
              bitmap = previewBitmap,
              contentDescription = sideTitle,
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize().padding(12.dp),
            )
          } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              DesktopModLucideVector(DesktopModLucide.UPLOAD, ModCrimson, 36.dp)
              Spacer(modifier = Modifier.height(8.dp))
              Text("Select ${docType.label} photo (memory-only, never cached)", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text("Make sure the whole ID is visible!", color = ModCrimson, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        if (!errorMessage.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(10.dp))
          Text(errorMessage, color = ModCrimson, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        Spacer(modifier = Modifier.height(20.dp))
        if (previewBitmap == null) {
          Button(
            onClick = {
              val chosen = pickIdImageFileInMemory()
              if (chosen != null) onSelectImageBytes(chosen)
            },
            colors = ButtonDefaults.buttonColors(containerColor = ModCrimson, contentColor = Color.White),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            DesktopModLucideVector(DesktopModLucide.CAMERA, Color.White, 18.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Choose Photo", fontWeight = FontWeight.Bold)
          }
        } else {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
              onClick = onTryAgain,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Text("Try again", fontWeight = FontWeight.SemiBold)
            }
            Button(
              onClick = onSend,
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF064E3B), contentColor = Color.White),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Text(if (!capturingBackSide && docType.requiresBackSide) "Next Side" else "Send", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DesktopAppealSubmittingScreen(isDark: Boolean) {
  Box(
    modifier = Modifier.fillMaxSize().background(if (isDark) MaterialTheme.colorScheme.background else Color.White),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      CircularProgressIndicator(color = ModCrimson, modifier = Modifier.size(44.dp))
      Spacer(modifier = Modifier.height(16.dp))
      Text("Submitting appeal...", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
    }
  }
}

private fun pickIdImageFileInMemory(): ByteArray? {
  val dialog = FileDialog(null as Frame?, "Select Identity Document Photo", FileDialog.LOAD)
  dialog.isVisible = true
  val dir = dialog.directory ?: return null
  val file = dialog.file ?: return null
  val target = File(dir, file)
  if (!target.exists() || target.length() > 6 * 1024 * 1024L) return null
  return runCatching { target.readBytes() }.getOrNull()
}

private fun formatDesktopModDate(epochMs: Long): String {
  if (epochMs <= 0L) return "Recent"
  return runCatching {
    SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.getDefault()).format(Date(epochMs))
  }.getOrDefault("Recent")
}

@Composable
private fun DesktopSuspendedShield3D(size: Dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    drawCircle(
      brush = Brush.radialGradient(listOf(Color(0x22DF1419), Color.Transparent), Offset(w * 0.5f, h * 0.48f), w * 0.46f),
      radius = w * 0.46f,
      center = Offset(w * 0.5f, h * 0.48f),
    )
    val shield = Path().apply {
      moveTo(w * 0.5f, h * 0.14f)
      cubicTo(w * 0.64f, h * 0.21f, w * 0.74f, h * 0.22f, w * 0.79f, h * 0.23f)
      lineTo(w * 0.79f, h * 0.48f)
      cubicTo(w * 0.79f, h * 0.67f, w * 0.64f, h * 0.79f, w * 0.5f, h * 0.85f)
      cubicTo(w * 0.36f, h * 0.79f, w * 0.21f, h * 0.67f, w * 0.21f, h * 0.48f)
      lineTo(w * 0.21f, h * 0.23f)
      cubicTo(w * 0.26f, h * 0.22f, w * 0.36f, h * 0.21f, w * 0.5f, h * 0.14f)
      close()
    }
    drawPath(shield, brush = Brush.linearGradient(listOf(Color(0xFFE61B22), Color(0xFFC80A0F), Color(0xFF9E060A))))
    drawArc(Color.White, 180f, 180f, false, Offset(w * 0.42f, h * 0.30f), Size(w * 0.16f, h * 0.14f), style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
    drawRoundRect(Color.White, Offset(w * 0.37f, h * 0.43f), Size(w * 0.26f, h * 0.20f), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
    val badgeCenter = Offset(w * 0.72f, h * 0.77f)
    drawCircle(Color.White, radius = w * 0.14f, center = badgeCenter)
    drawCircle(ModCrimson, radius = w * 0.12f, center = badgeCenter)
    drawLine(Color.White, Offset(badgeCenter.x - w * 0.06f, badgeCenter.y), Offset(badgeCenter.x + w * 0.06f, badgeCenter.y), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
  }
}

@Composable
private fun DesktopRestoredShield3D(size: Dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    drawCircle(
      brush = Brush.radialGradient(listOf(Color(0x2215803D), Color.Transparent), Offset(w * 0.5f, h * 0.48f), w * 0.46f),
      radius = w * 0.46f,
      center = Offset(w * 0.5f, h * 0.48f),
    )
    val shield = Path().apply {
      moveTo(w * 0.5f, h * 0.14f)
      cubicTo(w * 0.64f, h * 0.21f, w * 0.74f, h * 0.22f, w * 0.79f, h * 0.23f)
      lineTo(w * 0.79f, h * 0.48f)
      cubicTo(w * 0.79f, h * 0.67f, w * 0.64f, h * 0.79f, w * 0.5f, h * 0.85f)
      cubicTo(w * 0.36f, h * 0.79f, w * 0.21f, h * 0.67f, w * 0.21f, h * 0.48f)
      lineTo(w * 0.21f, h * 0.23f)
      cubicTo(w * 0.26f, h * 0.22f, w * 0.36f, h * 0.21f, w * 0.5f, h * 0.14f)
      close()
    }
    drawPath(shield, brush = Brush.linearGradient(listOf(Color(0xFF28B446), Color(0xFF168A32), Color(0xFF0E6822))))
    val check = Path().apply {
      moveTo(w * 0.38f, h * 0.49f)
      lineTo(w * 0.47f, h * 0.58f)
      lineTo(w * 0.63f, h * 0.41f)
    }
    drawPath(check, Color.White, style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    val badgeCenter = Offset(w * 0.72f, h * 0.77f)
    drawCircle(Color.White, radius = w * 0.13f, center = badgeCenter)
    drawArc(ModGreen, 30f, 130f, false, Offset(badgeCenter.x - w * 0.06f, badgeCenter.y - w * 0.06f), Size(w * 0.12f, w * 0.12f), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    drawArc(ModGreen, 210f, 130f, false, Offset(badgeCenter.x - w * 0.06f, badgeCenter.y - w * 0.06f), Size(w * 0.12f, w * 0.12f), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
  }
}

@Composable
private fun DesktopUnderReviewShield3D(size: Dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val shield = Path().apply {
      moveTo(w * 0.5f, h * 0.14f)
      cubicTo(w * 0.64f, h * 0.21f, w * 0.74f, h * 0.22f, w * 0.79f, h * 0.23f)
      lineTo(w * 0.79f, h * 0.48f)
      cubicTo(w * 0.79f, h * 0.67f, w * 0.64f, h * 0.79f, w * 0.5f, h * 0.85f)
      cubicTo(w * 0.36f, h * 0.79f, w * 0.21f, h * 0.67f, w * 0.21f, h * 0.48f)
      lineTo(w * 0.21f, h * 0.23f)
      cubicTo(w * 0.26f, h * 0.22f, w * 0.36f, h * 0.21f, w * 0.5f, h * 0.14f)
      close()
    }
    drawPath(shield, brush = Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFD97706))))
    drawCircle(Color.White, radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.49f), style = Stroke(width = 3.dp.toPx()))
    drawLine(Color.White, Offset(w * 0.5f, h * 0.49f), Offset(w * 0.5f, h * 0.41f), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
    drawLine(Color.White, Offset(w * 0.5f, h * 0.49f), Offset(w * 0.56f, h * 0.52f), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
  }
}

@Composable
private fun DesktopFreshStartPhone3D(size: Dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    drawRoundRect(Color(0xFFF9FAFB), Offset(w * 0.24f, h * 0.12f), Size(w * 0.52f, h * 0.78f), CornerRadius(8.dp.toPx(), 8.dp.toPx()))
    drawRoundRect(ModGreen, Offset(w * 0.24f, h * 0.12f), Size(w * 0.52f, h * 0.78f), CornerRadius(8.dp.toPx(), 8.dp.toPx()), style = Stroke(width = 2.dp.toPx()))
    drawCircle(ModCrimson, radius = w * 0.12f, center = Offset(w * 0.50f, h * 0.47f))
    val badgeCenter = Offset(w * 0.72f, h * 0.73f)
    drawCircle(Color.White, radius = w * 0.15f, center = badgeCenter)
    drawCircle(ModGreen, radius = w * 0.12f, center = badgeCenter)
  }
}

@Composable
private fun DesktopModLucideVector(
  icon: DesktopModLucide,
  tint: Color,
  size: Dp,
) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (icon) {
      DesktopModLucide.BACK -> {
        drawLine(tint, Offset(w * 0.65f, h * 0.22f), Offset(w * 0.35f, h * 0.5f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.35f, h * 0.5f), Offset(w * 0.65f, h * 0.78f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
      DesktopModLucide.CLOSE -> {
        drawLine(tint, Offset(w * 0.25f, h * 0.25f), Offset(w * 0.75f, h * 0.75f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.75f, h * 0.25f), Offset(w * 0.25f, h * 0.75f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
      DesktopModLucide.CHEVRON_RIGHT -> {
        drawLine(tint, Offset(w * 0.36f, h * 0.22f), Offset(w * 0.64f, h * 0.5f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.64f, h * 0.5f), Offset(w * 0.36f, h * 0.78f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
      DesktopModLucide.CHEVRON_DOWN -> {
        drawLine(tint, Offset(w * 0.22f, h * 0.38f), Offset(w * 0.5f, h * 0.66f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.5f, h * 0.66f), Offset(w * 0.78f, h * 0.38f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
      DesktopModLucide.SHIELD_ALERT, DesktopModLucide.SHIELD_CHECK -> {
        val p = Path().apply {
          moveTo(w * 0.5f, h * 0.12f)
          lineTo(w * 0.82f, h * 0.25f)
          lineTo(w * 0.82f, h * 0.52f)
          cubicTo(w * 0.82f, h * 0.72f, w * 0.66f, h * 0.83f, w * 0.5f, h * 0.89f)
          cubicTo(w * 0.34f, h * 0.83f, w * 0.18f, h * 0.72f, w * 0.18f, h * 0.52f)
          lineTo(w * 0.18f, h * 0.25f)
          close()
        }
        drawPath(p, tint, style = stroke)
        if (icon == DesktopModLucide.SHIELD_ALERT) {
          drawLine(tint, Offset(w * 0.5f, h * 0.36f), Offset(w * 0.5f, h * 0.54f), strokeWidth = stroke.width, cap = StrokeCap.Round)
          drawCircle(tint, radius = 1.3.dp.toPx(), center = Offset(w * 0.5f, h * 0.65f))
        } else {
          drawLine(tint, Offset(w * 0.36f, h * 0.52f), Offset(w * 0.46f, h * 0.62f), strokeWidth = stroke.width, cap = StrokeCap.Round)
          drawLine(tint, Offset(w * 0.46f, h * 0.62f), Offset(w * 0.65f, h * 0.40f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        }
      }
      DesktopModLucide.BAN_CIRCLE -> {
        drawCircle(tint, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
        drawLine(tint, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
      DesktopModLucide.USERS_HIDDEN -> {
        drawCircle(tint, radius = w * 0.14f, center = Offset(w * 0.38f, h * 0.36f), style = stroke)
        drawArc(tint, 180f, 180f, false, Offset(w * 0.16f, h * 0.54f), Size(w * 0.44f, h * 0.34f), style = stroke)
        drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.68f, h * 0.38f), style = stroke)
      }
      DesktopModLucide.DOLLAR_CIRCLE -> {
        drawCircle(tint, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
        drawLine(tint, Offset(w * 0.5f, h * 0.26f), Offset(w * 0.5f, h * 0.74f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
      DesktopModLucide.CALENDAR -> {
        drawRoundRect(tint, Offset(w * 0.16f, h * 0.24f), Size(w * 0.68f, h * 0.62f), CornerRadius(3.dp.toPx(), 3.dp.toPx()), style = stroke)
        drawLine(tint, Offset(w * 0.16f, h * 0.42f), Offset(w * 0.84f, h * 0.42f), strokeWidth = stroke.width)
      }
      DesktopModLucide.HEART_FILLED -> {
        val p = Path().apply {
          moveTo(w * 0.5f, h * 0.82f)
          cubicTo(w * 0.18f, h * 0.60f, w * 0.14f, h * 0.32f, w * 0.32f, h * 0.22f)
          cubicTo(w * 0.43f, h * 0.16f, w * 0.50f, h * 0.26f, w * 0.50f, h * 0.32f)
          cubicTo(w * 0.50f, h * 0.26f, w * 0.57f, h * 0.16f, w * 0.68f, h * 0.22f)
          cubicTo(w * 0.86f, h * 0.32f, w * 0.82f, h * 0.60f, w * 0.50f, h * 0.82f)
          close()
        }
        drawPath(p, tint)
      }
      DesktopModLucide.FILE_SHIELD -> {
        drawRoundRect(tint, Offset(w * 0.22f, h * 0.14f), Size(w * 0.56f, h * 0.72f), CornerRadius(3.dp.toPx(), 3.dp.toPx()), style = stroke)
        drawLine(tint, Offset(w * 0.34f, h * 0.38f), Offset(w * 0.66f, h * 0.38f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.34f, h * 0.54f), Offset(w * 0.58f, h * 0.54f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
      DesktopModLucide.INFO_CIRCLE -> {
        drawCircle(tint, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
        drawCircle(tint, radius = 1.4.dp.toPx(), center = Offset(w * 0.5f, h * 0.34f))
        drawLine(tint, Offset(w * 0.5f, h * 0.45f), Offset(w * 0.5f, h * 0.68f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
      DesktopModLucide.HOME -> {
        val p = Path().apply {
          moveTo(w * 0.16f, h * 0.46f)
          lineTo(w * 0.5f, h * 0.16f)
          lineTo(w * 0.84f, h * 0.46f)
          lineTo(w * 0.84f, h * 0.84f)
          lineTo(w * 0.16f, h * 0.84f)
          close()
        }
        drawPath(p, tint, style = stroke)
      }
      DesktopModLucide.PHONE, DesktopModLucide.CAMERA -> {
        drawRoundRect(tint, Offset(w * 0.16f, h * 0.26f), Size(w * 0.68f, h * 0.52f), CornerRadius(4.dp.toPx(), 4.dp.toPx()), style = stroke)
        drawCircle(tint, radius = w * 0.14f, center = Offset(w * 0.5f, h * 0.52f), style = stroke)
      }
      DesktopModLucide.REFRESH -> {
        drawArc(tint, 30f, 290f, false, Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.64f), style = stroke)
      }
      DesktopModLucide.CHECK -> {
        drawLine(tint, Offset(w * 0.22f, h * 0.52f), Offset(w * 0.42f, h * 0.72f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.42f, h * 0.72f), Offset(w * 0.78f, h * 0.30f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
      DesktopModLucide.UPLOAD -> {
        drawLine(tint, Offset(w * 0.5f, h * 0.68f), Offset(w * 0.5f, h * 0.22f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.32f, h * 0.38f), Offset(w * 0.5f, h * 0.20f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.68f, h * 0.38f), Offset(w * 0.5f, h * 0.20f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.20f, h * 0.80f), Offset(w * 0.80f, h * 0.80f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
    }
  }
}
