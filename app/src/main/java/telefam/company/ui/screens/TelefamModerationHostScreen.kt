package telefam.company.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.telefam.company.app.R
import telefam.company.core.NetworkTier
import telefam.company.data.model.CountryDialOption
import telefam.company.moderation.AppealFlowStep
import telefam.company.moderation.IdentityDocumentChoice
import telefam.company.moderation.ModerationAccountStatus
import telefam.company.moderation.ModerationStatusSnapshot
import telefam.company.moderation.ModerationUiState
import telefam.company.ui.components.FreshStartPhone3DGraphic
import telefam.company.ui.components.LucideBanCircleIcon
import telefam.company.ui.components.LucideCalendarIcon
import telefam.company.ui.components.LucideDollarCircleIcon
import telefam.company.ui.components.LucideFileShieldIcon
import telefam.company.ui.components.LucideHeartFilledIcon
import telefam.company.ui.components.LucideHomeIcon
import telefam.company.ui.components.LucideInfoCircleIcon
import telefam.company.ui.components.LucideShieldAlertIcon
import telefam.company.ui.components.LucideShieldCheckIcon
import telefam.company.ui.components.LucideUsersHiddenIcon
import telefam.company.ui.components.RestoredShield3DHero
import telefam.company.ui.components.SuspendedShield3DHero
import telefam.company.ui.components.TelefamLogoBadge
import telefam.company.ui.components.UnderReviewShield3DHero
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.theme.TelefamDarkBorder
import telefam.company.ui.theme.TelefamDarkSurface
import telefam.company.ui.theme.TelefamPureWhite
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TelefamModerationHostScreen(
  state: ModerationUiState,
  fullName: String,
  username: String,
  avatarLocalOrUrl: String?,
  networkTier: NetworkTier,
  onToggleViolations: () -> Unit,
  onStartAppeal: () -> Unit,
  onAppealBack: () -> Unit,
  onSelectCountry: (CountryDialOption) -> Unit,
  onCountrySearchChanged: (String) -> Unit,
  onPhoneDigitsChanged: (String) -> Unit,
  onPhoneOtpChanged: (String) -> Unit,
  onRequestPhoneOtp: () -> Unit,
  onVerifyPhoneOtp: () -> Unit,
  onBeginLiveness: () -> Unit,
  onSubmitLivenessStep: (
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
  ) -> Unit,
  onContinueFromLivenessComplete: () -> Unit,
  onSelectDocType: (IdentityDocumentChoice) -> Unit,
  onDocExplanationChanged: (String) -> Unit,
  onOpenDocScanner: () -> Unit,
  onToggleDocFlash: () -> Unit,
  onFlipDocCamera: () -> Unit,
  onCapturedDocSide: (ByteArray) -> Unit,
  onRetakeDocSide: () -> Unit,
  onConfirmDocSide: () -> Unit,
  onRefreshStatus: () -> Unit,
  onAcknowledgeRestored: () -> Unit,
  onOpenSupport: () -> Unit,
  onOpenTerms: () -> Unit,
  onSignOut: () -> Unit,
) {
  val snap = state.snapshot

  // Appeal pipeline sub-screens take priority when active
  when (state.appealStep) {
    AppealFlowStep.PHONE_VERIFY -> {
      BackHandler { onAppealBack() }
      AppealPhoneVerificationScreen(
        state = state,
        onBack = onAppealBack,
        onSelectCountry = onSelectCountry,
        onCountrySearchChanged = onCountrySearchChanged,
        onPhoneDigitsChanged = onPhoneDigitsChanged,
        onPhoneOtpChanged = onPhoneOtpChanged,
        onSendOtp = onRequestPhoneOtp,
        onVerifyOtp = onVerifyPhoneOtp,
      )
      return
    }
    AppealFlowStep.LIVENESS_INTRO -> {
      BackHandler { onAppealBack() }
      AppealLivenessIntroScreen(
        isLoading = state.isStartingLiveness,
        errorMessage = state.errorMessage,
        onBack = onAppealBack,
        onReady = onBeginLiveness,
      )
      return
    }
    AppealFlowStep.LIVENESS_CAMERA -> {
      BackHandler { onAppealBack() }
      AppealLivenessCameraScreen(
        state = state,
        onBack = onAppealBack,
        onStepCaptured = onSubmitLivenessStep,
      )
      return
    }
    AppealFlowStep.LIVENESS_COMPLETE -> {
      BackHandler { onContinueFromLivenessComplete() }
      AppealLivenessCompleteScreen(
        onContinue = onContinueFromLivenessComplete,
      )
      return
    }
    AppealFlowStep.DOC_SELECT -> {
      BackHandler { onAppealBack() }
      AppealDocTypeSelectScreen(
        selectedType = state.selectedDocType,
        explanation = state.docExplanation,
        onBack = onAppealBack,
        onSelectType = onSelectDocType,
        onExplanationChanged = onDocExplanationChanged,
        onOpenScanner = onOpenDocScanner,
      )
      return
    }
    AppealFlowStep.DOC_CAMERA -> {
      BackHandler { onAppealBack() }
      AppealDocScannerScreen(
        state = state,
        onBack = onAppealBack,
        onClose = { onAppealBack() },
        onToggleFlash = onToggleDocFlash,
        onFlipCamera = onFlipDocCamera,
        onCapturedBytes = onCapturedDocSide,
        onRetake = onRetakeDocSide,
        onConfirmSend = onConfirmDocSide,
      )
      return
    }
    AppealFlowStep.SUBMITTING -> {
      AppealSubmittingScreen()
      return
    }
    AppealFlowStep.UNDER_REVIEW -> {
      AppealUnderReviewScreen(
        snap = snap,
        networkTier = networkTier,
        onRefreshStatus = onRefreshStatus,
        onOpenSupport = onOpenSupport,
        onSignOut = onSignOut,
      )
      return
    }
    AppealFlowStep.NONE -> Unit
  }

  when {
    snap.showRestoredWelcome || snap.status == ModerationAccountStatus.RESTORED -> {
      AccountRestoredScreen(
        snap = snap,
        fullName = fullName,
        username = username,
        avatarLocalOrUrl = avatarLocalOrUrl,
        isAcknowledging = state.isAcknowledgingRestore,
        onAcknowledgeRestored = onAcknowledgeRestored,
        onOpenTerms = onOpenTerms,
        onOpenSupport = onOpenSupport,
      )
    }
    snap.status == ModerationAccountStatus.UNDER_REVIEW -> {
      AppealUnderReviewScreen(
        snap = snap,
        networkTier = networkTier,
        onRefreshStatus = onRefreshStatus,
        onOpenSupport = onOpenSupport,
        onSignOut = onSignOut,
      )
    }
    snap.status == ModerationAccountStatus.PERMANENTLY_DISABLED -> {
      AccountDisabledScreen(
        snap = snap,
        fullName = fullName,
        username = username,
        avatarLocalOrUrl = avatarLocalOrUrl,
        networkTier = networkTier,
        onOpenSupport = onOpenSupport,
        onOpenTerms = onOpenTerms,
        onSignOut = onSignOut,
      )
    }
    else -> {
      AccountSuspendedScreen(
        snap = snap,
        showViolationDetails = state.showViolationDetails,
        fullName = fullName,
        username = username,
        avatarLocalOrUrl = avatarLocalOrUrl,
        networkTier = networkTier,
        onToggleViolations = onToggleViolations,
        onStartAppeal = onStartAppeal,
        onOpenSupport = onOpenSupport,
        onSignOut = onSignOut,
      )
    }
  }
}

