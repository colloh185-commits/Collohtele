package telefam.company.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SubBackArrowIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val p = Path().apply {
      moveTo(w * 0.80f, h * 0.50f)
      lineTo(w * 0.22f, h * 0.50f)
      moveTo(w * 0.48f, h * 0.24f)
      lineTo(w * 0.20f, h * 0.50f)
      lineTo(w * 0.48f, h * 0.76f)
    }
    drawPath(p, color = color, style = stroke)
  }
}

@Composable
fun SubMoreDotsIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val cx = size.width * 0.5f
    val r = size.minDimension * 0.10f
    drawCircle(color = color, radius = r, center = Offset(cx, size.height * 0.22f))
    drawCircle(color = color, radius = r, center = Offset(cx, size.height * 0.50f))
    drawCircle(color = color, radius = r, center = Offset(cx, size.height * 0.78f))
  }
}

@Composable
fun SubCrownGlyphIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val crown = Path().apply {
      moveTo(w * 0.12f, h * 0.72f)
      lineTo(w * 0.10f, h * 0.30f)
      lineTo(w * 0.34f, h * 0.48f)
      lineTo(w * 0.50f, h * 0.20f)
      lineTo(w * 0.66f, h * 0.48f)
      lineTo(w * 0.90f, h * 0.30f)
      lineTo(w * 0.88f, h * 0.72f)
      close()
    }
    drawPath(crown, color = color, style = Fill)
    drawRoundRect(
      color = color,
      topLeft = Offset(w * 0.15f, h * 0.76f),
      size = Size(w * 0.70f, h * 0.11f),
      cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
    )
  }
}

@Composable
fun SubStarGlyphIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.52f
    val outer = size.minDimension * 0.46f
    val inner = size.minDimension * 0.20f
    val path = Path()
    for (i in 0 until 10) {
      val rad = (-PI / 2.0) + i * (PI / 5.0)
      val r = if (i % 2 == 0) outer else inner
      val x = (cx + cos(rad) * r).toFloat()
      val y = (cy + sin(rad) * r).toFloat()
      if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color, style = Fill)
  }
}

@Composable
fun SubBarChartIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val bw = w * 0.22f
    val r = CornerRadius(bw * 0.35f, bw * 0.35f)
    drawRoundRect(color, topLeft = Offset(w * 0.10f, h * 0.54f), size = Size(bw, h * 0.34f), cornerRadius = r)
    drawRoundRect(color, topLeft = Offset(w * 0.39f, h * 0.34f), size = Size(bw, h * 0.54f), cornerRadius = r)
    drawRoundRect(color, topLeft = Offset(w * 0.68f, h * 0.14f), size = Size(bw, h * 0.74f), cornerRadius = r)
  }
}

@Composable
fun SubTargetArrowIcon(accent: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val cx = size.width * 0.46f
    val cy = size.height * 0.54f
    val rOuter = size.minDimension * 0.38f
    drawCircle(color = accent, radius = rOuter, center = Offset(cx, cy), style = Stroke(width = size.minDimension * 0.11f))
    drawCircle(color = Color.White, radius = rOuter * 0.68f, center = Offset(cx, cy), style = Fill)
    drawCircle(color = accent, radius = rOuter * 0.48f, center = Offset(cx, cy), style = Fill)
    drawCircle(color = Color.White, radius = rOuter * 0.24f, center = Offset(cx, cy), style = Fill)
    drawCircle(color = accent, radius = rOuter * 0.11f, center = Offset(cx, cy), style = Fill)
    // Arrow shaft from upper right
    val stroke = Stroke(width = size.minDimension * 0.085f, cap = StrokeCap.Round)
    drawLine(color = Color.White, start = Offset(cx, cy), end = Offset(size.width * 0.86f, size.height * 0.14f), strokeWidth = stroke.width, cap = StrokeCap.Round)
    drawLine(color = accent, start = Offset(cx, cy), end = Offset(size.width * 0.80f, size.height * 0.20f), strokeWidth = size.minDimension * 0.045f, cap = StrokeCap.Round)
  }
}

