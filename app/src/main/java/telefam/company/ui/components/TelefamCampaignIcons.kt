package telefam.company.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import telefam.company.core.CampaignGoalType

@Composable
fun CampaignHeroSendBadge(
  badgeColor: Color,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .size(56.dp)
      .clip(RoundedCornerShape(16.dp))
      .background(badgeColor),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(30.dp)) {
      val w = size.width
      val h = size.height
      val paperPlane = Path().apply {
        moveTo(w * 0.90f, h * 0.12f)
        lineTo(w * 0.08f, h * 0.48f)
        lineTo(w * 0.42f, h * 0.60f)
        lineTo(w * 0.56f, h * 0.92f)
        close()
      }
      drawPath(paperPlane, color = Color.White)
      drawLine(
        color = badgeColor,
        start = Offset(w * 0.42f, h * 0.60f),
        end = Offset(w * 0.88f, h * 0.14f),
        strokeWidth = 2.2f,
        cap = StrokeCap.Round,
      )
    }
  }
}

@Composable
fun CampaignGoalLucideIcon(
  goal: CampaignGoalType,
  tint: Color,
  size: Dp = 24.dp,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (this.size.minDimension * 0.088f).coerceAtLeast(1.8f)
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

    when (goal) {
      CampaignGoalType.VIDEO_VIEWS -> {
        val p = Path().apply {
          moveTo(w * 0.28f, h * 0.18f)
          lineTo(w * 0.82f, h * 0.50f)
          lineTo(w * 0.28f, h * 0.82f)
          close()
        }
        drawPath(p, color = tint, style = stroke)
      }

      CampaignGoalType.LIKES_COMMENTS -> {
        val heart = Path().apply {
          moveTo(w * 0.50f, h * 0.83f)
          cubicTo(w * 0.14f, h * 0.58f, w * 0.10f, h * 0.26f, w * 0.30f, h * 0.20f)
          cubicTo(w * 0.42f, h * 0.16f, w * 0.49f, h * 0.26f, w * 0.50f, h * 0.33f)
          cubicTo(w * 0.51f, h * 0.26f, w * 0.58f, h * 0.16f, w * 0.70f, h * 0.20f)
          cubicTo(w * 0.90f, h * 0.26f, w * 0.86f, h * 0.58f, w * 0.50f, h * 0.83f)
        }
        drawPath(heart, color = tint, style = stroke)
      }

      CampaignGoalType.FOLLOWERS -> {
        drawCircle(tint, radius = w * 0.16f, center = Offset(w * 0.38f, h * 0.33f), style = stroke)
        val body = Path().apply {
          moveTo(w * 0.12f, h * 0.82f)
          cubicTo(w * 0.12f, h * 0.59f, w * 0.64f, h * 0.59f, w * 0.64f, h * 0.82f)
        }
        drawPath(body, color = tint, style = stroke)
        drawLine(tint, Offset(w * 0.78f, h * 0.38f), Offset(w * 0.78f, h * 0.62f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.66f, h * 0.50f), Offset(w * 0.90f, h * 0.50f), sw, StrokeCap.Round)
      }

      CampaignGoalType.SERIES_FOLLOWERS -> {
        drawCircle(tint, radius = w * 0.14f, center = Offset(w * 0.35f, h * 0.34f), style = stroke)
        drawCircle(tint, radius = w * 0.11f, center = Offset(w * 0.68f, h * 0.38f), style = stroke)
        val p1 = Path().apply {
          moveTo(w * 0.12f, h * 0.82f)
          cubicTo(w * 0.12f, h * 0.60f, w * 0.58f, h * 0.60f, w * 0.58f, h * 0.82f)
        }
        val p2 = Path().apply {
          moveTo(w * 0.58f, h * 0.62f)
          cubicTo(w * 0.74f, h * 0.60f, w * 0.88f, h * 0.66f, w * 0.88f, h * 0.82f)
        }
        drawPath(p1, color = tint, style = stroke)
        drawPath(p2, color = tint, style = stroke)
      }

      CampaignGoalType.GET_SALES -> {
        drawRoundRect(
          color = tint,
          topLeft = Offset(w * 0.18f, h * 0.32f),
          size = Size(w * 0.64f, h * 0.52f),
          cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
          style = stroke,
        )
        val handle = Path().apply {
          moveTo(w * 0.34f, h * 0.32f)
          cubicTo(w * 0.34f, h * 0.10f, w * 0.66f, h * 0.10f, w * 0.66f, h * 0.32f)
        }
        drawPath(handle, color = tint, style = stroke)
      }

      CampaignGoalType.APP_INSTALLS -> {
        drawLine(tint, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.64f), sw, StrokeCap.Round)
        val arrow = Path().apply {
          moveTo(w * 0.30f, h * 0.45f)
          lineTo(w * 0.50f, h * 0.65f)
          lineTo(w * 0.70f, h * 0.45f)
        }
        drawPath(arrow, color = tint, style = stroke)
        val tray = Path().apply {
          moveTo(w * 0.16f, h * 0.64f)
          lineTo(w * 0.16f, h * 0.82f)
          lineTo(w * 0.84f, h * 0.82f)
          lineTo(w * 0.84f, h * 0.64f)
        }
        drawPath(tray, color = tint, style = stroke)
      }

      CampaignGoalType.WEBSITE_TRAFFIC -> {
        val cursor = Path().apply {
          moveTo(w * 0.24f, h * 0.16f)
          lineTo(w * 0.42f, h * 0.82f)
          lineTo(w * 0.54f, h * 0.54f)
          lineTo(w * 0.82f, h * 0.42f)
          close()
        }
        drawPath(cursor, color = tint, style = stroke)
      }

      CampaignGoalType.BOOKINGS -> {
        drawRoundRect(
          color = tint,
          topLeft = Offset(w * 0.16f, h * 0.24f),
          size = Size(w * 0.68f, h * 0.60f),
          cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
          style = stroke,
        )
        drawLine(tint, Offset(w * 0.16f, h * 0.44f), Offset(w * 0.84f, h * 0.44f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.34f, h * 0.14f), Offset(w * 0.34f, h * 0.30f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.66f, h * 0.14f), Offset(w * 0.66f, h * 0.30f), sw, StrokeCap.Round)
      }

      CampaignGoalType.APPLICATIONS_FORMS -> {
        drawRoundRect(
          color = tint,
          topLeft = Offset(w * 0.20f, h * 0.14f),
          size = Size(w * 0.60f, h * 0.72f),
          cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
          style = stroke,
        )
        drawLine(tint, Offset(w * 0.34f, h * 0.36f), Offset(w * 0.66f, h * 0.36f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.34f, h * 0.52f), Offset(w * 0.66f, h * 0.52f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.34f, h * 0.68f), Offset(w * 0.54f, h * 0.68f), sw, StrokeCap.Round)
      }

      CampaignGoalType.WHATSAPP_CALL -> {
        val bubble = Path().apply {
          moveTo(w * 0.50f, h * 0.14f)
          cubicTo(w * 0.74f, h * 0.14f, w * 0.88f, h * 0.30f, w * 0.88f, h * 0.50f)
          cubicTo(w * 0.88f, h * 0.70f, w * 0.72f, h * 0.84f, w * 0.48f, h * 0.84f)
          lineTo(w * 0.20f, h * 0.88f)
          lineTo(w * 0.26f, h * 0.66f)
          cubicTo(w * 0.17f, h * 0.58f, w * 0.14f, h * 0.50f, w * 0.14f, h * 0.46f)
          cubicTo(w * 0.14f, h * 0.28f, w * 0.29f, h * 0.14f, w * 0.50f, h * 0.14f)
        }
        drawPath(bubble, color = tint, style = stroke)
        val phone = Path().apply {
          moveTo(w * 0.40f, h * 0.38f)
          cubicTo(w * 0.38f, h * 0.50f, w * 0.48f, h * 0.62f, w * 0.60f, h * 0.60f)
        }
        drawPath(phone, color = tint, style = stroke)
      }
    }
  }
}

@Composable
fun CampaignHistoryLucideIcon(
  tint: Color,
  size: Dp = 22.dp,
) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val sw = (this.size.minDimension * 0.09f).coerceAtLeast(1.8f)
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawCircle(tint, radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
    drawLine(tint, Offset(w * 0.5f, h * 0.30f), Offset(w * 0.5f, h * 0.52f), sw, StrokeCap.Round)
    drawLine(tint, Offset(w * 0.5f, h * 0.52f), Offset(w * 0.64f, h * 0.60f), sw, StrokeCap.Round)
  }
}
