package telefam.company.ui.components

import android.graphics.BitmapFactory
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.telefam.company.app.R
import kotlinx.coroutines.delay
import telefam.company.core.OwnerProfileTab
import telefam.company.core.ProfileBackgroundItem
import telefam.company.core.formatProfileMetricCount
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.viewmodel.UserProfileScreenState
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class DustParticleSpec(
  val startX: Float,
  val startY: Float,
  val driftX: Float,
  val driftY: Float,
  val sizeDp: Float,
  val startDelay: Float,
  val spinPhase: Float,
  val tintFallback: Color,
)

/**
 * Animated scenic default hero banner: ocean waves, layered mountains, pine trees,
 * and a slowly rising glowing sun. Falls back to a crisp serene static frame when reducedMotion is on.
 */
@Composable
fun OwnerScenicSunriseOceanCanvas(
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  val sunProgress: Float
  val wavePhase: Float
  if (reducedMotion) {
    sunProgress = 0.62f
    wavePhase = 0.0f
  } else {
    val transition = rememberInfiniteTransition(label = "owner_sunrise_scene")
    val animatedSun by transition.animateFloat(
      initialValue = 0.14f,
      targetValue = 0.86f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 22_000, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
      ),
      label = "sun_rise_progress",
    )
    val animatedWave by transition.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 7_500, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
      ),
      label = "ocean_wave_phase",
    )
    sunProgress = animatedSun
    wavePhase = animatedWave
  }

  Canvas(modifier = modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val horizonY = h * 0.64f

    // 1. Dynamic sky gradient warming as the sun slowly rises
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

    // Soft clouds glowing in the sunrise
    val cloudDrift = sin(wavePhase * 0.25f) * w * 0.03f
    drawOval(
      color = Color(0xFFFFB580).copy(alpha = 0.24f),
      topLeft = Offset(w * 0.08f + cloudDrift, h * 0.22f),
      size = androidx.compose.ui.geometry.Size(w * 0.36f, h * 0.12f),
    )
    drawOval(
      color = Color(0xFFF37D91).copy(alpha = 0.22f),
      topLeft = Offset(w * 0.52f - cloudDrift, h * 0.18f),
      size = androidx.compose.ui.geometry.Size(w * 0.38f, h * 0.13f),
    )

    // 2. Slowly rising sun with atmospheric glow & subtle rays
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

    // Subtle rotating sunrise rays
    val rayCount = 12
    for (i in 0 until rayCount) {
      val angle = (i.toFloat() / rayCount) * (2.0 * PI).toFloat() + wavePhase * 0.06f
      val endX = sunCenter.x + cos(angle) * sunRadius * 4.2f
      val endY = sunCenter.y + sin(angle) * sunRadius * 4.2f
      drawLine(
        color = Color(0xFFFFE58A).copy(alpha = 0.16f + 0.12f * sunProgress),
        start = sunCenter,
        end = Offset(endX, endY),
        strokeWidth = 3f,
      )
    }
    drawCircle(color = Color(0xFFFFFBE0), radius = sunRadius, center = sunCenter)

    // 3. Distant purple mountain ridge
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

    // Snow highlight tint along right distant peak facing the sun
    val snowRidge = Path().apply {
      moveTo(w * 0.72f, horizonY - h * 0.29f)
      lineTo(w * 0.62f, horizonY - h * 0.19f)
      lineTo(w * 0.69f, horizonY - h * 0.17f)
      lineTo(w * 0.76f, horizonY - h * 0.23f)
      close()
    }
    drawPath(snowRidge, color = Color(0xFFFFA57A).copy(alpha = 0.28f + 0.16f * sunProgress))

    // Closer mountain range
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

    // 4. Ocean water with gentle animated ripples and sun reflection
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
      size = androidx.compose.ui.geometry.Size(w, h - horizonY),
    )

    // Shimmering vertical golden sun reflection bands
    val bandCount = 12
    for (i in 0 until bandCount) {
      val t = i.toFloat() / bandCount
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

    // Subtle animated ocean wave crests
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
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6f),
      )
    }

    // 5. Left and right pine tree silhouettes framing the ocean & mountains
    val treeColor = Color(0xFF0C1712)
    val leftTrees = listOf(0.02f to 0.36f, 0.07f to 0.44f, 0.13f to 0.30f, 0.19f to 0.22f)
    val rightTrees = listOf(0.97f to 0.40f, 0.91f to 0.34f, 0.85f to 0.26f, 0.78f to 0.18f)
    (leftTrees + rightTrees).forEach { (cxFrac, heightFrac) ->
      val cx = w * cxFrac
      val baseY = h * 0.86f
      val treeH = h * heightFrac
      for (tier in 0 until 3) {
        val tierTop = baseY - treeH * (0.52f + tier * 0.24f)
        val tierBottom = baseY - treeH * (tier * 0.22f)
        val halfW = w * (0.046f - tier * 0.010f)
        val pinePath = Path().apply {
          moveTo(cx, tierTop)
          lineTo(cx - halfW, tierBottom)
          lineTo(cx + halfW, tierBottom)
          close()
        }
        drawPath(pinePath, color = treeColor)
      }
    }
  }
}

