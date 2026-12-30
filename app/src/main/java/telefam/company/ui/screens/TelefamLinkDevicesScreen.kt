package telefam.company.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.telefam.company.app.R
import telefam.company.core.ActiveLinkedDevice
import telefam.company.core.DeviceLinkDeviceInfo
import telefam.company.core.DeviceLinkStep
import telefam.company.core.DeviceLinkUiState
import telefam.company.ui.theme.LocalTelefamDarkTheme

private val LinkCrimson = Color(0xFFE60023)
private val LinkOnlineGreen = Color(0xFF22C55E)

@Composable
fun TelefamLinkDevicesScreen(
  state: DeviceLinkUiState,
  onBack: () -> Unit,
  onOpenScanner: () -> Unit,
  onOpenEnterCode: () -> Unit,
  onDismissSubStep: () -> Unit,
  onCodeCopied: () -> Unit,
  onRefreshChallenge: () -> Unit,
  onCodeInputChange: (String) -> Unit,
  onSubmitEnteredCode: () -> Unit,
  onConfirmDeviceApprove: () -> Unit,
  onConfirmDeviceDeny: () -> Unit,
  onSelectDeviceDetail: (ActiveLinkedDevice?) -> Unit,
  onRevokeDevice: (ActiveLinkedDevice) -> Unit,
  onShowLogoutAllDialog: (Boolean) -> Unit,
  onConfirmLogoutAllOthers: () -> Unit,
  onRefreshActiveDevices: () -> Unit,
  onFinishSuccess: () -> Unit,
) {
  BackHandler(enabled = true) {
    when {
      state.selectedDeviceForDetail != null -> onSelectDeviceDetail(null)
      state.showLogoutAllConfirm -> onShowLogoutAllDialog(false)
      state.step != DeviceLinkStep.HUB -> onDismissSubStep()
      else -> onBack()
    }
  }

  val isDark = LocalTelefamDarkTheme.current
  val screenBg = if (isDark) Color(0xFF000000) else Color(0xFFF3F5F9)
  val cardBg = if (isDark) Color(0xFF141417) else Color.White
  val cardBorder = if (isDark) Color(0xFF242429) else Color(0xFFE4E7EE)
  val subtleBg = if (isDark) Color(0xFF1D1D22) else Color(0xFFF1F3F8)
  val primaryText = if (isDark) Color.White else Color(0xFF0F172A)
  val mutedText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF64748B)
  val clipboard = LocalClipboardManager.current

  val qrBitmap = remember(state.challenge?.qrPayload) {
    val payload = state.challenge?.qrPayload.orEmpty()
    if (payload.isBlank()) null else generateQrBitmap(payload, 512)
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(screenBg)
      .windowInsetsPadding(WindowInsets.statusBars)
      .navigationBarsPadding(),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Top Navigation Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onBack)
            .testTag("link_devices_back_button")
            .semantics { contentDescription = "Back" },
          contentAlignment = Alignment.Center,
        ) {
          LinkArrowLeftIcon(color = primaryText, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "Link Devices",
          fontSize = 21.sp,
          fontWeight = FontWeight.Bold,
          color = primaryText,
          modifier = Modifier.weight(1f),
        )
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = !state.isRotatingChallenge, onClick = onRefreshChallenge)
            .testTag("link_devices_refresh_button")
            .semantics { contentDescription = "Refresh link code" },
          contentAlignment = Alignment.Center,
        ) {
          if (state.isRotatingChallenge) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = LinkCrimson,
            )
          } else {
            LinkRefreshIcon(color = mutedText, modifier = Modifier.size(20.dp))
          }
        }
      }

      // Main Scrollable Content
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
      ) {
        LazyColumn(
          modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // Optional Error / Success Feedback Strip
          if (!state.bannerError.isNullOrBlank()) {
            item(key = "banner_error") {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = LinkCrimson.copy(alpha = if (isDark) 0.16f else 0.10f),
                border = BorderStroke(1.dp, LinkCrimson.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  LinkInfoIcon(color = LinkCrimson, modifier = Modifier.size(18.dp))
                  Text(
                    text = state.bannerError,
                    color = if (isDark) Color(0xFFFFB4BE) else Color(0xFF9F1239),
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }
          } else if (!state.bannerSuccess.isNullOrBlank()) {
            item(key = "banner_success") {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = LinkOnlineGreen.copy(alpha = if (isDark) 0.15f else 0.10f),
                border = BorderStroke(1.dp, LinkOnlineGreen.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  LinkCheckCircleIcon(color = LinkOnlineGreen, modifier = Modifier.size(18.dp))
                  Text(
                    text = state.bannerSuccess,
                    color = if (isDark) Color(0xFF86EFAC) else Color(0xFF166534),
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }
          }

          // 1. Hero Card matching reference
          item(key = "hero_card") {
            Surface(
              shape = RoundedCornerShape(22.dp),
              color = cardBg,
              border = BorderStroke(1.dp, cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .background(
                    if (isDark) {
                      Brush.horizontalGradient(
                        listOf(Color(0xFF131316), Color(0xFF1C0C10)),
                      )
                    } else {
                      Brush.horizontalGradient(
                        listOf(Color.White, Color(0xFFFFF1F2)),
                      )
                    },
                  )
                  .padding(start = 18.dp, top = 16.dp, bottom = 16.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1.05f)) {
                  Text(
                    text = buildAnnotatedString {
                      withStyle(SpanStyle(color = primaryText, fontWeight = FontWeight.ExtraBold)) {
                        append("Link Your\n")
                      }
                      withStyle(SpanStyle(color = LinkCrimson, fontWeight = FontWeight.ExtraBold)) {
                        append("Device")
                      }
                    },
                    fontSize = 27.sp,
                    lineHeight = 31.sp,
                  )
                  Spacer(modifier = Modifier.height(10.dp))
                  Text(
                    text = "Scan the QR code or use the code below to log in to Telefam on other devices.",
                    color = mutedText,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                  )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                  modifier = Modifier
                    .width(146.dp)
                    .height(114.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0A0A0D)),
                ) {
                  Image(
                    painter = painterResource(id = R.drawable.img_link_devices_hero),
                    contentDescription = "Link Telefam devices artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                }
              }
            }
          }

          // 2. QR Split Card
          item(key = "qr_card") {
            Surface(
              shape = RoundedCornerShape(22.dp),
              color = cardBg,
              border = BorderStroke(1.dp, cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                // White-framed real ZXing QR Code
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = Color.White,
                  border = BorderStroke(1.dp, if (isDark) Color(0xFF2E2E35) else Color(0xFFE2E8F0)),
                  modifier = Modifier
                    .size(144.dp)
                    .testTag("link_devices_qr_container"),
                ) {
                  Box(
                    modifier = Modifier
                      .fillMaxSize()
                      .padding(8.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    when {
                      qrBitmap != null -> Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Link device QR code",
                        modifier = Modifier.fillMaxSize(),
                      )
                      state.isLoading || state.isRotatingChallenge -> CircularProgressIndicator(
                        color = LinkCrimson,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(30.dp),
                      )
                      else -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                          .fillMaxSize()
                          .clickable(onClick = onRefreshChallenge),
                      ) {
                        LinkRefreshIcon(color = LinkCrimson, modifier = Modifier.size(26.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                          text = "Tap to load",
                          color = Color(0xFF334155),
                          fontSize = 11.sp,
                          fontWeight = FontWeight.Medium,
                        )
                      }
                    }
                  }
                }

                // Vertical Hairline Divider
                Spacer(modifier = Modifier.width(14.dp))
                Box(
                  modifier = Modifier
                    .width(1.dp)
                    .height(126.dp)
                    .background(cardBorder),
                )
                Spacer(modifier = Modifier.width(14.dp))

                // Scan QR CTA
                Column(
                  modifier = Modifier.weight(1f),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Button(
                    onClick = onOpenScanner,
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                      containerColor = LinkCrimson,
                      contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(48.dp)
                      .testTag("link_devices_scan_qr_button"),
                  ) {
                    LinkScanIcon(color = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = "Scan QR Code",
                      fontSize = 14.sp,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                    )
                  }
                  Spacer(modifier = Modifier.height(12.dp))
                  Text(
                    text = "Open Telefam on another device and scan the code.",
                    color = mutedText,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center,
                  )
                }
              }
            }
          }

          // 3. OR Divider Pill
          item(key = "or_divider") {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              HorizontalDivider(modifier = Modifier.weight(1f), color = cardBorder)
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = subtleBg,
                border = BorderStroke(1.dp, cardBorder),
                modifier = Modifier.padding(horizontal = 12.dp),
              ) {
                Text(
                  text = "OR",
                  color = primaryText,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                )
              }
              HorizontalDivider(modifier = Modifier.weight(1f), color = cardBorder)
            }
          }

          // 4. Link Code Card
          item(key = "link_code_card") {
            Surface(
              shape = RoundedCornerShape(22.dp),
              color = cardBg,
              border = BorderStroke(1.dp, cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(16.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  // Shield-lock badge
                  Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = subtleBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.size(56.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      LinkShieldLockIcon(color = primaryText, modifier = Modifier.size(28.dp))
                    }
                  }
                  Spacer(modifier = Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "Your Link Code",
                      color = mutedText,
                      fontSize = 12.5.sp,
                      fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val codeDisplay = state.spacedLinkCode.ifBlank { "— — — — — — — —" }
                    Text(
                      text = codeDisplay,
                      color = primaryText,
                      fontSize = 19.sp,
                      fontWeight = FontWeight.ExtraBold,
                      fontFamily = FontFamily.Monospace,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.testTag("link_devices_code_text"),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      LinkClockIcon(color = mutedText, modifier = Modifier.size(14.dp))
                      Spacer(modifier = Modifier.width(5.dp))
                      Text(
                        text = "Expires in ${state.formattedCountdown}",
                        color = mutedText,
                        fontSize = 12.sp,
                        modifier = Modifier.testTag("link_devices_countdown_text"),
                      )
                    }
                  }
                  Spacer(modifier = Modifier.width(8.dp))
                  Button(
                    onClick = {
                      val raw = state.challenge?.linkCode.orEmpty()
                      if (raw.isNotBlank()) {
                        clipboard.setText(AnnotatedString(raw))
                        onCodeCopied()
                      }
                    },
                    enabled = !state.challenge?.linkCode.isNullOrBlank(),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                      containerColor = if (state.codeCopied) LinkOnlineGreen else LinkCrimson,
                      contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                      .height(48.dp)
                      .testTag("link_devices_copy_code_button"),
                  ) {
                    if (state.codeCopied) {
                      LinkCheckIcon(color = Color.White, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Copied", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    } else {
                      LinkCopyIcon(color = Color.White, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Copy Code", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                  }
                }

                Spacer(modifier = Modifier.height(14.dp))
                OutlinedButton(
                  onClick = onOpenEnterCode,
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.5.dp, LinkCrimson),
                  colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isDark) Color(0xFF0A0A0D) else Color.White,
                    contentColor = primaryText,
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("link_devices_enter_code_button"),
                ) {
                  LinkKeyboardIcon(color = primaryText, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(10.dp))
                  Text(
                    text = "Enter Code Instead",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }

          // 5. Info Strip Card
          item(key = "info_strip") {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = cardBg,
              border = BorderStroke(1.dp, cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                LinkInfoIcon(color = primaryText, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                  text = "You can also copy the code and open it on another device to link your account.",
                  color = mutedText,
                  fontSize = 13.sp,
                  lineHeight = 18.sp,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }

          // 6. Active Devices Section
          item(key = "active_devices_header") {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Active Devices",
                  color = primaryText,
                  fontSize = 20.sp,
                  fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "Devices currently linked to your account",
                  color = mutedText,
                  fontSize = 13.sp,
                )
              }
              Box(
                modifier = Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .clickable(onClick = onRefreshActiveDevices)
                  .semantics { contentDescription = "Refresh active devices" },
                contentAlignment = Alignment.Center,
              ) {
                LinkRefreshIcon(color = mutedText, modifier = Modifier.size(18.dp))
              }
            }
          }

          item(key = "active_devices_card") {
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = cardBg,
              border = BorderStroke(1.dp, cardBorder),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("link_devices_active_list"),
            ) {
              when {
                state.isLoading && state.activeDevices.isEmpty() -> Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  CircularProgressIndicator(
                    color = LinkCrimson,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(26.dp),
                  )
                }
                state.activeDevices.isEmpty() -> Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Text(
                    text = if (state.offline) "Offline — reconnect to load devices" else "No active sessions found",
                    color = mutedText,
                    fontSize = 13.5.sp,
                  )
                }
                else -> Column(modifier = Modifier.fillMaxWidth()) {
                  state.activeDevices.forEachIndexed { index, device ->
                    ActiveDeviceRow(
                      device = device,
                      primaryText = primaryText,
                      mutedText = mutedText,
                      onClick = { onSelectDeviceDetail(device) },
                    )
                    if (index < state.activeDevices.lastIndex) {
                      HorizontalDivider(
                        color = cardBorder,
                        modifier = Modifier.padding(horizontal = 16.dp),
                      )
                    }
                  }
                }
              }
            }
          }

          // 7. Log Out from All Devices Row
          item(key = "logout_all_row") {
            Surface(
              onClick = { onShowLogoutAllDialog(true) },
              shape = RoundedCornerShape(20.dp),
              color = cardBg,
              border = BorderStroke(1.dp, cardBorder),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("link_devices_logout_all_button"),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                LinkLogOutIcon(color = LinkCrimson, modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Log Out from All Devices",
                    color = primaryText,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                  )
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    text = "Sign out from all devices except this one.",
                    color = mutedText,
                    fontSize = 12.5.sp,
                  )
                }
                LinkChevronRightIcon(color = mutedText, modifier = Modifier.size(18.dp))
              }
            }
          }

          item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(20.dp))
          }
        }
      }
    }

    // ── Sub-Flow Overlays & Sheets ──────────────────────────────────────────────

    if (state.step == DeviceLinkStep.ENTER_CODE) {
      EnterLinkCodeOverlay(
        codeInput = state.codeInput,
        error = state.codeError,
        isSubmitting = state.isSubmitting,
        isDark = isDark,
        onCodeChange = onCodeInputChange,
        onPaste = {
          clipboard.getText()?.text?.let(onCodeInputChange)
        },
        onSubmit = onSubmitEnteredCode,
        onDismiss = onDismissSubStep,
      )
    }

    val confirmInfo = state.confirmDevice ?: state.pendingDeviceForHub
    if (state.step == DeviceLinkStep.CONFIRM_DEVICE && confirmInfo != null) {
      ConfirmLinkDeviceOverlay(
        info = confirmInfo,
        isSubmitting = state.isSubmitting,
        isDark = isDark,
        onApprove = onConfirmDeviceApprove,
        onDeny = onConfirmDeviceDeny,
      )
    }

    if (state.step == DeviceLinkStep.LOGIN_PROGRESS ||
      state.step == DeviceLinkStep.SYNCING ||
      state.step == DeviceLinkStep.SUCCESS
    ) {
      LinkingStatusOverlay(
        step = state.step,
        progress = state.syncProgress,
        stageLabel = state.syncStageLabel,
        linkedDevice = state.linkedDeviceSummary ?: confirmInfo,
        isDark = isDark,
        onDone = onFinishSuccess,
      )
    }

    // Single Device Detail & Exact Remote Logout Dialog
    state.selectedDeviceForDetail?.let { dev ->
      DeviceDetailLogoutDialog(
        device = dev,
        isRevoking = state.revokingDeviceId == dev.deviceId,
        isDark = isDark,
        onDismiss = { onSelectDeviceDetail(null) },
        onConfirmLogout = { onRevokeDevice(dev) },
      )
    }

    // Log Out from All Other Devices Confirmation Dialog
    if (state.showLogoutAllConfirm) {
      AlertDialog(
        onDismissRequest = { if (!state.isLoggingOutOthers) onShowLogoutAllDialog(false) },
        containerColor = cardBg,
        titleContentColor = primaryText,
        textContentColor = mutedText,
        title = {
          Text(
            text = "Log Out Other Devices?",
            fontWeight = FontWeight.Bold,
          )
        },
        text = {
          Text(
            text = "Every linked device except this one will be signed out immediately.",
          )
        },
        confirmButton = {
          Button(
            onClick = onConfirmLogoutAllOthers,
            enabled = !state.isLoggingOutOthers,
            colors = ButtonDefaults.buttonColors(containerColor = LinkCrimson, contentColor = Color.White),
            modifier = Modifier.testTag("confirm_logout_all_devices_button"),
          ) {
            if (state.isLoggingOutOthers) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
            } else {
              Text("Log Out All", fontWeight = FontWeight.Bold)
            }
          }
        },
        dismissButton = {
          TextButton(
            onClick = { onShowLogoutAllDialog(false) },
            enabled = !state.isLoggingOutOthers,
          ) {
            Text("Cancel", color = mutedText)
          }
        },
      )
    }
  }
}

