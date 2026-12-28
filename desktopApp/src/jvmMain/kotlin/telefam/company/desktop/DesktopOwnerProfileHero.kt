package telefam.company.desktop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import telefam.company.shared.SharedOwnerProfileTab
import telefam.company.shared.SharedProfileBackgroundItem
import telefam.company.shared.TelefamContactsRules
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class DesktopDustParticle(
  val startX: Float,
  val startY: Float,
  val driftX: Float,
  val driftY: Float,
  val sizeDp: Float,
  val startDelay: Float,
  val spinPhase: Float,
  val color: Color,
)

@Composable
internal fun DesktopScenicSunriseOceanCanvas(
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  val sunProgress: Float
  val wavePhase: Float
  if (reducedMotion) {
    sunProgress = 0.62f
    wavePhase = 0.0f
  } else {
    val transition = rememberInfiniteTransition()
    val animatedSun by transition.animateFloat(
      initialValue = 0.14f,
      targetValue = 0.86f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 22_000, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
      ),
    )
    val animatedWave by transition.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 7_500, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
    )
    sunProgress = animatedSun
    wavePhase = animatedWave
  }

  Canvas(modifier = modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val horizonY = h * 0.64f

    val skyTop = lerp(Color(0xFF1F1642), Color(0xFF3E3576), sunProgress)
    val skyMid = lerp(Color(0xFF8C2F66), Color(0xFFD95B43), sunProgress)
    val skyLow = lerp(Color(0xFFFF8F3F), Color(0xFFFFD86F), sunProgress)
    drawRect(
      brush = Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to skyTop,
          0.42f to skyMid,
          0.74f to skyLow,
          1.0f to Color(0xFFFFEC9E),
        ),
        startY = 0f,
        endY = horizonY + h * 0.08f,
      ),
      size = size,
    )

    val cloudDrift = sin(wavePhase * 0.25f) * w * 0.03f
    drawOval(
      color = Color(0xFFFFB580).copy(alpha = 0.24f),
      topLeft = Offset(w * 0.08f + cloudDrift, h * 0.22f),
      size = Size(w * 0.36f, h * 0.12f),
    )
    drawOval(
      color = Color(0xFFF37D91).copy(alpha = 0.22f),
      topLeft = Offset(w * 0.52f - cloudDrift, h * 0.18f),
      size = Size(w * 0.38f, h * 0.13f),
    )

    val sunCenter = Offset(w * 0.36f, horizonY + h * 0.07f - sunProgress * h * 0.23f)
    val sunRadius = w * 0.068f
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          Color(0xFFFFF7C2).copy(alpha = 0.90f),
          Color(0xFFFFAE33).copy(alpha = 0.42f),
          Color.Transparent,
        ),
        center = sunCenter,
        radius = sunRadius * 4.4f,
      ),
      radius = sunRadius * 4.4f,
      center = sunCenter,
    )

    for (i in 0 until 12) {
      val angle = (i.toFloat() / 12f) * (2.0 * PI).toFloat() + wavePhase * 0.06f
      drawLine(
        color = Color(0xFFFFE58A).copy(alpha = 0.16f + 0.12f * sunProgress),
        start = sunCenter,
        end = Offset(
          sunCenter.x + cos(angle) * sunRadius * 4.2f,
          sunCenter.y + sin(angle) * sunRadius * 4.2f,
        ),
        strokeWidth = 3f,
      )
    }
    drawCircle(color = Color(0xFFFFFBE0), radius = sunRadius, center = sunCenter)

    val farMountain = Path().apply {
      moveTo(0f, horizonY)
      lineTo(w * 0.12f, horizonY - h * 0.10f)
      lineTo(w * 0.28f, horizonY - h * 0.03f)
      lineTo(w * 0.50f, horizonY - h * 0.14f)
      lineTo(w * 0.72f, horizonY - h * 0.29f)
      lineTo(w * 0.86f, horizonY - h * 0.22f)
      lineTo(w, horizonY - h * 0.15f)
      lineTo(w, horizonY + 4f)
      lineTo(0f, horizonY + 4f)
      close()
    }
    drawPath(
      path = farMountain,
      brush = Brush.verticalGradient(
        colors = listOf(Color(0xFF4A3D85), Color(0xFF28204F)),
        startY = horizonY - h * 0.30f,
        endY = horizonY,
      ),
    )

    val snowRidge = Path().apply {
      moveTo(w * 0.72f, horizonY - h * 0.29f)
      lineTo(w * 0.62f, horizonY - h * 0.19f)
      lineTo(w * 0.69f, horizonY - h * 0.17f)
      lineTo(w * 0.76f, horizonY - h * 0.23f)
      close()
    }
    drawPath(snowRidge, color = Color(0xFFFFA57A).copy(alpha = 0.28f + 0.16f * sunProgress))

    val nearMountain = Path().apply {
      moveTo(0f, horizonY + 2f)
      lineTo(w * 0.10f, horizonY - h * 0.08f)
      lineTo(w * 0.24f, horizonY - h * 0.01f)
      lineTo(w * 0.54f, horizonY - h * 0.05f)
      lineTo(w * 0.66f, horizonY - h * 0.15f)
      lineTo(w * 0.83f, horizonY - h * 0.12f)
      lineTo(w, horizonY - h * 0.08f)
      lineTo(w, horizonY + 4f)
      close()
    }
    drawPath(nearMountain, color = Color(0xFF1E2240))

    drawRect(
      brush = Brush.verticalGradient(
        colors = listOf(
          lerp(Color(0xFF512D6D), Color(0xFFB34C6C), sunProgress * 0.85f),
          Color(0xFF282655),
          Color(0xFF10152B),
        ),
        startY = horizonY,
        endY = h,
      ),
      topLeft = Offset(0f, horizonY),
      size = Size(w, h - horizonY),
    )

    for (i in 0 until 12) {
      val t = i.toFloat() / 12f
      val y = horizonY + t * (h - horizonY) * 0.92f + 4f
      val rippleShift = sin(wavePhase + i * 0.9f) * (8f + t * 14f)
      val bandW = w * (0.14f + t * 0.26f)
      val alpha = (0.62f - t * 0.42f) * (0.6f + 0.4f * sunProgress)
      drawLine(
        color = lerp(Color(0xFFFFD873), Color(0xFFFF7F50), t).copy(alpha = alpha),
        start = Offset(sunCenter.x - bandW * 0.5f + rippleShift, y),
        end = Offset(sunCenter.x + bandW * 0.5f + rippleShift, y),
        strokeWidth = 2.6f + t * 3.5f,
      )
    }

    for (row in 0 until 4) {
      val wy = horizonY + (h - horizonY) * (0.18f + row * 0.20f)
      val wavePath = Path().apply {
        moveTo(0f, wy)
        val steps = 14
        for (s in 1..steps) {
          val x = (s.toFloat() / steps) * w
          val dy = sin(wavePhase + s * 0.85f + row * 1.4f) * (2.5f + row * 1.2f)
          lineTo(x, wy + dy)
        }
      }
      drawPath(
        path = wavePath,
        color = Color.White.copy(alpha = 0.08f + row * 0.015f),
        style = Stroke(width = 1.6f),
      )
    }

    val treeColor = Color(0xFF0C1712)
    val trees = listOf(
      0.02f to 0.36f, 0.07f to 0.44f, 0.13f to 0.30f, 0.19f to 0.22f,
      0.97f to 0.40f, 0.91f to 0.34f, 0.85f to 0.26f, 0.78f to 0.18f,
    )
    trees.forEach { (cxFrac, heightFrac) ->
      val cx = w * cxFrac
      val baseY = h * 0.86f
      val treeH = h * heightFrac
      for (tier in 0 until 3) {
        val tierTop = baseY - treeH * (0.52f + tier * 0.24f)
        val tierBottom = baseY - treeH * (tier * 0.22f)
        val halfW = w * (0.046f - tier * 0.010f)
        val pine = Path().apply {
          moveTo(cx, tierTop)
          lineTo(cx - halfW, tierBottom)
          lineTo(cx + halfW, tierBottom)
          close()
        }
        drawPath(pine, color = treeColor)
      }
    }
  }
}