/**
 * Cycles uploaded background photos every 5s. On photo change, the outgoing canvas
 * disintegrates into drifting dust particles while the incoming photo emerges cleanly underneath.
 */
@Composable
fun OwnerDustDisintegrationBackground(
  backgrounds: List<ProfileBackgroundItem>,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
) {
  var currentIndex by remember(backgrounds.size) { mutableIntStateOf(0) }
  var outgoingItem by remember { mutableStateOf<ProfileBackgroundItem?>(null) }
  var particleColors by remember { mutableStateOf<List<Color>>(emptyList()) }
  val dustProgress = remember { Animatable(1f) }

  val dustSpecs = remember {
    val fallbackPalette = listOf(
      Color(0xFFFFD699), Color(0xFFF3B391), Color(0xFFE58F65),
      Color(0xFFD9C6B0), Color(0xFFF8E8D4), Color(0xFF9FB4C7),
    )
    List(220) { idx ->
      val seedA = ((idx * 73 + 19) % 1000) / 1000f
      val seedB = ((idx * 137 + 41) % 1000) / 1000f
      val seedC = ((idx * 199 + 7) % 1000) / 1000f
      DustParticleSpec(
        startX = seedA,
        startY = seedB,
        driftX = (seedC - 0.35f) * 0.36f,
        driftY = -0.14f - seedB * 0.28f,
        sizeDp = 2.0f + seedC * 4.4f,
        startDelay = seedA * 0.34f,
        spinPhase = seedC * 6.28f,
        tintFallback = fallbackPalette[idx % fallbackPalette.size],
      )
    }
  }

  LaunchedEffect(backgrounds, reducedMotion) {
    if (backgrounds.size <= 1) return@LaunchedEffect
    while (true) {
      delay(5_000L)
      val prev = backgrounds.getOrNull(currentIndex)
      val nextIdx = (currentIndex + 1) % backgrounds.size
      outgoingItem = prev
      particleColors = sampleDustColors(prev)
      currentIndex = nextIdx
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
    // Incoming photo emerging cleanly beneath
    ProfileHeroPhotoLayer(
      item = active,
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
    )

    // Outgoing photo breaking apart & disintegrating into dust particles
    val out = outgoingItem
    if (out != null && p < 0.99f) {
      ProfileHeroPhotoLayer(
        item = out,
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            alpha = ((1f - p * 1.45f)).coerceIn(0f, 1f)
            if (!reducedMotion) {
              translationX = p * 22f
            }
          },
      )

      if (!reducedMotion) {
        Canvas(
          modifier = Modifier
            .fillMaxSize()
            .testTag("owner_profile_dust_canvas"),
        ) {
          val w = size.width
          val h = size.height
          val palette = particleColors
          dustSpecs.forEachIndexed { idx, spec ->
            val local = ((p - spec.startDelay) / (1f - spec.startDelay)).coerceIn(0f, 1f)
            if (local <= 0f || local >= 1f) return@forEachIndexed
            val ease = local * (2f - local)
            val px = (spec.startX + spec.driftX * ease) * w + sin(ease * 5f + spec.spinPhase) * 10f
            val py = (spec.startY + spec.driftY * ease) * h
            val r = (spec.sizeDp.dp.toPx()) * (1f - ease * 0.72f)
            val alpha = (1f - ease) * (if (local < 0.15f) local / 0.15f else 1f) * 0.88f
            val color = if (palette.isNotEmpty()) palette[idx % palette.size] else spec.tintFallback
            drawCircle(
              color = color.copy(alpha = alpha),
              radius = r.coerceAtLeast(1f),
              center = Offset(px, py),
            )
          }
        }
      }
    }
  }
}