@Composable
private fun ActiveDeviceRow(
  device: ActiveLinkedDevice,
  primaryText: Color,
  mutedText: Color,
  onClick: () -> Unit,
) {
  val platformLabel = when (device.platform.lowercase()) {
    "android" -> "Android"
    "ios" -> "iOS"
    "macos" -> "macOS"
    "windows" -> "Windows"
    "linux" -> "Linux"
    "desktop" -> "Desktop"
    else -> device.platform.replaceFirstChar { it.uppercase() }
  }
  val locText = device.location.ifBlank { "Unknown location" }
  val relativeLast = remember(device.lastActiveMs) {
    if (device.lastActiveMs <= 0L) "Recently"
    else DateUtils.getRelativeTimeSpanString(
      device.lastActiveMs,
      System.currentTimeMillis(),
      DateUtils.MINUTE_IN_MILLIS,
    ).toString()
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 18.dp, vertical = 14.dp)
      .testTag("active_device_row_${device.deviceId}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier.size(40.dp),
      contentAlignment = Alignment.Center,
    ) {
      when (device.platform.lowercase()) {
        "macos", "windows", "linux", "desktop" -> LinkLaptopIcon(color = primaryText, modifier = Modifier.size(30.dp))
        else -> LinkSmartphoneIcon(color = primaryText, modifier = Modifier.size(28.dp))
      }
    }
    Spacer(modifier = Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = device.deviceName.ifBlank { "Telefam Device" },
          color = primaryText,
          fontSize = 15.5.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (device.isCurrent) {
          Spacer(modifier = Modifier.width(8.dp))
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = LinkOnlineGreen.copy(alpha = 0.16f),
          ) {
            Text(
              text = "This device",
              color = LinkOnlineGreen,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = "$platformLabel • $locText",
        color = mutedText,
        fontSize = 13.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(3.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(if (device.online) LinkOnlineGreen else mutedText.copy(alpha = 0.65f)),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = if (device.online) "Online" else "Last active: $relativeLast",
          color = if (device.online) LinkOnlineGreen else mutedText,
          fontSize = 12.sp,
          fontWeight = if (device.online) FontWeight.SemiBold else FontWeight.Normal,
        )
      }
    }
    LinkChevronRightIcon(color = mutedText, modifier = Modifier.size(18.dp))
  }
}

