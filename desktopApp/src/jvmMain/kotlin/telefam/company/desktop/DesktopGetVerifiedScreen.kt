package telefam.company.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class DesktopVerificationTier(val key: String, val label: String, val badgeLabel: String) {
  NONE("none", "Regular Account", ""),
  BASIC("basic", "Basic", "Grey badge"),
  CREATOR("creator", "Creator", "Red badge"),
  PRO("pro", "Pro", "Gold badge"),
}

private data class DesktopVerifyTierInfo(
  val tier: DesktopVerificationTier,
  val isFree: Boolean,
  val isPopular: Boolean,
  val monthlyKes: String,
  val annualKes: String,
  val perks: List<String>,
)

private val DesktopVerifyTiers = listOf(
  DesktopVerifyTierInfo(
    tier = DesktopVerificationTier.BASIC,
    isFree = true,
    isPopular = false,
    monthlyKes = "Free",
    annualKes = "Free",
    perks = listOf("Verified Badge", "More Trust", "Profile Protection"),
  ),
  DesktopVerifyTierInfo(
    tier = DesktopVerificationTier.CREATOR,
    isFree = false,
    isPopular = true,
    monthlyKes = "KSh 499",
    annualKes = "KSh 2,999",
    perks = listOf("Verified Badge", "Priority Support", "Monetization Access", "Advanced Features"),
  ),
  DesktopVerifyTierInfo(
    tier = DesktopVerificationTier.PRO,
    isFree = false,
    isPopular = false,
    monthlyKes = "KSh 999",
    annualKes = "KSh 5,999",
    perks = listOf("Verified Badge", "Priority Support", "Monetization Access", "Advanced Features", "Exclusive Perks"),
  ),
)

