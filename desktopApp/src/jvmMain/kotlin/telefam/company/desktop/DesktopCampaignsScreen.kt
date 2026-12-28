package telefam.company.desktop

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class DesktopCampaignTier(
  val code: String,
  val label: String,
  val kesUnit: Long,
  val viewsRange: String,
  val imprRange: String,
  val engRange: String,
)

private val DesktopCampaignTiers = listOf(
  DesktopCampaignTier("A", "Starter", 100L, "1,500–2,500", "2,200–3,800", "120–240"),
  DesktopCampaignTier("B", "Growth", 250L, "3,000–4,500", "4,800–7,200", "300–520"),
  DesktopCampaignTier("C", "Boost", 500L, "6,000–9,500", "9,500–15,000", "650–1,100"),
  DesktopCampaignTier("D", "Pro", 1_000L, "13,000–20,000", "20,000–32,000", "1,400–2,400"),
  DesktopCampaignTier("E", "Max", 2_000L, "28,000–45,000", "42,000–68,000", "3,000–5,200"),
)

private val DesktopCampaignGoals = listOf(
  "Video Views",
  "Likes & Comments",
  "Followers",
  "Series Followers",
  "Get Sales",
  "App Installs",
  "Website Traffic",
  "Bookings",
  "Applications/Forms",
  "WhatsApp/Call",
)

@Composable
fun DesktopCreateCampaignOverlay(
  isDark: Boolean,
  onBack: () -> Unit,
) {
  val bg = if (isDark) Color(0xFF0A0B0E) else Color(0xFFF3F5F9)
  val cardBg = if (isDark) Color(0xFF14161D) else Color.White
  val border = if (isDark) Color(0xFF252833) else Color(0xFFE2E6EF)
  val onSurface = if (isDark) Color(0xFFF5F6FA) else Color(0xFF111318)
  val onMuted = if (isDark) Color(0xFF9EA4B3) else Color(0xFF636A79)
  val accentRed = Color(0xFFE60023)

  var selectedGoal by remember { mutableStateOf("Video Views") }
  var selectedTier by remember { mutableStateOf(DesktopCampaignTiers.first()) }
  var urlDraft by remember { mutableStateOf("") }
  val urls = remember { mutableStateListOf<String>() }
  var statusNote by remember { mutableStateOf<String?>(null) }
  val count = urls.size.coerceAtLeast(1)
  val totalKes = selectedTier.kesUnit * count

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
      Text("Create campaign", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = onSurface)
    }

    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, border), modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Campaign Goal", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = onSurface)
            DesktopCampaignGoals.chunked(5).forEach { row ->
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { goal ->
                  val active = goal == selectedGoal
                  Surface(
                    onClick = { selectedGoal = goal },
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) accentRed.copy(alpha = 0.14f) else Color.Transparent,
                    border = BorderStroke(if (active) 2.dp else 1.dp, if (active) accentRed else border),
                    modifier = Modifier.weight(1f).height(52.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                      Text(goal, color = onSurface, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                    }
                  }
                }
              }
            }
          }
        }
      }

      item {
        Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, border), modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Select Content (HTTPS Links)", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              OutlinedTextField(
                value = urlDraft,
                onValueChange = { urlDraft = it },
                placeholder = { Text("https://...") },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              Surface(
                onClick = {
                  val t = urlDraft.trim()
                  if (t.startsWith("https://") && t !in urls) {
                    urls.add(t)
                    urlDraft = ""
                  }
                },
                shape = RoundedCornerShape(12.dp),
                color = accentRed,
                modifier = Modifier.height(50.dp),
              ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                  Text("Add", color = Color.White, fontWeight = FontWeight.Bold)
                }
              }
            }
            Text("${urls.size} selected · Total: $count × KSh ${selectedTier.kesUnit} = KSh $totalKes", color = onMuted, fontSize = 13.sp)
          }
        }
      }

      item {
        Text("Choose Tier (5 admin-editable tiers)", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = onSurface)
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          items(DesktopCampaignTiers, key = { it.code }) { tier ->
            val active = tier.code == selectedTier.code
            Surface(
              onClick = { selectedTier = tier },
              shape = RoundedCornerShape(16.dp),
              color = if (active) accentRed.copy(alpha = 0.12f) else cardBg,
              border = BorderStroke(if (active) 2.dp else 1.dp, if (active) accentRed else border),
              modifier = Modifier.width(170.dp),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("${tier.code} · ${tier.label}", fontWeight = FontWeight.Bold, color = onSurface)
                Text("KSh ${tier.kesUnit}", fontWeight = FontWeight.Bold, color = if (active) accentRed else onSurface)
                Text("Views: ${tier.viewsRange}", fontSize = 11.sp, color = onMuted)
                Text("Impr: ${tier.imprRange}", fontSize = 11.sp, color = onMuted)
                Text("Likes/Cmt: ${tier.engRange}", fontSize = 11.sp, color = onMuted)
              }
            }
          }
        }
      }

      statusNote?.let { note ->
        item {
          Text(note, color = Color(0xFFF59E0B), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
      }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
      Surface(
        onClick = { statusNote = "Paystack checkout ready (webhook verification -> Under Review)." },
        shape = CircleShape,
        color = accentRed,
        modifier = Modifier.weight(1f).height(48.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text("Pay via Paystack · KSh $totalKes", color = Color.White, fontWeight = FontWeight.Bold)
        }
      }
      Surface(
        onClick = { statusNote = "PayPal checkout ready (webhook verification -> Under Review)." },
        shape = CircleShape,
        color = cardBg,
        border = BorderStroke(1.dp, accentRed),
        modifier = Modifier.weight(1f).height(48.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text("Pay via PayPal · KSh $totalKes", color = accentRed, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