@Composable
private fun EnterLinkCodeOverlay(
  codeInput: String,
  error: String?,
  isSubmitting: Boolean,
  isDark: Boolean,
  onCodeChange: (String) -> Unit,
  onPaste: () -> Unit,
  onSubmit: () -> Unit,
  onDismiss: () -> Unit,
) {
  val cardBg = if (isDark) Color(0xFF16161A) else Color.White
  val primaryText = if (isDark) Color.White else Color(0xFF0F172A)
  val mutedText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF64748B)
  val border = if (isDark) Color(0xFF2B2B33) else Color(0xFFDDE2EC)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black.copy(alpha = 0.68f))
      .clickable(enabled = !isSubmitting, onClick = onDismiss),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = cardBg,
      border = BorderStroke(1.dp, border),
      modifier = Modifier
        .widthIn(max = 420.dp)
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .clickable(enabled = false, onClick = {})
        .testTag("enter_link_code_sheet"),
    ) {
      Column(modifier = Modifier.padding(22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          LinkKeyboardIcon(color = LinkCrimson, modifier = Modifier.size(22.dp))
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = "Enter Link Code",
            color = primaryText,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
          value = codeInput,
          onValueChange = onCodeChange,
          singleLine = true,
          placeholder = { Text("7K9Q2F4B", fontFamily = FontFamily.Monospace) },
          isError = !error.isNullOrBlank(),
          trailingIcon = {
            TextButton(onClick = onPaste) {
              Text("Paste", color = LinkCrimson, fontWeight = FontWeight.Bold)
            }
          },
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LinkCrimson,
            unfocusedBorderColor = border,
            focusedTextColor = primaryText,
            unfocusedTextColor = primaryText,
            cursorColor = LinkCrimson,
          ),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("enter_link_code_input"),
        )
        if (!error.isNullOrBlank()) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(text = error, color = LinkCrimson, fontSize = 12.5.sp)
        }
        Spacer(modifier = Modifier.height(18.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onDismiss,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, border),
            modifier = Modifier
              .weight(1f)
              .height(48.dp),
          ) {
            Text("Cancel", color = mutedText, fontWeight = FontWeight.SemiBold)
          }
          Button(
            onClick = onSubmit,
            enabled = !isSubmitting && codeInput.length == 8,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = LinkCrimson, contentColor = Color.White),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("enter_link_code_submit_button"),
          ) {
            if (isSubmitting) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
            } else {
              Text("Continue", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ConfirmLinkDeviceOverlay(
  info: DeviceLinkDeviceInfo,
  isSubmitting: Boolean,
  isDark: Boolean,
  onApprove: () -> Unit,
  onDeny: () -> Unit,
) {
  val cardBg = if (isDark) Color(0xFF16161A) else Color.White
  val subtleBg = if (isDark) Color(0xFF1F1F25) else Color(0xFFF3F5F9)
  val primaryText = if (isDark) Color.White else Color(0xFF0F172A)
  val mutedText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF64748B)
  val border = if (isDark) Color(0xFF2B2B33) else Color(0xFFDDE2EC)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black.copy(alpha = 0.72f)),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = cardBg,
      border = BorderStroke(1.dp, border),
      modifier = Modifier
        .widthIn(max = 420.dp)
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .testTag("confirm_link_device_card"),
    ) {
      Column(
        modifier = Modifier.padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Surface(
          shape = CircleShape,
          color = LinkCrimson.copy(alpha = 0.14f),
          modifier = Modifier.size(58.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            LinkShieldLockIcon(color = LinkCrimson, modifier = Modifier.size(28.dp))
          }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = "Link New Device?",
          color = primaryText,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = subtleBg,
          border = BorderStroke(1.dp, border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              when (info.platform.lowercase()) {
                "macos", "windows", "linux", "desktop" -> LinkLaptopIcon(color = primaryText, modifier = Modifier.size(24.dp))
                else -> LinkSmartphoneIcon(color = primaryText, modifier = Modifier.size(22.dp))
              }
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = info.deviceName.ifBlank { "New Device" },
                color = primaryText,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
              )
            }
            Text(
              text = "${info.platform.replaceFirstChar { it.uppercase() }} • ${info.location.ifBlank { "Unknown location" }}",
              color = mutedText,
              fontSize = 13.sp,
            )
            if (info.ipMasked.isNotBlank()) {
              Text(
                text = "IP: ${info.ipMasked}",
                color = mutedText,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
              )
            }
          }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onDeny,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, border),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("confirm_link_deny_button"),
          ) {
            Text("Cancel", color = primaryText, fontWeight = FontWeight.SemiBold)
          }
          Button(
            onClick = onApprove,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = LinkCrimson, contentColor = Color.White),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("confirm_link_approve_button"),
          ) {
            if (isSubmitting) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
            } else {
              Text("Link Device", fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LinkingStatusOverlay(
  step: DeviceLinkStep,
  progress: Float,
  stageLabel: String,
  linkedDevice: DeviceLinkDeviceInfo?,
  isDark: Boolean,
  onDone: () -> Unit,
) {
  val cardBg = if (isDark) Color(0xFF16161A) else Color.White
  val primaryText = if (isDark) Color.White else Color(0xFF0F172A)
  val mutedText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF64748B)
  val border = if (isDark) Color(0xFF2B2B33) else Color(0xFFDDE2EC)
  val animProgress by animateFloatAsState(targetValue = progress.coerceIn(0f, 1f), label = "sync_progress")

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black.copy(alpha = 0.78f)),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = cardBg,
      border = BorderStroke(1.dp, border),
      modifier = Modifier
        .widthIn(max = 400.dp)
        .fillMaxWidth()
        .padding(horizontal = 24.dp)
        .testTag("link_devices_status_overlay"),
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        if (step == DeviceLinkStep.SUCCESS) {
          Surface(
            shape = CircleShape,
            color = LinkOnlineGreen.copy(alpha = 0.16f),
            modifier = Modifier.size(64.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              LinkCheckCircleIcon(color = LinkOnlineGreen, modifier = Modifier.size(34.dp))
            }
          }
          Spacer(modifier = Modifier.height(16.dp))
          Text(
            text = "Device Linked",
            color = primaryText,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
          )
          if (linkedDevice != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = "${linkedDevice.deviceName} • ${linkedDevice.location.ifBlank { "Connected" }}",
              color = mutedText,
              fontSize = 13.5.sp,
              textAlign = TextAlign.Center,
            )
          }
          Spacer(modifier = Modifier.height(20.dp))
          Button(
            onClick = onDone,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = LinkCrimson, contentColor = Color.White),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("link_devices_success_done_button"),
          ) {
            Text("Done", fontWeight = FontWeight.Bold)
          }
        } else {
          CircularProgressIndicator(
            color = LinkCrimson,
            strokeWidth = 3.dp,
            modifier = Modifier.size(44.dp),
          )
          Spacer(modifier = Modifier.height(16.dp))
          Text(
            text = if (step == DeviceLinkStep.LOGIN_PROGRESS) "Signing In" else "Syncing Device",
            color = primaryText,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = stageLabel,
            color = mutedText,
            fontSize = 13.sp,
          )
          Spacer(modifier = Modifier.height(16.dp))
          LinearProgressIndicator(
            progress = { animProgress },
            color = LinkCrimson,
            trackColor = border,
            modifier = Modifier
              .fillMaxWidth()
              .height(6.dp)
              .clip(RoundedCornerShape(4.dp)),
          )
        }
      }
    }
  }
}