private fun sampleDustColors(item: ProfileBackgroundItem?): List<Color> {
  val path = item?.url?.takeIf { !it.startsWith("http") && !it.startsWith("/") }
    ?: item?.url?.takeIf { File(it).exists() }
  if (path != null) {
    val opts = BitmapFactory.Options().apply { inSampleSize = 16 }
    val bmp = runCatching { BitmapFactory.decodeFile(path, opts) }.getOrNull()
    if (bmp != null) {
      val sampled = mutableListOf<Color>()
      val stepX = (bmp.width / 6).coerceAtLeast(1)
      val stepY = (bmp.height / 4).coerceAtLeast(1)
      var y = 0
      while (y < bmp.height) {
        var x = 0
        while (x < bmp.width) {
          sampled += Color(bmp.getPixel(x, y))
          x += stepX
        }
        y += stepY
      }
      bmp.recycle()
      if (sampled.isNotEmpty()) return sampled
    }
  }
  return listOf(
    Color(0xFFFFD180), Color(0xFFFFAB91), Color(0xFFCE93D8),
    Color(0xFFF5E6D3), Color(0xFFB3C5D7), Color(0xFFE8A87C),
  )
}

@Composable
private fun ProfileHeroPhotoLayer(
  item: ProfileBackgroundItem,
  modifier: Modifier = Modifier,
) {
  val localFile = remember(item.url) {
    if (item.url.isNotBlank() && !item.url.startsWith("http")) {
      File(item.url).takeIf { it.exists() }
    } else null
  }
  if (localFile != null) {
    val bmp = remember(localFile.absolutePath) {
      runCatching { BitmapFactory.decodeFile(localFile.absolutePath)?.asImageBitmap() }.getOrNull()
    }
    if (bmp != null) {
      Image(
        bitmap = bmp,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
      )
      return
    }
  }
  AsyncImage(
    model = item.url,
    contentDescription = null,
    contentScale = ContentScale.Crop,
    modifier = modifier,
  )
}

/**
 * Full redesigned Owner Profile header matching the uploaded reference screenshot:
 * top crimson wave ribbon, scenic animated ocean/mountain/sunrise hero (or dust-disintegration
 * photo switcher), curved bottom scoop, overlapping avatar + camera badge, Edit Profile & Settings
 * pills, bold name (no verification badge), @handle, quoted bio, Followers | Following + Share pill,
 * and rounded tab pills (Posts, Reposts, Locked, Saved).
 */
