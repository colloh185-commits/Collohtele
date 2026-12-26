package telefam.company.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image as SkiaImage
import telefam.company.shared.SharedFeedMath
import telefam.company.shared.TelefamContactsRules
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.util.Locale

private val DesktopCmtCrimson = Color(0xFFD61921)
private val DesktopCmtGold = Color(0xFFFFD84A)

enum class DesktopCommentLucide {
  CHEVRON_LEFT,
  CHAT_SMILE,
  CLOSE_X,
  HEART,
  HEART_FILLED,
  MORE_DOTS,
  IMAGE_PHOTO,
  STICKER_SMILE,
  STAR,
  SEND_PLANE,
  PLUS,
  COPY,
  PENCIL,
  TRASH,
  PIN,
  FLAG,
  TRANSLATE,
  WIFI_OFF,
  REFRESH,
  CHEVRON_DOWN,
  CHEVRON_UP,
  VERIFIED,
  CLOCK,
}

@Composable
fun DesktopCommentLucideIcon(
  kind: DesktopCommentLucide,
  tint: Color,
  size: Dp = 18.dp,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val stroke = Stroke(width = (w * 0.088f).coerceAtLeast(1.4f), cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (kind) {
      DesktopCommentLucide.CHEVRON_LEFT -> {
        val p = Path().apply {
          moveTo(w * 0.62f, h * 0.22f)
          lineTo(w * 0.34f, h * 0.50f)
          lineTo(w * 0.62f, h * 0.78f)
        }
        drawPath(p, tint, style = stroke)
      }
      DesktopCommentLucide.CHEVRON_DOWN -> {
        val p = Path().apply {
          moveTo(w * 0.24f, h * 0.38f)
          lineTo(w * 0.50f, h * 0.64f)
          lineTo(w * 0.76f, h * 0.38f)
        }
        drawPath(p, tint, style = stroke)
      }
      DesktopCommentLucide.CHEVRON_UP -> {
        val p = Path().apply {
          moveTo(w * 0.24f, h * 0.62f)
          lineTo(w * 0.50f, h * 0.36f)
          lineTo(w * 0.76f, h * 0.62f)
        }
        drawPath(p, tint, style = stroke)
      }
      DesktopCommentLucide.CLOSE_X -> {
        drawLine(tint, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
      DesktopCommentLucide.CHAT_SMILE -> {
        val p = Path().apply {
          moveTo(w * 0.14f, h * 0.50f)
          cubicTo(w * 0.14f, h * 0.22f, w * 0.86f, h * 0.22f, w * 0.86f, h * 0.50f)
          cubicTo(w * 0.86f, h * 0.78f, w * 0.44f, h * 0.82f, w * 0.32f, h * 0.78f)
          lineTo(w * 0.16f, h * 0.86f)
          lineTo(w * 0.22f, h * 0.68f)
          close()
        }
        drawPath(p, tint, style = stroke)
        drawCircle(tint, radius = w * 0.045f, center = Offset(w * 0.38f, h * 0.44f))
        drawCircle(tint, radius = w * 0.045f, center = Offset(w * 0.62f, h * 0.44f))
        val smile = Path().apply {
          moveTo(w * 0.38f, h * 0.58f)
          cubicTo(w * 0.45f, h * 0.65f, w * 0.55f, h * 0.65f, w * 0.62f, h * 0.58f)
        }
        drawPath(smile, tint, style = stroke)
      }
      DesktopCommentLucide.HEART, DesktopCommentLucide.HEART_FILLED -> {
        val p = Path().apply {
          moveTo(w * 0.50f, h * 0.84f)
          cubicTo(w * 0.18f, h * 0.62f, w * 0.10f, h * 0.42f, w * 0.18f, h * 0.27f)
          cubicTo(w * 0.25f, h * 0.14f, w * 0.43f, h * 0.16f, w * 0.50f, h * 0.30f)
          cubicTo(w * 0.57f, h * 0.16f, w * 0.75f, h * 0.14f, w * 0.82f, h * 0.27f)
          cubicTo(w * 0.90f, h * 0.42f, w * 0.82f, h * 0.62f, w * 0.50f, h * 0.84f)
          close()
        }
        drawPath(p, tint, style = if (kind == DesktopCommentLucide.HEART_FILLED) Fill else stroke)
      }
      DesktopCommentLucide.MORE_DOTS -> {
        val r = w * 0.07f
        drawCircle(tint, r, Offset(w * 0.22f, h * 0.50f))
        drawCircle(tint, r, Offset(w * 0.50f, h * 0.50f))
        drawCircle(tint, r, Offset(w * 0.78f, h * 0.50f))
      }
      DesktopCommentLucide.IMAGE_PHOTO -> {
        drawRoundRect(tint, Offset(w * 0.14f, h * 0.16f), Size(w * 0.72f, h * 0.68f), CornerRadius(w * 0.12f), style = stroke)
        drawCircle(tint, w * 0.065f, Offset(w * 0.35f, h * 0.36f))
        val hill = Path().apply {
          moveTo(w * 0.20f, h * 0.74f)
          lineTo(w * 0.44f, h * 0.48f)
          lineTo(w * 0.60f, h * 0.64f)
          lineTo(w * 0.70f, h * 0.54f)
          lineTo(w * 0.82f, h * 0.74f)
        }
        drawPath(hill, tint, style = stroke)
      }
      DesktopCommentLucide.STICKER_SMILE -> {
        drawCircle(tint, w * 0.36f, Offset(w * 0.50f, h * 0.50f), style = stroke)
        drawCircle(tint, w * 0.05f, Offset(w * 0.38f, h * 0.42f))
        drawCircle(tint, w * 0.05f, Offset(w * 0.62f, h * 0.42f))
        val s = Path().apply {
          moveTo(w * 0.36f, h * 0.58f)
          cubicTo(w * 0.44f, h * 0.68f, w * 0.56f, h * 0.68f, w * 0.64f, h * 0.58f)
        }
        drawPath(s, tint, style = stroke)
      }
      DesktopCommentLucide.STAR -> {
        val cx = w / 2f
        val cy = h / 2f
        val outer = w * 0.42f
        val inner = w * 0.19f
        val p = Path()
        for (i in 0 until 10) {
          val a = (-Math.PI / 2.0) + i * (Math.PI / 5.0)
          val rad = if (i % 2 == 0) outer else inner
          val px = cx + (kotlin.math.cos(a) * rad).toFloat()
          val py = cy + (kotlin.math.sin(a) * rad).toFloat()
          if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
        drawPath(p, tint)
      }
      DesktopCommentLucide.SEND_PLANE -> {
        val p = Path().apply {
          moveTo(w * 0.16f, h * 0.48f)
          lineTo(w * 0.86f, h * 0.16f)
          lineTo(w * 0.62f, h * 0.86f)
          lineTo(w * 0.46f, h * 0.56f)
          close()
        }
        drawPath(p, tint)
      }
      DesktopCommentLucide.PLUS -> {
        drawLine(tint, Offset(w * 0.24f, h * 0.50f), Offset(w * 0.76f, h * 0.50f), strokeWidth = stroke.width * 1.1f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, h * 0.24f), Offset(w * 0.50f, h * 0.76f), strokeWidth = stroke.width * 1.1f, cap = StrokeCap.Round)
      }
      DesktopCommentLucide.COPY -> {
        drawRoundRect(tint, Offset(w * 0.30f, h * 0.30f), Size(w * 0.54f, h * 0.54f), CornerRadius(w * 0.1f), style = stroke)
        val back = Path().apply {
          moveTo(w * 0.22f, h * 0.68f)
          lineTo(w * 0.18f, h * 0.68f)
          lineTo(w * 0.18f, h * 0.18f)
          lineTo(w * 0.68f, h * 0.18f)
          lineTo(w * 0.68f, h * 0.22f)
        }
        drawPath(back, tint, style = stroke)
      }
      DesktopCommentLucide.PENCIL -> {
        val p = Path().apply {
          moveTo(w * 0.20f, h * 0.80f)
          lineTo(w * 0.26f, h * 0.58f)
          lineTo(w * 0.70f, h * 0.16f)
          lineTo(w * 0.84f, h * 0.30f)
          lineTo(w * 0.40f, h * 0.72f)
          close()
        }
        drawPath(p, tint, style = stroke)
      }
      DesktopCommentLucide.TRASH -> {
        drawLine(tint, Offset(w * 0.18f, h * 0.28f), Offset(w * 0.82f, h * 0.28f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawRoundRect(tint, Offset(w * 0.26f, h * 0.28f), Size(w * 0.48f, h * 0.56f), CornerRadius(w * 0.08f), style = stroke)
        drawLine(tint, Offset(w * 0.38f, h * 0.18f), Offset(w * 0.62f, h * 0.18f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
      DesktopCommentLucide.PIN -> {
        drawLine(tint, Offset(w * 0.30f, h * 0.22f), Offset(w * 0.70f, h * 0.22f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, h * 0.22f), Offset(w * 0.50f, h * 0.84f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.26f, h * 0.56f), Offset(w * 0.74f, h * 0.56f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
      DesktopCommentLucide.FLAG -> {
        drawLine(tint, Offset(w * 0.24f, h * 0.16f), Offset(w * 0.24f, h * 0.86f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        val f = Path().apply {
          moveTo(w * 0.24f, h * 0.20f)
          lineTo(w * 0.78f, h * 0.26f)
          lineTo(w * 0.70f, h * 0.52f)
          lineTo(w * 0.24f, h * 0.48f)
        }
        drawPath(f, tint, style = stroke)
      }
      DesktopCommentLucide.TRANSLATE -> {
        drawCircle(tint, w * 0.34f, Offset(w * 0.50f, h * 0.50f), style = stroke)
        drawLine(tint, Offset(w * 0.16f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), strokeWidth = stroke.width)
        drawLine(tint, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.84f), strokeWidth = stroke.width)
      }
      DesktopCommentLucide.WIFI_OFF -> {
        val a1 = Path().apply {
          moveTo(w * 0.18f, h * 0.40f)
          cubicTo(w * 0.38f, h * 0.22f, w * 0.62f, h * 0.22f, w * 0.82f, h * 0.40f)
        }
        drawPath(a1, tint, style = stroke)
        drawCircle(tint, w * 0.06f, Offset(w * 0.50f, h * 0.72f))
        drawLine(tint, Offset(w * 0.18f, h * 0.18f), Offset(w * 0.82f, h * 0.82f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
      DesktopCommentLucide.REFRESH -> {
        drawCircle(tint, w * 0.30f, Offset(w * 0.50f, h * 0.50f), style = stroke)
      }
      DesktopCommentLucide.VERIFIED -> {
        drawCircle(DesktopCmtCrimson, w * 0.44f, Offset(w * 0.50f, h * 0.50f))
        val check = Path().apply {
          moveTo(w * 0.30f, h * 0.50f)
          lineTo(w * 0.44f, h * 0.64f)
          lineTo(w * 0.70f, h * 0.36f)
        }
        drawPath(check, Color.White, style = Stroke(width = (w * 0.11f).coerceAtLeast(1.4f), cap = StrokeCap.Round, join = StrokeJoin.Round))
      }
      DesktopCommentLucide.CLOCK -> {
        drawCircle(tint, w * 0.34f, Offset(w * 0.50f, h * 0.50f), style = stroke)
        drawLine(tint, Offset(w * 0.50f, h * 0.32f), Offset(w * 0.50f, h * 0.52f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, h * 0.52f), Offset(w * 0.64f, h * 0.60f), strokeWidth = stroke.width, cap = StrokeCap.Round)
      }
    }
  }
}

@Composable
fun DesktopNetworkErrorView(
  message: String,
  onRetry: () -> Unit,
  accentColor: Color = DesktopCmtCrimson,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Surface(
      shape = CircleShape,
      color = accentColor.copy(alpha = 0.12f),
      modifier = Modifier.size(60.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        DesktopCommentLucideIcon(DesktopCommentLucide.WIFI_OFF, accentColor, 28.dp)
      }
    }
    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = "No Internet Connection",
      fontSize = 16.sp,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = message,
      fontSize = 13.sp,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(16.dp))
    Button(
      onClick = onRetry,
      colors = ButtonDefaults.buttonColors(containerColor = accentColor),
      shape = RoundedCornerShape(20.dp),
    ) {
      DesktopCommentLucideIcon(DesktopCommentLucide.REFRESH, Color.White, 15.dp)
      Spacer(modifier = Modifier.width(6.dp))
      Text("Retry", color = Color.White, fontWeight = FontWeight.SemiBold)
    }
  }
}

@Composable
fun DesktopCommentsOverlaySheet(
  state: DesktopCommentsUiState,
  controller: DesktopCommentsController,
  chatController: DesktopChatController,
  apiClient: DesktopApiClient,
  isDark: Boolean,
  onOpenProfile: (String) -> Unit,
) {
  val post = state.activePost ?: return

  val sheetBg = if (isDark) Color(0xFF0A090A) else Color(0xFFFDFBFB)
  val borderCrimson = DesktopCmtCrimson.copy(alpha = if (isDark) 0.55f else 0.35f)
  val primaryText = if (isDark) Color.White else Color(0xFF141619)
  val secondaryText = if (isDark) Color(0xFFA0A4AE) else Color(0xFF6B7280)
  val composerBg = if (isDark) Color(0xFF181517) else Color(0xFFF4F1F2)

  val listState = rememberLazyListState()
  val topLevel = remember(state.comments) { state.comments.filter { it.parentCommentId.isBlank() } }
  val repliesByParent = remember(state.comments) {
    state.comments.filter { it.parentCommentId.isNotBlank() }.groupBy { it.parentCommentId }
  }

  LaunchedEffect(listState, topLevel.size, state.hasMore) {
    snapshotFlow {
      val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
      lastVisible to listState.layoutInfo.totalItemsCount
    }.collect { (lastVis, total) ->
      if (state.hasMore && !state.isLoadingMore && total > 0 && lastVis >= total - 4) {
        controller.loadMoreComments()
      }
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black.copy(alpha = 0.58f))
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = { controller.close() },
      ),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = sheetBg,
      border = BorderStroke(1.dp, borderCrimson),
      modifier = Modifier
        .widthIn(min = 420.dp, max = 560.dp)
        .heightIn(min = 520.dp, max = 760.dp)
        .fillMaxSize(0.88f)
        .clickable(enabled = false) {},
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Header matching screenshot (< back | Comments + X comments • | X close)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            onClick = { controller.close() },
            shape = CircleShape,
            color = if (isDark) Color(0xFF1E1B1C) else Color(0xFFF0EEEE),
            modifier = Modifier.size(36.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              DesktopCommentLucideIcon(DesktopCommentLucide.CHEVRON_LEFT, primaryText, 18.dp)
            }
          }
          Spacer(modifier = Modifier.width(12.dp))
          DesktopCommentLucideIcon(DesktopCommentLucide.CHAT_SMILE, primaryText, 24.dp)
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Comments",
              color = primaryText,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
              Text(
                text = "${SharedFeedMath.formatCompactCount(state.totalComments)} comments",
                color = secondaryText,
                fontSize = 12.sp,
              )
              Box(
                modifier = Modifier
                  .size(6.dp)
                  .clip(CircleShape)
                  .background(DesktopCmtCrimson),
              )
              if (state.isOfflineCacheOnly) {
                Text("Offline", color = DesktopCmtCrimson, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
              }
            }
          }
          Surface(
            onClick = { controller.close() },
            shape = CircleShape,
            color = DesktopCmtCrimson.copy(alpha = 0.22f),
            border = BorderStroke(1.dp, DesktopCmtCrimson.copy(alpha = 0.45f)),
            modifier = Modifier.size(36.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              DesktopCommentLucideIcon(DesktopCommentLucide.CLOSE_X, DesktopCmtCrimson, 16.dp)
            }
          }
        }

        HorizontalDivider(color = borderCrimson, thickness = 0.8.dp)

        // Comments list body
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          when {
            state.networkUnreachable && topLevel.isEmpty() -> {
              DesktopNetworkErrorView(
                message = state.errorMessage ?: "Unable to connect to Telefam",
                onRetry = { controller.retry() },
                modifier = Modifier.align(Alignment.Center),
              )
            }
            state.isLoading && topLevel.isEmpty() -> {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = DesktopCmtCrimson, modifier = Modifier.size(28.dp))
              }
            }
            topLevel.isEmpty() -> {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  DesktopCommentLucideIcon(DesktopCommentLucide.CHAT_SMILE, secondaryText, 34.dp)
                  Spacer(modifier = Modifier.height(8.dp))
                  Text("No comments yet", color = secondaryText, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
              }
            }
            else -> {
              LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
              ) {
                itemsIndexed(topLevel, key = { _, item -> item.commentId }) { _, parent ->
                  val childReplies = repliesByParent[parent.commentId].orEmpty()
                  val isHidden = state.hiddenReplyThreadIds.contains(parent.commentId)
                  val isExpanded = state.expandedReplyThreadIds.contains(parent.commentId)
                  val visibleReplies = when {
                    isHidden -> emptyList()
                    isExpanded -> childReplies
                    else -> childReplies.take(1)
                  }
                  val totalReplies = maxOf(parent.repliesCount, childReplies.size.toLong())
                  val hiddenCount = (totalReplies - visibleReplies.size).coerceAtLeast(0L)
                  Column {
                    DesktopCommentItemRow(
                      comment = parent,
                      postIsOwner = post.isOwner,
                      isNested = false,
                      showConnectorDown = visibleReplies.isNotEmpty() || (!isHidden && totalReplies > 0L),
                      isTranslating = state.translatingCommentIds.contains(parent.commentId),
                      showOriginal = state.showingOriginalIds.contains(parent.commentId),
                      isDark = isDark,
                      primaryText = primaryText,
                      secondaryText = secondaryText,
                      apiClient = apiClient,
                      onReply = { controller.startReplyTo(parent) },
                      onToggleLike = { controller.toggleLike(parent) },
                      onToggleFollow = { controller.toggleFollowCommentAuthor(parent) },
                      onTogglePin = { controller.togglePin(parent) },
                      onEdit = { controller.startEditComment(parent) },
                      onDelete = { controller.deleteComment(parent) },
                      onReport = { controller.openReportDialog(parent) },
                      onTranslate = { controller.toggleTranslateComment(parent) },
                      onOpenProfile = { onOpenProfile(parent.authorUserId) },
                      onOpenMedia = { url, trans -> controller.openFullScreenMedia(url, trans) },
                    )

                    visibleReplies.forEachIndexed { rIdx, rep ->
                      val hasNextSibling = rIdx < visibleReplies.lastIndex
                      DesktopCommentItemRow(
                        comment = rep,
                        postIsOwner = post.isOwner,
                        isNested = true,
                        showConnectorDown = hasNextSibling || hiddenCount > 0 || state.hasMoreRepliesByParent[parent.commentId] == true,
                        isTranslating = state.translatingCommentIds.contains(rep.commentId),
                        showOriginal = state.showingOriginalIds.contains(rep.commentId),
                        isDark = isDark,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        apiClient = apiClient,
                        onReply = { controller.startReplyTo(parent) },
                        onToggleLike = { controller.toggleLike(rep) },
                        onToggleFollow = { controller.toggleFollowCommentAuthor(rep) },
                        onTogglePin = {},
                        onEdit = { controller.startEditComment(rep) },
                        onDelete = { controller.deleteComment(rep) },
                        onReport = { controller.openReportDialog(rep) },
                        onTranslate = { controller.toggleTranslateComment(rep) },
                        onOpenProfile = { onOpenProfile(rep.authorUserId) },
                        onOpenMedia = { url, trans -> controller.openFullScreenMedia(url, trans) },
                      )
                    }

                    val isLoadingReps = state.loadingReplyParentIds.contains(parent.commentId)
                    val hasMoreReps = state.hasMoreRepliesByParent[parent.commentId] == true
                    if (totalReplies > 0L || childReplies.isNotEmpty()) {
                      Row(
                        modifier = Modifier.padding(start = 52.dp, top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        if (isLoadingReps) {
                          CircularProgressIndicator(color = DesktopCmtCrimson, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                          Text("Loading replies...", color = secondaryText, fontSize = 11.5.sp)
                        } else if (isHidden || hiddenCount > 0L || hasMoreReps) {
                          val countToShow = if (isHidden) totalReplies else hiddenCount.coerceAtLeast(1L)
                          val suffix = if (visibleReplies.isNotEmpty() && !isHidden) {
                            if (countToShow == 1L) "more reply" else "more replies"
                          } else {
                            if (countToShow == 1L) "reply" else "replies"
                          }
                          Surface(
                            onClick = { controller.loadMoreReplies(parent.commentId) },
                            shape = RoundedCornerShape(14.dp),
                            color = DesktopCmtCrimson.copy(alpha = 0.14f),
                            border = BorderStroke(0.8.dp, DesktopCmtCrimson.copy(alpha = 0.45f)),
                          ) {
                            Row(
                              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                              verticalAlignment = Alignment.CenterVertically,
                              horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                              Text(
                                text = "View $countToShow $suffix",
                                color = DesktopCmtCrimson,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                              )
                              DesktopCommentLucideIcon(DesktopCommentLucide.CHEVRON_DOWN, DesktopCmtCrimson, 12.dp)
                            }
                          }
                        }
                        if (!isHidden && isExpanded && (childReplies.isNotEmpty() || totalReplies > 0L)) {
                          Surface(
                            onClick = { controller.hideReplies(parent.commentId) },
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                          ) {
                            Row(
                              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                              verticalAlignment = Alignment.CenterVertically,
                              horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                              Text("Hide", color = secondaryText, fontSize = 11.5.sp)
                              DesktopCommentLucideIcon(DesktopCommentLucide.CHEVRON_UP, secondaryText, 12.dp)
                            }
                          }
                        }
                      }
                    }
                  }
                }
                if (state.isLoadingMore) {
                  item {
                    Box(modifier = Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                      CircularProgressIndicator(color = DesktopCmtCrimson, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    }
                  }
                }
              }
            }
          }

          state.toastMessage?.let { msg ->
            Surface(
              color = Color.Black.copy(alpha = 0.85f),
              shape = CircleShape,
              modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
            ) {
              Text(msg, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
            }
            LaunchedEffect(msg) {
              kotlinx.coroutines.delay(2000L)
              controller.clearToast()
            }
          }
        }

        // Sticker / GIF sheet inline drawer
        AnimatedVisibility(visible = state.showStickerSheet) {
          DesktopGiflyPickerPanel(
            controller = chatController,
            apiClient = apiClient,
            accentColor = DesktopCmtCrimson,
            sendActionLabel = "Attach",
            onSendItem = { item, tab -> controller.attachGiflyMedia(item, tab) },
            onClose = { controller.closeStickerSheet() },
          )
        }

        HorizontalDivider(color = borderCrimson, thickness = 0.8.dp)

        // Docked Composer Bar (always visible)
        Column(modifier = Modifier.fillMaxWidth().background(sheetBg).padding(horizontal = 14.dp, vertical = 10.dp)) {
          val replyTarget = state.replyingToComment
          val editTarget = state.editingComment
          if (replyTarget != null || editTarget != null) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = if (editTarget != null) "Editing comment" else "Replying to @${replyTarget?.authorUsername}",
                color = DesktopCmtCrimson,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "Cancel",
                color = secondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable {
                  if (editTarget != null) controller.cancelEditComment() else controller.clearReplyTarget()
                },
              )
            }
          }

          val pendingMedia = state.pendingMedia
          if (pendingMedia != null) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(composerBg)
                .padding(8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              DesktopCommentMediaThumb(pendingMedia, apiClient, modifier = Modifier.size(56.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (pendingMedia.isPreparing) "Processing media..." else if (pendingMedia.transparentBg) "Transparent Sticker" else "Photo attached",
                  color = primaryText,
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.SemiBold,
                )
                if (pendingMedia.canToggleStickerCutout && !pendingMedia.isPreparing) {
                  Spacer(modifier = Modifier.height(4.dp))
                  Surface(
                    onClick = { controller.toggleStickerCutoutMode() },
                    shape = RoundedCornerShape(10.dp),
                    color = if (pendingMedia.transparentBg) DesktopCmtCrimson.copy(alpha = 0.16f) else Color.Transparent,
                    border = BorderStroke(1.dp, DesktopCmtCrimson.copy(alpha = 0.5f)),
                  ) {
                    Text(
                      text = if (pendingMedia.transparentBg) "Sticker Cutout ✓" else "Convert to Sticker",
                      color = DesktopCmtCrimson,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.SemiBold,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }
              }
              Surface(
                onClick = { controller.clearPendingMedia() },
                shape = CircleShape,
                color = DesktopCmtCrimson.copy(alpha = 0.16f),
                modifier = Modifier.size(28.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  DesktopCommentLucideIcon(DesktopCommentLucide.CLOSE_X, DesktopCmtCrimson, 13.dp)
                }
              }
            }
          }

          if (!state.canComment) {
            Surface(
              shape = RoundedCornerShape(22.dp),
              color = composerBg,
              border = BorderStroke(0.8.dp, borderCrimson),
              modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            ) {
              Text(
                text = "Comments are limited on this post",
                color = secondaryText,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
              )
            }
          } else {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              // Photo picker button (resize to photo or sticker cutout)
              Surface(
                onClick = {
                  val fd = FileDialog(null as Frame?, "Choose Image", FileDialog.LOAD)
                  fd.setFilenameFilter { _, name ->
                    val low = name.lowercase(Locale.US)
                    low.endsWith(".png") || low.endsWith(".jpg") || low.endsWith(".jpeg") || low.endsWith(".webp")
                  }
                  fd.isVisible = true
                  val dir = fd.directory
                  val fileName = fd.file
                  if (dir != null && fileName != null) {
                    controller.prepareImageFile(File(dir, fileName), asSticker = false)
                  }
                },
                shape = RoundedCornerShape(10.dp),
                color = composerBg,
                border = BorderStroke(1.dp, borderCrimson),
                modifier = Modifier.size(38.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  DesktopCommentLucideIcon(DesktopCommentLucide.IMAGE_PHOTO, secondaryText, 19.dp)
                }
              }

              // Sticker sheet toggle button
              Surface(
                onClick = { if (state.showStickerSheet) controller.closeStickerSheet() else controller.openStickerSheet() },
                shape = RoundedCornerShape(10.dp),
                color = if (state.showStickerSheet) DesktopCmtCrimson.copy(alpha = 0.2f) else composerBg,
                border = BorderStroke(1.dp, if (state.showStickerSheet) DesktopCmtCrimson else borderCrimson),
                modifier = Modifier.size(38.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  DesktopCommentLucideIcon(DesktopCommentLucide.STICKER_SMILE, if (state.showStickerSheet) DesktopCmtCrimson else secondaryText, 19.dp)
                }
              }

              // Text field pill + Middle Gold Star button inside
              Surface(
                shape = RoundedCornerShape(22.dp),
                color = composerBg,
                border = BorderStroke(1.dp, borderCrimson),
                modifier = Modifier.weight(1f).heightIn(min = 42.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(modifier = Modifier.weight(1f)) {
                    if (state.composerText.isEmpty()) {
                      Text(
                        text = if (pendingMedia != null) "Add a caption..." else "Add a comment...",
                        color = secondaryText,
                        fontSize = 13.5.sp,
                      )
                    }
                    BasicTextField(
                      value = state.composerText,
                      onValueChange = { controller.updateComposerText(it) },
                      textStyle = MaterialTheme.typography.bodyMedium.copy(color = primaryText, fontSize = 13.5.sp),
                      cursorBrush = SolidColor(DesktopCmtCrimson),
                      modifier = Modifier.fillMaxWidth(),
                    )
                  }
                  Spacer(modifier = Modifier.width(6.dp))
                  Box(
                    modifier = Modifier
                      .size(28.dp)
                      .clip(CircleShape)
                      .clickable { controller.openStarGiftFlow() },
                    contentAlignment = Alignment.Center,
                  ) {
                    DesktopCommentLucideIcon(DesktopCommentLucide.STAR, DesktopCmtGold, 20.dp)
                  }
                }
              }

              // Right crimson Send pill button
              val canSend = state.composerText.isNotBlank() || (pendingMedia != null && !pendingMedia.isPreparing)
              Surface(
                onClick = { if (canSend) controller.submitComposer() },
                shape = CircleShape,
                color = if (canSend) DesktopCmtCrimson else DesktopCmtCrimson.copy(alpha = 0.45f),
                modifier = Modifier.size(42.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  DesktopCommentLucideIcon(DesktopCommentLucide.SEND_PLANE, Color.White, 19.dp)
                }
              }
            }
          }
        }
      }
    }
  }

  // Full-screen media viewer dialog
  val fsUrl = state.fullScreenMediaUrl
  if (!fsUrl.isNullOrBlank()) {
    Dialog(
      onDismissRequest = { controller.closeFullScreenMedia() },
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.92f))
          .clickable { controller.closeFullScreenMedia() },
        contentAlignment = Alignment.Center,
      ) {
        if (state.fullScreenMediaTransparent) {
          DesktopAnimatedGiflyMedia(
            apiClient = apiClient,
            url = fsUrl,
            contentDescription = "Media preview",
            modifier = Modifier.size(340.dp),
          )
        } else {
          DesktopCommentNetworkImage(
            apiClient = apiClient,
            urlOrPath = fsUrl,
            modifier = Modifier.fillMaxSize(0.84f),
          )
        }
        Surface(
          onClick = { controller.closeFullScreenMedia() },
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.18f),
          modifier = Modifier.align(Alignment.TopEnd).padding(24.dp).size(42.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            DesktopCommentLucideIcon(DesktopCommentLucide.CLOSE_X, Color.White, 18.dp)
          }
        }
      }
    }
  }

  // Report dialog
  val reportTarget = state.reportTargetComment
  if (reportTarget != null) {
    Dialog(onDismissRequest = { controller.dismissReportDialog() }) {
      Surface(shape = RoundedCornerShape(18.dp), color = sheetBg, border = BorderStroke(1.dp, borderCrimson)) {
        Column(modifier = Modifier.width(340.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Report comment", color = primaryText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
          listOf("Spam", "Harassment", "Hate speech", "Inappropriate media", "Scam").forEach { reason ->
            OutlinedButton(
              onClick = { controller.submitReport(reportTarget, reason) },
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
            ) {
              Text(reason, color = primaryText)
            }
          }
          OutlinedButton(
            onClick = { controller.dismissReportDialog() },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
          ) {
            Text("Cancel", color = secondaryText)
          }
        }
      }
    }
  }
}

