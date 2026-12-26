package telefam.company.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import telefam.company.ui.theme.TelefamCrimsonBright

/** Shared rounded-square paper-plane emblem + two-tone "Telefam" wordmark. */
@Composable
fun TelefamBrandWordmark(
  modifier: Modifier = Modifier,
  emblemSize: Dp = 36.dp,
  fontSizeSp: Float = 22f,
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .size(emblemSize)
        .clip(RoundedCornerShape(10.dp))
        .background(TelefamCrimsonBright),
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.size(emblemSize * 0.56f)) {
        val w = size.width
        val h = size.height
        val plane = Path().apply {
          moveTo(w * 0.90f, h * 0.14f)
          lineTo(w * 0.08f, h * 0.45f)
          lineTo(w * 0.45f, h * 0.58f)
          lineTo(w * 0.62f, h * 0.90f)
          close()
        }
        drawPath(plane, color = Color.White, style = Fill)
        drawLine(
          color = TelefamCrimsonBright,
          start = Offset(w * 0.45f, h * 0.58f),
          end = Offset(w * 0.85f, h * 0.19f),
          strokeWidth = w * 0.08f,
          cap = StrokeCap.Round,
        )
      }
    }
    Spacer(modifier = Modifier.width(10.dp))
    Text(
      text = buildAnnotatedString {
        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)) {
          append("Tele")
        }
        withStyle(SpanStyle(color = TelefamCrimsonBright, fontWeight = FontWeight.Bold)) {
          append("fam")
        }
      },
      fontSize = fontSizeSp.sp,
      letterSpacing = (-0.4).sp,
    )
  }
}

@Composable
fun LucideSearchIcon(tint: Color, size: Dp = 20.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val sw = size.toPx() * 0.095f
    val r = this.size.minDimension * 0.30f
    val c = Offset(this.size.width * 0.44f, this.size.height * 0.44f)
    drawCircle(color = tint, radius = r, center = c, style = Stroke(width = sw))
    drawLine(
      color = tint,
      start = Offset(this.size.width * 0.66f, this.size.height * 0.66f),
      end = Offset(this.size.width * 0.88f, this.size.height * 0.88f),
      strokeWidth = sw,
      cap = StrokeCap.Round,
    )
  }
}

@Composable
fun LucideSettingsGearIcon(tint: Color, size: Dp = 20.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = size.toPx() * 0.085f
    val cx = w / 2f
    val cy = h / 2f
    val outerR = w * 0.40f
    val innerR = w * 0.28f
    val teeth = 8
    val path = Path()
    for (i in 0 until teeth * 4) {
      val a = (i.toDouble() / (teeth * 4).toDouble()) * 2.0 * PI - PI / 2.0
      val mod = i % 4
      val r = if (mod == 1 || mod == 2) outerR else innerR
      val x = cx + (cos(a) * r).toFloat()
      val y = cy + (sin(a) * r).toFloat()
      if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(
      path = path,
      color = tint,
      style = Stroke(width = sw, join = StrokeJoin.Round, cap = StrokeCap.Round),
    )
    drawCircle(color = tint, radius = w * 0.135f, center = Offset(cx, cy), style = Stroke(width = sw))
  }
}

