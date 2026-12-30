package telefam.company.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import telefam.company.core.ChatBubbleColorOption
import telefam.company.core.ChatThemeSpec

/**
 * Multi-stop scroll-reactive bubble palette adapted directly from the active chat wallpaper theme.
 */
fun resolveThemeScrollPalette(
  theme: ChatThemeSpec,
  bubbleColor: ChatBubbleColorOption,
  isDark: Boolean,
): List<Color> = when (theme.themeId) {
  "doodle_crimson", "telefam_crimson" -> if (isDark) {
    listOf(Color(0xFFE04868), Color(0xFFD6223B), Color(0xFFC81E56), Color(0xFF9F1239))
  } else {
    listOf(Color(0xFFE11D48), Color(0xFFDC2626), Color(0xFFBE185D), Color(0xFF9F1239))
  }
  "doodle_amber", "festive_fireside", "safari_sunset" -> if (isDark) {
    listOf(Color(0xFFF59E0B), Color(0xFFEA580C), Color(0xFFE14B2F), Color(0xFFC2410C))
  } else {
    listOf(Color(0xFFD97706), Color(0xFFEA580C), Color(0xFFDC2626), Color(0xFFB45309))
  }
  "doodle_rose", "botanical_tulip", "neon_romance" -> if (isDark) {
    listOf(Color(0xFFEC5C92), Color(0xFFC9449C), Color(0xFFA84EC4), Color(0xFF7B57DC))
  } else {
    listOf(Color(0xFFDB2777), Color(0xFFC026D3), Color(0xFF9333EA), Color(0xFF7C3AED))
  }
  "doodle_violet", "retro_arcade", "cosmic_nebula" -> if (isDark) {
    // Matches uploaded screenshot progression: warm rose-coral -> magenta -> orchid -> blue-violet
    listOf(Color(0xFFE86E88), Color(0xFFD35C9B), Color(0xFF9E62CA), Color(0xFF6A6BE5))
  } else {
    listOf(Color(0xFFBE185D), Color(0xFF9333EA), Color(0xFF6D28D9), Color(0xFF2563EB))
  }
  "spring_meadow", "academia_math" -> if (isDark) {
    listOf(Color(0xFF10B981), Color(0xFF0D9488), Color(0xFF0891B2), Color(0xFF059669))
  } else {
    listOf(Color(0xFF15803D), Color(0xFF0F766E), Color(0xFF0E7490), Color(0xFF047857))
  }
  "arctic_snow", "deep_sea", "classic_home" -> if (isDark) {
    listOf(Color(0xFF38BDF8), Color(0xFF2563EB), Color(0xFF4F46E5), Color(0xFF0EA5E9))
  } else {
    listOf(Color(0xFF0284C7), Color(0xFF1D4ED8), Color(0xFF4338CA), Color(0xFF0369A1))
  }
  else -> {
    val start = Color(if (isDark) bubbleColor.darkStartHex else bubbleColor.lightStartHex)
    val end = Color(if (isDark) bubbleColor.darkEndHex else bubbleColor.lightEndHex)
    val mid = lerp(start, end, 0.5f)
    val deep = lerp(end, Color(0xFF4F46E5), if (isDark) 0.25f else 0.16f)
    listOf(start, mid, end, deep)
  }
}

/**
 * Smoothly interpolates an outgoing gradient pair based on normalized viewport Y position [0f..1f].
 */
fun interpolateScrollBubbleGradient(
  palette: List<Color>,
  normalizedY: Float,
): Pair<Color, Color> {
  if (palette.isEmpty()) return Color(0xFF7C3AED) to Color(0xFF2563EB)
  if (palette.size == 1) return palette[0] to palette[0]

  val clamped = normalizedY.coerceIn(0f, 1f)
  val maxIdx = palette.lastIndex
  val scaled = clamped * maxIdx
  val i0 = scaled.toInt().coerceIn(0, maxIdx - 1)
  val frac = (scaled - i0).coerceIn(0f, 1f)

  val start = lerp(palette[i0], palette[(i0 + 1).coerceAtMost(maxIdx)], frac)
  val nextScaled = (clamped + 0.18f).coerceIn(0f, 1f) * maxIdx
  val j0 = nextScaled.toInt().coerceIn(0, maxIdx - 1)
  val jFrac = (nextScaled - j0).coerceIn(0f, 1f)
  val end = lerp(palette[j0], palette[(j0 + 1).coerceAtMost(maxIdx)], jFrac)
  return start to end
}

fun formatChatDatePillLabel(timestampMs: Long): String {
  if (timestampMs <= 0L) return ""
  return SimpleDateFormat("MMMM d", Locale.getDefault()).format(Date(timestampMs))
}

fun sameLocalCalendarDay(aMs: Long, bMs: Long): Boolean {
  if (aMs <= 0L || bMs <= 0L) return false
  val fmt = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
  return fmt.format(Date(aMs)) == fmt.format(Date(bMs))
}

@Composable
fun ChatDateSeparatorPill(
  label: String,
  isDark: Boolean,
  modifier: Modifier = Modifier,
) {
  if (label.isBlank()) return
  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(vertical = 8.dp)
      .testTag("chat_date_separator_$label"),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(12.dp))
        .background(
          if (isDark) Color(0x99262B36) else Color(0xCCFFFFFF),
        )
        .padding(horizontal = 12.dp, vertical = 3.dp),
    ) {
      Text(
        text = label,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (isDark) Color(0xFFF3F4F6) else Color(0xFF1E222B),
      )
    }
  }
}