@Composable
private fun DesktopCommentItemRow(
  comment: DesktopFeedComment,
  postIsOwner: Boolean,
  isNested: Boolean,
  showConnectorDown: Boolean,
  isTranslating: Boolean,
  showOriginal: Boolean,
  isDark: Boolean,
  primaryText: Color,
  secondaryText: Color,
  apiClient: DesktopApiClient,
  onReply: () -> Unit,
  onToggleLike: () -> Unit,
  onToggleFollow: () -> Unit,
  onTogglePin: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  onReport: () -> Unit,
  onTranslate: () -> Unit,
  onOpenProfile: () -> Unit,
  onOpenMedia: (String, Boolean) -> Unit,
) {
  var showMenu by remember(comment.commentId) { mutableStateOf(false) }
  val clipboard = LocalClipboardManager.current
  val connectorColor = DesktopCmtCrimson.copy(alpha = 0.45f)
  val indent = if (isNested) ((comment.depth.coerceIn(1, 3)) * 34).dp else 0.dp

  Box(modifier = Modifier.fillMaxWidth().padding(start = indent)) {
    if (isNested) {
      Canvas(modifier = Modifier.matchParentSize()) {
        val lineX = -18.dp.toPx()
        val midY = 18.dp.toPx()
        val p = Path().apply {
          moveTo(lineX, -12.dp.toPx())
          lineTo(lineX, midY - 6.dp.toPx())
          quadraticBezierTo(lineX, midY, lineX + 10.dp.toPx(), midY)
          lineTo(2.dp.toPx(), midY)
        }
        drawPath(p, connectorColor, style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
        if (showConnectorDown) {
          drawLine(connectorColor, Offset(lineX, midY - 6.dp.toPx()), Offset(lineX, size.height + 12.dp.toPx()), strokeWidth = 1.4.dp.toPx())
        }
      }
    }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
      // Avatar + '+' quick follow badge
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(if (isNested) 34.dp else 40.dp)) {
          Box(
            modifier = Modifier
              .size(if (isNested) 32.dp else 38.dp)
              .clip(CircleShape)
              .background(DesktopCmtCrimson.copy(alpha = 0.14f))
              .clickable(onClick = onOpenProfile),
            contentAlignment = Alignment.Center,
          ) {
            DesktopChatAvatar(
              avatarUrl = comment.authorAvatarUrl,
              fallbackName = comment.authorFullName.ifBlank { comment.authorUsername },
              apiClient = apiClient,
              size = if (isNested) 32.dp else 38.dp,
            )
          }
          if (!comment.isOwnComment && !comment.isFollowingAuthor) {
            Box(
              modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(16.dp)
                .clip(CircleShape)
                .background(DesktopCmtCrimson)
                .border(1.dp, Color.White, CircleShape)
                .clickable(onClick = onToggleFollow),
              contentAlignment = Alignment.Center,
            ) {
              DesktopCommentLucideIcon(DesktopCommentLucide.PLUS, Color.White, 9.dp)
            }
          }
        }
        if (showConnectorDown && !isNested) {
          Box(
            modifier = Modifier
              .padding(top = 4.dp)
              .width(1.5.dp)
              .height(28.dp)
              .background(connectorColor),
          )
        }
      }

      Spacer(modifier = Modifier.width(10.dp))

      Column(modifier = Modifier.weight(1f)) {
        // Author handle + Verified + Time + Pinned/Sync chips
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Text(
            text = comment.authorUsername.ifBlank { comment.authorFullName },
            color = primaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable(onClick = onOpenProfile),
          )
          if (comment.authorVerified) {
            DesktopCommentLucideIcon(DesktopCommentLucide.VERIFIED, DesktopCmtCrimson, 13.dp)
          }
          Text(
            text = formatDesktopRelativeTime(comment.createdAtMs),
            color = secondaryText,
            fontSize = 11.5.sp,
          )
          if (comment.isPinned) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = DesktopCmtCrimson.copy(alpha = 0.16f),
            ) {
              Text(
                text = "Pinned",
                color = DesktopCmtCrimson,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
          if (comment.isEdited) {
            Text("Edited", color = secondaryText, fontSize = 10.5.sp)
          }
          if (comment.syncState == "pending") {
            DesktopCommentLucideIcon(DesktopCommentLucide.CLOCK, secondaryText, 11.dp)
          }
        }

        // Star Gift animated 3D Star card with red Telefam wording
        if (comment.starGiftAmount > 0L) {
          Spacer(modifier = Modifier.height(6.dp))
          val starScaleDp = when {
            comment.starGiftAmount >= 10_000L -> 68.dp
            comment.starGiftAmount >= 1_000L -> 56.dp
            comment.starGiftAmount >= 100L -> 46.dp
            else -> 38.dp
          }
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = DesktopCmtCrimson.copy(alpha = if (isDark) 0.16f else 0.08f),
            border = BorderStroke(1.dp, DesktopCmtGold.copy(alpha = 0.55f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Desktop3DAnimatedStar(
                size = starScaleDp,
                starAmount = comment.starGiftAmount,
                animate3D = true,
                showSparkles = true,
              )
              Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                  Text(
                    text = "Telefam",
                    color = DesktopCmtCrimson,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                  )
                  Text(
                    text = "${DesktopStarsCatalog.formatComma(comment.starGiftAmount)} Stars",
                    color = if (isDark) DesktopCmtGold else Color(0xFFA05B00),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
                if (comment.starGiftSenderName.isNotBlank()) {
                  Text(
                    text = "From ${comment.starGiftSenderName}",
                    color = secondaryText,
                    fontSize = 11.sp,
                  )
                }
              }
            }
          }
        }

        val displayText = if (comment.translatedText.isNotBlank() && !showOriginal) comment.translatedText else comment.text
        if (displayText.isNotBlank()) {
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = displayText,
            color = primaryText,
            fontSize = 13.5.sp,
            lineHeight = 18.sp,
          )
        }

        if (isTranslating) {
          Spacer(modifier = Modifier.height(3.dp))
          Text("Translating...", color = DesktopCmtCrimson, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        } else if (comment.translatedText.isNotBlank()) {
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = if (showOriginal) "See translation" else "Show original",
            color = DesktopCmtCrimson,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable(onClick = onTranslate),
          )
        }

        // Attached media (autoplaying transparent sticker/GIF or clickable photo)
        val mediaSrc = comment.mediaUrl.ifBlank { comment.localMediaPath }
        if (mediaSrc.isNotBlank()) {
          Spacer(modifier = Modifier.height(6.dp))
          val isAnimatedStickerOrGif = comment.transparentBg || comment.mediaType in listOf("sticker", "gif", "clip")
          Box(
            modifier = Modifier
              .size(if (isAnimatedStickerOrGif) 112.dp else 156.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable { onOpenMedia(mediaSrc, comment.transparentBg || comment.mediaType == "sticker") },
          ) {
            if (isAnimatedStickerOrGif && !mediaSrc.startsWith("/")) {
              DesktopAnimatedGiflyMedia(
                apiClient = apiClient,
                url = mediaSrc,
                contentDescription = comment.mediaType,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              DesktopCommentNetworkImage(
                apiClient = apiClient,
                urlOrPath = mediaSrc,
                modifier = Modifier.fillMaxSize(),
              )
            }
          }
        }

        // Action Bar: Heart + Count | Reply | ••• Menu
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onToggleLike)
              .padding(end = 10.dp, top = 2.dp, bottom = 2.dp),
          ) {
            DesktopCommentLucideIcon(
              kind = if (comment.isLiked) DesktopCommentLucide.HEART_FILLED else DesktopCommentLucide.HEART,
              tint = if (comment.isLiked) DesktopCmtCrimson else secondaryText,
              size = 15.dp,
            )
            Text(
              text = SharedFeedMath.formatCompactCount(comment.likesCount),
              color = if (comment.isLiked) DesktopCmtCrimson else secondaryText,
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
            )
          }

          Text(
            text = "Reply",
            color = secondaryText,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onReply)
              .padding(horizontal = 8.dp, vertical = 2.dp),
          )

          Spacer(modifier = Modifier.weight(1f))

          Box {
            Box(
              modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable { showMenu = true },
              contentAlignment = Alignment.Center,
            ) {
              DesktopCommentLucideIcon(DesktopCommentLucide.MORE_DOTS, secondaryText, 16.dp)
            }

            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
              if (comment.text.isNotBlank()) {
                DropdownMenuItem(
                  text = { Text("Copy") },
                  leadingIcon = { DesktopCommentLucideIcon(DesktopCommentLucide.COPY, primaryText, 15.dp) },
                  onClick = {
                    showMenu = false
                    clipboard.setText(AnnotatedString(comment.text))
                  },
                )
                DropdownMenuItem(
                  text = { Text(if (comment.translatedText.isNotBlank() && !showOriginal) "Show original" else "Translate") },
                  leadingIcon = { DesktopCommentLucideIcon(DesktopCommentLucide.TRANSLATE, primaryText, 15.dp) },
                  onClick = {
                    showMenu = false
                    onTranslate()
                  },
                )
              }
              if (postIsOwner && comment.parentCommentId.isBlank()) {
                DropdownMenuItem(
                  text = { Text(if (comment.isPinned) "Unpin" else "Pin") },
                  leadingIcon = { DesktopCommentLucideIcon(DesktopCommentLucide.PIN, DesktopCmtCrimson, 15.dp) },
                  onClick = {
                    showMenu = false
                    onTogglePin()
                  },
                )
              }
              if (comment.isOwnComment) {
                if (comment.text.isNotBlank()) {
                  DropdownMenuItem(
                    text = { Text("Edit") },
                    leadingIcon = { DesktopCommentLucideIcon(DesktopCommentLucide.PENCIL, primaryText, 15.dp) },
                    onClick = {
                      showMenu = false
                      onEdit()
                    },
                  )
                }
                DropdownMenuItem(
                  text = { Text("Delete", color = DesktopCmtCrimson) },
                  leadingIcon = { DesktopCommentLucideIcon(DesktopCommentLucide.TRASH, DesktopCmtCrimson, 15.dp) },
                  onClick = {
                    showMenu = false
                    onDelete()
                  },
                )
              } else {
                if (postIsOwner) {
                  DropdownMenuItem(
                    text = { Text("Delete", color = DesktopCmtCrimson) },
                    leadingIcon = { DesktopCommentLucideIcon(DesktopCommentLucide.TRASH, DesktopCmtCrimson, 15.dp) },
                    onClick = {
                      showMenu = false
                      onDelete()
                    },
                  )
                }
                DropdownMenuItem(
                  text = { Text("Report", color = DesktopCmtCrimson) },
                  leadingIcon = { DesktopCommentLucideIcon(DesktopCommentLucide.FLAG, DesktopCmtCrimson, 15.dp) },
                  onClick = {
                    showMenu = false
                    onReport()
                  },
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DesktopCommentMediaThumb(
  pending: DesktopCommentPendingMedia,
  apiClient: DesktopApiClient,
  modifier: Modifier = Modifier,
) {
  val src = pending.localFilePath.ifBlank { pending.mediaUrl }
  Box(modifier = modifier.clip(RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
    if (pending.isPreparing) {
      CircularProgressIndicator(color = DesktopCmtCrimson, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
    } else if (src.startsWith("/") || File(src).exists()) {
      DesktopCommentNetworkImage(apiClient = apiClient, urlOrPath = src, modifier = Modifier.fillMaxSize())
    } else {
      DesktopAnimatedGiflyMedia(apiClient = apiClient, url = src, contentDescription = pending.mediaType, modifier = Modifier.fillMaxSize())
    }
  }
}

@Composable
private fun DesktopCommentNetworkImage(
  apiClient: DesktopApiClient,
  urlOrPath: String,
  modifier: Modifier = Modifier,
) {
  var bmp by remember(urlOrPath) { mutableStateOf<ImageBitmap?>(null) }
  LaunchedEffect(urlOrPath) {
    bmp = withContext(Dispatchers.IO) {
      val local = File(urlOrPath)
      val bytes = if (local.exists()) {
        runCatching { local.readBytes() }.getOrNull()
      } else {
        apiClient.downloadMediaBytes(urlOrPath)
      }
      bytes?.let { b -> runCatching { SkiaImage.makeFromEncoded(b).toComposeImageBitmap() }.getOrNull() }
    }
  }
  if (bmp != null) {
    Image(
      bitmap = bmp!!,
      contentDescription = "Comment media",
      contentScale = ContentScale.Fit,
      modifier = modifier,
    )
  } else {
    Box(modifier = modifier.background(Color.White.copy(alpha = 0.06f)))
  }
}

private fun formatDesktopRelativeTime(createdAtMs: Long): String {
  if (createdAtMs <= 0L) return "now"
  val diff = (System.currentTimeMillis() - createdAtMs).coerceAtLeast(0L)
  val mins = diff / 60_000L
  val hrs = diff / 3_600_000L
  val days = diff / 86_400_000L
  return when {
    mins < 1L -> "now"
    hrs < 1L -> "${mins}m"
    days < 1L -> "${hrs}h"
    days < 7L -> "${days}d"
    else -> "${days / 7L}w"
  }
}