@Composable
fun SubLockIcon(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val shackle = Path().apply {
      moveTo(w * 0.31f, h * 0.45f)
      lineTo(w * 0.31f, h * 0.31f)
      cubicTo(w * 0.31f, h * 0.14f, w * 0.69f, h * 0.14f, w * 0.69f, h * 0.31f)
      lineTo(w * 0.69f, h * 0.45f)
    }
    drawPath(shackle, color = color, style = Stroke(width = w * 0.10f, cap = StrokeCap.Round))
    drawRoundRect(
      color = color,
      topLeft = Offset(w * 0.18f, h * 0.43f),
      size = Size(w * 0.64f, h * 0.45f),
      cornerRadius = CornerRadius(w * 0.11f, w * 0.11f),
    )
    drawCircle(color = Color(0xFF1A1C22), radius = w * 0.07f, center = Offset(w * 0.50f, h * 0.63f))
    drawLine(
      color = Color(0xFF1A1C22),
      start = Offset(w * 0.50f, h * 0.65f),
      end = Offset(w * 0.50f, h * 0.77f),
      strokeWidth = w * 0.06f,
      cap = StrokeCap.Round,
    )
  }
}

@Composable
fun SubVerifiedSealIcon(accent: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val seal = Path()
    for (i in 0 until 16) {
      val rad = i * (2.0 * PI / 16.0)
      val r = if (i % 2 == 0) size.minDimension * 0.45f else size.minDimension * 0.36f
      val x = (cx + cos(rad) * r).toFloat()
      val y = (cy + sin(rad) * r).toFloat()
      if (i == 0) seal.moveTo(x, y) else seal.lineTo(x, y)
    }
    seal.close()
    drawPath(seal, color = Color.White, style = Fill)
    drawPath(seal, color = accent, style = Stroke(width = size.minDimension * 0.07f))
    val check = Path().apply {
      moveTo(size.width * 0.33f, size.height * 0.52f)
      lineTo(size.width * 0.45f, size.height * 0.64f)
      lineTo(size.width * 0.68f, size.height * 0.39f)
    }
    drawPath(check, color = accent, style = Stroke(width = size.minDimension * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
fun SubGiftIcon(accent: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    // Lid
    drawRoundRect(color = accent, topLeft = Offset(w * 0.14f, h * 0.34f), size = Size(w * 0.72f, h * 0.16f), cornerRadius = CornerRadius(w * 0.05f, w * 0.05f))
    // Box body
    drawRoundRect(color = accent, topLeft = Offset(w * 0.18f, h * 0.52f), size = Size(w * 0.64f, h * 0.36f), cornerRadius = CornerRadius(w * 0.06f, w * 0.06f))
    // Vertical & horizontal white ribbon
    drawRect(color = Color.White, topLeft = Offset(w * 0.45f, h * 0.34f), size = Size(w * 0.10f, h * 0.54f))
    drawRect(color = Color.White, topLeft = Offset(w * 0.18f, h * 0.64f), size = Size(w * 0.64f, h * 0.08f))
    // Bow loops
    drawArc(color = accent, startAngle = 150f, sweepAngle = 240f, useCenter = false, topLeft = Offset(w * 0.25f, h * 0.16f), size = Size(w * 0.24f, h * 0.22f), style = Stroke(width = w * 0.075f, cap = StrokeCap.Round))
    drawArc(color = accent, startAngle = -30f, sweepAngle = 240f, useCenter = false, topLeft = Offset(w * 0.51f, h * 0.16f), size = Size(w * 0.24f, h * 0.22f), style = Stroke(width = w * 0.075f, cap = StrokeCap.Round))
  }
}

@Composable
fun SubCalendarPlanIcon(isAnnual: Boolean, accent: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    drawRoundRect(color = accent, topLeft = Offset(w * 0.12f, h * 0.22f), size = Size(w * 0.76f, h * 0.66f), cornerRadius = CornerRadius(w * 0.12f, w * 0.12f))
    drawRoundRect(color = accent, topLeft = Offset(w * 0.26f, h * 0.10f), size = Size(w * 0.12f, h * 0.20f), cornerRadius = CornerRadius(w * 0.06f, w * 0.06f))
    drawRoundRect(color = accent, topLeft = Offset(w * 0.62f, h * 0.10f), size = Size(w * 0.12f, h * 0.20f), cornerRadius = CornerRadius(w * 0.06f, w * 0.06f))
    drawRoundRect(color = Color.White, topLeft = Offset(w * 0.20f, h * 0.42f), size = Size(w * 0.60f, h * 0.38f), cornerRadius = CornerRadius(w * 0.06f, w * 0.06f))
    val innerColor = Color(0xFF1A1C22)
    if (isAnnual) {
      val crown = Path().apply {
        moveTo(w * 0.30f, h * 0.71f)
        lineTo(w * 0.29f, h * 0.51f)
        lineTo(w * 0.41f, h * 0.60f)
        lineTo(w * 0.50f, h * 0.47f)
        lineTo(w * 0.59f, h * 0.60f)
        lineTo(w * 0.71f, h * 0.51f)
        lineTo(w * 0.70f, h * 0.71f)
        close()
      }
      drawPath(crown, color = innerColor, style = Fill)
    } else {
      val cx = w * 0.50f
      val cy = h * 0.61f
      val outer = w * 0.14f
      val inner = w * 0.062f
      val star = Path()
      for (i in 0 until 10) {
        val rad = (-PI / 2.0) + i * (PI / 5.0)
        val r = if (i % 2 == 0) outer else inner
        val x = (cx + cos(rad) * r).toFloat()
        val y = (cy + sin(rad) * r).toFloat()
        if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
      }
      star.close()
      drawPath(star, color = innerColor, style = Fill)
    }
  }
}

@Composable
fun SubEmptySubscribersArt(accent: Color, silhouetteColor: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    // Crown above silhouettes
    val crown = Path().apply {
      moveTo(w * 0.40f, h * 0.28f)
      lineTo(w * 0.39f, h * 0.11f)
      lineTo(w * 0.45f, h * 0.19f)
      lineTo(w * 0.50f, h * 0.08f)
      lineTo(w * 0.55f, h * 0.19f)
      lineTo(w * 0.61f, h * 0.11f)
      lineTo(w * 0.60f, h * 0.28f)
      close()
    }
    drawPath(crown, color = accent, style = Fill)
    // Tiny sparkles
    fun sparkle(cx: Float, cy: Float, r: Float) {
      val p = Path().apply {
        moveTo(cx, cy - r)
        quadraticTo(cx, cy, cx + r, cy)
        quadraticTo(cx, cy, cx, cy + r)
        quadraticTo(cx, cy, cx - r, cy)
        quadraticTo(cx, cy, cx, cy - r)
        close()
      }
      drawPath(p, color = silhouetteColor.copy(alpha = 0.7f), style = Fill)
    }
    sparkle(w * 0.20f, h * 0.30f, w * 0.036f)
    sparkle(w * 0.14f, h * 0.52f, w * 0.028f)
    sparkle(w * 0.78f, h * 0.34f, w * 0.032f)
    sparkle(w * 0.86f, h * 0.54f, w * 0.036f)

    // Left silhouette
    drawCircle(silhouetteColor.copy(alpha = 0.65f), radius = w * 0.085f, center = Offset(w * 0.30f, h * 0.50f))
    drawArc(silhouetteColor.copy(alpha = 0.65f), startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = Offset(w * 0.16f, h * 0.60f), size = Size(w * 0.28f, h * 0.36f))
    // Right silhouette
    drawCircle(silhouetteColor.copy(alpha = 0.65f), radius = w * 0.085f, center = Offset(w * 0.70f, h * 0.50f))
    drawArc(silhouetteColor.copy(alpha = 0.65f), startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = Offset(w * 0.56f, h * 0.60f), size = Size(w * 0.28f, h * 0.36f))
    // Center primary silhouette
    drawCircle(silhouetteColor, radius = w * 0.125f, center = Offset(w * 0.50f, h * 0.45f))
    drawPath(
      Path().apply {
        addArc(Rect(w * 0.31f, h * 0.60f, w * 0.69f, h * 1.12f), 180f, 180f)
        close()
      },
      color = silhouetteColor,
      style = Fill,
    )
  }
}