@Composable
private fun DeviceDetailLogoutDialog(
  device: ActiveLinkedDevice,
  isRevoking: Boolean,
  isDark: Boolean,
  onDismiss: () -> Unit,
  onConfirmLogout: () -> Unit,
) {
  val cardBg = if (isDark) Color(0xFF16161A) else Color.White
  val primaryText = if (isDark) Color.White else Color(0xFF0F172A)
  val mutedText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF64748B)

  AlertDialog(
    onDismissRequest = { if (!isRevoking) onDismiss() },
    containerColor = cardBg,
    titleContentColor = primaryText,
    textContentColor = mutedText,
    title = {
      Text(text = device.deviceName.ifBlank { "Linked Device" }, fontWeight = FontWeight.Bold)
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("OS: ${device.platform.replaceFirstChar { it.uppercase() }}")
        Text("Location: ${device.location.ifBlank { "Unknown location" }}")
        if (device.ipMasked.isNotBlank()) {
          Text("IP: ${device.ipMasked}")
        }
        Text(
          text = if (device.online) "Status: Online" else "Status: Inactive",
          color = if (device.online) LinkOnlineGreen else mutedText,
        )
      }
    },
    confirmButton = {
      if (!device.isCurrent) {
        Button(
          onClick = onConfirmLogout,
          enabled = !isRevoking,
          colors = ButtonDefaults.buttonColors(containerColor = LinkCrimson, contentColor = Color.White),
          modifier = Modifier.testTag("logout_single_device_button"),
        ) {
          if (isRevoking) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
          } else {
            Text("Log Out", fontWeight = FontWeight.Bold)
          }
        }
      } else {
        TextButton(onClick = onDismiss) {
          Text("Close", color = LinkCrimson, fontWeight = FontWeight.Bold)
        }
      }
    },
    dismissButton = {
      if (!device.isCurrent) {
        TextButton(onClick = onDismiss, enabled = !isRevoking) {
          Text("Cancel", color = mutedText)
        }
      }
    },
  )
}

