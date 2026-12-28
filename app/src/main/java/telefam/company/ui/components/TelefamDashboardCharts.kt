package telefam.company.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import telefam.company.core.DashboardFormatSlice
import telefam.company.core.DashboardSourceSlice
import telefam.company.core.DashboardTimeseriesPoint
import telefam.company.core.formatDashboardPercent
import telefam.company.core.formatProfileMetricCount
import telefam.company.core.formatShortChartDate
import telefam.company.ui.theme.InterFontFamily
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.theme.TelefamCrimsonDarkMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun AnimatedDashboardCounter(
  targetValue: Long,
  reducedMotion: Boolean,
  color: Color,
  fontSize: TextUnit = 24.sp,
  fontWeight: FontWeight = FontWeight.Bold,
  prefix: String = "",
  modifier: Modifier = Modifier,
) {
  val animated by animateFloatAsState(
    targetValue = targetValue.toFloat(),
    animationSpec = if (reducedMotion) tween(0) else tween(durationMillis = 520, easing = FastOutSlowInEasing),
    label = "dashboard_counter",
  )
  val displayed = if (reducedMotion) targetValue else animated.roundToLong()
  Text(
    text = prefix + formatProfileMetricCount(abs(displayed)),
    style = TextStyle(
      fontFamily = InterFontFamily,
      fontSize = fontSize,
      fontWeight = fontWeight,
      color = color,
      fontFeatureSettings = "tnum",
    ),
    maxLines = 1,
    modifier = modifier,
  )
}