@Composable
fun LucideChatBubbleDotsIcon(
  tint: Color,
  dotTint: Color,
  filled: Boolean = true,
  size: Dp = 18.dp,
) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = size.toPx() * 0.095f
    val bubble = Path().apply {
      moveTo(w * 0.50f, h * 0.12f)
      cubicTo(w * 0.77f, h * 0.12f, w * 0.92f, h * 0.27f, w * 0.92f, h * 0.47f)
      cubicTo(w * 0.92f, h * 0.67f, w * 0.77f, h * 0.80f, w * 0.50f, h * 0.80f)
      lineTo(w * 0.35f, h * 0.80f)
      lineTo(w * 0.16f, h * 0.91f)
      lineTo(w * 0.21f, h * 0.72f)
      cubicTo(w * 0.12f, h * 0.65f, w * 0.08f, h * 0.56f, w * 0.08f, h * 0.47f)
      cubicTo(w * 0.08f, h * 0.27f, w * 0.23f, h * 0.12f, w * 0.50f, h * 0.12f)
      close()
    }
    if (filled) {
      drawPath(bubble, color = tint, style = Fill)
    } else {
      drawPath(bubble, color = tint, style = Stroke(width = sw, join = StrokeJoin.Round, cap = StrokeCap.Round))
    }
    val dotR = w * 0.062f
    val cy = h * 0.47f
    val dColor = if (filled) dotTint else tint
    drawCircle(color = dColor, radius = dotR, center = Offset(w * 0.31f, cy))
    drawCircle(color = dColor, radius = dotR, center = Offset(w * 0.50f, cy))
    drawCircle(color = dColor, radius = dotR, center = Offset(w * 0.69f, cy))
  }
}

@Composable
fun LucideUsersGroupIcon(tint: Color, size: Dp = 18.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    // Center person
    drawCircle(color = tint, radius = w * 0.145f, center = Offset(w * 0.50f, h * 0.31f))
    val centerBody = Path().apply {
      moveTo(w * 0.25f, h * 0.82f)
      cubicTo(w * 0.25f, h * 0.56f, w * 0.36f, h * 0.48f, w * 0.50f, h * 0.48f)
      cubicTo(w * 0.64f, h * 0.48f, w * 0.75f, h * 0.56f, w * 0.75f, h * 0.82f)
      close()
    }
    drawPath(centerBody, color = tint, style = Fill)
    // Left person
    drawCircle(color = tint.copy(alpha = 0.92f), radius = w * 0.115f, center = Offset(w * 0.21f, h * 0.37f))
    val leftBody = Path().apply {
      moveTo(w * 0.05f, h * 0.76f)
      cubicTo(w * 0.05f, h * 0.58f, w * 0.13f, h * 0.52f, w * 0.24f, h * 0.52f)
      lineTo(w * 0.28f, h * 0.52f)
      cubicTo(w * 0.22f, h * 0.58f, w * 0.20f, h * 0.66f, w * 0.20f, h * 0.76f)
      close()
    }
    drawPath(leftBody, color = tint.copy(alpha = 0.92f), style = Fill)
    // Right person
    drawCircle(color = tint.copy(alpha = 0.92f), radius = w * 0.115f, center = Offset(w * 0.79f, h * 0.37f))
    val rightBody = Path().apply {
      moveTo(w * 0.95f, h * 0.76f)
      cubicTo(w * 0.95f, h * 0.58f, w * 0.87f, h * 0.52f, w * 0.76f, h * 0.52f)
      lineTo(w * 0.72f, h * 0.52f)
      cubicTo(w * 0.78f, h * 0.58f, w * 0.80f, h * 0.66f, w * 0.80f, h * 0.76f)
      close()
    }
    drawPath(rightBody, color = tint.copy(alpha = 0.92f), style = Fill)
  }
}

@Composable
fun LucideMegaphoneIcon(tint: Color, size: Dp = 18.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = size.toPx() * 0.09f
    val horn = Path().apply {
      moveTo(w * 0.14f, h * 0.42f)
      lineTo(w * 0.30f, h * 0.42f)
      lineTo(w * 0.74f, h * 0.18f)
      lineTo(w * 0.74f, h * 0.74f)
      lineTo(w * 0.30f, h * 0.56f)
      lineTo(w * 0.14f, h * 0.56f)
      close()
    }
    drawPath(horn, color = tint, style = Stroke(width = sw, join = StrokeJoin.Round, cap = StrokeCap.Round))
    val handle = Path().apply {
      moveTo(w * 0.28f, h * 0.56f)
      lineTo(w * 0.32f, h * 0.84f)
      lineTo(w * 0.44f, h * 0.84f)
      lineTo(w * 0.40f, h * 0.60f)
    }
    drawPath(handle, color = tint, style = Stroke(width = sw, join = StrokeJoin.Round, cap = StrokeCap.Round))
    // Sound wave arc
    drawLine(
      color = tint,
      start = Offset(w * 0.84f, h * 0.36f),
      end = Offset(w * 0.90f, h * 0.32f),
      strokeWidth = sw,
      cap = StrokeCap.Round,
    )
    drawLine(
      color = tint,
      start = Offset(w * 0.84f, h * 0.56f),
      end = Offset(w * 0.90f, h * 0.60f),
      strokeWidth = sw,
      cap = StrokeCap.Round,
    )
  }
}