private fun generateQrBitmap(content: String, sizePx: Int): Bitmap? {
  return runCatching {
    val hints = mapOf(
      EncodeHintType.MARGIN to 1,
      EncodeHintType.CHARACTER_SET to "UTF-8",
    )
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    val pixels = IntArray(sizePx * sizePx)
    for (y in 0 until sizePx) {
      val rowOffset = y * sizePx
      for (x in 0 until sizePx) {
        pixels[rowOffset + x] = if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
      }
    }
    Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
      setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
    }
  }.getOrNull()
}

// ── Clean Lucide-style Vector Icons (stroke-based, consistent weight) ────────────

@Composable
internal fun LinkArrowLeftIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val s = Stroke(width = size.minDimension * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawLine(color, Offset(size.width * 0.80f, size.height * 0.50f), Offset(size.width * 0.20f, size.height * 0.50f), strokeWidth = s.width, cap = StrokeCap.Round)
    val p = Path().apply {
      moveTo(size.width * 0.46f, size.height * 0.24f)
      lineTo(size.width * 0.20f, size.height * 0.50f)
      lineTo(size.width * 0.46f, size.height * 0.76f)
    }
    drawPath(p, color, style = s)
  }
}

@Composable
private fun LinkChevronRightIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val s = Stroke(width = size.minDimension * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val p = Path().apply {
      moveTo(size.width * 0.36f, size.height * 0.20f)
      lineTo(size.width * 0.68f, size.height * 0.50f)
      lineTo(size.width * 0.36f, size.height * 0.80f)
    }
    drawPath(p, color, style = s)
  }
}

