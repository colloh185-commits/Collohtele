package telefam.company.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telefam.company.app.R
import telefam.company.data.model.CountryCatalog
import telefam.company.data.model.CountryDialOption
import telefam.company.moderation.IdentityDocumentChoice
import telefam.company.moderation.ModerationUiState
import telefam.company.ui.components.IdentityDocumentScannerCamera
import telefam.company.ui.components.LiveSelfieLivenessCamera
import telefam.company.ui.components.LucideFaceGuideIcon
import telefam.company.ui.components.LucideIdCardIcon
import telefam.company.ui.components.LucideInfoCircleIcon
import telefam.company.ui.components.LucidePhoneIcon
import telefam.company.ui.components.LucideShieldCheckIcon
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.theme.TelefamDarkBorder
import telefam.company.ui.theme.TelefamDarkSurface
import telefam.company.ui.theme.TelefamPureWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppealPhoneVerificationScreen(
  state: ModerationUiState,
  onBack: () -> Unit,
  onSelectCountry: (CountryDialOption) -> Unit,
  onCountrySearchChanged: (String) -> Unit,
  onPhoneDigitsChanged: (String) -> Unit,
  onPhoneOtpChanged: (String) -> Unit,
  onSendOtp: () -> Unit,
  onVerifyOtp: () -> Unit,
) {
  var showCountryPicker by remember { mutableStateOf(false) }
  val isDark = LocalTelefamDarkTheme.current
  val bg = MaterialTheme.colorScheme.background
  val cardBg = if (isDark) TelefamDarkSurface else TelefamPureWhite
  val border = if (isDark) TelefamDarkBorder else Color(0xFFE5E7EB)
  val primaryText = MaterialTheme.colorScheme.onBackground
  val mutedText = MaterialTheme.colorScheme.onSurfaceVariant

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bg)
      .statusBarsPadding()
      .navigationBarsPadding()
      .imePadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 520.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.size(48.dp).testTag("appeal_phone_back"),
        ) {
          Text("‹", fontSize = 30.sp, color = primaryText)
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column {
          Text(
            text = stringResource(R.string.mod_appeal_step_phone_title),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = primaryText,
          )
          Text(
            text = stringResource(R.string.mod_appeal_step_phone_sub),
            style = MaterialTheme.typography.labelMedium,
            color = mutedText,
          )
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      // Country Picker (auto-filled from device + all countries searchable dropdown)
      Text(
        text = stringResource(R.string.mod_country_label),
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = primaryText,
      )
      Spacer(modifier = Modifier.height(8.dp))
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { showCountryPicker = true }
          .testTag("appeal_country_dropdown"),
        shape = RoundedCornerShape(12.dp),
        color = cardBg,
        border = BorderStroke(1.dp, border),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(text = state.selectedCountry.flagEmoji, fontSize = 20.sp)
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = "${state.selectedCountry.name} (${state.selectedCountry.dialCode})",
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = primaryText,
            modifier = Modifier.weight(1f),
          )
          Text("▾", color = mutedText, fontSize = 18.sp)
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Text(
        text = stringResource(R.string.mod_phone_number_label),
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = primaryText,
      )
      Spacer(modifier = Modifier.height(8.dp))
      OutlinedTextField(
        value = state.phoneDigits,
        onValueChange = onPhoneDigitsChanged,
        singleLine = true,
        prefix = {
          Text(
            text = "${state.selectedCountry.dialCode} ",
            fontWeight = FontWeight.SemiBold,
            color = primaryText,
          )
        },
        leadingIcon = { LucidePhoneIcon(tint = mutedText, size = 18.dp) },
        placeholder = { Text(stringResource(R.string.mod_phone_number_hint)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("appeal_phone_input"),
      )

      Spacer(modifier = Modifier.height(14.dp))

      Button(
        onClick = onSendOtp,
        enabled = !state.isSendingPhoneOtp && state.phoneCooldownSec <= 0L,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson, contentColor = TelefamPureWhite),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("appeal_send_sms_button"),
      ) {
        if (state.isSendingPhoneOtp) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), color = TelefamPureWhite, strokeWidth = 2.dp)
        } else {
          Text(
            text = if (state.phoneCooldownSec > 0L) {
              stringResource(R.string.mod_resend_sms_wait, state.phoneCooldownSec.toInt())
            } else {
              stringResource(R.string.mod_send_sms_code)
            },
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      if (state.phoneOtpSent) {
        Spacer(modifier = Modifier.height(22.dp))
        OutlinedTextField(
          value = state.phoneOtpCode,
          onValueChange = onPhoneOtpChanged,
          singleLine = true,
          label = { Text(stringResource(R.string.mod_enter_sms_code)) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("appeal_sms_code_input"),
        )
        Spacer(modifier = Modifier.height(14.dp))
        Button(
          onClick = onVerifyOtp,
          enabled = !state.isVerifyingPhoneOtp && state.phoneOtpCode.length == 6,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E7A26), contentColor = TelefamPureWhite),
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("appeal_verify_sms_button"),
        ) {
          if (state.isVerifyingPhoneOtp) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = TelefamPureWhite, strokeWidth = 2.dp)
          } else {
            Text(text = stringResource(R.string.mod_verify_phone_continue), fontWeight = FontWeight.Bold)
          }
        }
      }

      if (!state.errorMessage.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(14.dp))
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = TelefamCrimson.copy(alpha = 0.12f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = state.errorMessage,
            color = TelefamCrimson,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    }
  }

  if (showCountryPicker) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val filtered = remember(state.countrySearchQuery) {
      val q = state.countrySearchQuery.trim()
      if (q.isBlank()) {
        CountryCatalog.allCountries
      } else {
        CountryCatalog.allCountries.filter {
          it.name.contains(q, ignoreCase = true) ||
            it.iso.contains(q, ignoreCase = true) ||
            it.dialCode.contains(q)
        }
      }
    }
    ModalBottomSheet(
      onDismissRequest = { showCountryPicker = false },
      sheetState = sheetState,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 8.dp),
      ) {
        OutlinedTextField(
          value = state.countrySearchQuery,
          onValueChange = onCountrySearchChanged,
          singleLine = true,
          placeholder = { Text(stringResource(R.string.profile_search_country)) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("appeal_country_search"),
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(modifier = Modifier.height(380.dp)) {
          items(filtered, key = { it.iso }) { option ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable {
                  onSelectCountry(option)
                  showCountryPicker = false
                }
                .padding(vertical = 12.dp, horizontal = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(text = option.flagEmoji, fontSize = 20.sp)
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = option.name,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = option.dialCode,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = mutedText,
              )
            }
            HorizontalDivider(thickness = 0.5.dp, color = border)
          }
        }
      }
    }
  }
}

