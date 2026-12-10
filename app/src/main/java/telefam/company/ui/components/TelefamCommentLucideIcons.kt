package telefam.company.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.telefam.company.app.R
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.theme.TelefamPureWhite

@Composable
fun TelefamNetworkErrorView(
  title: String = stringResource(R.string.comments_network_error_title),
  subtitle: String = stringResource(R.string.comments_network_error_subtitle),
  isRetrying: Boolean = false,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalTelefamDarkTheme.current
  val iconBg = if (isDark) TelefamCrimson.copy(alpha = 0.16f) else TelefamCrimson.copy(alpha = 0.10f)
  val titleColor = if (isDark) TelefamPureWhite else Color(0xFF15171C)
  val subColor = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .widthIn(max = 360.dp)
      .testTag("telefam_network_error_view")
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 24.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier = Modifier
        .size(52.dp)
        .clip(CircleShape)
        .background(iconBg),
      contentAlignment = Alignment.Center,
    ) {
      LucideWifiOffIcon(tint = TelefamCrimson, size = 24.dp)
    }
    Spacer(modifier = Modifier.height(10.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = titleColor,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodySmall,
      color = subColor,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(12.dp))
    Button(
      onClick = onRetry,
      enabled = !isRetrying,
      shape = RoundedCornerShape(22.dp),
      colors = ButtonDefaults.buttonColors(
        containerColor = TelefamCrimson,
        contentColor = TelefamPureWhite,
      ),
      contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
      modifier = Modifier.testTag("telefam_network_retry_button"),
    ) {
      if (isRetrying) {
        CircularProgressIndicator(
          modifier = Modifier.size(16.dp),
          strokeWidth = 2.dp,
          color = TelefamPureWhite,
        )
      } else {
        Text(
          text = stringResource(R.string.comments_retry),
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}

@Composable
fun LucideChevronLeftIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val path = Path().apply {
      moveTo(w * 0.62f, h * 0.24f)
      lineTo(w * 0.36f, h * 0.50f)
      lineTo(w * 0.62f, h * 0.76f)
    }
    drawPath(
      path = path,
      color = tint,
      style = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }
}

@Composable
fun LucideCloseIcon(tint: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val st = w * 0.12f
    drawLine(tint, Offset(w * 0.26f, h * 0.26f), Offset(w * 0.74f, h * 0.74f), st, cap = StrokeCap.Round)
    drawLine(tint, Offset(w * 0.74f, h * 0.26f), Offset(w * 0.26f, h * 0.74f), st, cap = StrokeCap.Round)
  }
}

@Composable
fun LucideCommentSmileIcon(tint: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val st = w * 0.085f
    val bubble = Path().apply {
      moveTo(w * 0.16f, h * 0.52f)
      cubicTo(w * 0.16f, h * 0.24f, w * 0.34f, h * 0.14f, w * 0.52f, h * 0.14f)
      cubicTo(w * 0.76f, h * 0.14f, w * 0.88f, h * 0.30f, w * 0.88f, h * 0.50f)
      cubicTo(w * 0.88f, h * 0.72f, w * 0.72f, h * 0.84f, w * 0.50f, h * 0.84f)
      lineTo(w * 0.34f, h * 0.84f)
      lineTo(w * 0.16f, h * 0.90f)
      lineTo(w * 0.20f, h * 0.70f)
      cubicTo(w * 0.17f, h * 0.64f, w * 0.16f, h * 0.58f, w * 0.16f, h * 0.52f)
      close()
    }
    drawPath(bubble, color = tint, style = Stroke(width = st, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(tint, radius = w * 0.048f, center = Offset(w * 0.42f, h * 0.44f))
    drawCircle(tint, radius = w * 0.048f, center = Offset(w * 0.62f, h * 0.44f))
    val smile = Path().apply {
      moveTo(w * 0.40f, h * 0.57f)
      quadraticTo(w * 0.52f, h * 0.67f, w * 0.64f, h * 0.57f)
    }
    drawPath(smile, color = tint, style = Stroke(width = st, cap = StrokeCap.Round))
  }
}

@Composable
fun LucideHeartIcon(filled: Boolean, tint: Color, size: Dp = 17.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val path = Path().apply {
      moveTo(w * 0.50f, h * 0.84f)
      cubicTo(w * 0.14f, h * 0.60f, w * 0.08f, h * 0.34f, w * 0.22f, h * 0.22f)
      cubicTo(w * 0.34f, h * 0.12f, w * 0.46f, h * 0.20f, w * 0.50f, h * 0.30f)
      cubicTo(w * 0.54f, h * 0.20f, w * 0.66f, h * 0.12f, w * 0.78f, h * 0.22f)
      cubicTo(w * 0.92f, h * 0.34f, w * 0.86f, h * 0.60f, w * 0.50f, h * 0.84f)
      close()
    }
    if (filled) {
      drawPath(path, color = tint, style = Fill)
    } else {
      drawPath(path, color = tint, style = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
  }
}

@Composable
fun LucidePinIcon(tint: Color, size: Dp = 14.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val st = w * 0.10f
    val head = Path().apply {
      moveTo(w * 0.34f, h * 0.16f)
      lineTo(w * 0.66f, h * 0.16f)
      lineTo(w * 0.60f, h * 0.44f)
      lineTo(w * 0.76f, h * 0.58f)
      lineTo(w * 0.24f, h * 0.58f)
      lineTo(w * 0.40f, h * 0.44f)
      close()
    }
    drawPath(head, color = tint, style = Stroke(width = st, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(tint, Offset(w * 0.50f, h * 0.58f), Offset(w * 0.50f, h * 0.88f), st, cap = StrokeCap.Round)
  }
}

@Composable
fun LucideMoreHorizontalIcon(tint: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val cy = this.size.height * 0.5f
    val r = this.size.width * 0.08f
    drawCircle(tint, r, Offset(this.size.width * 0.22f, cy))
    drawCircle(tint, r, Offset(this.size.width * 0.50f, cy))
    drawCircle(tint, r, Offset(this.size.width * 0.78f, cy))
  }
}

@Composable
fun LucideImageIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val st = w * 0.085f
    drawRoundRect(
      color = tint,
      topLeft = Offset(w * 0.14f, h * 0.14f),
      size = Size(w * 0.72f, h * 0.72f),
      cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
      style = Stroke(width = st),
    )
    drawCircle(tint, radius = w * 0.06f, center = Offset(w * 0.34f, h * 0.36f))
    val mtn = Path().apply {
      moveTo(w * 0.18f, h * 0.74f)
      lineTo(w * 0.44f, h * 0.48f)
      lineTo(w * 0.60f, h * 0.64f)
      lineTo(w * 0.70f, h * 0.54f)
      lineTo(w * 0.84f, h * 0.74f)
    }
    drawPath(mtn, color = tint, style = Stroke(width = st, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
fun LucideSmileStickerIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val st = w * 0.085f
    drawCircle(tint, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = st))
    drawCircle(tint, radius = w * 0.048f, center = Offset(w * 0.38f, h * 0.42f))
    drawCircle(tint, radius = w * 0.048f, center = Offset(w * 0.62f, h * 0.42f))
    val smile = Path().apply {
      moveTo(w * 0.36f, h * 0.58f)
      quadraticTo(w * 0.50f, h * 0.70f, w * 0.64f, h * 0.58f)
    }
    drawPath(smile, color = tint, style = Stroke(width = st, cap = StrokeCap.Round))
  }
}

@Composable
fun LucideSendPlaneIcon(tint: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val st = w * 0.09f
    val path = Path().apply {
      moveTo(w * 0.86f, h * 0.18f)
      lineTo(w * 0.14f, h * 0.46f)
      lineTo(w * 0.44f, h * 0.58f)
      lineTo(w * 0.56f, h * 0.86f)
      close()
    }
    drawPath(path, color = tint, style = Stroke(width = st, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(tint, Offset(w * 0.86f, h * 0.18f), Offset(w * 0.44f, h * 0.58f), st, cap = StrokeCap.Round)
  }
}

@Composable
fun LucideWifiOffIcon(tint: Color, size: Dp = 26.dp, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val st = w * 0.09f
    val arc1 = Path().apply {
      moveTo(w * 0.14f, h * 0.36f)
      quadraticTo(w * 0.50f, h * 0.12f, w * 0.86f, h * 0.36f)
    }
    val arc2 = Path().apply {
      moveTo(w * 0.28f, h * 0.54f)
      quadraticTo(w * 0.50f, h * 0.36f, w * 0.72f, h * 0.54f)
    }
    drawPath(arc1, color = tint, style = Stroke(width = st, cap = StrokeCap.Round))
    drawPath(arc2, color = tint, style = Stroke(width = st, cap = StrokeCap.Round))
    drawCircle(tint, radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.72f))
    drawLine(tint, Offset(w * 0.16f, h * 0.16f), Offset(w * 0.84f, h * 0.84f), st, cap = StrokeCap.Round)
  }
}
