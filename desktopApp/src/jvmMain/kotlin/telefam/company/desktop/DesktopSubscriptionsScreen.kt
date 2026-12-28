package telefam.company.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun DesktopCrownSparkleBadge(modifier: Modifier = Modifier) {
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .background(
        Brush.radialGradient(
          colors = listOf(Color(0x99E50924), Color(0xFF0A0608)),
        ),
      ),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val crown = Path().apply {
        moveTo(w * 0.22f, h * 0.66f)
        lineTo(w * 0.18f, h * 0.30f)
        lineTo(w * 0.38f, h * 0.48f)
        lineTo(w * 0.50f, h * 0.22f)
        lineTo(w * 0.62f, h * 0.48f)
        lineTo(w * 0.82f, h * 0.30f)
        lineTo(w * 0.78f, h * 0.66f)
        close()
      }
      drawPath(
        crown,
        brush = Brush.verticalGradient(listOf(Color(0xFFFFE57F), Color(0xFFE89B0C))),
        style = Fill,
      )
      drawCircle(Color(0xFFE50924), radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.52f))
      drawCircle(Color(0xFFFFF3B0), radius = w * 0.032f, center = Offset(w * 0.18f, h * 0.22f))
      drawCircle(Color(0xFFFFFFFF), radius = w * 0.028f, center = Offset(w * 0.84f, h * 0.20f))
    }
  }
}