@Composable
fun DashboardSplineAreaChart(
  points: List<DashboardTimeseriesPoint>,
  accentColor: Color,
  isDark: Boolean,
  reducedMotion: Boolean,
  chartDescription: String,
  modifier: Modifier = Modifier,
) {
  val gridColor = if (isDark) Color(0xFF282D38) else Color(0xFFECEDF2)
  val prevLineColor = if (isDark) Color(0xFF525A6B) else Color(0xFFC6CAD4)
  val labelColor = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
  val tooltipBg = if (isDark) Color(0xFF222631) else Color(0xFF14161C)
  val surfaceBg = if (isDark) Color(0xFF171A21) else Color.White

  val reveal = remember { Animatable(if (reducedMotion) 1f else 0f) }
  LaunchedEffect(points, accentColor, reducedMotion) {
    if (reducedMotion) {
      reveal.snapTo(1f)
    } else {
      reveal.snapTo(0f)
      reveal.animateTo(1f, animationSpec = tween(durationMillis = 580, easing = FastOutSlowInEasing))
    }
  }

  var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
  var canvasWidthPx by remember { mutableStateOf(1) }
  val density = LocalDensity.current

  val minVal = remember(points) {
    val lo = points.minOfOrNull { minOf(it.value, it.previousValue) } ?: 0L
    if (lo < 0L) lo else 0L
  }
  val maxVal = remember(points) {
    val hi = points.maxOfOrNull { maxOf(it.value, it.previousValue) } ?: 0L
    if (hi <= minVal) minVal + 4L else hi
  }

  val hasNonZero = remember(points) { points.any { it.value != 0L || it.previousValue != 0L } }

  Column(modifier = modifier.fillMaxWidth()) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(196.dp)
        .onSizeChanged { canvasWidthPx = it.width.coerceAtLeast(1) }
        .semantics { contentDescription = chartDescription }
        .pointerInput(points) {
          if (points.isEmpty()) return@pointerInput
          detectTapGestures { offset ->
            val pad = 12.dp.toPx()
            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
            val fraction = ((offset.x - pad) / usableW).coerceIn(0f, 1f)
            val idx = if (points.size <= 1) 0 else (fraction * (points.size - 1)).roundToInt()
            selectedIndex = if (selectedIndex == idx) null else idx
          }
        }
        .pointerInput(points) {
          if (points.isEmpty()) return@pointerInput
          detectHorizontalDragGestures(
            onHorizontalDrag = { change, _ ->
              change.consume()
              val pad = 12.dp.toPx()
              val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
              val fraction = ((change.position.x - pad) / usableW).coerceIn(0f, 1f)
              selectedIndex = if (points.size <= 1) 0 else (fraction * (points.size - 1)).roundToInt()
            },
          )
        },
    ) {
      Canvas(modifier = Modifier.matchParentSize()) {
        val w = size.width
        val h = size.height
        val padH = 12.dp.toPx()
        val padTop = 18.dp.toPx()
        val padBottom = 14.dp.toPx()
        val plotW = (w - padH * 2f).coerceAtLeast(1f)
        val plotH = (h - padTop - padBottom).coerceAtLeast(1f)
        val span = (maxVal - minVal).coerceAtLeast(1L).toFloat()

        val rows = 3
        for (r in 0..rows) {
          val y = padTop + plotH * (r.toFloat() / rows)
          drawLine(
            color = gridColor,
            start = Offset(padH, y),
            end = Offset(w - padH, y),
            strokeWidth = 1.dp.toPx(),
            pathEffect = if (r == rows) null else PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
          )
        }

        if (points.isEmpty()) return@Canvas

        fun xAt(index: Int): Float {
          if (points.size <= 1) return padH + plotW / 2f
          return padH + (index.toFloat() / (points.size - 1)) * plotW
        }

        fun yAt(value: Long): Float {
          val norm = ((value - minVal).toFloat() / span).coerceIn(0f, 1f)
          return padTop + plotH * (1f - norm)
        }

        if (hasNonZero && points.any { it.previousValue != 0L }) {
          val prevPath = Path()
          points.forEachIndexed { idx, pt ->
            val p = Offset(xAt(idx), yAt(pt.previousValue))
            if (idx == 0) {
              prevPath.moveTo(p.x, p.y)
            } else {
              val prev = Offset(xAt(idx - 1), yAt(points[idx - 1].previousValue))
              val cx = (prev.x + p.x) / 2f
              prevPath.cubicTo(cx, prev.y, cx, p.y, p.x, p.y)
            }
          }
          drawPath(
            path = prevPath,
            color = prevLineColor,
            style = Stroke(
              width = 1.5.dp.toPx(),
              cap = StrokeCap.Round,
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 7f)),
            ),
          )
        }

        val linePath = Path()
        val areaPath = Path()
        val lastX = xAt(points.lastIndex)
        val baseY = padTop + plotH

        points.forEachIndexed { idx, pt ->
          val curr = Offset(xAt(idx), yAt(pt.value))
          if (idx == 0) {
            linePath.moveTo(curr.x, curr.y)
            areaPath.moveTo(curr.x, baseY)
            areaPath.lineTo(curr.x, curr.y)
          } else {
            val prev = Offset(xAt(idx - 1), yAt(points[idx - 1].value))
            val cx = (prev.x + curr.x) / 2f
            linePath.cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
            areaPath.cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
          }
        }
        areaPath.lineTo(lastX, baseY)
        areaPath.close()

        val clipRight = padH + plotW * reveal.value
        clipRect(left = 0f, top = 0f, right = clipRight.coerceAtLeast(padH), bottom = h) {
          drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(
              colors = listOf(
                accentColor.copy(alpha = if (hasNonZero) 0.24f else 0.08f),
                accentColor.copy(alpha = 0.01f),
              ),
              startY = padTop,
              endY = baseY,
            ),
          )
          drawPath(
            path = linePath,
            color = if (hasNonZero) accentColor else accentColor.copy(alpha = 0.45f),
            style = Stroke(
              width = 2.6.dp.toPx(),
              cap = StrokeCap.Round,
              join = StrokeJoin.Round,
              pathEffect = if (hasNonZero) null else PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
            ),
          )
        }

        val activeIdx = selectedIndex?.coerceIn(0, points.lastIndex)
        if (activeIdx != null) {
          val ax = xAt(activeIdx)
          val ay = yAt(points[activeIdx].value)
          drawLine(
            color = accentColor.copy(alpha = 0.55f),
            start = Offset(ax, padTop),
            end = Offset(ax, baseY),
            strokeWidth = 1.25.dp.toPx(),
          )
          drawCircle(color = accentColor.copy(alpha = 0.22f), radius = 9.dp.toPx(), center = Offset(ax, ay))
          drawCircle(color = surfaceBg, radius = 5.5.dp.toPx(), center = Offset(ax, ay))
          drawCircle(color = accentColor, radius = 3.6.dp.toPx(), center = Offset(ax, ay))
        } else if (reveal.value > 0.96f && hasNonZero) {
          val lastPt = Offset(lastX, yAt(points.last().value))
          drawCircle(color = accentColor.copy(alpha = 0.20f), radius = 7.dp.toPx(), center = lastPt)
          drawCircle(color = accentColor, radius = 3.5.dp.toPx(), center = lastPt)
        }
      }

      val idx = selectedIndex?.coerceIn(0, points.lastIndex)
      if (idx != null) {
        val pt = points[idx]
        val fraction = if (points.size <= 1) 0.5f else idx.toFloat() / points.size.coerceAtLeast(2).minus(1)
        val rawX = (fraction * (canvasWidthPx - with(density) { 124.dp.toPx() })).roundToInt()
        val clampedX = max(0, rawX)
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = tooltipBg,
          shadowElevation = 4.dp,
          modifier = Modifier
            .offset { IntOffset(clampedX, 0) }
            .padding(horizontal = 4.dp),
        ) {
          Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(
              text = formatShortChartDate(pt.date),
              fontSize = 10.5.sp,
              color = Color.White.copy(alpha = 0.72f),
              fontFamily = InterFontFamily,
            )
            Text(
              text = formatProfileMetricCount(pt.value),
              style = TextStyle(
                fontFamily = InterFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                fontFeatureSettings = "tnum",
              ),
            )
          }
        }
      }
    }

    if (points.size >= 2) {
      val midIdx = points.size / 2
      Spacer(modifier = Modifier.height(4.dp))
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(text = formatShortChartDate(points.first().date), fontSize = 11.sp, color = labelColor, fontFamily = InterFontFamily)
        Text(text = formatShortChartDate(points[midIdx].date), fontSize = 11.sp, color = labelColor, fontFamily = InterFontFamily)
        Text(text = formatShortChartDate(points.last().date), fontSize = 11.sp, color = labelColor, fontFamily = InterFontFamily)
      }
    }
  }
}