@Composable
fun LucidePhotoPreviewIcon(tint: Color, size: Dp = 15.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = size.toPx() * 0.09f
    drawRoundRect(
      color = tint,
      topLeft = Offset(w * 0.08f, h * 0.14f),
      size = Size(w * 0.84f, h * 0.72f),
      cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
      style = Stroke(width = sw),
    )
    drawCircle(color = tint, radius = w * 0.08f, center = Offset(w * 0.32f, h * 0.37f))
    val mtn = Path().apply {
      moveTo(w * 0.14f, h * 0.78f)
      lineTo(w * 0.40f, h * 0.52f)
      lineTo(w * 0.56f, h * 0.66f)
      lineTo(w * 0.70f, h * 0.48f)
      lineTo(w * 0.88f, h * 0.78f)
    }
    drawPath(mtn, color = tint, style = Stroke(width = sw, join = StrokeJoin.Round, cap = StrokeCap.Round))
  }
}

@Composable
fun LucideMicPreviewIcon(tint: Color, size: Dp = 15.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = size.toPx() * 0.095f
    drawRoundRect(
      color = tint,
      topLeft = Offset(w * 0.35f, h * 0.12f),
      size = Size(w * 0.30f, h * 0.48f),
      cornerRadius = CornerRadius(w * 0.15f, w * 0.15f),
      style = Stroke(width = sw),
    )
    val arc = Path().apply {
      moveTo(w * 0.22f, h * 0.46f)
      cubicTo(w * 0.22f, h * 0.72f, w * 0.78f, h * 0.72f, w * 0.78f, h * 0.46f)
    }
    drawPath(arc, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round))
    drawLine(tint, Offset(w * 0.50f, h * 0.70f), Offset(w * 0.50f, h * 0.88f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(tint, Offset(w * 0.34f, h * 0.88f), Offset(w * 0.66f, h * 0.88f), strokeWidth = sw, cap = StrokeCap.Round)
  }
}

@Composable
fun LucideVideoPreviewIcon(tint: Color, size: Dp = 15.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = size.toPx() * 0.095f
    drawRoundRect(
      color = tint,
      topLeft = Offset(w * 0.08f, h * 0.24f),
      size = Size(w * 0.56f, h * 0.52f),
      cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
      style = Stroke(width = sw),
    )
    val lens = Path().apply {
      moveTo(w * 0.64f, h * 0.42f)
      lineTo(w * 0.92f, h * 0.27f)
      lineTo(w * 0.92f, h * 0.73f)
      lineTo(w * 0.64f, h * 0.58f)
      close()
    }
    drawPath(lens, color = tint, style = Stroke(width = sw, join = StrokeJoin.Round, cap = StrokeCap.Round))
  }
}