@Composable
fun OwnerProfileRedesignedHeader(
  profile: UserProfileScreenState,
  reducedMotion: Boolean,
  onOpenEditProfile: () -> Unit,
  onOpenBackgrounds: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenMenu: () -> Unit = {},
  onShareProfile: () -> Unit,
  onOpenConnections: (isFollowers: Boolean) -> Unit,
  onSelectOwnerTab: (OwnerProfileTab) -> Unit,
) {
  val isDark = LocalTelefamDarkTheme.current
  val pageBg = if (isDark) Color(0xFF0A0B0E) else Color.White
  val primaryText = if (isDark) Color.White else Color(0xFF111318)
  val secondaryText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
  val pillSurface = if (isDark) Color(0xFF171A21) else Color.White
  val pillBorder = if (isDark) Color(0xFF2B303A) else Color(0xFFE5E7EB)
  val heroHeight = 236.dp

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(pageBg),
  ) {
    // 1. Hero banner with crimson top wave ribbon, scenic/photo canvas, curved bottom scoop, and avatar overlap
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(heroHeight + 48.dp),
    ) {
      // Hero canvas background
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(heroHeight)
          .align(Alignment.TopCenter),
      ) {
        if (profile.backgrounds.isEmpty()) {
          OwnerScenicSunriseOceanCanvas(
            reducedMotion = reducedMotion,
            modifier = Modifier
              .fillMaxSize()
              .testTag("owner_profile_sunrise_canvas"),
          )
        } else {
          OwnerDustDisintegrationBackground(
            backgrounds = profile.backgrounds,
            reducedMotion = reducedMotion,
            modifier = Modifier
              .fillMaxSize()
              .testTag("owner_profile_photo_canvas"),
          )
        }

        // Flowing crimson top wave ribbon matching reference screenshot
        Canvas(
          modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .align(Alignment.TopCenter),
        ) {
          val w = size.width
          val h = size.height
          val backWave = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.56f)
            cubicTo(w * 0.78f, h * 0.92f, w * 0.62f, h * 0.25f, w * 0.42f, h * 0.62f)
            cubicTo(w * 0.24f, h * 0.96f, w * 0.12f, h * 0.44f, 0f, h * 0.74f)
            close()
          }
          drawPath(backWave, color = TelefamCrimson.copy(alpha = 0.85f))

          val frontWave = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.40f)
            cubicTo(w * 0.80f, h * 0.82f, w * 0.56f, h * 0.14f, w * 0.34f, h * 0.50f)
            cubicTo(w * 0.16f, h * 0.78f, w * 0.06f, h * 0.46f, 0f, h * 0.58f)
            close()
          }
          drawPath(frontWave, color = TelefamCrimson)
        }

        // Curved bottom scoop transitioning seamlessly into the page surface
        Canvas(
          modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .align(Alignment.BottomCenter),
        ) {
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

        // Translucent circular 3-dash menu button at top-right of Owner Profile hero banner
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .statusBarsPadding()
            .padding(top = 8.dp, end = 12.dp)
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(onClick = onOpenMenu)
            .testTag("owner_profile_menu_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Menu,
            contentDescription = stringResource(R.string.cd_profile_menu),
            tint = Color.White,
            modifier = Modifier.size(22.dp),
          )
        }

        // Dark translucent "Change Background" pill at bottom-right of hero banner
        Surface(
          onClick = onOpenBackgrounds,
          shape = RoundedCornerShape(22.dp),
          color = Color.Black.copy(alpha = 0.60f),
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 14.dp, bottom = 36.dp)
            .minimumInteractiveComponentSize()
            .testTag("owner_change_background_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.CameraAlt,
              contentDescription = stringResource(R.string.cd_change_background),
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = stringResource(R.string.profile_change_background),
              color = Color.White,
              fontSize = 10.5.sp,
              lineHeight = 12.5.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      // Status-bar spacer keeps top wave ribbon clean on edge-to-edge devices
      Spacer(modifier = Modifier.statusBarsPadding())

      // Overlapping circular avatar with crisp surface border & camera edit button
      Box(
        modifier = Modifier
          .align(Alignment.BottomStart)
          .padding(start = 16.dp)
          .size(112.dp),
      ) {
        Box(
          modifier = Modifier
            .size(106.dp)
            .clip(CircleShape)
            .background(pageBg)
            .padding(4.dp)
            .clip(CircleShape)
            .background(if (isDark) Color(0xFF232732) else Color(0xFFEFF1F5))
            .clickable(onClick = onOpenEditProfile)
            .testTag("owner_profile_avatar"),
          contentAlignment = Alignment.Center,
        ) {
          val initial = profile.fullName.ifBlank { profile.username }.trim().firstOrNull()?.uppercase() ?: "T"
          Text(
            text = initial,
            color = primaryText,
            fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold,
          )
          if (!profile.avatarUrl.isNullOrBlank()) {
            AsyncImage(
              model = profile.avatarUrl,
              contentDescription = profile.fullName.ifBlank { profile.username },
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }

        // Camera badge button at bottom-right of avatar
        Surface(
          onClick = onOpenEditProfile,
          shape = CircleShape,
          color = pillSurface,
          shadowElevation = 3.dp,
          border = BorderStroke(1.dp, pillBorder),
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .offset(x = (-2).dp, y = (-4).dp)
            .minimumInteractiveComponentSize()
            .size(36.dp)
            .testTag("owner_avatar_camera_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Outlined.CameraAlt,
              contentDescription = stringResource(R.string.cd_change_avatar),
              tint = primaryText,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      // Edit Profile & Settings outlined pill buttons to the right of the avatar
      Row(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(end = 16.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          onClick = onOpenEditProfile,
          shape = RoundedCornerShape(50),
          color = pillSurface,
          border = BorderStroke(1.dp, pillBorder),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("profile_edit_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = null,
              tint = primaryText,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = stringResource(R.string.profile_action_edit),
              color = primaryText,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
            )
          }
        }

        Surface(
          onClick = onOpenSettings,
          shape = RoundedCornerShape(50),
          color = pillSurface,
          border = BorderStroke(1.dp, pillBorder),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("profile_settings_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Settings,
              contentDescription = null,
              tint = primaryText,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = stringResource(R.string.profile_settings_title),
              color = primaryText,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
            )
          }
        }
      }
    }

    // 2. Identity block: Full Name (NO verification badge), @username, quoted Bio
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = profile.fullName.ifBlank { "@${profile.username.ifBlank { profile.userId }}" },
        color = primaryText,
        fontSize = 22.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.3).sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.testTag("profile_display_name"),
      )

      Text(
        text = "@${profile.username.ifBlank { profile.userId }}",
        color = secondaryText,
        fontSize = 14.5.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.testTag("profile_username"),
      )

      if (profile.bio.isNotBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "\u201C",
            color = primaryText,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            lineHeight = 20.sp,
          )
          Text(
            text = profile.bio,
            color = primaryText.copy(alpha = 0.90f),
            fontSize = 14.sp,
            lineHeight = 19.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("profile_bio"),
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // 3. Stats & Share row: Followers | Following   [Share Profile crimson pill]
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .weight(0.75f)
          .clip(RoundedCornerShape(10.dp))
          .clickable { onOpenConnections(true) }
          .padding(vertical = 4.dp)
          .testTag("profile_stat_followers"),
      ) {
        Text(
          text = formatProfileMetricCount(profile.followersCount),
          color = primaryText,
          fontSize = 18.sp,
          fontWeight = FontWeight.ExtraBold,
        )
        Text(
          text = stringResource(R.string.profile_stat_followers),
          color = secondaryText,
          fontSize = 12.5.sp,
        )
      }

      Box(
        modifier = Modifier
          .width(1.dp)
          .height(32.dp)
          .background(pillBorder),
      )

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .weight(0.75f)
          .clip(RoundedCornerShape(10.dp))
          .clickable { onOpenConnections(false) }
          .padding(vertical = 4.dp)
          .testTag("profile_stat_following"),
      ) {
        Text(
          text = formatProfileMetricCount(profile.followingCount),
          color = primaryText,
          fontSize = 18.sp,
          fontWeight = FontWeight.ExtraBold,
        )
        Text(
          text = stringResource(R.string.profile_stat_following),
          color = secondaryText,
          fontSize = 12.5.sp,
        )
      }

      Spacer(modifier = Modifier.width(10.dp))

      Surface(
        onClick = onShareProfile,
        shape = RoundedCornerShape(50),
        color = TelefamCrimson,
        modifier = Modifier
          .weight(1.25f)
          .height(46.dp)
          .testTag("profile_share_button"),
      ) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.Share,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(7.dp))
          Text(
            text = stringResource(R.string.profile_action_share),
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 4. Filter tab pills matching screenshot order: Posts | Reposts | Locked | Saved
    OwnerProfileTabPillsRow(
      activeTab = profile.activeOwnerTab,
      onSelectTab = onSelectOwnerTab,
      pillSurface = pillSurface,
      pillBorder = pillBorder,
      primaryText = primaryText,
    )

    Spacer(modifier = Modifier.height(10.dp))
  }
}