@Composable
fun DesktopVerificationBadge(
  tier: DesktopVerificationTier,
  size: Dp = 16.dp,
  modifier: Modifier = Modifier,
) {
  if (tier == DesktopVerificationTier.NONE) return
  val (topColor, bottomColor) = when (tier) {
    DesktopVerificationTier.BASIC -> Color(0xFFBCC5D1) to Color(0xFF6B7787)
    DesktopVerificationTier.CREATOR -> Color(0xFFFF3652) to Color(0xFFC8001D)
    DesktopVerificationTier.PRO -> Color(0xFFFFDF6E) to Color(0xFFD6930B)
    DesktopVerificationTier.NONE -> Color.Transparent to Color.Transparent
  }
  Canvas(modifier = modifier.size(size)) {
    val cx = this.size.width / 2f
    val cy = this.size.height / 2f
    val outerR = this.size.minDimension * 0.49f
    val innerR = outerR * 0.80f
    val lobes = 10
    val path = Path()
    for (i in 0 until lobes * 2) {
      val angle = (i * PI / lobes) - PI / 2.0
      val r = if (i % 2 == 0) outerR else innerR
      val x = cx + (cos(angle) * r).toFloat()
      val y = cy + (sin(angle) * r).toFloat()
      if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, Brush.verticalGradient(listOf(topColor, bottomColor)))
    val check = Path().apply {
      moveTo(cx - outerR * 0.34f, cy + outerR * 0.02f)
      lineTo(cx - outerR * 0.08f, cy + outerR * 0.28f)
      lineTo(cx + outerR * 0.36f, cy - outerR * 0.24f)
    }
    drawPath(check, Color.White, style = Stroke(width = (this.size.minDimension * 0.14f).coerceAtLeast(1.5f), cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
fun DesktopGetVerifiedOverlay(
  userFullName: String,
  userUsername: String,
  isDark: Boolean,
  onBack: () -> Unit,
  onToast: (String) -> Unit,
) {
  val bg = if (isDark) Color(0xFF060709) else Color(0xFFF3F5F9)
  val cardBg = if (isDark) Color(0xFF111319) else Color.White
  val border = if (isDark) Color(0xFF232732) else Color(0xFFE0E5EE)
  val onSurface = if (isDark) Color(0xFFF5F6FA) else Color(0xFF111318)
  val onMuted = if (isDark) Color(0xFF9EA5B5) else Color(0xFF5F6778)
  val accentRed = Color(0xFFE60023)

  var selectedTier by remember { mutableStateOf(DesktopVerificationTier.CREATOR) }
  var isAnnual by remember { mutableStateOf(false) }
  var showCancelDialog by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier.fillMaxSize().background(bg).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Surface(
        onClick = onBack,
        shape = CircleShape,
        color = cardBg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier.height(40.dp),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
          Text("Back", color = onSurface, fontWeight = FontWeight.SemiBold)
        }
      }
      Text("Get Verified", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = onSurface)
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = cardBg,
            border = BorderStroke(1.dp, border),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(18.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Box(modifier = Modifier.size(64.dp).clip(CircleShape).background(if (isDark) Color(0xFF232836) else Color(0xFFE5EAF2)), contentAlignment = Alignment.Center) {
                Text(userFullName.ifBlank { "T" }.take(1).uppercase(), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = onSurface)
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(userFullName.ifBlank { "Telefam Member" }, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = onSurface)
                Text("@${userUsername.ifBlank { "member" }}", fontSize = 13.sp, color = onMuted)
              }
              DesktopVerificationBadge(tier = selectedTier, size = 34.dp)
            }
          }
        }

        item {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Verification Tiers", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
              DesktopVerifyTiers.forEach { info ->
                val selected = info.tier == selectedTier
                val ring = when {
                  selected && info.tier == DesktopVerificationTier.PRO -> Color(0xFFD6930B)
                  selected && info.tier == DesktopVerificationTier.BASIC -> Color(0xFF8B95A5)
                  selected || info.isPopular -> accentRed
                  else -> border
                }
                Box(modifier = Modifier.weight(1f).padding(top = 10.dp)) {
                  Surface(
                    onClick = { selectedTier = info.tier },
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(if (selected) 1.6.dp else 1.dp, ring),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Column(
                      modifier = Modifier.padding(14.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      DesktopVerificationBadge(info.tier, size = 32.dp)
                      Text(info.tier.label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = onSurface)
                      Text(info.tier.badgeLabel, fontSize = 11.sp, color = onMuted)
                      Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        info.perks.forEach { perk ->
                          Text("• $perk", fontSize = 11.5.sp, color = onSurface)
                        }
                      }
                      Spacer(Modifier.height(4.dp))
                      Text(
                        text = if (info.isFree) "Free" else if (isAnnual) "${info.annualKes} / yr" else "${info.monthlyKes} / mo",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = onSurface,
                      )
                      Button(
                        onClick = {
                          selectedTier = info.tier
                          onToast(
                            if (info.isFree) {
                              "Open Telefam mobile app for live selfie & ID scan (Basic — Grey, never expires)."
                            } else {
                              "Webhook-verified ${info.tier.label} checkout ready via Paystack & PayPal."
                            },
                          )
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                          containerColor = if (info.tier == DesktopVerificationTier.CREATOR) accentRed else if (isDark) Color(0xFF232732) else Color(0xFFE6EAF2),
                          contentColor = if (info.tier == DesktopVerificationTier.CREATOR) Color.White else onSurface,
                        ),
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                      ) {
                        Text(if (info.isFree) "Apply" else "Subscribe", fontWeight = FontWeight.Bold)
                      }
                    }
                  }
                  if (info.isPopular) {
                    Surface(
                      shape = RoundedCornerShape(999.dp),
                      color = accentRed,
                      modifier = Modifier.align(Alignment.TopCenter).offset(y = (-8).dp),
                    ) {
                      Text("Most Popular", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                    }
                  }
                }
              }
            }
          }
        }

        if (selectedTier != DesktopVerificationTier.BASIC) {
          item {
            Surface(shape = RoundedCornerShape(14.dp), color = cardBg, border = BorderStroke(1.dp, border), modifier = Modifier.fillMaxWidth()) {
              Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                  onClick = { isAnnual = false },
                  shape = RoundedCornerShape(11.dp),
                  color = if (!isAnnual) accentRed else Color.Transparent,
                  modifier = Modifier.weight(1f).height(44.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text("Monthly", fontWeight = FontWeight.Bold, color = if (!isAnnual) Color.White else onSurface)
                  }
                }
                Surface(
                  onClick = { isAnnual = true },
                  shape = RoundedCornerShape(11.dp),
                  color = if (isAnnual) accentRed else Color.Transparent,
                  modifier = Modifier.weight(1f).height(44.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text("Annual · Save 50%", fontWeight = FontWeight.Bold, color = if (isAnnual) Color.White else onSurface)
                  }
                }
              }
            }
          }
        }

        item {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = {
                onToast(
                  if (selectedTier == DesktopVerificationTier.BASIC) {
                    "Live selfie & ID capture runs securely on Android/iOS with Gemini AI review and admin fallback."
                  } else {
                    "Paystack & PayPal webhook verification unlocks live selfie & ID review."
                  },
                )
              },
              shape = RoundedCornerShape(999.dp),
              colors = ButtonDefaults.buttonColors(containerColor = accentRed, contentColor = Color.White),
              modifier = Modifier.weight(1f).height(50.dp),
            ) {
              Text(if (selectedTier == DesktopVerificationTier.BASIC) "Apply & Verify" else "Subscribe & Verify", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
              onClick = { showCancelDialog = true },
              shape = RoundedCornerShape(999.dp),
              border = BorderStroke(1.dp, border),
              modifier = Modifier.height(50.dp),
            ) {
              Text("Cancel Badge", color = onSurface)
            }
          }
        }

        item {
          Text(
            text = "Grey Basic badges never expire. Creator (Red) and Pro (Gold) badges require server-side webhook payment confirmation plus Gemini AI review (with automatic manual admin review fallback).",
            fontSize = 12.sp,
            color = onMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          )
        }
      }
    }
  }

  if (showCancelDialog) {
    AlertDialog(
      onDismissRequest = { showCancelDialog = false },
      containerColor = cardBg,
      title = { Text("Cancel Verification?", color = onSurface, fontWeight = FontWeight.Bold) },
      text = { Text("You can cancel an active badge or re-apply anytime from Get Verified.", color = onMuted) },
      confirmButton = {
        TextButton(onClick = {
          showCancelDialog = false
          onToast("Use POST /v1/verification/cancel on an active badge.")
        }) {
          Text("OK", color = accentRed, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showCancelDialog = false }) { Text("Close", color = onSurface) }
      },
    )
  }
}