@Composable
internal fun LinkScanIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val s = Stroke(width = size.minDimension * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val w = size.width
    val h = size.height
    val c = 0.28f
    drawPath(Path().apply { moveTo(w * 0.12f, h * c); lineTo(w * 0.12f, h * 0.12f); lineTo(w * c, h * 0.12f) }, color, style = s)
    drawPath(Path().apply { moveTo(w * (1 - c), h * 0.12f); lineTo(w * 0.88f, h * 0.12f); lineTo(w * 0.88f, h * c) }, color, style = s)
    drawPath(Path().apply { moveTo(w * 0.12f, h * (1 - c)); lineTo(w * 0.12f, h * 0.88f); lineTo(w * c, h * 0.88f) }, color, style = s)
    drawPath(Path().apply { moveTo(w * (1 - c), h * 0.88f); lineTo(w * 0.88f, h * 0.88f); lineTo(w * 0.88f, h * (1 - c)) }, color, style = s)
    drawLine(color, Offset(w * 0.24f, h * 0.50f), Offset(w * 0.76f, h * 0.50f), strokeWidth = s.width, cap = StrokeCap.Round)
  }
}

@Composable
private fun LinkShieldLockIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val s = Stroke(width = size.minDimension * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val w = size.width
    val h = size.height
    val shield = Path().apply {
      moveTo(w * 0.50f, h * 0.10f)
      lineTo(w * 0.84f, h * 0.24f)
      lineTo(w * 0.84f, h * 0.52f)
      cubicTo(w * 0.84f, h * 0.72f, w * 0.68f, h * 0.84f, w * 0.50f, h * 0.92f)
      cubicTo(w * 0.32f, h * 0.84f, w * 0.16f, h * 0.72f, w * 0.16f, h * 0.52f)
      lineTo(w * 0.16f, h * 0.24f)
      close()
    }
    drawPath(shield, color, style = s)
    drawRoundRect(
      color = color,
      topLeft = Offset(w * 0.36f, h * 0.48f),
      size = Size(w * 0.28f, h * 0.22f),
      cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
      style = s,
    )
    drawArc(
      color = color,
      startAngle = 180f,
      sweepAngle = 180f,
      useCenter = false,
      topLeft = Offset(w * 0.41f, h * 0.34f),
      size = Size(w * 0.18f, h * 0.24f),
      style = s,
    )
  }
}

