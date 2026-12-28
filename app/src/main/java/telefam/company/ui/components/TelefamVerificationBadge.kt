package telefam.company.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import telefam.company.core.VerificationTier

/**
 * Global authoritative badge map injected at the root of the app and updated from
 * backend verification overview + batch lookup responses.
 */
val LocalTelefamVerificationBadges = compositionLocalOf<Map<String, VerificationTier>> { emptyMap() }

/**
 * Scalloped verified badge rendered identically across profiles, feeds, contacts,
 * chats, search, and comments:
 * - Basic   → Metallic Grey
 * - Creator → Vivid Crimson Red
 * - Pro     → Royal Metallic Gold
 */
@Composable
fun TelefamVerificationBadge(
  tier: VerificationTier,
  size: Dp = 16.dp,
  modifier: Modifier = Modifier,
) {
  if (tier == VerificationTier.NONE) return
  val desc = when (tier) {
    VerificationTier.BASIC -> "Basic verified"
    VerificationTier.CREATOR -> "Creator verified"
    VerificationTier.PRO -> "Pro verified"
    VerificationTier.NONE -> ""
  }
  val (topColor, bottomColor, strokeColor) = when (tier) {
    VerificationTier.BASIC -> Triple(Color(0xFFBCC5D1), Color(0xFF6B7787), Color(0xFF4C5664))
    VerificationTier.CREATOR -> Triple(Color(0xFFFF3652), Color(0xFFC8001D), Color(0xFF8E0014))
    VerificationTier.PRO -> Triple(Color(0xFFFFDF6E), Color(0xFFD6930B), Color(0xFF9C6600))
    VerificationTier.NONE -> Triple(Color.Transparent, Color.Transparent, Color.Transparent)
  }

  Canvas(
    modifier = modifier
      .size(size)
      .semantics { contentDescription = desc }
      .testTag("verification_badge_${tier.apiValue}"),
  ) {
    val cx = this.size.width / 2f
    val cy = this.size.height / 2f
    val outerR = this.size.minDimension * 0.49f
    val innerR = outerR * 0.80f
    val lobes = 10
    val path = Path()
    val steps = lobes * 2
    for (i in 0 until steps) {
      val angle = (i * PI / lobes) - PI / 2.0
      val r = if (i % 2 == 0) outerR else innerR
      val x = cx + (cos(angle) * r).toFloat()
      val y = cy + (sin(angle) * r).toFloat()
      if (i == 0) path.moveTo(x, y) else {
        val prevAngle = ((i - 1) * PI / lobes) - PI / 2.0
        val midAngle = (prevAngle + angle) / 2.0
        val ctrlR = outerR * 1.04f
        val ctrlX = cx + (cos(midAngle) * ctrlR).toFloat()
        val ctrlY = cy + (sin(midAngle) * ctrlR).toFloat()
        path.quadraticTo(ctrlX, ctrlY, x, y)
      }
    }
    path.close()

    drawPath(
      path = path,
      brush = Brush.verticalGradient(
        colors = listOf(topColor, bottomColor),
        startY = cy - outerR,
        endY = cy + outerR,
      ),
    )
    drawPath(
      path = path,
      color = strokeColor.copy(alpha = 0.55f),
      style = Stroke(width = (this.size.minDimension * 0.045f).coerceAtLeast(0.75f)),
    )

    val check = Path().apply {
      moveTo(cx - outerR * 0.34f, cy + outerR * 0.02f)
      lineTo(cx - outerR * 0.08f, cy + outerR * 0.28f)
      lineTo(cx + outerR * 0.36f, cy - outerR * 0.24f)
    }
    drawPath(
      path = check,
      color = Color.White,
      style = Stroke(
        width = (this.size.minDimension * 0.14f).coerceAtLeast(1.6f),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
      ),
    )
  }
}

@Composable
fun UserVerificationBadgeById(
  userId: String,
  size: Dp = 15.dp,
  modifier: Modifier = Modifier,
  explicitTier: VerificationTier? = null,
) {
  val map = LocalTelefamVerificationBadges.current
  val tier = explicitTier ?: map[userId] ?: VerificationTier.NONE
  TelefamVerificationBadge(tier = tier, size = size, modifier = modifier)
}

/**
 * Crisp vector Lucide-style shield/lock/check icons used on Get Verified checklist rows
 * and buttons.
 */
@Composable
fun VerificationShieldOutlineIcon(
  color: Color,
  size: Dp = 20.dp,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val stroke = w * 0.095f
    val shield = Path().apply {
      moveTo(w * 0.5f, h * 0.10f)
      lineTo(w * 0.85f, h * 0.24f)
      lineTo(w * 0.85f, h * 0.52f)
      cubicTo(w * 0.85f, h * 0.72f, w * 0.68f, h * 0.85f, w * 0.5f, h * 0.92f)
      cubicTo(w * 0.32f, h * 0.85f, w * 0.15f, h * 0.72f, w * 0.15f, h * 0.52f)
      lineTo(w * 0.15f, h * 0.24f)
      close()
    }
    drawPath(shield, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round, cap = StrokeCap.Round))
    val check = Path().apply {
      moveTo(w * 0.35f, h * 0.51f)
      lineTo(w * 0.46f, h * 0.62f)
      lineTo(w * 0.67f, h * 0.39f)
    }
    drawPath(check, color = color, style = Stroke(width = stroke, join = StrokeJoin.Round, cap = StrokeCap.Round))
  }
}

@Composable
fun VerificationLockOutlineIcon(
  color: Color,
  size: Dp = 18.dp,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val stroke = w * 0.095f
    drawRoundRect(
      color = color,
      topLeft = Offset(w * 0.2f, h * 0.46f),
      size = androidx.compose.ui.geometry.Size(w * 0.6f, h * 0.42f),
      cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.10f),
      style = Stroke(width = stroke),
    )
    drawArc(
      color = color,
      startAngle = 180f,
      sweepAngle = 180f,
      useCenter = false,
      topLeft = Offset(w * 0.30f, h * 0.14f),
      size = androidx.compose.ui.geometry.Size(w * 0.40f, h * 0.44f),
      style = Stroke(width = stroke, cap = StrokeCap.Round),
    )
  }
}
