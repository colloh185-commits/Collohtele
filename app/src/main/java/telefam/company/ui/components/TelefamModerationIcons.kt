package telefam.company.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// 3D Hero Illustrations matching Telefam suspension, review, restored, and disabled states

@Composable
fun SuspendedShield3DHero(
  modifier: Modifier = Modifier,
  size: Dp = 124.dp,
  contentDesc: String? = "Account suspended shield",
) {
  Canvas(
    modifier = modifier
      .size(size)
      .semantics { if (contentDesc != null) contentDescription = contentDesc },
  ) {
    val w = this.size.width
    val h = this.size.height

    // Soft halo background aura
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(Color(0x22DF1419), Color(0x0CDF1419), Color.Transparent),
        center = Offset(w * 0.5f, h * 0.48f),
        radius = w * 0.46f,
      ),
      radius = w * 0.46f,
      center = Offset(w * 0.5f, h * 0.48f),
    )

    // Decorative "+" and "x" particles
    val redAccent = Color(0xFFE0242A)
    val darkDot = Color(0xFF4B5563)
    drawLine(redAccent.copy(alpha = 0.55f), Offset(w * 0.14f, h * 0.25f), Offset(w * 0.19f, h * 0.30f), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(redAccent.copy(alpha = 0.55f), Offset(w * 0.19f, h * 0.25f), Offset(w * 0.14f, h * 0.30f), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(darkDot.copy(alpha = 0.65f), Offset(w * 0.19f, h * 0.63f), Offset(w * 0.23f, h * 0.67f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(darkDot.copy(alpha = 0.65f), Offset(w * 0.23f, h * 0.63f), Offset(w * 0.19f, h * 0.67f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(redAccent.copy(alpha = 0.7f), Offset(w * 0.85f, h * 0.27f), Offset(w * 0.89f, h * 0.31f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(redAccent.copy(alpha = 0.7f), Offset(w * 0.89f, h * 0.27f), Offset(w * 0.85f, h * 0.31f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(redAccent.copy(alpha = 0.45f), radius = 2.2.dp.toPx(), center = Offset(w * 0.88f, h * 0.57f))
    drawCircle(redAccent.copy(alpha = 0.35f), radius = 2.dp.toPx(), center = Offset(w * 0.25f, h * 0.17f))

    // 3D Crimson Shield shadow
    val shieldPath = Path().apply {
      moveTo(w * 0.50f, h * 0.14f)
      cubicTo(w * 0.64f, h * 0.21f, w * 0.74f, h * 0.22f, w * 0.79f, h * 0.23f)
      lineTo(w * 0.79f, h * 0.48f)
      cubicTo(w * 0.79f, h * 0.67f, w * 0.64f, h * 0.79f, w * 0.50f, h * 0.85f)
      cubicTo(w * 0.36f, h * 0.79f, w * 0.21f, h * 0.67f, w * 0.21f, h * 0.48f)
      lineTo(w * 0.21f, h * 0.23f)
      cubicTo(w * 0.26f, h * 0.22f, w * 0.36f, h * 0.21f, w * 0.50f, h * 0.14f)
      close()
    }
    drawPath(
      path = shieldPath,
      brush = Brush.linearGradient(
        colors = listOf(Color(0xFFE61B22), Color(0xFFC80A0F), Color(0xFF9E060A)),
        start = Offset(w * 0.25f, h * 0.16f),
        end = Offset(w * 0.78f, h * 0.84f),
      ),
    )
    // Specular 3D rim on left bevel
    drawPath(
      path = shieldPath,
      color = Color.White.copy(alpha = 0.22f),
      style = Stroke(width = 1.6.dp.toPx()),
    )

    // White glossy Padlock inside shield
    val shackleW = w * 0.16f
    val shackleH = h * 0.14f
    drawArc(
      color = Color.White,
      startAngle = 180f,
      sweepAngle = 180f,
      useCenter = false,
      topLeft = Offset(w * 0.50f - shackleW / 2f, h * 0.30f),
      size = Size(shackleW, shackleH),
      style = Stroke(width = 4.2.dp.toPx(), cap = StrokeCap.Round),
    )
    drawLine(Color.White, Offset(w * 0.50f - shackleW / 2f, h * 0.37f), Offset(w * 0.50f - shackleW / 2f, h * 0.44f), strokeWidth = 4.2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(Color.White, Offset(w * 0.50f + shackleW / 2f, h * 0.37f), Offset(w * 0.50f + shackleW / 2f, h * 0.44f), strokeWidth = 4.2.dp.toPx(), cap = StrokeCap.Round)

    drawRoundRect(
      color = Color.White,
      topLeft = Offset(w * 0.37f, h * 0.43f),
      size = Size(w * 0.26f, h * 0.20f),
      cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
    )
    // Keyhole cutout
    drawCircle(Color(0xFFC80A0F), radius = 2.6.dp.toPx(), center = Offset(w * 0.50f, h * 0.515f))
    drawLine(Color(0xFFC80A0F), Offset(w * 0.50f, h * 0.525f), Offset(w * 0.50f, h * 0.565f), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)

    // Bottom-right 3D circular minus badge
    val badgeCenter = Offset(w * 0.72f, h * 0.77f)
    val badgeRadius = w * 0.12f
    drawCircle(Color.White, radius = badgeRadius + 2.5.dp.toPx(), center = badgeCenter)
    drawCircle(
      brush = Brush.linearGradient(listOf(Color(0xFFE11319), Color(0xFFB3050A))),
      radius = badgeRadius,
      center = badgeCenter,
    )
    drawLine(
      color = Color.White,
      start = Offset(badgeCenter.x - badgeRadius * 0.48f, badgeCenter.y),
      end = Offset(badgeCenter.x + badgeRadius * 0.48f, badgeCenter.y),
      strokeWidth = 3.2.dp.toPx(),
      cap = StrokeCap.Round,
    )
  }
}

@Composable
fun RestoredShield3DHero(
  modifier: Modifier = Modifier,
  size: Dp = 124.dp,
  contentDesc: String? = "Account restored shield",
) {
  Canvas(
    modifier = modifier
      .size(size)
      .semantics { if (contentDesc != null) contentDescription = contentDesc },
  ) {
    val w = this.size.width
    val h = this.size.height

    val greenBright = Color(0xFF22A942)
    val greenDark = Color(0xFF0E7A26)

    // Soft green halo
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(Color(0x2015803D), Color(0x0A15803D), Color.Transparent),
        center = Offset(w * 0.5f, h * 0.48f),
        radius = w * 0.46f,
      ),
      radius = w * 0.46f,
      center = Offset(w * 0.5f, h * 0.48f),
    )

    // Decorative green sparkles
    drawLine(greenBright.copy(alpha = 0.7f), Offset(w * 0.14f, h * 0.36f), Offset(w * 0.19f, h * 0.36f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(greenBright.copy(alpha = 0.7f), Offset(w * 0.165f, h * 0.335f), Offset(w * 0.165f, h * 0.385f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(greenBright.copy(alpha = 0.8f), Offset(w * 0.85f, h * 0.31f), Offset(w * 0.90f, h * 0.31f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(greenBright.copy(alpha = 0.8f), Offset(w * 0.875f, h * 0.285f), Offset(w * 0.875f, h * 0.335f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(greenDark.copy(alpha = 0.7f), Offset(w * 0.78f, h * 0.17f), Offset(w * 0.82f, h * 0.21f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(greenDark.copy(alpha = 0.7f), Offset(w * 0.82f, h * 0.17f), Offset(w * 0.78f, h * 0.21f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(greenBright.copy(alpha = 0.45f), radius = 2.dp.toPx(), center = Offset(w * 0.22f, h * 0.72f))

    // 3D Green Shield
    val shieldPath = Path().apply {
      moveTo(w * 0.50f, h * 0.14f)
      cubicTo(w * 0.64f, h * 0.21f, w * 0.74f, h * 0.22f, w * 0.79f, h * 0.23f)
      lineTo(w * 0.79f, h * 0.48f)
      cubicTo(w * 0.79f, h * 0.67f, w * 0.64f, h * 0.79f, w * 0.50f, h * 0.85f)
      cubicTo(w * 0.36f, h * 0.79f, w * 0.21f, h * 0.67f, w * 0.21f, h * 0.48f)
      lineTo(w * 0.21f, h * 0.23f)
      cubicTo(w * 0.26f, h * 0.22f, w * 0.36f, h * 0.21f, w * 0.50f, h * 0.14f)
      close()
    }
    drawPath(
      path = shieldPath,
      brush = Brush.linearGradient(
        colors = listOf(Color(0xFF28B446), Color(0xFF168A32), Color(0xFF0E6822)),
        start = Offset(w * 0.24f, h * 0.16f),
        end = Offset(w * 0.78f, h * 0.84f),
      ),
    )
    drawPath(path = shieldPath, color = Color.White.copy(alpha = 0.22f), style = Stroke(width = 1.6.dp.toPx()))

    // Glossy white checkmark
    val checkPath = Path().apply {
      moveTo(w * 0.38f, h * 0.49f)
      lineTo(w * 0.47f, h * 0.58f)
      lineTo(w * 0.63f, h * 0.41f)
    }
    drawPath(
      path = checkPath,
      color = Color.White,
      style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // Bottom-right white circular refresh badge
    val badgeCenter = Offset(w * 0.72f, h * 0.77f)
    val badgeR = w * 0.135f
    drawCircle(Color(0x18000000), radius = badgeR + 2.dp.toPx(), center = Offset(badgeCenter.x, badgeCenter.y + 1.5.dp.toPx()))
    drawCircle(Color.White, radius = badgeR, center = badgeCenter)
    drawCircle(Color(0xFFE6F4EA), radius = badgeR, center = badgeCenter, style = Stroke(width = 1.2.dp.toPx()))
    val arcSize = Size(badgeR * 1.05f, badgeR * 1.05f)
    val arcTL = Offset(badgeCenter.x - arcSize.width / 2f, badgeCenter.y - arcSize.height / 2f)
    drawArc(
      color = greenDark,
      startAngle = -55f,
      sweepAngle = 240f,
      useCenter = false,
      topLeft = arcTL,
      size = arcSize,
      style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
    )
    // Refresh arrow head
    val arrowTip = Offset(badgeCenter.x + arcSize.width * 0.44f, badgeCenter.y - arcSize.height * 0.22f)
    drawLine(greenDark, arrowTip, Offset(arrowTip.x - 4.dp.toPx(), arrowTip.y - 1.dp.toPx()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(greenDark, arrowTip, Offset(arrowTip.x + 1.dp.toPx(), arrowTip.y - 5.dp.toPx()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
  }
}

@Composable
fun FreshStartPhone3DGraphic(
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.size(width = 88.dp, height = 76.dp)) {
    val w = size.width
    val h = size.height
    val green = Color(0xFF1A8E38)
    val phoneW = w * 0.46f
    val phoneH = h * 0.86f
    val phoneL = w * 0.26f
    val phoneT = h * 0.08f

    // Sparkle accents
    drawLine(green, Offset(w * 0.08f, h * 0.46f), Offset(w * 0.14f, h * 0.46f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
    drawLine(green, Offset(w * 0.11f, h * 0.42f), Offset(w * 0.11f, h * 0.50f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
    drawLine(green, Offset(w * 0.84f, h * 0.26f), Offset(w * 0.90f, h * 0.26f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
    drawLine(green, Offset(w * 0.87f, h * 0.22f), Offset(w * 0.87f, h * 0.30f), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)

    // Phone shell
    drawRoundRect(
      color = Color.White,
      topLeft = Offset(phoneL, phoneT),
      size = Size(phoneW, phoneH),
      cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
    )
    drawRoundRect(
      color = green,
      topLeft = Offset(phoneL, phoneT),
      size = Size(phoneW, phoneH),
      cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
      style = Stroke(width = 1.8.dp.toPx()),
    )
    // Telefam red emblem inside phone screen
    val logoCenter = Offset(phoneL + phoneW * 0.5f, phoneT + phoneH * 0.44f)
    drawCircle(Color(0xFFD60D12), radius = 8.5.dp.toPx(), center = logoCenter)
    val plane = Path().apply {
      moveTo(logoCenter.x - 4.dp.toPx(), logoCenter.y + 0.5.dp.toPx())
      lineTo(logoCenter.x + 4.dp.toPx(), logoCenter.y - 3.dp.toPx())
      lineTo(logoCenter.x + 1.5.dp.toPx(), logoCenter.y + 3.5.dp.toPx())
      close()
    }
    drawPath(plane, color = Color.White)

    // Home ring at bottom of phone
    drawCircle(
      color = green,
      radius = 2.6.dp.toPx(),
      center = Offset(phoneL + phoneW * 0.5f, phoneT + phoneH * 0.88f),
      style = Stroke(width = 1.4.dp.toPx()),
    )

    // 3D Check badge overlapping bottom-right of phone
    val badgeCenter = Offset(phoneL + phoneW * 0.98f, phoneT + phoneH * 0.72f)
    drawCircle(Color.White, radius = 11.dp.toPx(), center = badgeCenter)
    drawCircle(green, radius = 9.5.dp.toPx(), center = badgeCenter)
    val chk = Path().apply {
      moveTo(badgeCenter.x - 4.dp.toPx(), badgeCenter.y + 0.2.dp.toPx())
      lineTo(badgeCenter.x - 1.dp.toPx(), badgeCenter.y + 3.2.dp.toPx())
      lineTo(badgeCenter.x + 4.5.dp.toPx(), badgeCenter.y - 2.8.dp.toPx())
    }
    drawPath(chk, Color.White, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
fun UnderReviewShield3DHero(
  modifier: Modifier = Modifier,
  size: Dp = 112.dp,
) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(Color(0x22D97706), Color.Transparent),
        center = Offset(w * 0.5f, h * 0.5f),
        radius = w * 0.45f,
      ),
      radius = w * 0.45f,
      center = Offset(w * 0.5f, h * 0.5f),
    )
    val shield = Path().apply {
      moveTo(w * 0.50f, h * 0.14f)
      cubicTo(w * 0.64f, h * 0.21f, w * 0.74f, h * 0.22f, w * 0.79f, h * 0.23f)
      lineTo(w * 0.79f, h * 0.48f)
      cubicTo(w * 0.79f, h * 0.67f, w * 0.64f, h * 0.79f, w * 0.50f, h * 0.85f)
      cubicTo(w * 0.36f, h * 0.79f, w * 0.21f, h * 0.67f, w * 0.21f, h * 0.48f)
      lineTo(w * 0.21f, h * 0.23f)
      cubicTo(w * 0.26f, h * 0.22f, w * 0.36f, h * 0.21f, w * 0.50f, h * 0.14f)
      close()
    }
    drawPath(
      path = shield,
      brush = Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFD97706), Color(0xFFB45309))),
    )
    drawPath(shield, Color.White.copy(alpha = 0.24f), style = Stroke(width = 1.6.dp.toPx()))
    // Clock inside shield
    val c = Offset(w * 0.5f, h * 0.49f)
    drawCircle(Color.White, radius = w * 0.15f, center = c, style = Stroke(width = 3.2.dp.toPx()))
    drawLine(Color.White, c, Offset(c.x, c.y - w * 0.08f), strokeWidth = 2.8.dp.toPx(), cap = StrokeCap.Round)
    drawLine(Color.White, c, Offset(c.x + w * 0.06f, c.y + w * 0.03f), strokeWidth = 2.8.dp.toPx(), cap = StrokeCap.Round)
  }
}

// Lucide-style crisp vector icons for moderation & verification controls

@Composable
fun LucideShieldAlertIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (size.toPx() / 24f) * 2f
    val path = Path().apply {
      moveTo(w * 0.5f, h * 0.08f)
      lineTo(w * 0.84f, h * 0.21f)
      lineTo(w * 0.84f, h * 0.50f)
      cubicTo(w * 0.84f, h * 0.72f, w * 0.68f, h * 0.84f, w * 0.5f, h * 0.92f)
      cubicTo(w * 0.32f, h * 0.84f, w * 0.16f, h * 0.72f, w * 0.16f, h * 0.50f)
      lineTo(w * 0.16f, h * 0.21f)
      close()
    }
    drawPath(path, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(tint, Offset(w * 0.5f, h * 0.34f), Offset(w * 0.5f, h * 0.54f), strokeWidth = sw, cap = StrokeCap.Round)
    drawCircle(tint, radius = sw * 0.55f, center = Offset(w * 0.5f, h * 0.67f))
  }
}

@Composable
fun LucideShieldCheckIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (size.toPx() / 24f) * 2f
    val path = Path().apply {
      moveTo(w * 0.5f, h * 0.08f)
      lineTo(w * 0.84f, h * 0.21f)
      lineTo(w * 0.84f, h * 0.50f)
      cubicTo(w * 0.84f, h * 0.72f, w * 0.68f, h * 0.84f, w * 0.5f, h * 0.92f)
      cubicTo(w * 0.32f, h * 0.84f, w * 0.16f, h * 0.72f, w * 0.16f, h * 0.50f)
      lineTo(w * 0.16f, h * 0.21f)
      close()
    }
    drawPath(path, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val chk = Path().apply {
      moveTo(w * 0.36f, h * 0.50f)
      lineTo(w * 0.46f, h * 0.60f)
      lineTo(w * 0.66f, h * 0.40f)
    }
    drawPath(chk, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
fun LucideBanCircleIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (size.toPx() / 24f) * 2f
    drawCircle(tint, radius = w * 0.40f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = sw))
    drawLine(tint, Offset(w * 0.22f, h * 0.22f), Offset(w * 0.78f, h * 0.78f), strokeWidth = sw, cap = StrokeCap.Round)
  }
}

@Composable
fun LucideUsersHiddenIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (size.toPx() / 24f) * 1.9f
    drawCircle(tint, radius = w * 0.14f, center = Offset(w * 0.38f, h * 0.33f), style = Stroke(width = sw))
    drawArc(tint, 195f, 150f, false, Offset(w * 0.14f, h * 0.56f), Size(w * 0.48f, h * 0.38f), style = Stroke(width = sw, cap = StrokeCap.Round))
    drawCircle(tint, radius = w * 0.11f, center = Offset(w * 0.69f, h * 0.38f), style = Stroke(width = sw))
    drawArc(tint, 215f, 110f, false, Offset(w * 0.52f, h * 0.58f), Size(w * 0.34f, h * 0.32f), style = Stroke(width = sw, cap = StrokeCap.Round))
  }
}

@Composable
fun LucideDollarCircleIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (size.toPx() / 24f) * 1.9f
    drawCircle(tint, radius = w * 0.40f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = sw))
    drawLine(tint, Offset(w * 0.5f, h * 0.25f), Offset(w * 0.5f, h * 0.75f), strokeWidth = sw, cap = StrokeCap.Round)
    val sPath = Path().apply {
      moveTo(w * 0.60f, h * 0.36f)
      cubicTo(w * 0.40f, h * 0.30f, w * 0.37f, h * 0.48f, w * 0.50f, h * 0.50f)
      cubicTo(w * 0.63f, h * 0.52f, w * 0.60f, h * 0.68f, w * 0.40f, h * 0.64f)
    }
    drawPath(sPath, tint, style = Stroke(width = sw, cap = StrokeCap.Round))
  }
}

@Composable
fun LucideCalendarIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (size.toPx() / 24f) * 2f
    drawRoundRect(
      tint,
      topLeft = Offset(w * 0.14f, h * 0.20f),
      size = Size(w * 0.72f, h * 0.66f),
      cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
      style = Stroke(width = sw),
    )
    drawLine(tint, Offset(w * 0.34f, h * 0.11f), Offset(w * 0.34f, h * 0.27f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(tint, Offset(w * 0.66f, h * 0.11f), Offset(w * 0.66f, h * 0.27f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(tint, Offset(w * 0.14f, h * 0.40f), Offset(w * 0.86f, h * 0.40f), strokeWidth = sw)
  }
}

@Composable
fun LucideInfoCircleIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (size.toPx() / 24f) * 2f
    drawCircle(tint, radius = w * 0.40f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = sw))
    drawLine(tint, Offset(w * 0.5f, h * 0.47f), Offset(w * 0.5f, h * 0.68f), strokeWidth = sw, cap = StrokeCap.Round)
    drawCircle(tint, radius = sw * 0.55f, center = Offset(w * 0.5f, h * 0.34f))
  }
}

@Composable
fun LucideFileShieldIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (size.toPx() / 24f) * 1.9f
    val doc = Path().apply {
      moveTo(w * 0.22f, h * 0.14f)
      lineTo(w * 0.58f, h * 0.14f)
      lineTo(w * 0.74f, h * 0.30f)
      lineTo(w * 0.74f, h * 0.86f)
      lineTo(w * 0.22f, h * 0.86f)
      close()
    }
    drawPath(doc, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(tint, Offset(w * 0.34f, h * 0.44f), Offset(w * 0.60f, h * 0.44f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(tint, Offset(w * 0.34f, h * 0.58f), Offset(w * 0.56f, h * 0.58f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(tint, Offset(w * 0.34f, h * 0.72f), Offset(w * 0.48f, h * 0.72f), strokeWidth = sw, cap = StrokeCap.Round)
  }
}

@Composable
fun LucideHeartFilledIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val heart = Path().apply {
      moveTo(w * 0.5f, h * 0.82f)
      cubicTo(w * 0.16f, h * 0.60f, w * 0.12f, h * 0.34f, w * 0.28f, h * 0.23f)
      cubicTo(w * 0.38f, h * 0.17f, w * 0.48f, h * 0.23f, w * 0.50f, h * 0.31f)
      cubicTo(w * 0.52f, h * 0.23f, w * 0.62f, h * 0.17f, w * 0.72f, h * 0.23f)
      cubicTo(w * 0.88f, h * 0.34f, w * 0.84f, h * 0.60f, w * 0.50f, h * 0.82f)
      close()
    }
    drawPath(heart, color = tint)
  }
}

@Composable
fun LucideHomeIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (size.toPx() / 24f) * 2f
    val roof = Path().apply {
      moveTo(w * 0.14f, h * 0.46f)
      lineTo(w * 0.50f, h * 0.16f)
      lineTo(w * 0.86f, h * 0.46f)
      lineTo(w * 0.86f, h * 0.86f)
      lineTo(w * 0.14f, h * 0.86f)
      close()
    }
    drawPath(roof, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawRoundRect(
      tint,
      topLeft = Offset(w * 0.41f, h * 0.56f),
      size = Size(w * 0.18f, h * 0.30f),
      cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
      style = Stroke(width = sw),
    )
  }
}

@Composable
fun LucideZapIcon(tint: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (size.toPx() / 24f) * 2f
    val bolt = Path().apply {
      moveTo(w * 0.55f, h * 0.10f)
      lineTo(w * 0.20f, h * 0.54f)
      lineTo(w * 0.50f, h * 0.54f)
      lineTo(w * 0.45f, h * 0.90f)
      lineTo(w * 0.80f, h * 0.46f)
      lineTo(w * 0.50f, h * 0.46f)
      close()
    }
    drawPath(bolt, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
fun LucideRefreshCwIcon(tint: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (size.toPx() / 24f) * 2f
    drawArc(
      tint,
      startAngle = -45f,
      sweepAngle = 260f,
      useCenter = false,
      topLeft = Offset(w * 0.16f, h * 0.16f),
      size = Size(w * 0.68f, h * 0.68f),
      style = Stroke(width = sw, cap = StrokeCap.Round),
    )
    drawLine(tint, Offset(w * 0.78f, h * 0.24f), Offset(w * 0.60f, h * 0.24f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(tint, Offset(w * 0.78f, h * 0.24f), Offset(w * 0.78f, h * 0.42f), strokeWidth = sw, cap = StrokeCap.Round)
  }
}

@Composable
fun LucideIdCardIcon(tint: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (size.toPx() / 24f) * 1.9f
    drawRoundRect(
      tint,
      topLeft = Offset(w * 0.10f, h * 0.22f),
      size = Size(w * 0.80f, h * 0.56f),
      cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
      style = Stroke(width = sw),
    )
    drawCircle(tint, radius = w * 0.09f, center = Offset(w * 0.31f, h * 0.45f), style = Stroke(width = sw))
    drawLine(tint, Offset(w * 0.52f, h * 0.42f), Offset(w * 0.76f, h * 0.42f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(tint, Offset(w * 0.52f, h * 0.56f), Offset(w * 0.70f, h * 0.56f), strokeWidth = sw, cap = StrokeCap.Round)
  }
}

@Composable
fun LucidePhoneIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (size.toPx() / 24f) * 1.9f
    val path = Path().apply {
      moveTo(w * 0.28f, h * 0.18f)
      lineTo(w * 0.40f, h * 0.34f)
      lineTo(w * 0.32f, h * 0.44f)
      cubicTo(w * 0.38f, h * 0.56f, w * 0.44f, h * 0.62f, w * 0.56f, h * 0.68f)
      lineTo(w * 0.66f, h * 0.60f)
      lineTo(w * 0.82f, h * 0.72f)
      cubicTo(w * 0.78f, h * 0.84f, w * 0.66f, h * 0.88f, w * 0.52f, h * 0.82f)
      cubicTo(w * 0.32f, h * 0.72f, w * 0.18f, h * 0.48f, w * 0.18f, h * 0.28f)
      close()
    }
    drawPath(path, tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
fun LucideFaceGuideIcon(tint: Color, size: Dp = 44.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = 2.2.dp.toPx()
    // Corner brackets
    val b = w * 0.18f
    drawLine(tint.copy(alpha = 0.3f), Offset(w * 0.08f, h * 0.08f), Offset(w * 0.08f + b, h * 0.08f), sw, cap = StrokeCap.Round)
    drawLine(tint.copy(alpha = 0.3f), Offset(w * 0.08f, h * 0.08f), Offset(w * 0.08f, h * 0.08f + b), sw, cap = StrokeCap.Round)
    drawLine(tint.copy(alpha = 0.3f), Offset(w * 0.92f, h * 0.08f), Offset(w * 0.92f - b, h * 0.08f), sw, cap = StrokeCap.Round)
    drawLine(tint.copy(alpha = 0.3f), Offset(w * 0.92f, h * 0.08f), Offset(w * 0.92f, h * 0.08f + b), sw, cap = StrokeCap.Round)
    drawLine(tint.copy(alpha = 0.3f), Offset(w * 0.08f, h * 0.92f), Offset(w * 0.08f + b, h * 0.92f), sw, cap = StrokeCap.Round)
    drawLine(tint.copy(alpha = 0.3f), Offset(w * 0.08f, h * 0.92f), Offset(w * 0.08f, h * 0.92f - b), sw, cap = StrokeCap.Round)
    drawLine(tint.copy(alpha = 0.3f), Offset(w * 0.92f, h * 0.92f), Offset(w * 0.92f - b, h * 0.92f), sw, cap = StrokeCap.Round)
    drawLine(tint.copy(alpha = 0.3f), Offset(w * 0.92f, h * 0.92f), Offset(w * 0.92f, h * 0.92f - b), sw, cap = StrokeCap.Round)
    // Face silhouette
    drawArc(tint, 0f, 360f, false, Offset(w * 0.30f, h * 0.24f), Size(w * 0.40f, h * 0.48f), style = Stroke(width = sw))
    drawCircle(tint, radius = 2.dp.toPx(), center = Offset(w * 0.43f, h * 0.46f))
    drawCircle(tint, radius = 2.dp.toPx(), center = Offset(w * 0.57f, h * 0.46f))
    drawArc(tint, 20f, 140f, false, Offset(w * 0.42f, h * 0.52f), Size(w * 0.16f, h * 0.10f), style = Stroke(width = sw, cap = StrokeCap.Round))
  }
}