@Composable
fun AppealLivenessIntroScreen(
  isLoading: Boolean,
  errorMessage: String?,
  onBack: () -> Unit,
  onReady: () -> Unit,
) {
  val bg = MaterialTheme.colorScheme.background
  val onBg = MaterialTheme.colorScheme.onBackground
  val muted = MaterialTheme.colorScheme.onSurfaceVariant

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
        .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.size(48.dp).testTag("liveness_intro_back"),
      ) {
        Text("‹", fontSize = 30.sp, color = onBg)
      }

      Spacer(modifier = Modifier.height(26.dp))
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        LucideFaceGuideIcon(tint = onBg, size = 76.dp)
      }
      Spacer(modifier = Modifier.height(34.dp))

      Text(
        text = stringResource(R.string.mod_liveness_intro_title),
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = onBg,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = stringResource(R.string.mod_liveness_intro_sub),
        style = MaterialTheme.typography.bodyMedium,
        color = muted,
      )
      Spacer(modifier = Modifier.height(20.dp))
      Text(
        text = "•  ${stringResource(R.string.mod_liveness_rule_1)}",
        style = MaterialTheme.typography.bodyMedium,
        color = onBg,
      )
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = "•  ${stringResource(R.string.mod_liveness_rule_2)}",
        style = MaterialTheme.typography.bodyMedium,
        color = onBg,
      )

      if (!errorMessage.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
          text = errorMessage,
          style = MaterialTheme.typography.bodySmall,
          color = TelefamCrimson,
        )
      }

      Spacer(modifier = Modifier.weight(1f))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(bottom = 16.dp),
      ) {
        LucideInfoCircleIcon(tint = muted, size = 18.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = stringResource(R.string.mod_liveness_privacy_note),
          style = MaterialTheme.typography.bodySmall,
          color = muted,
        )
      }

      Button(
        onClick = onReady,
        enabled = !isLoading,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4267E6), contentColor = TelefamPureWhite),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("liveness_im_ready_button"),
      ) {
        if (isLoading) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), color = TelefamPureWhite, strokeWidth = 2.dp)
        } else {
          Text(text = stringResource(R.string.mod_im_ready), fontWeight = FontWeight.SemiBold)
        }
      }
      Spacer(modifier = Modifier.height(10.dp))
    }
  }
}

