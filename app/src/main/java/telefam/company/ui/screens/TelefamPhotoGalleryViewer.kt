package telefam.company.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.telefam.company.app.R
import telefam.company.ui.components.LucideCloseIcon
import telefam.company.ui.viewmodel.PhotoGalleryState

@Composable
fun TelefamPhotoGalleryViewer(
  gallery: PhotoGalleryState,
  onClose: () -> Unit,
) {
  if (gallery.urls.isEmpty()) return

  BackHandler(enabled = true) {
    onClose()
  }

  val pagerState = rememberPagerState(
    initialPage = gallery.initialIndex.coerceIn(0, gallery.urls.lastIndex),
    pageCount = { gallery.urls.size },
  )
  var currentPageZoomScale by remember { mutableFloatStateOf(1f) }

  LaunchedEffect(pagerState.currentPage) {
    currentPageZoomScale = 1f
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black)
      .testTag("photo_gallery_viewer"),
  ) {
    HorizontalPager(
      state = pagerState,
      userScrollEnabled = currentPageZoomScale <= 1.02f,
      modifier = Modifier.fillMaxSize(),
    ) { pageIdx ->
      ZoomablePhotoPage(
        imageUrl = gallery.urls[pageIdx],
        isActive = pagerState.currentPage == pageIdx,
        onScaleChanged = { newScale ->
          if (pagerState.currentPage == pageIdx) {
            currentPageZoomScale = newScale
          }
        },
        contentDescription = stringResource(R.string.post_mode_photos),
      )
    }

    // Top overlay bar: page counter pill + close button
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .align(Alignment.TopCenter)
        .statusBarsPadding()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.Black.copy(alpha = 0.6f),
      ) {
        Text(
          text = "${pagerState.currentPage + 1} / ${gallery.urls.size}",
          color = Color.White,
          fontSize = 13.5.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("photo_gallery_counter"),
        )
      }

      Box(modifier = Modifier.weight(1f))

      IconButton(
        onClick = onClose,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(42.dp)
          .clip(CircleShape)
          .background(Color.Black.copy(alpha = 0.6f))
          .testTag("gallery_close_button"),
      ) {
        LucideCloseIcon(tint = Color.White, size = 20.dp)
      }
    }

    if (gallery.urls.size > 1) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Black.copy(alpha = 0.5f),
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(bottom = 20.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          repeat(gallery.urls.size) { idx ->
            Box(
              modifier = Modifier
                .padding(horizontal = 3.dp)
                .size(if (pagerState.currentPage == idx) 8.dp else 6.dp)
                .clip(CircleShape)
                .background(if (pagerState.currentPage == idx) Color.White else Color.White.copy(alpha = 0.42f)),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ZoomablePhotoPage(
  imageUrl: String,
  isActive: Boolean,
  onScaleChanged: (Float) -> Unit,
  contentDescription: String,
) {
  var scale by remember(imageUrl) { mutableFloatStateOf(1f) }
  var offset by remember(imageUrl) { mutableStateOf(Offset.Zero) }
  var containerSize by remember { mutableStateOf(IntSize.Zero) }

  LaunchedEffect(isActive) {
    if (!isActive) {
      scale = 1f
      offset = Offset.Zero
      onScaleChanged(1f)
    }
  }

  fun clampOffset(raw: Offset, curScale: Float): Offset {
    if (curScale <= 1f || containerSize.width <= 0 || containerSize.height <= 0) return Offset.Zero
    val maxX = ((curScale - 1f) * containerSize.width) / 2f
    val maxY = ((curScale - 1f) * containerSize.height) / 2f
    return Offset(
      x = raw.x.coerceIn(-maxX, maxX),
      y = raw.y.coerceIn(-maxY, maxY),
    )
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .onSizeChanged { containerSize = it }
      .pointerInput(imageUrl) {
        detectTapGestures(
          onDoubleTap = {
            if (scale > 1.05f) {
              scale = 1f
              offset = Offset.Zero
            } else {
              scale = 2.5f
            }
            onScaleChanged(scale)
          },
        )
      }
      .pointerInput(imageUrl) {
        awaitEachGesture {
          awaitFirstDown(requireUnconsumed = false)
          do {
            val event = awaitPointerEvent()
            val pressedCount = event.changes.count { it.pressed }
            val canceled = event.changes.any { it.isConsumed }
            if (!canceled && (pressedCount >= 2 || scale > 1.02f)) {
              val zoom = event.calculateZoom()
              val pan = event.calculatePan()
              val nextScale = (scale * zoom).coerceIn(1f, 4f)
              if (nextScale > 1.02f || scale > 1.02f || zoom != 1f) {
                scale = nextScale
                offset = if (nextScale <= 1.02f) Offset.Zero else clampOffset(offset + pan, nextScale)
                onScaleChanged(nextScale)
                event.changes.forEach { change ->
                  if (change.positionChanged()) {
                    change.consume()
                  }
                }
              }
            }
          } while (event.changes.any { it.pressed })
          if (scale <= 1.02f && scale != 1f) {
            scale = 1f
            offset = Offset.Zero
            onScaleChanged(1f)
          }
        }
      },
    contentAlignment = Alignment.Center,
  ) {
    AsyncImage(
      model = imageUrl,
      contentDescription = contentDescription,
      contentScale = ContentScale.Fit,
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer(
          scaleX = scale,
          scaleY = scale,
          translationX = offset.x,
          translationY = offset.y,
        ),
    )
  }
}