@Composable
fun DesktopOwnerSubscriptionOverlay(
  isDark: Boolean,
  onBack: () -> Unit,
  onToast: (String) -> Unit,
) {
  val bg = if (isDark) Color(0xFF070709) else Color(0xFFF3F5F9)
  val cardBg = if (isDark) Color(0xFF121318) else Color.White
  val border = if (isDark) Color(0xFF23262F) else Color(0xFFE4E8F0)
  val red = Color(0xFFE50924)
  val onSurface = if (isDark) Color.White else Color(0xFF111318)
  val onMuted = if (isDark) Color(0xFF9AA1AE) else Color(0xFF5D6472)

  var selectedTab by remember { mutableStateOf(0) }
  var showOverflow by remember { mutableStateOf(false) }
  var monthlyKes by remember { mutableStateOf("99") }
  var annualKes by remember { mutableStateOf("999") }
  var goalTarget by remember { mutableStateOf("100") }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(bg),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(CircleShape)
          .clickable(onClick = onBack),
        contentAlignment = Alignment.Center,
      ) {
        DesktopSvgIcon(DesktopIconKind.BACK_ARROW, onSurface, 20.dp)
      }
      Spacer(modifier = Modifier.width(8.dp))
      Text("Subscription", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = onSurface, modifier = Modifier.weight(1f))
      Box {
        TextButtonDot(onSurface) { showOverflow = true }
        DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
          DropdownMenuItem(
            text = { Text("My Subscriptions") },
            onClick = {
              showOverflow = false
              onToast("My Subscriptions synced with server")
            },
          )
        }
      }
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          Surface(shape = RoundedCornerShape(20.dp), color = cardBg, border = BorderStroke(1.dp, border), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
              DesktopCrownSparkleBadge(modifier = Modifier.size(88.dp))
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text("Subscription", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = onSurface)
                Text("Let your audience support you with subscriptions", fontSize = 13.sp, color = onMuted)
              }
              Surface(onClick = { selectedTab = 1 }, shape = CircleShape, color = red, modifier = Modifier.height(44.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                  Text("Create Goal", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
              }
            }
          }
        }

        item {
          Surface(shape = CircleShape, color = cardBg, border = BorderStroke(1.dp, border), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(4.dp)) {
              listOf("Subscribers", "Goals", "Analytics").forEachIndexed { idx, label ->
                Surface(
                  onClick = { selectedTab = idx },
                  shape = CircleShape,
                  color = if (selectedTab == idx) red else Color.Transparent,
                  modifier = Modifier.weight(1f).height(44.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(label, color = if (selectedTab == idx) Color.White else onMuted, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                  }
                }
              }
            }
          }
        }

        if (selectedTab == 0) {
          item {
            Surface(shape = RoundedCornerShape(20.dp), color = cardBg, border = BorderStroke(1.dp, border), modifier = Modifier.fillMaxWidth()) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text("No Subscribers Yet", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = onSurface)
                Text("Default pricing: KES $monthlyKes/mo · KES $annualKes/yr", fontSize = 13.sp, color = onMuted)
              }
            }
          }
        } else if (selectedTab == 1) {
          item {
            Surface(shape = RoundedCornerShape(20.dp), color = cardBg, border = BorderStroke(1.dp, border), modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Subscription Goal & Pricing", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                  listOf("50", "100", "299").forEach { preset ->
                    OutlinedButton(onClick = { monthlyKes = preset }, modifier = Modifier.weight(1f).height(44.dp)) {
                      Text("KES $preset", color = if (monthlyKes == preset) red else onSurface, fontSize = 12.sp)
                    }
                  }
                }
                OutlinedTextField(value = monthlyKes, onValueChange = { monthlyKes = it.filter(Char::isDigit).take(5) }, label = { Text("Monthly KES (50–50,000)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = annualKes, onValueChange = { annualKes = it.filter(Char::isDigit).take(5) }, label = { Text("Annual KES (50–50,000)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = goalTarget, onValueChange = { goalTarget = it.filter(Char::isDigit).take(7) }, label = { Text("Subscriber goal") }, modifier = Modifier.fillMaxWidth())
                Surface(
                  onClick = {
                    val m = monthlyKes.toLongOrNull() ?: 0L
                    val a = annualKes.toLongOrNull() ?: 0L
                    if (m in 50..50_000 && a in 50..50_000) {
                      onToast("Goal validated (KES $m/mo · KES $a/yr)")
                      selectedTab = 0
                    } else {
                      onToast("Price must be between KES 50 and KES 50,000")
                    }
                  },
                  shape = CircleShape,
                  color = red,
                  modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text("Save Goal", color = Color.White, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        } else {
          item {
            Surface(shape = RoundedCornerShape(20.dp), color = cardBg, border = BorderStroke(1.dp, border), modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Subscription Analytics", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = onSurface)
                Text("Ksh 0", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = onSurface)
                Text("Live earnings update automatically after verified webhooks.", fontSize = 12.5.sp, color = onMuted)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun DesktopVisitorSubscribeOverlay(
  creatorName: String,
  isDark: Boolean,
  onBack: () -> Unit,
  onToast: (String) -> Unit,
) {
  val bg = if (isDark) Color(0xFF070709) else Color(0xFFF3F5F9)
  val cardBg = if (isDark) Color(0xFF121318) else Color.White
  val border = if (isDark) Color(0xFF23262F) else Color(0xFFE4E8F0)
  val red = Color(0xFFE50924)
  val onSurface = if (isDark) Color.White else Color(0xFF111318)
  val onMuted = if (isDark) Color(0xFF9AA1AE) else Color(0xFF5D6472)

  var cycle by remember { mutableStateOf("monthly") }

  Column(modifier = Modifier.fillMaxSize().background(bg)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(modifier = Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
        DesktopSvgIcon(DesktopIconKind.BACK_ARROW, onSurface, 20.dp)
      }
      Spacer(modifier = Modifier.width(8.dp))
      Text("Subscribe", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = onSurface)
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(20.dp))
              .background(Brush.horizontalGradient(listOf(Color(0xFF42040B), Color(0xFFB50819))))
              .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Subscribe to", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
              Text(creatorName.ifBlank { "Creator" }, color = Color(0xFFFF4055), fontSize = 20.sp, fontWeight = FontWeight.Bold)
              Text("Get exclusive content, support my work and be part of the journey.", color = Color.White.copy(alpha = 0.86f), fontSize = 12.5.sp)
            }
            DesktopCrownSparkleBadge(modifier = Modifier.size(96.dp))
          }
        }

        item {
          Surface(
            onClick = { cycle = "monthly" },
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            border = BorderStroke(if (cycle == "monthly") 2.dp else 1.dp, if (cycle == "monthly") red else border),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Monthly Subscription", color = onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Ksh 99 / month", color = onMuted, fontSize = 14.sp)
              }
              Text("Most Popular", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(CircleShape).background(red).padding(horizontal = 10.dp, vertical = 4.dp))
            }
          }
        }

        item {
          Surface(
            onClick = { cycle = "annual" },
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            border = BorderStroke(if (cycle == "annual") 2.dp else 1.dp, if (cycle == "annual") red else border),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Annual Subscription", color = onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Ksh 999 / year", color = onMuted, fontSize = 14.sp)
              }
            }
          }
        }

        item {
          Surface(
            onClick = { onToast("Checkout starts server-side via Paystack & PayPal webhook verification") },
            shape = CircleShape,
            color = red,
            modifier = Modifier.fillMaxWidth().height(52.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text("Subscribe Now", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TextButtonDot(color: Color, onClick: () -> Unit) {
  Box(modifier = Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
    Text("⋮", color = color, fontSize = 22.sp, fontWeight = FontWeight.Bold)
  }
}