@Composable
fun LucideDoubleCheckIcon(tint: Color, size: Dp = 16.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = size.toPx() * 0.105f
    val c1 = Path().apply {
      moveTo(w * 0.06f, h * 0.54f)
      lineTo(w * 0.28f, h * 0.76f)
      lineTo(w * 0.66f, h * 0.26f)
    }
    val c2 = Path().apply {
      moveTo(w * 0.34f, h * 0.54f)
      lineTo(w * 0.56f, h * 0.76f)
      lineTo(w * 0.94f, h * 0.26f)
    }
    drawPath(c1, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(c2, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
fun LucideSingleCheckIcon(tint: Color, size: Dp = 15.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = size.toPx() * 0.11f
    val c1 = Path().apply {
      moveTo(w * 0.16f, h * 0.54f)
      lineTo(w * 0.42f, h * 0.78f)
      lineTo(w * 0.86f, h * 0.24f)
    }
    drawPath(c1, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
fun LucideNewChatIcon(tint: Color, size: Dp = 22.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = size.toPx() * 0.09f
    val bubble = Path().apply {
      moveTo(w * 0.14f, h * 0.20f)
      lineTo(w * 0.86f, h * 0.20f)
      quadraticTo(w * 0.90f, h * 0.20f, w * 0.90f, h * 0.24f)
      lineTo(w * 0.90f, h * 0.66f)
      quadraticTo(w * 0.90f, h * 0.70f, w * 0.86f, h * 0.70f)
      lineTo(w * 0.36f, h * 0.70f)
      lineTo(w * 0.14f, h * 0.88f)
      lineTo(w * 0.14f, h * 0.24f)
      quadraticTo(w * 0.14f, h * 0.20f, w * 0.14f, h * 0.20f)
      close()
    }
    drawPath(bubble, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(tint, Offset(w * 0.52f, h * 0.33f), Offset(w * 0.52f, h * 0.57f), strokeWidth = sw, cap = StrokeCap.Round)
    drawLine(tint, Offset(w * 0.40f, h * 0.45f), Offset(w * 0.64f, h * 0.45f), strokeWidth = sw, cap = StrokeCap.Round)
  }
}

@Composable
fun LucideHomeNavIcon(tint: Color, filled: Boolean, size: Dp = 23.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = size.toPx() * 0.088f
    val roof = Path().apply {
      moveTo(w * 0.14f, h * 0.46f)
      lineTo(w * 0.50f, h * 0.14f)
      lineTo(w * 0.86f, h * 0.46f)
      lineTo(w * 0.86f, h * 0.86f)
      lineTo(w * 0.60f, h * 0.86f)
      lineTo(w * 0.60f, h * 0.56f)
      lineTo(w * 0.40f, h * 0.56f)
      lineTo(w * 0.40f, h * 0.86f)
      lineTo(w * 0.14f, h * 0.86f)
      close()
    }
    drawPath(
      path = roof,
      color = tint,
      style = if (filled) Fill else Stroke(width = sw, join = StrokeJoin.Round, cap = StrokeCap.Round),
    )
  }
}

@Composable
fun LucideReelsNavIcon(tint: Color, filled: Boolean, size: Dp = 23.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = size.toPx() * 0.085f
    drawRoundRect(
      color = tint,
      topLeft = Offset(w * 0.12f, h * 0.16f),
      size = Size(w * 0.76f, h * 0.70f),
      cornerRadius = CornerRadius(w * 0.15f, w * 0.15f),
      style = if (filled) Fill else Stroke(width = sw),
    )
    val stripeColor = if (filled) Color.Black.copy(alpha = 0.25f) else tint
    drawLine(stripeColor, Offset(w * 0.12f, h * 0.38f), Offset(w * 0.88f, h * 0.38f), strokeWidth = sw)
    drawLine(stripeColor, Offset(w * 0.32f, h * 0.16f), Offset(w * 0.44f, h * 0.38f), strokeWidth = sw)
    drawLine(stripeColor, Offset(w * 0.58f, h * 0.16f), Offset(w * 0.70f, h * 0.38f), strokeWidth = sw)
    val play = Path().apply {
      moveTo(w * 0.43f, h * 0.49f)
      lineTo(w * 0.65f, h * 0.61f)
      lineTo(w * 0.43f, h * 0.73f)
      close()
    }
    drawPath(play, color = if (filled) Color.White else tint, style = Fill)
  }
}
