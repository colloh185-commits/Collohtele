package telefam.company.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.launch
import telefam.company.chat.E2eeVerificationFingerprint
import telefam.company.chat.E2eeVerificationResult
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.theme.TelefamPureWhite

@Composable
fun TelefamVerifyE2eeScreen(
  peerName: String,
  accentColor: Color,
  hasMessages: Boolean,
  onLoadVerification: suspend () -> E2eeVerificationResult,
  onStartConversation: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(enabled = true, onBack = onBack)

  val isDark = LocalTelefamDarkTheme.current
  val bg = if (isDark) Color(0xFF0A0B0E) else Color(0xFFF6F7FA)
  val cardBg = if (isDark) Color(0xFF151820) else TelefamPureWhite
  val cardBorder = if (isDark) Color(0xFF252A36) else Color(0xFFE2E6EF)
  val titleColor = if (isDark) TelefamPureWhite else Color(0xFF14161D)
  val mutedColor = if (isDark) Color(0xFF9BA3B4) else Color(0xFF5D6575)

  val scope = rememberCoroutineScope()
  var isLoading by remember { mutableStateOf(true) }
  var result by remember { mutableStateOf<E2eeVerificationResult?>(null) }
  var showScanner by remember { mutableStateOf(false) }
  var scanStatus by remember { mutableStateOf<Boolean?>(null) } // true=verified, false=mismatch
  var scanError by remember { mutableStateOf<String?>(null) }

  fun reload() {
    isLoading = true
    scanStatus = null
    scanError = null
    scope.launch {
      result = runCatching { onLoadVerification() }
        .getOrElse { E2eeVerificationResult.Error(it.message ?: "Unable to verify keys") }
      isLoading = false
    }
  }

  LaunchedEffect(Unit) { reload() }

  if (showScanner) {
    val activeFp = (result as? E2eeVerificationResult.Ready)?.fingerprint
    TelefamQrScannerScreen(
      isSubmitting = false,
      errorMessage = scanError,
      onBack = {
        showScanner = false
        scanError = null
      },
      onEnterCodeInstead = {
        showScanner = false
        scanError = null
      },
      onQrScanned = { raw ->
        if (activeFp != null) {
          val ok = activeFp.matchesScannedQr(raw)
          scanStatus = ok
          scanError = if (ok) null else "Code does not match"
          showScanner = false
        } else {
          scanError = "Keys not ready"
        }
      },
    )
    return
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(bg)
      .statusBarsPadding()
      .navigationBarsPadding()
      .testTag("verify_e2ee_screen"),
  ) {
    // Clean minimal top bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .clickable(onClick = onBack)
          .testTag("verify_e2ee_back"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Back",
          tint = titleColor,
          modifier = Modifier.size(22.dp),
        )
      }
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "Verify E2EE",
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        color = titleColor,
        modifier = Modifier.weight(1f),
      )
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .clickable(enabled = !isLoading, onClick = { reload() })
          .testTag("verify_e2ee_refresh"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = "Refresh",
          tint = mutedColor,
          modifier = Modifier.size(21.dp),
        )
      }
    }

    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier = Modifier
          .widthIn(max = 520.dp)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        when {
          isLoading -> {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 80.dp)
                .testTag("verify_e2ee_loading"),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              CircularProgressIndicator(color = accentColor, modifier = Modifier.size(34.dp), strokeWidth = 3.dp)
              Text(
                text = "Loading keys…",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = mutedColor,
              )
            }
          }

          result is E2eeVerificationResult.NotStarted || (!hasMessages && result !is E2eeVerificationResult.Ready) -> {
            Surface(
              shape = RoundedCornerShape(24.dp),
              color = cardBg,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                .testTag("verify_e2ee_not_started"),
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(Icons.Filled.Lock, contentDescription = null, tint = accentColor, modifier = Modifier.size(30.dp))
                }
                Text(
                  text = "Start a conversation first",
                  fontSize = 18.sp,
                  fontWeight = FontWeight.Bold,
                  color = titleColor,
                  textAlign = TextAlign.Center,
                )
                Text(
                  text = "Send a message to $peerName to exchange encryption keys.",
                  fontSize = 13.5.sp,
                  color = mutedColor,
                  textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                  onClick = onStartConversation,
                  shape = RoundedCornerShape(24.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = TelefamPureWhite),
                  modifier = Modifier
                    .height(48.dp)
                    .fillMaxWidth()
                    .testTag("verify_e2ee_start_conversation_button"),
                ) {
                  Text("Start conversation", fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                }
              }
            }
          }

          result is E2eeVerificationResult.Error -> {
            val err = result as E2eeVerificationResult.Error
            Surface(
              shape = RoundedCornerShape(24.dp),
              color = cardBg,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                .testTag("verify_e2ee_error"),
            ) {
              Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = TelefamCrimson, modifier = Modifier.size(34.dp))
                Text(err.message, fontSize = 14.sp, color = titleColor, textAlign = TextAlign.Center)
                OutlinedButton(
                  onClick = { reload() },
                  modifier = Modifier.height(48.dp),
                ) {
                  Text("Retry", color = accentColor)
                }
              }
            }
          }

          result is E2eeVerificationResult.Ready -> {
            val fp = (result as E2eeVerificationResult.Ready).fingerprint
            val qrBitmap = remember(fp.qrPayload) { encodeE2eeQrBitmap(fp.qrPayload, 520) }

            if (scanStatus != null) {
              val matched = scanStatus == true
              Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (matched) Color(0xFF14532D).copy(alpha = if (isDark) 0.55f else 0.14f) else TelefamCrimson.copy(alpha = 0.15f),
                modifier = Modifier
                  .fillMaxWidth()
                  .border(
                    1.dp,
                    if (matched) Color(0xFF22C55E) else TelefamCrimson,
                    RoundedCornerShape(18.dp),
                  )
                  .testTag(if (matched) "verify_e2ee_matched_banner" else "verify_e2ee_mismatch_banner"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = if (matched) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = if (matched) Color(0xFF22C55E) else TelefamCrimson,
                    modifier = Modifier.size(22.dp),
                  )
                  Text(
                    text = if (matched) "Verified" else "Keys do not match",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (matched) Color(0xFF22C55E) else TelefamCrimson,
                  )
                }
              }
            }

            // QR Card
            Surface(
              shape = RoundedCornerShape(24.dp),
              color = cardBg,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, cardBorder, RoundedCornerShape(24.dp)),
            ) {
              Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(214.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(TelefamPureWhite)
                    .padding(12.dp)
                    .testTag("verify_e2ee_qr_code"),
                  contentAlignment = Alignment.Center,
                ) {
                  if (qrBitmap != null) {
                    Image(
                      bitmap = qrBitmap.asImageBitmap(),
                      contentDescription = "E2EE verification QR code",
                      modifier = Modifier.fillMaxSize(),
                    )
                  } else {
                    CircularProgressIndicator(color = accentColor, modifier = Modifier.size(28.dp))
                  }
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(Icons.Filled.Shield, contentDescription = null, tint = Color(0xFF22C55E), modifier = Modifier.size(16.dp))
                  Text(
                    text = fp.protocolLabel,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = mutedColor,
                  )
                }
                Button(
                  onClick = { showScanner = true },
                  shape = RoundedCornerShape(24.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = TelefamPureWhite),
                  modifier = Modifier
                    .height(48.dp)
                    .fillMaxWidth()
                    .testTag("verify_e2ee_scan_button"),
                ) {
                  Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(19.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Scan QR", fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                }
              }
            }

            // 60-Digit Safety Number Grid (derived directly from real Signal identity keys)
            Surface(
              shape = RoundedCornerShape(24.dp),
              color = cardBg,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
                .testTag("verify_e2ee_digits_card"),
            ) {
              Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Text(
                  text = peerName,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = mutedColor,
                )
                fp.groups.chunked(4).forEach { rowGroups ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                  ) {
                    rowGroups.forEach { group ->
                      Text(
                        text = group,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

private fun encodeE2eeQrBitmap(content: String, sizePx: Int): Bitmap? = runCatching {
  val hints = mapOf(EncodeHintType.MARGIN to 1)
  val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
  val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
  for (x in 0 until sizePx) {
    for (y in 0 until sizePx) {
      bmp.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    }
  }
  bmp
}.getOrNull()