@Composable
fun AppealLivenessCameraScreen(
  state: ModerationUiState,
  onBack: () -> Unit,
  onStepCaptured: (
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
) {
  LiveSelfieLivenessCamera(
    activeStep = state.activeLivenessStep,
    completedSteps = state.livenessSteps.count { it.completed },
    totalSteps = state.livenessSteps.size.coerceAtLeast(3),
    isUploading = state.isUploadingLivenessStep,
    errorMessage = state.errorMessage,
    onBack = onBack,
    onStepCaptured = onStepCaptured,
  )
}

@Composable
fun AppealLivenessCompleteScreen(
  onContinue: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFF282B33))
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Box(
        modifier = Modifier
          .size(width = 230.dp, height = 300.dp)
          .clip(RoundedCornerShape(140.dp))
          .background(Color(0xFF343842))
          .padding(4.dp),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(Color(0xFFBBF7D0)),
          contentAlignment = Alignment.Center,
        ) {
          LucideShieldCheckIcon(tint = Color(0xFF15803D), size = 32.dp)
        }
      }
      Spacer(modifier = Modifier.height(26.dp))
      Text(
        text = stringResource(R.string.mod_liveness_complete),
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        color = TelefamPureWhite,
      )
      Spacer(modifier = Modifier.height(22.dp))
      Button(
        onClick = onContinue,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22A942), contentColor = TelefamPureWhite),
        modifier = Modifier.height(48.dp).testTag("liveness_complete_continue"),
      ) {
        Text(text = stringResource(R.string.mod_continue), fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
fun AppealDocTypeSelectScreen(
  selectedType: IdentityDocumentChoice,
  explanation: String,
  onBack: () -> Unit,
  onSelectType: (IdentityDocumentChoice) -> Unit,
  onExplanationChanged: (String) -> Unit,
  onOpenScanner: () -> Unit,
) {
  val isDark = LocalTelefamDarkTheme.current
  val bg = MaterialTheme.colorScheme.background
  val cardBg = if (isDark) TelefamDarkSurface else TelefamPureWhite
  val border = if (isDark) TelefamDarkBorder else Color(0xFFE5E7EB)
  val primaryText = MaterialTheme.colorScheme.onBackground
  val muted = MaterialTheme.colorScheme.onSurfaceVariant

  val docOptions = listOf(
    IdentityDocumentChoice.NATIONAL_ID to stringResource(R.string.mod_doc_national_id),
    IdentityDocumentChoice.PASSPORT to stringResource(R.string.mod_doc_passport),
    IdentityDocumentChoice.DRIVERS_LICENSE to stringResource(R.string.mod_doc_drivers_license),
    IdentityDocumentChoice.RESIDENCE_PERMIT to stringResource(R.string.mod_doc_residence_permit),
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bg)
      .statusBarsPadding()
      .navigationBarsPadding()
      .imePadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 520.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("doc_select_back")) {
          Text("‹", fontSize = 30.sp, color = primaryText)
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column {
          Text(
            text = stringResource(R.string.mod_doc_select_title),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = primaryText,
          )
          Text(
            text = stringResource(R.string.mod_doc_select_sub),
            style = MaterialTheme.typography.labelMedium,
            color = muted,
          )
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      docOptions.forEach { (choice, label) ->
        val selected = selectedType == choice
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clickable { onSelectType(choice) }
            .testTag("doc_type_${choice.apiValue}"),
          shape = RoundedCornerShape(14.dp),
          color = if (selected) TelefamCrimson.copy(alpha = 0.08f) else cardBg,
          border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) TelefamCrimson else border),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            LucideIdCardIcon(tint = if (selected) TelefamCrimson else primaryText, size = 24.dp)
            Spacer(modifier = Modifier.width(14.dp))
            Text(
              text = label,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = primaryText,
              modifier = Modifier.weight(1f),
            )
            if (selected) {
              LucideShieldCheckIcon(tint = TelefamCrimson, size = 20.dp)
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      OutlinedTextField(
        value = explanation,
        onValueChange = onExplanationChanged,
        label = { Text(stringResource(R.string.mod_doc_explanation_hint)) },
        minLines = 2,
        maxLines = 4,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("doc_explanation_input"),
      )

      Spacer(modifier = Modifier.height(22.dp))
      Button(
        onClick = onOpenScanner,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B4635), contentColor = TelefamPureWhite),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("doc_open_scanner_button"),
      ) {
        Text(text = stringResource(R.string.mod_doc_scan_start), fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
fun AppealDocScannerScreen(
  state: ModerationUiState,
  onBack: () -> Unit,
  onClose: () -> Unit,
  onToggleFlash: () -> Unit,
  onFlipCamera: () -> Unit,
  onCapturedBytes: (ByteArray) -> Unit,
  onRetake: () -> Unit,
  onConfirmSend: () -> Unit,
) {
  val docLabel = when (state.selectedDocType) {
    IdentityDocumentChoice.NATIONAL_ID -> stringResource(R.string.mod_doc_national_id)
    IdentityDocumentChoice.PASSPORT -> stringResource(R.string.mod_doc_passport)
    IdentityDocumentChoice.DRIVERS_LICENSE -> stringResource(R.string.mod_doc_drivers_license)
    IdentityDocumentChoice.RESIDENCE_PERMIT -> stringResource(R.string.mod_doc_residence_permit)
  }
  val subtitle = if (state.scanningBackSide) {
    stringResource(R.string.mod_scan_back_id, docLabel)
  } else {
    stringResource(R.string.mod_scan_front_id, docLabel)
  }
  val activeBytes = if (state.scanningBackSide) state.docBackBytes else state.docFrontBytes
  val isLastSide = state.scanningBackSide || !state.selectedDocType.requiresBackSide

  IdentityDocumentScannerCamera(
    title = stringResource(R.string.mod_verify_identity_title),
    subtitle = subtitle,
    capturedBytes = activeBytes,
    isLastSide = isLastSide,
    isFlashEnabled = state.isFlashEnabled,
    useFrontCamera = state.useFrontDocCamera,
    errorMessage = state.errorMessage,
    onBack = onBack,
    onClose = onClose,
    onToggleFlash = onToggleFlash,
    onFlipCamera = onFlipCamera,
    onCapturedBytes = onCapturedBytes,
    onRetake = onRetake,
    onConfirmSend = onConfirmSend,
  )
}

@Composable
fun AppealSubmittingScreen() {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      CircularProgressIndicator(
        modifier = Modifier.size(52.dp),
        color = TelefamCrimson,
        strokeWidth = 4.dp,
      )
      Spacer(modifier = Modifier.height(22.dp))
      Text(
        text = stringResource(R.string.mod_submitting_title),
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = stringResource(R.string.mod_submitting_desc),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}