@Composable
private fun OwnerProfileTabPillsRow(
  activeTab: OwnerProfileTab,
  onSelectTab: (OwnerProfileTab) -> Unit,
  pillSurface: Color,
  pillBorder: Color,
  primaryText: Color,
) {
  val tabs = listOf(
    Triple(OwnerProfileTab.POSTS, Icons.Outlined.GridView, R.string.profile_tab_posts),
    Triple(OwnerProfileTab.REPOSTS, Icons.Outlined.Repeat, R.string.profile_tab_reposts),
    Triple(OwnerProfileTab.LOCKED, Icons.Outlined.Lock, R.string.profile_tab_locked),
    Triple(OwnerProfileTab.SAVED, Icons.Outlined.BookmarkBorder, R.string.profile_tab_saved),
  )

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState())
      .padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    tabs.forEach { (tab, icon, labelRes) ->
      val selected = tab == activeTab
      val bg by animateColorAsState(
        targetValue = if (selected) TelefamCrimson else pillSurface,
        animationSpec = tween(180),
        label = "owner_tab_bg",
      )
      val fg by animateColorAsState(
        targetValue = if (selected) Color.White else primaryText,
        animationSpec = tween(180),
        label = "owner_tab_fg",
      )
      Surface(
        onClick = { onSelectTab(tab) },
        shape = RoundedCornerShape(50),
        color = bg,
        border = if (selected) null else BorderStroke(1.dp, pillBorder),
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("profile_tab_${tab.name.lowercase()}"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = stringResource(labelRes),
            color = fg,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
          )
        }
      }
    }
  }
}