@Composable
private fun LinkClockIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val s = Stroke(width = size.minDimension * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawCircle(color, radius = size.minDimension * 0.41f, style = s)
    drawLine(color, center, Offset(size.width * 0.50f, size.height * 0.28f), strokeWidth = s.width, cap = StrokeCap.Round)
    drawLine(color, center, Offset(size.width * 0.67f, size.height * 0.58f), strokeWidth = s.width, cap = StrokeCap.Round)
  }
}

@Composable
private fun LinkCopyIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val s = Stroke(width = size.minDimension * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val w = size.width
    val h = size.height
    drawRoundRect(color, Offset(w * 0.34f, h * 0.32f), Size(w * 0.52f, h * 0.56f), CornerRadius(w * 0.10f), style = s)
    val back = Path().apply {
      moveTo(w * 0.24f, h * 0.66f)
      lineTo(w * 0.16f, h * 0.66f)
      lineTo(w * 0.16f, h * 0.14f)
      lineTo(w * 0.66f, h * 0.14f)
      lineTo(w * 0.66f, h * 0.22f)
    }
    drawPath(back, color, style = s)
  }
}

@Composable
internal fun LinkKeyboardIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val s = Stroke(width = size.minDimension * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val w = size.width
    val h = size.height
    drawRoundRect(color, Offset(w * 0.08f, h * 0.22f), Size(w * 0.84f, h * 0.56f), CornerRadius(w * 0.10f), style = s)
    listOf(0.24f, 0.42f, 0.60f, 0.76f).forEach { x ->
      drawCircle(color, radius = size.minDimension * 0.035f, center = Offset(w * x, h * 0.40f))
    }
    drawLine(color, Offset(w * 0.30f, h * 0.60f), Offset(w * 0.70f, h * 0.60f), strokeWidth = s.width, cap = StrokeCap.Round)
  }
}

