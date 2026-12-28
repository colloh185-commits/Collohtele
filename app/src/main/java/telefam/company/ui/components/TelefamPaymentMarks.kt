package telefam.company.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.telefam.company.app.R
import kotlin.math.PI
import kotlin.math.sin

/** Shared Paystack stacked-bars brand mark reused across Stars and Subscriptions checkout. */
@Composable
fun PaystackBrandMark(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val cyan = Color(0xFF00C3F7)
    val barH = h * 0.14f
    val r = CornerRadius(barH * 0.5f, barH * 0.5f)
    drawRoundRect(cyan, topLeft = Offset(w * 0.12f, h * 0.18f), size = Size(w * 0.76f, barH), cornerRadius = r)
    drawRoundRect(cyan, topLeft = Offset(w * 0.12f, h * 0.37f), size = Size(w * 0.76f, barH), cornerRadius = r)
    drawRoundRect(cyan, topLeft = Offset(w * 0.12f, h * 0.56f), size = Size(w * 0.52f, barH), cornerRadius = r)
    drawRoundRect(cyan, topLeft = Offset(w * 0.12f, h * 0.75f), size = Size(w * 0.32f, barH), cornerRadius = r)
  }
}

/** Shared PayPal overlapping P brand mark reused across Stars and Subscriptions checkout. */
@Composable
fun PayPalBrandMark(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val navy = Color(0xFF003087)
    val lightBlue = Color(0xFF0079C1)
    val backP = Path().apply {
      moveTo(w * 0.26f, h * 0.14f)
      lineTo(w * 0.60f, h * 0.14f)
      cubicTo(w * 0.80f, h * 0.14f, w * 0.84f, h * 0.48f, w * 0.58f, h * 0.52f)
      lineTo(w * 0.40f, h * 0.52f)
      lineTo(w * 0.34f, h * 0.82f)
      lineTo(w * 0.18f, h * 0.82f)
      close()
    }
    drawPath(backP, color = navy, style = Fill)
    val frontP = Path().apply {
      moveTo(w * 0.38f, h * 0.28f)
      lineTo(w * 0.68f, h * 0.28f)
      cubicTo(w * 0.86f, h * 0.28f, w * 0.88f, h * 0.60f, w * 0.64f, h * 0.64f)
      lineTo(w * 0.48f, h * 0.64f)
      lineTo(w * 0.42f, h * 0.90f)
      lineTo(w * 0.28f, h * 0.90f)
      close()
    }
    drawPath(frontP, color = lightBlue.copy(alpha = 0.92f), style = Fill)
  }
}

private data class SparkleSpec(
  val xFrac: Float,
  val yFrac: Float,
  val sizeFrac: Float,
  val phase: Float,
  val tint: Color,
)

private val CrownSparkles = listOf(
  SparkleSpec(0.14f, 0.22f, 0.090f, 0.00f, Color(0xFFFFE58F)),
  SparkleSpec(0.86f, 0.18f, 0.082f, 0.22f, Color(0xFFFFFFFF)),
  SparkleSpec(0.24f, 0.78f, 0.068f, 0.41f, Color(0xFFFFD056)),
  SparkleSpec(0.80f, 0.74f, 0.075f, 0.63f, Color(0xFFFFF4C2)),
  SparkleSpec(0.50f, 0.08f, 0.062f, 0.14f, Color(0xFFFFFFFF)),
  SparkleSpec(0.08f, 0.52f, 0.056f, 0.78f, Color(0xFFFFB732)),
  SparkleSpec(0.92f, 0.48f, 0.060f, 0.51f, Color(0xFFFFE07D)),
)

/**
 * 3D golden crown hero artwork with animated glittering 4-point sparkles.
 * Respects reducedMotion preferences by rendering calm static sparkles when disabled.
 */
@Composable
fun SubscriptionCrownHeroArt(
  contentDescription: String,
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 18.dp,
  reducedMotion: Boolean = false,
) {
  val previewPainter = if (LocalInspectionMode.current) {
    painterResource(R.drawable.img_subscription_crown)
  } else {
    null
  }
  val shimmerPhase = if (!reducedMotion) {
    val transition = rememberInfiniteTransition(label = "crown_sparkles")
    val phase by transition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 2800, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "crown_sparkle_phase",
    )
    phase
  } else {
    0.25f
  }

  Box(
    modifier = modifier.clip(RoundedCornerShape(cornerRadius)),
    contentAlignment = Alignment.Center,
  ) {
    // Soft ambient crimson halo behind image for seamless blending
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(Color(0x55E50924), Color(0xFF0A0608)),
          center = Offset(size.width * 0.5f, size.height * 0.52f),
          radius = size.maxDimension * 0.65f,
        ),
      )
    }

    AsyncImage(
      model = R.drawable.img_subscription_crown,
      contentDescription = contentDescription,
      placeholder = previewPainter,
      error = previewPainter,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )

    // Animated glittering 4-point star sparkles overlaid around the crown
    Canvas(modifier = Modifier.fillMaxSize()) {
      val baseDim = size.minDimension
      CrownSparkles.forEach { sp ->
        val wave = 0.5f + 0.5f * sin(((shimmerPhase + sp.phase) * 2.0 * PI)).toFloat()
        val alpha = 0.20f + wave * 0.80f
        val radius = baseDim * sp.sizeFrac * (0.55f + wave * 0.65f)
        val cx = size.width * sp.xFrac
        val cy = size.height * sp.yFrac
        val inner = radius * 0.22f

        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(sp.tint.copy(alpha = alpha * 0.45f), Color.Transparent),
            center = Offset(cx, cy),
            radius = radius * 1.4f,
          ),
          radius = radius * 1.4f,
          center = Offset(cx, cy),
        )

        val star = Path().apply {
          moveTo(cx, cy - radius)
          quadraticTo(cx + inner * 0.5f, cy - inner * 0.5f, cx + radius, cy)
          quadraticTo(cx + inner * 0.5f, cy + inner * 0.5f, cx, cy + radius)
          quadraticTo(cx - inner * 0.5f, cy + inner * 0.5f, cx - radius, cy)
          quadraticTo(cx - inner * 0.5f, cy - inner * 0.5f, cx, cy - radius)
          close()
        }
        drawPath(star, color = sp.tint.copy(alpha = alpha), style = Fill)
      }
    }
  }
}