@Composable
internal fun DesktopDustBackground(
  apiClient: DesktopApiClient,
  backgrounds: List<SharedProfileBackgroundItem>,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  var currentIndex by remember(backgrounds.size) { mutableIntStateOf(0) }
  var outgoingItem by remember { mutableStateOf<SharedProfileBackgroundItem?>(null) }
  val dustProgress = remember { Animatable(1f) }

  val particles = remember {
    val palette = listOf(
      Color(0xFFFFD699), Color(0xFFF3B391), Color(0xFFE58F65),
      Color(0xFFD9C6B0), Color(0xFFF8E8D4), Color(0xFF9FB4C7),
    )
    List(180) { idx ->
      val seedA = ((idx * 73 + 19) % 1000) / 1000f
      val seedB = ((idx * 137 + 41) % 1000) / 1000f
      val seedC = ((idx * 199 + 7) % 1000) / 1000f
      DesktopDustParticle(
        startX = seedA,
        startY = seedB,
        driftX = (seedC - 0.35f) * 0.36f,
        driftY = -0.14f - seedB * 0.28f,
        sizeDp = 2.0f + seedC * 4.4f,
        startDelay = seedA * 0.34f,
        spinPhase = seedC * 6.28f,
        color = palette[idx % palette.size],
      )
    }
  }

  LaunchedEffect(backgrounds, reducedMotion) {
    if (backgrounds.size <= 1) return@LaunchedEffect
    while (true) {
      delay(5_000L)
      outgoingItem = backgrounds.getOrNull(currentIndex)
      currentIndex = (currentIndex + 1) % backgrounds.size
      dustProgress.snapTo(0f)
      dustProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(
          durationMillis = if (reducedMotion) 450 else 1_200,
          easing = FastOutSlowInEasing,
        ),
      )
      outgoingItem = null
    }
  }

  val active = backgrounds.getOrNull(currentIndex) ?: backgrounds.first()
  val p = dustProgress.value

  Box(modifier = modifier.fillMaxSize()) {
    DesktopRemoteCachedImage(
      apiClient = apiClient,
      pathOrUrl = active.url,
      contentScale = ContentScale.Crop,
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
          alpha = if (outgoingItem != null) (0.35f + p * 0.65f).coerceIn(0f, 1f) else 1f
          if (!reducedMotion && outgoingItem != null) {
            val sc = 1.04f - p * 0.04f
            scaleX = sc
            scaleY = sc
          }
        },
    ) {
      DesktopScenicSunriseOceanCanvas(reducedMotion = reducedMotion)
    }

    val out = outgoingItem
    if (out != null && p < 0.99f) {
      DesktopRemoteCachedImage(
        apiClient = apiClient,
        pathOrUrl = out.url,
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            alpha = (1f - p * 1.45f).coerceIn(0f, 1f)
            if (!reducedMotion) translationX = p * 22f
          },
      ) {}

      if (!reducedMotion) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val h = size.height
          particles.forEach { spec ->
            val local = ((p - spec.startDelay) / (1f - spec.startDelay)).coerceIn(0f, 1f)
            if (local <= 0f || local >= 1f) return@forEach
            val ease = local * (2f - local)
            val px = (spec.startX + spec.driftX * ease) * w + sin(ease * 5f + spec.spinPhase) * 10f
            val py = (spec.startY + spec.driftY * ease) * h
            val r = spec.sizeDp.dp.toPx() * (1f - ease * 0.72f)
            val alpha = (1f - ease) * (if (local < 0.15f) local / 0.15f else 1f) * 0.88f
            drawCircle(
              color = spec.color.copy(alpha = alpha),
              radius = r.coerceAtLeast(1f),
              center = Offset(px, py),
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun DesktopOwnerProfileRedesignedHeader(
  apiClient: DesktopApiClient,
  profile: DesktopUserProfile,
  heroBackgrounds: List<SharedProfileBackgroundItem>,
  activeTab: SharedOwnerProfileTab,
  isDark: Boolean,
  reducedMotion: Boolean,
  onOpenEditProfile: () -> Unit,
  onOpenBackgrounds: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenMenu: () -> Unit = {},
  onShareProfile: () -> Unit,
  onOpenConnections: (isFollowers: Boolean) -> Unit,
  onSelectTab: (SharedOwnerProfileTab) -> Unit,
) {
  val pageBg = if (isDark) Color(0xFF0A0B0E) else Color.White
  val primaryText = if (isDark) Color.White else Color(0xFF111318)
  val secondaryText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
  val pillSurface = if (isDark) Color(0xFF171A21) else Color.White
  val pillBorder = if (isDark) Color(0xFF2B303A) else Color(0xFFE5E7EB)
  val heroHeight = 236.dp

  Column(modifier = Modifier.fillMaxWidth().background(pageBg)) {
    Box(modifier = Modifier.fillMaxWidth().height(heroHeight + 48.dp)) {
      Box(modifier = Modifier.fillMaxWidth().height(heroHeight).align(Alignment.TopCenter)) {
        if (heroBackgrounds.isEmpty()) {
          DesktopScenicSunriseOceanCanvas(reducedMotion = reducedMotion)
        } else {
          DesktopDustBackground(
            apiClient = apiClient,
            backgrounds = heroBackgrounds,
            reducedMotion = reducedMotion,
          )
        }

        // Flowing crimson top wave ribbon
        Canvas(modifier = Modifier.fillMaxWidth().height(64.dp).align(Alignment.TopCenter)) {
          val w = size.width
          val h = size.height
          val back = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.56f)
            cubicTo(w * 0.78f, h * 0.92f, w * 0.62f, h * 0.25f, w * 0.42f, h * 0.62f)
            cubicTo(w * 0.24f, h * 0.96f, w * 0.12f, h * 0.44f, 0f, h * 0.74f)
            close()
          }
          drawPath(back, color = DesktopCrimson.copy(alpha = 0.85f))

          val front = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.40f)
            cubicTo(w * 0.80f, h * 0.82f, w * 0.56f, h * 0.14f, w * 0.34f, h * 0.50f)
            cubicTo(w * 0.16f, h * 0.78f, w * 0.06f, h * 0.46f, 0f, h * 0.58f)
            close()
          }
          drawPath(front, color = DesktopCrimson)
        }

        // Curved bottom scoop into page surface
        Canvas(modifier = Modifier.fillMaxWidth().height(64.dp).align(Alignment.BottomCenter)) {
          val w = size.width
          val h = size.height
          val scoop = Path().apply {
            moveTo(0f, h * 0.42f)
            cubicTo(w * 0.26f, h * 0.04f, w * 0.54f, h * 0.98f, w, h * 0.44f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
          }
          drawPath(scoop, color = pageBg)
        }

        // Top-right 3-dash menu button
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 10.dp, end = 12.dp)
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onOpenMenu),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center,
          ) {
            Canvas(modifier = Modifier.size(18.dp)) {
              val stroke = 2.4.dp.toPx()
              listOf(0.24f, 0.50f, 0.76f).forEach { frac ->
                val y = size.height * frac
                drawLine(Color.White, Offset(size.width * 0.10f, y), Offset(size.width * 0.90f, y), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
              }
            }
          }
        }

        // Bottom-right "Change Background" dark translucent pill
        Surface(
          onClick = onOpenBackgrounds,
          shape = RoundedCornerShape(22.dp),
          color = Color.Black.copy(alpha = 0.60f),
          modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 36.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
          ) {
            DesktopSvgIcon(DesktopIconKind.CAMERA, Color.White, 17.dp)
            Text(
              text = "Change\nBackground",
              color = Color.White,
              fontSize = 10.5.sp,
              lineHeight = 12.5.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      // Overlapping circular avatar + camera button
      Box(
        modifier = Modifier.align(Alignment.BottomStart).padding(start = 16.dp).size(112.dp),
      ) {
        Box(
          modifier = Modifier
            .size(106.dp)
            .clip(CircleShape)
            .background(pageBg)
            .padding(4.dp)
            .clip(CircleShape)
            .background(if (isDark) Color(0xFF232732) else Color(0xFFEFF1F5))
            .clickable(onClick = onOpenEditProfile),
          contentAlignment = Alignment.Center,
        ) {
          DesktopRemoteCachedImage(
            apiClient = apiClient,
            pathOrUrl = profile.avatarUrl,
            modifier = Modifier.fillMaxSize().clip(CircleShape),
          ) {
            Text(
              text = TelefamContactsRules.initialsFor(profile.fullName, profile.username),
              color = primaryText,
              fontSize = 32.sp,
              fontWeight = FontWeight.ExtraBold,
            )
          }
        }

        Surface(
          onClick = onOpenEditProfile,
          shape = CircleShape,
          color = pillSurface,
          shadowElevation = 3.dp,
          border = BorderStroke(1.dp, pillBorder),
          modifier = Modifier.align(Alignment.BottomEnd).offset(x = (-2).dp, y = (-4).dp).size(36.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            DesktopSvgIcon(DesktopIconKind.CAMERA, primaryText, 17.dp)
          }
        }
      }

      // Edit Profile & Settings outlined pill buttons
      Row(
        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          onClick = onOpenEditProfile,
          shape = RoundedCornerShape(50),
          color = pillSurface,
          border = BorderStroke(1.dp, pillBorder),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            DesktopSvgIcon(DesktopIconKind.EDIT_PENCIL, primaryText, 14.dp)
            Text("Edit Profile", color = primaryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          }
        }

        Surface(
          onClick = onOpenSettings,
          shape = RoundedCornerShape(50),
          color = pillSurface,
          border = BorderStroke(1.dp, pillBorder),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            DesktopSvgIcon(DesktopIconKind.GEAR, primaryText, 14.dp)
            Text("Settings", color = primaryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }

    // Identity block: NO verification badge
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = profile.fullName.ifBlank { "@${profile.username.ifBlank { profile.userId }}" },
        color = primaryText,
        fontSize = 22.sp,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "@${profile.username.ifBlank { profile.userId }}",
        color = secondaryText,
        fontSize = 14.5.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (profile.bio.isNotBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("\u201C", color = primaryText, fontSize = 20.sp, fontWeight = FontWeight.Black, lineHeight = 20.sp)
          Text(
            text = profile.bio,
            color = primaryText.copy(alpha = 0.90f),
            fontSize = 14.sp,
            lineHeight = 19.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Stats & Share Profile row
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.weight(0.75f).clip(RoundedCornerShape(10.dp)).clickable { onOpenConnections(true) }.padding(vertical = 4.dp),
      ) {
        Text(formatDesktopProfileCount(profile.followersCount), color = primaryText, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Text("Followers", color = secondaryText, fontSize = 12.5.sp)
      }
      Box(modifier = Modifier.width(1.dp).height(32.dp).background(pillBorder))
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.weight(0.75f).clip(RoundedCornerShape(10.dp)).clickable { onOpenConnections(false) }.padding(vertical = 4.dp),
      ) {
        Text(formatDesktopProfileCount(profile.followingCount), color = primaryText, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Text("Following", color = secondaryText, fontSize = 12.5.sp)
      }
      Spacer(modifier = Modifier.width(10.dp))
      Surface(
        onClick = onShareProfile,
        shape = RoundedCornerShape(50),
        color = DesktopCrimson,
        modifier = Modifier.weight(1.25f).height(46.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          DesktopSvgIcon(DesktopIconKind.SHARE_NODES, Color.White, 17.dp)
          Spacer(modifier = Modifier.width(7.dp))
          Text("Share Profile", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Tab pills: Posts | Reposts | Locked | Saved
    val tabs = listOf(
      SharedOwnerProfileTab.POSTS to DesktopIconKind.GRID_2X2,
      SharedOwnerProfileTab.REPOSTS to DesktopIconKind.REPOST,
      SharedOwnerProfileTab.LOCKED to DesktopIconKind.LOCK,
      SharedOwnerProfileTab.SAVED to DesktopIconKind.BOOKMARK,
    )
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      tabs.forEach { (tab, icon) ->
        val selected = tab == activeTab
        val bg by animateColorAsState(if (selected) DesktopCrimson else pillSurface, tween(180))
        val fg by animateColorAsState(if (selected) Color.White else primaryText, tween(180))
        Surface(
          onClick = { onSelectTab(tab) },
          shape = RoundedCornerShape(50),
          color = bg,
          border = if (selected) null else BorderStroke(1.dp, pillBorder),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            DesktopSvgIcon(icon, fg, 15.dp)
            Text(tab.label, color = fg, fontSize = 13.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold)
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
  }
}

@Composable
internal fun DesktopVisitorProfileRedesignedHeader(
  apiClient: DesktopApiClient,
  profile: DesktopUserProfile,
  heroBackgrounds: List<SharedProfileBackgroundItem>,
  activeTab: SharedOwnerProfileTab,
  isDark: Boolean,
  reducedMotion: Boolean,
  onBack: () -> Unit,
  onOpenMore: () -> Unit,
  onToggleFollow: () -> Unit,
  onMessageClick: () -> Unit,
  onSubscribeClick: () -> Unit,
  onOpenConnections: (isFollowers: Boolean) -> Unit,
  onSelectTab: (SharedOwnerProfileTab) -> Unit,
) {
  val pageBg = if (isDark) Color(0xFF0A0B0E) else Color.White
  val primaryText = if (isDark) Color.White else Color(0xFF111318)
  val secondaryText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
  val pillSurface = if (isDark) Color(0xFF171A21) else Color.White
  val pillBorder = if (isDark) Color(0xFF2B303A) else Color(0xFFE5E7EB)
  val accentCrimson = DesktopCrimson
  val heroHeight = 232.dp

  Column(modifier = Modifier.fillMaxWidth().background(pageBg)) {
    Box(modifier = Modifier.fillMaxWidth().height(heroHeight + 56.dp)) {
      Box(modifier = Modifier.fillMaxWidth().height(heroHeight).align(Alignment.TopCenter)) {
        if (heroBackgrounds.isEmpty()) {
          DesktopScenicSunriseOceanCanvas(reducedMotion = reducedMotion)
        } else {
          DesktopDustBackground(
            apiClient = apiClient,
            backgrounds = heroBackgrounds,
            reducedMotion = reducedMotion,
          )
        }

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .align(Alignment.TopCenter)
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent))),
        )

        Canvas(modifier = Modifier.fillMaxWidth().height(64.dp).align(Alignment.BottomCenter)) {
          val w = size.width
          val h = size.height
          val scoop = Path().apply {
            moveTo(0f, h * 0.44f)
            cubicTo(w * 0.28f, h * 0.06f, w * 0.56f, h * 0.94f, w, h * 0.46f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
          }
          drawPath(scoop, color = pageBg)
        }

        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.56f))
              .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
          ) {
            DesktopSvgIcon(DesktopIconKind.BACK_ARROW, Color.White, 19.dp)
          }
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.56f))
              .clickable(onClick = onOpenMore),
            contentAlignment = Alignment.Center,
          ) {
            DesktopSvgIcon(DesktopIconKind.MORE_DOTS, Color.White, 19.dp)
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().align(Alignment.BottomStart).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.Bottom,
      ) {
        Surface(shape = CircleShape, color = pageBg, shadowElevation = 4.dp, modifier = Modifier.size(112.dp)) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(4.dp)
              .clip(CircleShape)
              .background(if (isDark) Color(0xFF232732) else Color(0xFFEFF1F5)),
            contentAlignment = Alignment.Center,
          ) {
            DesktopRemoteCachedImage(
              apiClient = apiClient,
              pathOrUrl = profile.avatarUrl,
              modifier = Modifier.fillMaxSize().clip(CircleShape),
            ) {
              Text(
                text = TelefamContactsRules.initialsFor(profile.fullName, profile.username),
                color = primaryText,
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
              )
            }
          }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f).padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = profile.fullName.ifBlank { "@${profile.username.ifBlank { profile.userId }}" },
            color = primaryText,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "@${profile.username.ifBlank { profile.userId }}",
            color = secondaryText,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    if (profile.bio.isNotBlank()) {
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = profile.bio,
        color = primaryText.copy(alpha = 0.92f),
        fontSize = 14.sp,
        lineHeight = 19.sp,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
      )
    }

    Spacer(modifier = Modifier.height(14.dp))

    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { onOpenConnections(true) }.padding(vertical = 4.dp),
      ) {
        Text(formatDesktopProfileCount(profile.followersCount), color = primaryText, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Text("Followers", color = secondaryText, fontSize = 12.5.sp)
      }
      Box(modifier = Modifier.width(1.dp).height(30.dp).background(pillBorder))
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { onOpenConnections(false) }.padding(vertical = 4.dp),
      ) {
        Text(formatDesktopProfileCount(profile.followingCount), color = primaryText, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Text("Following", color = secondaryText, fontSize = 12.5.sp)
      }
      Box(modifier = Modifier.width(1.dp).height(30.dp).background(pillBorder))
      Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).padding(vertical = 4.dp)) {
        Text(formatDesktopProfileCount(profile.likesCount), color = primaryText, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        Text("Likes", color = secondaryText, fontSize = 12.5.sp)
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    val rel = profile.relationship
    val isFilledFollow = rel == telefam.company.shared.ContactRelationshipState.FOLLOW ||
      rel == telefam.company.shared.ContactRelationshipState.FOLLOW_BACK
    val followLabel = when (rel) {
      telefam.company.shared.ContactRelationshipState.FOLLOW -> "Follow"
      telefam.company.shared.ContactRelationshipState.FOLLOWING -> "Following"
      telefam.company.shared.ContactRelationshipState.FOLLOW_BACK -> "Follow Back"
      telefam.company.shared.ContactRelationshipState.FRIENDS -> "Friends"
    }
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        onClick = onToggleFollow,
        shape = RoundedCornerShape(50),
        color = if (isFilledFollow) accentCrimson else pillSurface,
        border = if (isFilledFollow) null else BorderStroke(1.dp, pillBorder),
        modifier = Modifier.weight(1f).height(44.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (isFilledFollow) {
            DesktopSvgIcon(DesktopIconKind.PERSON_ADD, Color.White, 15.dp)
            Spacer(modifier = Modifier.width(6.dp))
          }
          Text(
            text = followLabel,
            color = if (isFilledFollow) Color.White else primaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
          )
        }
      }
      Surface(
        onClick = onMessageClick,
        shape = RoundedCornerShape(50),
        color = pillSurface,
        border = BorderStroke(1.dp, pillBorder),
        modifier = Modifier.weight(1f).height(44.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          DesktopSvgIcon(DesktopIconKind.SHARE_ARROW, primaryText, 15.dp)
          Spacer(modifier = Modifier.width(6.dp))
          Text("Message", color = primaryText, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
      }
      Surface(
        onClick = onSubscribeClick,
        shape = RoundedCornerShape(50),
        color = accentCrimson,
        modifier = Modifier.weight(1f).height(44.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          DesktopSvgIcon(DesktopIconKind.CROWN, Color.White, 15.dp)
          Spacer(modifier = Modifier.width(5.dp))
          Text("Subscribe", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    val activeVisitorTab = if (activeTab == SharedOwnerProfileTab.REPOSTS) SharedOwnerProfileTab.REPOSTS else SharedOwnerProfileTab.POSTS
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      listOf(
        SharedOwnerProfileTab.POSTS to DesktopIconKind.GRID_2X2,
        SharedOwnerProfileTab.REPOSTS to DesktopIconKind.REPOST,
      ).forEach { (tab, icon) ->
        val selected = tab == activeVisitorTab
        val bg by animateColorAsState(if (selected) accentCrimson else pillSurface, tween(180))
        val fg by animateColorAsState(if (selected) Color.White else primaryText, tween(180))
        Surface(
          onClick = { onSelectTab(tab) },
          shape = RoundedCornerShape(50),
          color = bg,
          border = if (selected) null else BorderStroke(1.dp, pillBorder),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            DesktopSvgIcon(icon, fg, 15.dp)
            Text(tab.label, color = fg, fontSize = 13.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold)
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
  }
}