@Composable
fun DashboardFormatBreakdownBar(
  slices: List<DashboardFormatSlice>,
  isDark: Boolean,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF1A1C1E)
  val textMuted = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
  val trackBg = if (isDark) Color(0xFF252A36) else Color(0xFFEEEFF4)
  val palette = mapOf(
    "video" to if (isDark) TelefamCrimsonDarkMode else TelefamCrimson,
    "photos" to Color(0xFF0D9488),
    "text" to Color(0xFFD97706),
  )
  val animProgress by animateFloatAsState(
    targetValue = 1f,
    animationSpec = if (reducedMotion) tween(0) else tween(500, easing = FastOutSlowInEasing),
    label = "format_bar_anim",
  )
  val totalPct = slices.sumOf { it.sharePct }.coerceAtLeast(0.0)

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(14.dp)
        .clip(RoundedCornerShape(7.dp)),
    ) {
      drawRoundRect(color = trackBg, size = size, cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()))
      if (totalPct > 0.0) {
        var cursorX = 0f
        slices.forEach { slice ->
          val segW = ((slice.sharePct / totalPct).toFloat() * size.width * animProgress).coerceAtLeast(0f)
          if (segW > 0f) {
            drawRect(color = palette[slice.mode] ?: TelefamCrimson, topLeft = Offset(cursorX, 0f), size = Size(segW, size.height))
            cursorX += segW
          }
        }
      }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      slices.forEach { slice ->
        val dotColor = palette[slice.mode] ?: TelefamCrimson
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
          Column {
            Text(text = slice.label, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = textMuted, fontFamily = InterFontFamily)
            Text(
              text = formatDashboardPercent(slice.sharePct),
              style = TextStyle(fontFamily = InterFontFamily, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = textPrimary, fontFeatureSettings = "tnum"),
            )
          }
        }
      }
    }
  }
}