@Composable
fun AccountSuspendedScreen(
  snap: ModerationStatusSnapshot,
  showViolationDetails: Boolean,
  fullName: String,
  username: String,
  avatarLocalOrUrl: String?,
  networkTier: NetworkTier,
  onToggleViolations: () -> Unit,
  onStartAppeal: () -> Unit,
  onOpenSupport: () -> Unit,
  onSignOut: () -> Unit,
) {
  val isDark = LocalTelefamDarkTheme.current
  val bg = if (isDark) MaterialTheme.colorScheme.background else Color(0xFFFAFAFC)
  val cardBg = if (isDark) TelefamDarkSurface else TelefamPureWhite
  val border = if (isDark) TelefamDarkBorder else Color(0xFFECEEF2)
  val primaryText = if (isDark) Color(0xFFF3F4F6) else Color(0xFF14161A)
  val mutedText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
  val softRedCard = if (isDark) Color(0xFF281619) else Color(0xFFFDF6F6)
  val softRedBorder = if (isDark) Color(0xFF4A2125) else Color(0xFFF5DADA)
  val redAccent = if (isDark) Color(0xFFEF4444) else TelefamCrimson

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bg)
      .statusBarsPadding()
      .navigationBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 560.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      ModerationBrandHeader(
        showRestored = false,
        networkTier = networkTier,
        onLeftClick = onSignOut,
        onRightShieldClick = onOpenSupport,
      )

      SuspendedShield3DHero(size = 118.dp)
      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text = buildAnnotatedString {
          withStyle(SpanStyle(color = primaryText)) {
            append(stringResource(R.string.mod_suspended_title_prefix))
          }
          withStyle(SpanStyle(color = redAccent)) {
            append(stringResource(R.string.mod_suspended_title_highlight))
          }
        },
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 25.sp),
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = stringResource(R.string.mod_suspended_subtitle),
        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
        color = mutedText,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 8.dp),
      )

      Spacer(modifier = Modifier.height(18.dp))

      // Identity Status Card
      ModerationIdentityCard(
        fullName = fullName,
        username = username,
        avatarLocalOrUrl = avatarLocalOrUrl,
        statusLabel = stringResource(R.string.mod_status_label),
        badgeText = stringResource(R.string.mod_status_badge_suspended),
        badgeBg = if (isDark) Color(0xFF3E181B) else Color(0xFFFCE8E8),
        badgeTextColor = redAccent,
        isRestored = false,
        cardBg = cardBg,
        border = border,
        primaryText = primaryText,
        mutedText = mutedText,
      )

      Spacer(modifier = Modifier.height(12.dp))

      // Suspended Date & Reason Card + Expandable Violations
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = softRedCard,
        border = BorderStroke(1.dp, softRedBorder),
      ) {
        Column(modifier = Modifier.padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            LucideCalendarIcon(tint = redAccent, size = 20.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.mod_suspended_on),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = primaryText,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = formatModerationDate(snap.suspendedAtMs),
                style = MaterialTheme.typography.bodySmall,
                color = mutedText,
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
              modifier = Modifier
                .width(1.dp)
                .height(34.dp)
                .background(softRedBorder),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1.15f)) {
              Text(
                text = stringResource(R.string.mod_reason_label),
                style = MaterialTheme.typography.labelMedium,
                color = mutedText,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = snap.primaryReason.ifBlank { "Violation of Community Guidelines" },
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (snap.violationSummary.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = if (showViolationDetails) {
                stringResource(R.string.mod_hide_violation_reasons)
              } else {
                stringResource(R.string.mod_view_violation_reasons, snap.violationSummary.size)
              },
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = redAccent,
              modifier = Modifier
                .clickable { onToggleViolations() }
                .padding(vertical = 4.dp)
                .testTag("mod_toggle_violations"),
            )
            AnimatedVisibility(visible = showViolationDetails) {
              Column(modifier = Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                snap.violationSummary.forEach { v ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = "• ${v.reason}",
                      style = MaterialTheme.typography.bodySmall,
                      color = primaryText,
                      modifier = Modifier.weight(1f),
                    )
                    Text(
                      text = formatShortDate(v.createdAtMs),
                      style = MaterialTheme.typography.labelSmall,
                      color = mutedText,
                    )
                  }
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // "What this means" card
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(1.dp, border),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(
            text = stringResource(R.string.mod_what_this_means),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = primaryText,
          )
          Spacer(modifier = Modifier.height(14.dp))
          WhatThisMeansRow(
            icon = { LucideBanCircleIcon(tint = redAccent, size = 20.dp) },
            circleBg = if (isDark) Color(0xFF3A1A1D) else Color(0xFFFDECEC),
            title = stringResource(R.string.mod_mean_restricted_title),
            desc = stringResource(R.string.mod_mean_restricted_desc),
            primaryText = primaryText,
            mutedText = mutedText,
          )
          Spacer(modifier = Modifier.height(12.dp))
          WhatThisMeansRow(
            icon = { LucideUsersHiddenIcon(tint = redAccent, size = 20.dp) },
            circleBg = if (isDark) Color(0xFF3A1A1D) else Color(0xFFFDECEC),
            title = stringResource(R.string.mod_mean_profile_title),
            desc = stringResource(R.string.mod_mean_profile_desc),
            primaryText = primaryText,
            mutedText = mutedText,
          )
          Spacer(modifier = Modifier.height(12.dp))
          WhatThisMeansRow(
            icon = { LucideDollarCircleIcon(tint = redAccent, size = 20.dp) },
            circleBg = if (isDark) Color(0xFF3A1A1D) else Color(0xFFFDECEC),
            title = stringResource(R.string.mod_mean_earnings_title),
            desc = stringResource(R.string.mod_mean_earnings_desc),
            primaryText = primaryText,
            mutedText = mutedText,
          )
          Spacer(modifier = Modifier.height(12.dp))
          WhatThisMeansRow(
            icon = { LucideShieldAlertIcon(tint = redAccent, size = 20.dp) },
            circleBg = if (isDark) Color(0xFF3A1A1D) else Color(0xFFFDECEC),
            title = stringResource(R.string.mod_mean_safety_title),
            desc = stringResource(R.string.mod_mean_safety_desc),
            primaryText = primaryText,
            mutedText = mutedText,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Appeal / Final Retry Decision Card
      if (snap.canAppeal) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          color = softRedCard,
          border = BorderStroke(1.dp, softRedBorder),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(cardBg)
                .border(1.dp, softRedBorder, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              LucideShieldAlertIcon(tint = redAccent, size = 20.dp)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(
                  if (snap.canRetryFinal) R.string.mod_appeal_final_title else R.string.mod_appeal_card_title,
                ),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = primaryText,
              )
              Spacer(modifier = Modifier.height(2.dp))
              val desc = if (snap.canRetryFinal && snap.lastRejectionReason.isNotBlank()) {
                "${snap.lastRejectionReason}. ${stringResource(R.string.mod_appeal_final_desc)}"
              } else if (snap.canRetryFinal) {
                stringResource(R.string.mod_appeal_final_desc)
              } else {
                stringResource(R.string.mod_appeal_card_desc)
              }
              Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = mutedText,
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            OutlinedButton(
              onClick = onStartAppeal,
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.2.dp, redAccent),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = redAccent, containerColor = cardBg),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
              modifier = Modifier.testTag("mod_submit_appeal_button"),
            ) {
              Text(
                text = stringResource(if (snap.canRetryFinal) R.string.mod_retry_final_appeal else R.string.mod_submit_appeal),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(12.dp))
      }

      // Need help? Support Card
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { onOpenSupport() }
          .testTag("mod_need_help_card"),
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(1.dp, border),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(if (isDark) Color(0xFF3A1A1D) else Color(0xFFFDECEC)),
            contentAlignment = Alignment.Center,
          ) {
            LucideInfoCircleIcon(tint = redAccent, size = 20.dp)
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.mod_need_help),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = primaryText,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = stringResource(R.string.mod_need_help_desc),
              style = MaterialTheme.typography.bodySmall,
              color = mutedText,
            )
          }
          Text("›", fontSize = 22.sp, color = mutedText)
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      TextButton(
        onClick = onSignOut,
        modifier = Modifier.testTag("mod_suspended_sign_out"),
      ) {
        Text(
          text = stringResource(R.string.mod_sign_out_btn),
          color = mutedText,
          style = MaterialTheme.typography.labelLarge,
        )
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
fun AccountRestoredScreen(
  snap: ModerationStatusSnapshot,
  fullName: String,
  username: String,
  avatarLocalOrUrl: String?,
  isAcknowledging: Boolean,
  onAcknowledgeRestored: () -> Unit,
  onOpenTerms: () -> Unit,
  onOpenSupport: () -> Unit,
) {
  val isDark = LocalTelefamDarkTheme.current
  val bg = if (isDark) MaterialTheme.colorScheme.background else Color(0xFFFAFAFC)
  val cardBg = if (isDark) TelefamDarkSurface else TelefamPureWhite
  val border = if (isDark) TelefamDarkBorder else Color(0xFFECEEF2)
  val primaryText = if (isDark) Color(0xFFF3F4F6) else Color(0xFF14161A)
  val mutedText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
  val greenAccent = if (isDark) Color(0xFF34D399) else Color(0xFF168A32)
  val greenPillBg = if (isDark) Color(0xFF123322) else Color(0xFFDDF6E4)
  val redAccent = if (isDark) Color(0xFFEF4444) else TelefamCrimson

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bg)
      .statusBarsPadding()
      .navigationBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 560.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      ModerationBrandHeader(
        showRestored = true,
        networkTier = NetworkTier.GOOD,
        onLeftClick = onAcknowledgeRestored,
        onRightShieldClick = onOpenSupport,
      )

      RestoredShield3DHero(size = 118.dp)
      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text = buildAnnotatedString {
          withStyle(SpanStyle(color = primaryText)) {
            append(stringResource(R.string.mod_restored_title_prefix))
          }
          withStyle(SpanStyle(color = greenAccent)) {
            append(stringResource(R.string.mod_restored_title_highlight))
          }
        },
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 25.sp),
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = stringResource(R.string.mod_restored_subtitle),
        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
        color = mutedText,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 8.dp),
      )

      Spacer(modifier = Modifier.height(18.dp))

      ModerationIdentityCard(
        fullName = fullName,
        username = username,
        avatarLocalOrUrl = avatarLocalOrUrl,
        statusLabel = stringResource(R.string.mod_account_status_label),
        badgeText = stringResource(R.string.mod_status_badge_restored),
        badgeBg = greenPillBg,
        badgeTextColor = greenAccent,
        isRestored = true,
        cardBg = cardBg,
        border = border,
        primaryText = primaryText,
        mutedText = mutedText,
      )

      Spacer(modifier = Modifier.height(12.dp))

      // We Apologize card
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(1.dp, border),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(if (isDark) Color(0xFF3A1A1D) else Color(0xFFFDECEC)),
            contentAlignment = Alignment.Center,
          ) {
            LucideHeartFilledIcon(tint = redAccent, size = 20.dp)
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.mod_we_apologize_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = primaryText,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.mod_we_apologize_desc),
              style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
              color = mutedText,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // A Fresh Start card with 3D Phone Artwork
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(1.dp, border),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(if (isDark) Color(0xFF143524) else Color(0xFFE7F6EC)),
            contentAlignment = Alignment.Center,
          ) {
            LucideShieldCheckIcon(tint = greenAccent, size = 20.dp)
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.mod_fresh_start_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = primaryText,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.mod_fresh_start_desc),
              style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
              color = mutedText,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          FreshStartPhone3DGraphic()
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Read Terms card
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(1.dp, border),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(if (isDark) Color(0xFF3A1A1D) else Color(0xFFFDECEC)),
            contentAlignment = Alignment.Center,
          ) {
            LucideFileShieldIcon(tint = redAccent, size = 20.dp)
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.mod_read_terms_title),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = primaryText,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.mod_read_terms_desc),
              style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
              color = mutedText,
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          OutlinedButton(
            onClick = onOpenTerms,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, redAccent.copy(alpha = 0.7f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = redAccent, containerColor = cardBg),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier.testTag("mod_read_terms_button"),
          ) {
            Text(
              text = stringResource(R.string.mod_read_terms_btn),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Thank you soft footer banner
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) Color(0xFF281619) else Color(0xFFFDF4F4),
        border = BorderStroke(1.dp, if (isDark) Color(0xFF4A2125) else Color(0xFFF5E0E0)),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          LucideInfoCircleIcon(tint = redAccent, size = 20.dp)
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
              text = stringResource(R.string.mod_thank_you_title),
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
              color = primaryText,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = stringResource(R.string.mod_thank_you_desc),
              style = MaterialTheme.typography.bodySmall,
              color = mutedText,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Button(
        onClick = onAcknowledgeRestored,
        enabled = !isAcknowledging,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson, contentColor = TelefamPureWhite),
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("mod_return_to_account_button"),
      ) {
        if (isAcknowledging) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), color = TelefamPureWhite, strokeWidth = 2.dp)
        } else {
          LucideHomeIcon(tint = TelefamPureWhite, size = 18.dp)
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.mod_return_to_account),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
fun AppealUnderReviewScreen(
  snap: ModerationStatusSnapshot,
  networkTier: NetworkTier,
  onRefreshStatus: () -> Unit,
  onOpenSupport: () -> Unit,
  onSignOut: () -> Unit,
) {
  val isDark = LocalTelefamDarkTheme.current
  val bg = if (isDark) MaterialTheme.colorScheme.background else Color(0xFFFAFAFC)
  val cardBg = if (isDark) TelefamDarkSurface else TelefamPureWhite
  val border = if (isDark) TelefamDarkBorder else Color(0xFFECEEF2)
  val primaryText = if (isDark) Color(0xFFF3F4F6) else Color(0xFF14161A)
  val mutedText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bg)
      .statusBarsPadding()
      .navigationBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 520.dp)
        .padding(horizontal = 22.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      ModerationBrandHeader(
        showRestored = false,
        networkTier = networkTier,
        onLeftClick = onSignOut,
        onRightShieldClick = onOpenSupport,
      )
      Spacer(modifier = Modifier.weight(0.5f))
      UnderReviewShield3DHero(size = 118.dp)
      Spacer(modifier = Modifier.height(14.dp))
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isDark) Color(0xFF3A280F) else Color(0xFFFEF3C7),
      ) {
        Text(
          text = stringResource(R.string.mod_under_review_badge),
          color = Color(0xFFD97706),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
      }
      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = stringResource(R.string.mod_under_review_title),
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = primaryText,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = stringResource(R.string.mod_under_review_desc),
        style = MaterialTheme.typography.bodyMedium,
        color = mutedText,
        textAlign = TextAlign.Center,
      )
      if (snap.activeAppealId.isNotBlank()) {
        Spacer(modifier = Modifier.height(16.dp))
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = cardBg,
          border = BorderStroke(1.dp, border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Text(
              text = "Case ${snap.activeAppealId}",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = primaryText,
            )
            if (snap.appealSubmittedAtMs > 0L) {
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = formatModerationDate(snap.appealSubmittedAtMs),
                style = MaterialTheme.typography.bodySmall,
                color = mutedText,
              )
            }
          }
        }
      }
      Spacer(modifier = Modifier.weight(1f))
      Button(
        onClick = onRefreshStatus,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson, contentColor = TelefamPureWhite),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("mod_refresh_status_button"),
      ) {
        Text(text = stringResource(R.string.mod_refresh_status), fontWeight = FontWeight.SemiBold)
      }
      Spacer(modifier = Modifier.height(8.dp))
      TextButton(onClick = onSignOut, modifier = Modifier.testTag("mod_review_sign_out")) {
        Text(text = stringResource(R.string.mod_sign_out_btn), color = mutedText)
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@Composable
fun AccountDisabledScreen(
  snap: ModerationStatusSnapshot,
  fullName: String,
  username: String,
  avatarLocalOrUrl: String?,
  networkTier: NetworkTier,
  onOpenSupport: () -> Unit,
  onOpenTerms: () -> Unit,
  onSignOut: () -> Unit,
) {
  val isDark = LocalTelefamDarkTheme.current
  val bg = if (isDark) MaterialTheme.colorScheme.background else Color(0xFFFAFAFC)
  val cardBg = if (isDark) TelefamDarkSurface else TelefamPureWhite
  val border = if (isDark) TelefamDarkBorder else Color(0xFFECEEF2)
  val primaryText = if (isDark) Color(0xFFF3F4F6) else Color(0xFF14161A)
  val mutedText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
  val redAccent = if (isDark) Color(0xFFEF4444) else TelefamCrimson

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bg)
      .statusBarsPadding()
      .navigationBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 540.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      ModerationBrandHeader(
        showRestored = false,
        networkTier = networkTier,
        onLeftClick = onSignOut,
        onRightShieldClick = onOpenSupport,
      )
      SuspendedShield3DHero(size = 118.dp, contentDesc = "Account disabled")
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = buildAnnotatedString {
          withStyle(SpanStyle(color = primaryText)) { append(stringResource(R.string.mod_disabled_title_prefix)) }
          withStyle(SpanStyle(color = redAccent)) { append(stringResource(R.string.mod_disabled_title_highlight)) }
        },
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 25.sp),
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = snap.lastRejectionReason.ifBlank { stringResource(R.string.mod_disabled_subtitle) },
        style = MaterialTheme.typography.bodyMedium,
        color = mutedText,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(18.dp))
      ModerationIdentityCard(
        fullName = fullName,
        username = username,
        avatarLocalOrUrl = avatarLocalOrUrl,
        statusLabel = stringResource(R.string.mod_account_status_label),
        badgeText = stringResource(R.string.mod_status_badge_disabled),
        badgeBg = if (isDark) Color(0xFF3E181B) else Color(0xFFFCE8E8),
        badgeTextColor = redAccent,
        isRestored = false,
        cardBg = cardBg,
        border = border,
        primaryText = primaryText,
        mutedText = mutedText,
      )
      Spacer(modifier = Modifier.height(14.dp))
      OutlinedButton(
        onClick = onOpenTerms,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, border),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mod_disabled_terms"),
      ) {
        Text(text = stringResource(R.string.mod_read_terms_btn), color = primaryText)
      }
      Spacer(modifier = Modifier.height(10.dp))
      OutlinedButton(
        onClick = onOpenSupport,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, border),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("mod_disabled_support"),
      ) {
        Text(text = stringResource(R.string.mod_need_help), color = primaryText)
      }
      Spacer(modifier = Modifier.height(18.dp))
      Button(
        onClick = onSignOut,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson, contentColor = TelefamPureWhite),
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("mod_disabled_sign_out"),
      ) {
        Text(text = stringResource(R.string.mod_sign_out_btn), fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun ModerationBrandHeader(
  showRestored: Boolean,
  networkTier: NetworkTier,
  onLeftClick: () -> Unit,
  onRightShieldClick: () -> Unit,
) {
  val isDark = LocalTelefamDarkTheme.current
  val redAccent = if (isDark) Color(0xFFEF4444) else TelefamCrimson
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(
      onClick = onLeftClick,
      modifier = Modifier.size(48.dp).testTag("mod_header_back"),
    ) {
      Text("‹", fontSize = 30.sp, color = redAccent, fontWeight = FontWeight.Light)
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      TelefamLogoBadge(size = 30.dp, animated = false)
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.titleLarge.copy(
          fontWeight = FontWeight.ExtraBold,
          fontStyle = FontStyle.Italic,
          fontSize = 23.sp,
        ),
        color = redAccent,
      )
      if (networkTier == NetworkTier.OFFLINE) {
        Spacer(modifier = Modifier.width(6.dp))
        Surface(shape = RoundedCornerShape(8.dp), color = redAccent.copy(alpha = 0.14f)) {
          Text(
            text = stringResource(R.string.mod_offline_cached_badge),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = redAccent,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }
    }

    IconButton(
      onClick = onRightShieldClick,
      modifier = Modifier.size(48.dp).testTag("mod_header_shield"),
    ) {
      if (showRestored) {
        LucideShieldCheckIcon(tint = redAccent, size = 22.dp)
      } else {
        LucideShieldAlertIcon(tint = redAccent, size = 22.dp)
      }
    }
  }
}

@Composable
private fun ModerationIdentityCard(
  fullName: String,
  username: String,
  avatarLocalOrUrl: String?,
  statusLabel: String,
  badgeText: String,
  badgeBg: Color,
  badgeTextColor: Color,
  isRestored: Boolean,
  cardBg: Color,
  border: Color,
  primaryText: Color,
  mutedText: Color,
) {
  val displayName = fullName.ifBlank { username.ifBlank { "Telefam Member" } }
  val handle = username.trimStart('@').let { if (it.isBlank()) "@member" else "@$it" }
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = cardBg,
    border = BorderStroke(1.dp, border),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .background(if (LocalTelefamDarkTheme.current) Color(0xFF282C36) else Color(0xFFE5E7EB)),
        contentAlignment = Alignment.Center,
      ) {
        val model: Any? = when {
          avatarLocalOrUrl.isNullOrBlank() -> null
          avatarLocalOrUrl.startsWith("http") -> avatarLocalOrUrl
          else -> File(avatarLocalOrUrl).takeIf { it.exists() }
        }
        if (model != null) {
          AsyncImage(
            model = model,
            contentDescription = displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Text(
            text = displayName.firstOrNull()?.uppercase() ?: "T",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = primaryText,
          )
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = displayName,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Spacer(modifier = Modifier.width(6.dp))
          if (isRestored) {
            LucideShieldCheckIcon(tint = Color(0xFF2563EB), size = 16.dp)
          } else {
            LucideShieldAlertIcon(tint = TelefamCrimson, size = 16.dp)
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = handle,
          style = MaterialTheme.typography.bodySmall,
          color = mutedText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(10.dp))
      Box(
        modifier = Modifier
          .width(1.dp)
          .height(36.dp)
          .background(border),
      )
      Spacer(modifier = Modifier.width(14.dp))
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = statusLabel,
          style = MaterialTheme.typography.labelMedium,
          color = mutedText,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = badgeBg,
        ) {
          Text(
            text = badgeText,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = badgeTextColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun WhatThisMeansRow(
  icon: @Composable () -> Unit,
  circleBg: Color,
  title: String,
  desc: String,
  primaryText: Color,
  mutedText: Color,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(
      modifier = Modifier
        .size(38.dp)
        .clip(CircleShape)
        .background(circleBg),
      contentAlignment = Alignment.Center,
    ) {
      icon()
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = primaryText,
      )
      Text(
        text = desc,
        style = MaterialTheme.typography.bodySmall,
        color = mutedText,
      )
    }
  }
}

private fun formatModerationDate(epochMs: Long): String {
  val safeMs = if (epochMs > 0L) epochMs else System.currentTimeMillis()
  return SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.getDefault()).format(Date(safeMs))
}

private fun formatShortDate(epochMs: Long): String {
  if (epochMs <= 0L) return ""
  return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(epochMs))
}