/**
 * Redesigned Other User Profile header matching the uploaded reference screenshot:
 * full-bleed animated ocean/mountain/sunrise hero (or dust-disintegration photo switcher),
 * top-left dark translucent Back button & top-right overflow More button (no crimson wave ribbon),
 * curved bottom scoop, overlapping circular avatar with Name & @handle beside it, centered bio,
 * 3-column stats bar (Followers | Following | Likes), rounded Follow / Message / Subscribe pills,
 * and Posts / Reposts pill tabs.
 */
@Composable
fun VisitorProfileRedesignedHeader(
  profile: UserProfileScreenState,
  reducedMotion: Boolean,
  isPrivateRestricted: Boolean,
  onBack: () -> Unit,
  onToggleFollow: () -> Unit,
  onMessageClick: () -> Unit,
  onSubscribeClick: () -> Unit,
  onOpenConnections: (isFollowers: Boolean) -> Unit,
  onSelectTab: (OwnerProfileTab) -> Unit,
  onShowToast: (String) -> Unit,
  moreMenuContent: @Composable () -> Unit,
) {
  val isDark = LocalTelefamDarkTheme.current
  val context = androidx.compose.ui.platform.LocalContext.current
  val pageBg = if (isDark) Color(0xFF0A0B0E) else Color.White
  val primaryText = if (isDark) Color.White else Color(0xFF111318)
  val secondaryText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
  val pillSurface = if (isDark) Color(0xFF171A21) else Color.White
  val pillBorder = if (isDark) Color(0xFF2B303A) else Color(0xFFE5E7EB)
  val accentCrimson = if (isDark) telefam.company.ui.theme.TelefamCrimsonBright else TelefamCrimson
  val heroHeight = 232.dp

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(pageBg),
  ) {
    // 1. Hero banner + curved scoop + top-left back & top-right overflow + overlapping avatar + right-aligned name/@handle
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(heroHeight + 56.dp),
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(heroHeight)
          .align(Alignment.TopCenter),
      ) {
        if (profile.backgrounds.isEmpty()) {
          OwnerScenicSunriseOceanCanvas(
            reducedMotion = reducedMotion,
            modifier = Modifier
              .fillMaxSize()
              .testTag("visitor_profile_sunrise_canvas"),
          )
        } else {
          OwnerDustDisintegrationBackground(
            backgrounds = profile.backgrounds,
            reducedMotion = reducedMotion,
            modifier = Modifier
              .fillMaxSize()
              .testTag("visitor_profile_photo_canvas"),
          )
        }

        // Subtle top scrim for translucent controls legibility
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .align(Alignment.TopCenter)
            .background(
              Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent),
              ),
            ),
        )

        // Curved bottom scoop transitioning smoothly into page background
        Canvas(
          modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .align(Alignment.BottomCenter),
        ) {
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

        // Top overlay navigation row: dark translucent circular Back & Overflow More buttons
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            onClick = onBack,
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.56f),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(40.dp)
              .testTag("profile_back_button"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = Color.White,
                modifier = Modifier.size(20.dp),
              )
            }
          }

          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.56f)),
            contentAlignment = Alignment.Center,
          ) {
            moreMenuContent()
          }
        }
      }

      // Overlapping avatar + Name & @handle aligned to the right of the avatar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .align(Alignment.BottomStart)
          .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.Bottom,
      ) {
        Surface(
          shape = CircleShape,
          color = pageBg,
          shadowElevation = 4.dp,
          modifier = Modifier
            .size(112.dp)
            .testTag("visitor_profile_avatar"),
        ) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(4.dp)
              .clip(CircleShape)
              .background(if (isDark) Color(0xFF232732) else Color(0xFFEFF1F5)),
            contentAlignment = Alignment.Center,
          ) {
            val initial = profile.fullName.ifBlank { profile.username }.trim().firstOrNull()?.uppercase() ?: "T"
            Text(
              text = initial,
              color = primaryText,
              fontSize = 34.sp,
              fontWeight = FontWeight.ExtraBold,
            )
            if (!profile.avatarUrl.isNullOrBlank()) {
              AsyncImage(
                model = profile.avatarUrl,
                contentDescription = profile.fullName.ifBlank { profile.username },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            }
          }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
          modifier = Modifier
            .weight(1f)
            .padding(bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = profile.fullName.ifBlank { "@${profile.username.ifBlank { profile.userId }}" },
            color = primaryText,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.3).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("profile_display_name"),
          )
          Text(
            text = "@${profile.username.ifBlank { profile.userId }}",
            color = secondaryText,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("profile_username"),
          )
        }
      }
    }

    // 2. Centered Bio
    if (profile.bio.isNotBlank()) {
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = profile.bio,
        color = primaryText.copy(alpha = 0.92f),
        fontSize = 14.sp,
        lineHeight = 19.sp,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp)
          .testTag("profile_bio"),
      )
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 3. Three-column Stats Bar: Followers | Following | Likes (server-authoritative)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .weight(1f)
          .clip(RoundedCornerShape(10.dp))
          .clickable {
            if (isPrivateRestricted) {
              onShowToast(context.getString(R.string.profile_private_account_title))
            } else {
              onOpenConnections(true)
            }
          }
          .padding(vertical = 4.dp)
          .testTag("profile_stat_followers"),
      ) {
        Text(
          text = formatProfileMetricCount(profile.followersCount),
          color = primaryText,
          fontSize = 18.sp,
          fontWeight = FontWeight.ExtraBold,
        )
        Text(
          text = stringResource(R.string.profile_stat_followers),
          color = secondaryText,
          fontSize = 12.5.sp,
        )
      }

      Box(
        modifier = Modifier
          .width(1.dp)
          .height(30.dp)
          .background(pillBorder),
      )

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .weight(1f)
          .clip(RoundedCornerShape(10.dp))
          .clickable {
            when {
              isPrivateRestricted -> onShowToast(context.getString(R.string.profile_private_account_title))
              profile.followingVisibility == "only_me" -> onShowToast(context.getString(R.string.profile_following_private_toast))
              else -> onOpenConnections(false)
            }
          }
          .padding(vertical = 4.dp)
          .testTag("profile_stat_following"),
      ) {
        Text(
          text = formatProfileMetricCount(profile.followingCount),
          color = primaryText,
          fontSize = 18.sp,
          fontWeight = FontWeight.ExtraBold,
        )
        Text(
          text = stringResource(R.string.profile_stat_following),
          color = secondaryText,
          fontSize = 12.5.sp,
        )
      }

      Box(
        modifier = Modifier
          .width(1.dp)
          .height(30.dp)
          .background(pillBorder),
      )

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .weight(1f)
          .padding(vertical = 4.dp)
          .testTag("profile_stat_likes"),
      ) {
        Text(
          text = formatProfileMetricCount(profile.likesCount),
          color = primaryText,
          fontSize = 18.sp,
          fontWeight = FontWeight.ExtraBold,
        )
        Text(
          text = stringResource(R.string.profile_stat_likes),
          color = secondaryText,
          fontSize = 12.5.sp,
        )
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 4. Rounded Primary Action Pills: Follow | Message | Subscribe
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val rel = profile.relationshipState
      val isFilledFollow = rel == telefam.company.core.ContactRelationshipState.FOLLOW ||
        rel == telefam.company.core.ContactRelationshipState.FOLLOW_BACK
      val followBg = when (rel) {
        telefam.company.core.ContactRelationshipState.FOLLOW,
        telefam.company.core.ContactRelationshipState.FOLLOW_BACK -> accentCrimson
        telefam.company.core.ContactRelationshipState.FOLLOWING -> pillSurface
        telefam.company.core.ContactRelationshipState.FRIENDS -> if (isDark) telefam.company.ui.theme.TelefamDarkBlush else telefam.company.ui.theme.TelefamBlushWave
      }
      val followFg = when (rel) {
        telefam.company.core.ContactRelationshipState.FOLLOW,
        telefam.company.core.ContactRelationshipState.FOLLOW_BACK -> Color.White
        telefam.company.core.ContactRelationshipState.FOLLOWING -> primaryText
        telefam.company.core.ContactRelationshipState.FRIENDS -> accentCrimson
      }
      val followLabel = when (rel) {
        telefam.company.core.ContactRelationshipState.FOLLOW -> R.string.contacts_action_follow
        telefam.company.core.ContactRelationshipState.FOLLOWING -> R.string.contacts_action_following
        telefam.company.core.ContactRelationshipState.FOLLOW_BACK -> R.string.contacts_action_follow_back
        telefam.company.core.ContactRelationshipState.FRIENDS -> R.string.contacts_action_friends
      }
      Surface(
        onClick = onToggleFollow,
        shape = RoundedCornerShape(50),
        color = followBg,
        border = if (isFilledFollow) null else BorderStroke(1.dp, pillBorder),
        modifier = Modifier
          .weight(1f)
          .height(44.dp)
          .testTag("profile_follow_button"),
      ) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = if (isFilledFollow) {
              androidx.compose.material.icons.Icons.Outlined.PersonAdd
            } else {
              androidx.compose.material.icons.Icons.Outlined.Check
            },
            contentDescription = null,
            tint = followFg,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(followLabel),
            color = followFg,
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
        modifier = Modifier
          .weight(1f)
          .height(44.dp)
          .testTag("profile_message_button"),
      ) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = androidx.compose.material.icons.Icons.Outlined.ChatBubbleOutline,
            contentDescription = null,
            tint = primaryText,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.profile_action_message),
            color = primaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
          )
        }
      }

      Surface(
        onClick = onSubscribeClick,
        shape = RoundedCornerShape(50),
        color = accentCrimson,
        modifier = Modifier
          .weight(1f)
          .height(44.dp)
          .testTag("profile_subscribe_button"),
      ) {
        Row(
          modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = androidx.compose.material.icons.Icons.Outlined.WorkspacePremium,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(17.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = stringResource(R.string.profile_action_subscribe),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // 5. Filter tab pills: Posts | Reposts
    val activeVisitorTab = if (profile.activeOwnerTab == OwnerProfileTab.REPOSTS) {
      OwnerProfileTab.REPOSTS
    } else {
      OwnerProfileTab.POSTS
    }
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      listOf(
        Triple(OwnerProfileTab.POSTS, Icons.Outlined.GridView, R.string.profile_tab_posts),
        Triple(OwnerProfileTab.REPOSTS, Icons.Outlined.Repeat, R.string.profile_tab_reposts),
      ).forEach { (tab, icon, labelRes) ->
        val selected = tab == activeVisitorTab
        val bg by animateColorAsState(
          targetValue = if (selected) accentCrimson else pillSurface,
          animationSpec = tween(180),
          label = "visitor_tab_bg",
        )
        val fg by animateColorAsState(
          targetValue = if (selected) Color.White else primaryText,
          animationSpec = tween(180),
          label = "visitor_tab_fg",
        )
        Surface(
          onClick = { onSelectTab(tab) },
          shape = RoundedCornerShape(50),
          color = bg,
          border = if (selected) null else BorderStroke(1.dp, pillBorder),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("profile_tab_${tab.name.lowercase()}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = fg,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = stringResource(labelRes),
              color = fg,
              fontSize = 13.5.sp,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
              maxLines = 1,
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))
  }
}