@Composable
fun DashboardSourceRankBars(
  sources: List<DashboardSourceSlice>,
  isDark: Boolean,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  val textPrimary = if (isDark) Color(0xFFF3F4F6) else Color(0xFF1A1C1E)
  val textMuted = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
  val trackBg = if (isDark) Color(0xFF252A36) else Color(0xFFEEEFF4)
  val accent = if (isDark) TelefamCrimsonDarkMode else TelefamCrimson

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    sources.forEachIndexed { idx, src ->
      val targetFraction = (src.sharePct / 100.0).toFloat().coerceIn(0f, 1f)
      val animatedFill by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (reducedMotion) tween(0) else tween(420 + idx * 50, easing = FastOutSlowInEasing),
        label = "source_fill_$idx",
      )
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(text = src.label, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = textPrimary, fontFamily = InterFontFamily)
          Text(
            text = formatDashboardPercent(src.sharePct),
            style = TextStyle(fontFamily = InterFontFamily, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = textMuted, fontFeatureSettings = "tnum"),
          )
        }
        Box(modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)).background(trackBg)) {
          if (animatedFill > 0f) {
            Box(
              modifier = Modifier
                .fillMaxWidth(animatedFill.coerceAtLeast(0.02f))
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (idx == 0) accent else Color(0xFF0D9488).copy(alpha = (0.95f - idx * 0.14f).coerceAtLeast(0.45f))),
            )
          }
        }
      }
    }
  }
}

@Composable
fun DashboardSkeletonLoader(
  isDark: Boolean,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  val baseColor = if (isDark) Color(0xFF1D212B) else Color(0xFFEBEDF2)
  val highColor = if (isDark) Color(0xFF282E3C) else Color(0xFFF6F7FA)
  val cardBg = if (isDark) Color(0xFF171A21) else Color.White
  val cardBorder = if (isDark) Color(0xFF2D323F) else Color(0xFFF0F0F4)

  val shimmerAlpha = if (reducedMotion) {
    0.5f
  } else {
    val transition = rememberInfiniteTransition(label = "dashboard_shimmer")
    val a by transition.animateFloat(
      initialValue = 0.25f,
      targetValue = 0.85f,
      animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "shimmer_alpha",
    )
    a
  }
  val blockBrush = Brush.linearGradient(listOf(baseColor, highColor.copy(alpha = shimmerAlpha), baseColor))

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      repeat(2) {
        Surface(shape = RoundedCornerShape(16.dp), color = cardBg, border = BorderStroke(1.dp, cardBorder), modifier = Modifier.weight(1f)) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.width(72.dp).height(12.dp).clip(RoundedCornerShape(6.dp)).background(blockBrush))
            Box(Modifier.width(96.dp).height(26.dp).clip(RoundedCornerShape(8.dp)).background(blockBrush))
            Box(Modifier.width(48.dp).height(16.dp).clip(RoundedCornerShape(8.dp)).background(blockBrush))
          }
        }
      }
    }
    Surface(shape = RoundedCornerShape(18.dp), color = cardBg, border = BorderStroke(1.dp, cardBorder), modifier = Modifier.fillMaxWidth()) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.width(120.dp).height(16.dp).clip(RoundedCornerShape(6.dp)).background(blockBrush))
        Box(Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp)).background(blockBrush))
      }
    }
    repeat(3) {
      Surface(shape = RoundedCornerShape(14.dp), color = cardBg, border = BorderStroke(1.dp, cardBorder), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Box(Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)).background(blockBrush))
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.fillMaxWidth(0.7f).height(14.dp).clip(RoundedCornerShape(6.dp)).background(blockBrush))
            Box(Modifier.fillMaxWidth(0.45f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(blockBrush))
          }
        }
      }
    }
  }
}