@Composable
private fun LinkInfoIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val s = Stroke(width = size.minDimension * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawCircle(color, radius = size.minDimension * 0.42f, style = s)
    drawCircle(color, radius = size.minDimension * 0.045f, center = Offset(size.width * 0.50f, size.height * 0.32f))
    drawLine(color, Offset(size.width * 0.50f, size.height * 0.48f), Offset(size.width * 0.50f, size.height * 0.70f), strokeWidth = s.width, cap = StrokeCap.Round)
  }
}

@Composable
private fun LinkSmartphoneIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val s = Stroke(width = size.minDimension * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val w = size.width
    val h = size.height
    drawRoundRect(color, Offset(w * 0.24f, h * 0.08f), Size(w * 0.52f, h * 0.84f), CornerRadius(w * 0.10f), style = s)
    drawCircle(color, radius = size.minDimension * 0.04f, center = Offset(w * 0.50f, h * 0.78f))
  }
}

@Composable
private fun LinkLaptopIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val s = Stroke(width = size.minDimension * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val w = size.width
    val h = size.height
    drawRoundRect(color, Offset(w * 0.16f, h * 0.20f), Size(w * 0.68f, h * 0.48f), CornerRadius(w * 0.06f), style = s)
    drawLine(color, Offset(w * 0.08f, h * 0.78f), Offset(w * 0.92f, h * 0.78f), strokeWidth = s.width * 1.15f, cap = StrokeCap.Round)
  }
}

@Composable
private fun LinkLogOutIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val s = Stroke(width = size.minDimension * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val w = size.width
    val h = size.height
    val box = Path().apply {
      moveTo(w * 0.44f, h * 0.14f)
      lineTo(w * 0.18f, h * 0.14f)
      lineTo(w * 0.18f, h * 0.86f)
      lineTo(w * 0.44f, h * 0.86f)
    }
    drawPath(box, color, style = s)
    drawLine(color, Offset(w * 0.42f, h * 0.50f), Offset(w * 0.86f, h * 0.50f), strokeWidth = s.width, cap = StrokeCap.Round)
    val tip = Path().apply {
      moveTo(w * 0.68f, h * 0.30f)
      lineTo(w * 0.86f, h * 0.50f)
      lineTo(w * 0.68f, h * 0.70f)
    }
    drawPath(tip, color, style = s)
  }
}

@Composable
private fun LinkRefreshIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val s = Stroke(width = size.minDimension * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawArc(color, startAngle = -30f, sweepAngle = 285f, useCenter = false, topLeft = Offset(size.width * 0.14f, size.height * 0.14f), size = Size(size.width * 0.72f, size.height * 0.72f), style = s)
    val arrow = Path().apply {
      moveTo(size.width * 0.64f, size.height * 0.14f)
      lineTo(size.width * 0.86f, size.height * 0.24f)
      lineTo(size.width * 0.72f, size.height * 0.42f)
    }
    drawPath(arrow, color, style = s)
  }
}

@Composable
private fun LinkCheckIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val s = Stroke(width = size.minDimension * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val p = Path().apply {
      moveTo(size.width * 0.18f, size.height * 0.52f)
      lineTo(size.width * 0.42f, size.height * 0.76f)
      lineTo(size.width * 0.84f, size.height * 0.26f)
    }
    drawPath(p, color, style = s)
  }
}

@Composable
private fun LinkCheckCircleIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val s = Stroke(width = size.minDimension * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawCircle(color, radius = size.minDimension * 0.42f, style = s)
    val p = Path().apply {
      moveTo(size.width * 0.30f, size.height * 0.52f)
      lineTo(size.width * 0.45f, size.height * 0.67f)
      lineTo(size.width * 0.72f, size.height * 0.35f)
    }
    drawPath(p, color, style = s)
  }
}
