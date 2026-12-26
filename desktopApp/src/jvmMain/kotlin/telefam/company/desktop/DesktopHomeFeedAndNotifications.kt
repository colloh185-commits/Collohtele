package telefam.company.desktop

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
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import telefam.company.shared.SharedFeedMath
import telefam.company.shared.SharedFeedTab
import telefam.company.shared.SharedPostMode
import telefam.company.shared.SharedPostPrivacy
import telefam.company.shared.SharedPostRules
import telefam.company.shared.SharedSongTrack
import telefam.company.shared.TelefamContactsRules
import java.util.Locale

private val HomeBrandCrimson = Color(0xFFE31B23)

@Composable
internal fun DesktopHomeBrandTopHeader(
  isDark: Boolean,
  unreadNotificationsCount: Long,
  themeLabel: String,
  onSearchClick: () -> Unit,
  onNotificationsClick: () -> Unit,
  onContactsClick: () -> Unit,
  onToggleTheme: () -> Unit,
) {
  val iconSurfaceBg = if (isDark) Color(0xFF1F242E) else Color(0xFFF3F4F6)
  val iconTint = MaterialTheme.colorScheme.onSurface
  Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Brand Crimson Paper-Plane Emblem + Two-Tone Wordmark
      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(RoundedCornerShape(11.dp))
          .background(HomeBrandCrimson),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.size(22.dp)) {
          val w = size.width
          val h = size.height
          val plane = Path().apply {
            moveTo(w * 0.88f, h * 0.14f)
            lineTo(w * 0.10f, h * 0.48f)
            lineTo(w * 0.44f, h * 0.60f)
            lineTo(w * 0.56f, h * 0.90f)
            close()
          }
          drawPath(
            plane,
            Color.White,
            style = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
          drawLine(
            color = Color.White,
            start = Offset(w * 0.44f, h * 0.60f),
            end = Offset(w * 0.84f, h * 0.18f),
            strokeWidth = w * 0.085f,
            cap = StrokeCap.Round,
          )
        }
      }
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = buildAnnotatedString {
          withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.ExtraBold)) {
            append("Tele")
          }
          withStyle(SpanStyle(color = HomeBrandCrimson, fontWeight = FontWeight.ExtraBold)) {
            append("fam")
          }
        },
        fontSize = 22.sp,
      )

      Spacer(modifier = Modifier.weight(1f))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          onClick = onSearchClick,
          shape = CircleShape,
          color = iconSurfaceBg,
          modifier = Modifier.size(40.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            DesktopSvgIcon(DesktopIconKind.SEARCH, iconTint, 19.dp)
          }
        }

        Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
          Surface(
            onClick = onNotificationsClick,
            shape = CircleShape,
            color = iconSurfaceBg,
            modifier = Modifier.size(40.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              DesktopSvgIcon(DesktopIconKind.BELL, iconTint, 19.dp)
            }
          }
          if (unreadNotificationsCount > 0L) {
            val badgeText = if (unreadNotificationsCount > 99L) "99+" else unreadNotificationsCount.toString()
            Box(
              modifier = Modifier
                .align(Alignment.TopEnd)
                .clip(RoundedCornerShape(10.dp))
                .background(HomeBrandCrimson)
                .padding(horizontal = 5.dp, vertical = 1.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = badgeText,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }

        Surface(
          onClick = onContactsClick,
          shape = CircleShape,
          color = iconSurfaceBg,
          modifier = Modifier.size(40.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            DesktopSvgIcon(DesktopIconKind.CONTACTS, iconTint, 19.dp)
          }
        }

        Surface(
          onClick = onToggleTheme,
          shape = RoundedCornerShape(16.dp),
          color = iconSurfaceBg,
        ) {
          Text(
            text = themeLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
          )
        }
      }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
  }
}

@Composable
internal fun DesktopNetworkErrorPanel(
  message: String,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier = Modifier
        .size(64.dp)
        .clip(CircleShape)
        .background(HomeBrandCrimson.copy(alpha = 0.12f)),
      contentAlignment = Alignment.Center,
    ) {
      DesktopCommentLucideIcon(DesktopCommentLucide.WIFI_OFF, HomeBrandCrimson, 30.dp)
    }
    Text(
      text = "Unable to reach server",
      color = MaterialTheme.colorScheme.onBackground,
      fontWeight = FontWeight.Bold,
      fontSize = 17.sp,
      textAlign = TextAlign.Center,
    )
    if (message.isNotBlank()) {
      Text(
        text = message,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.5.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 360.dp),
      )
    }
    Button(
      onClick = onRetry,
      shape = RoundedCornerShape(20.dp),
      colors = ButtonDefaults.buttonColors(containerColor = HomeBrandCrimson),
    ) {
      DesktopCommentLucideIcon(DesktopCommentLucide.REFRESH, Color.White, 16.dp)
      Spacer(modifier = Modifier.width(8.dp))
      Text("Retry", color = Color.White, fontWeight = FontWeight.SemiBold)
    }
  }
}

@Composable
internal fun DesktopVerifiedSealBadge(size: Dp = 15.dp) {
  Box(
    modifier = Modifier
      .size(size)
      .clip(CircleShape)
      .background(HomeBrandCrimson),
    contentAlignment = Alignment.Center,
  ) {
    DesktopSvgIcon(DesktopIconKind.CHECK, Color.White, size * 0.64f)
  }
}

@Composable
internal fun DesktopHomeFeedScreen(
  apiClient: DesktopApiClient,
  isDark: Boolean,
  items: List<DesktopFeedPost>,
  activeTab: SharedFeedTab,
  isLoading: Boolean,
  isLoadingMore: Boolean,
  networkError: String?,
  onSelectTab: (SharedFeedTab) -> Unit,
  onRefresh: () -> Unit,
  onLoadMore: () -> Unit,
  onCreatePost: () -> Unit,
  onOpenAuthorProfile: (String) -> Unit,
  onOpenGallery: (List<String>, Int) -> Unit,
  onCommentClick: (DesktopFeedPost) -> Unit,
  onToggleLike: (String) -> Unit,
  onToggleFavourite: (String) -> Unit,
  onToggleRepost: (String) -> Unit,
  onCopyShareLink: (DesktopFeedPost) -> Unit,
  onNotInterested: (String) -> Unit,
  onReport: (String, String) -> Unit,
  onMuteAuthor: (String, String) -> Unit,
  onBlockAuthor: (String, String) -> Unit,
  onEditOwnerPost: (DesktopFeedPost) -> Unit,
  onChangePostPrivacy: (String, String) -> Unit,
  onDeleteOwnerPost: (String) -> Unit,
  onTapHashtag: (String, SharedPostMode) -> Unit,
  onTapAudio: (SharedSongTrack, SharedPostMode) -> Unit,
  onPostViewed: (String) -> Unit = {},
) {
  val listState = rememberLazyListState()
  var menuPost by remember { mutableStateOf<DesktopFeedPost?>(null) }
  var menuDialogMode by remember { mutableStateOf("more") }
  var sharePost by remember { mutableStateOf<DesktopFeedPost?>(null) }

  LaunchedEffect(listState, items.size) {
    snapshotFlow {
      val layout = listState.layoutInfo
      val total = layout.totalItemsCount
      val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
      total to lastVisible
    }.collect { (total, lastVisible) ->
      if (total > 0 && lastVisible >= total - 3) {
        onLoadMore()
      }
    }
  }

  LaunchedEffect(listState, items) {
    if (items.isEmpty()) return@LaunchedEffect
    snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.index } }
      .collect { indices ->
        if (indices.isNotEmpty()) {
          kotlinx.coroutines.delay(450L)
          listState.layoutInfo.visibleItemsInfo.forEach { info ->
            items.getOrNull(info.index)?.let { onPostViewed(it.postId) }
          }
        }
      }
  }

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    // Tab selector bar (For You / Following + Refresh)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(SharedFeedTab.FOR_YOU, SharedFeedTab.FOLLOWING).forEach { tab ->
            val selected = tab == activeTab
            Surface(
              onClick = { onSelectTab(tab) },
              shape = RoundedCornerShape(18.dp),
              color = if (selected) HomeBrandCrimson else MaterialTheme.colorScheme.surface,
              border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Text(
                text = tab.label,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
              )
            }
          }
        }
        Spacer(modifier = Modifier.weight(1f))
        Surface(
          onClick = onRefresh,
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            DesktopCommentLucideIcon(
              kind = DesktopCommentLucide.REFRESH,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              size = 16.dp,
            )
          }
        }
      }
    }

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
      when {
        isLoading && items.isEmpty() -> {
          DesktopHomeFeedSkeletonList()
        }

        networkError != null && items.isEmpty() -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            DesktopNetworkErrorPanel(message = networkError, onRetry = onRefresh)
          }
        }

        items.isEmpty() -> {
          Column(
            modifier = Modifier.align(Alignment.Center).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "No posts yet",
              color = MaterialTheme.colorScheme.onBackground,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedButton(onClick = onRefresh, shape = RoundedCornerShape(20.dp)) {
                Text("Retry")
              }
              Button(
                onClick = onCreatePost,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HomeBrandCrimson),
              ) {
                Text("Post", color = Color.White)
              }
            }
          }
        }

        else -> {
          LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize(),
          ) {
            items(items, key = { it.postId }) { item ->
              DesktopHomePostCard(
                apiClient = apiClient,
                isDark = isDark,
                item = item,
                onOpenAuthorProfile = { onOpenAuthorProfile(item.authorUserId) },
                onOpenMore = {
                  menuDialogMode = "more"
                  menuPost = item
                },
                onOpenGallery = { idx -> onOpenGallery(item.photoUrls, idx) },
                onToggleLike = { onToggleLike(item.postId) },
                onCommentClick = { onCommentClick(item) },
                onShareClick = { sharePost = item },
                onToggleBookmark = { onToggleFavourite(item.postId) },
                onTapHashtag = { tag -> onTapHashtag(tag, item.mode) },
                onTapAudio = { song -> onTapAudio(song, item.mode) },
              )
            }
            if (isLoadingMore) {
              item(key = "home_loading_more") {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                  DesktopTricolorSpinner(size = 28.dp)
                }
              }
            }
          }
        }
      }
    }
  }

  val targetShare = sharePost
  if (targetShare != null) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.55f))
        .clickable { sharePost = null },
      contentAlignment = Alignment.Center,
    ) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.width(340.dp).clickable(enabled = false) {},
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Share", fontWeight = FontWeight.Bold, fontSize = 17.sp)
          DesktopDialogButton("Copy link") {
            onCopyShareLink(targetShare)
            sharePost = null
          }
          DesktopDialogButton(if (targetShare.isReposted) "Remove repost" else "Repost") {
            onToggleRepost(targetShare.postId)
            sharePost = null
          }
          DesktopDialogButton("Cancel") { sharePost = null }
        }
      }
    }
  }

  val targetMore = menuPost
  if (targetMore != null) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.55f))
        .clickable { menuPost = null },
      contentAlignment = Alignment.Center,
    ) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.width(340.dp).clickable(enabled = false) {},
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          when (menuDialogMode) {
            "report" -> {
              Text("Report", fontWeight = FontWeight.Bold, fontSize = 17.sp)
              listOf("Spam", "Harassment", "Inappropriate content", "Misinformation").forEach { reason ->
                DesktopDialogButton(reason) {
                  onReport(targetMore.postId, reason)
                  menuPost = null
                }
              }
            }

            "privacy" -> {
              Text("Post privacy", fontWeight = FontWeight.Bold, fontSize = 17.sp)
              val activePriv = SharedPostPrivacy.fromApi(targetMore.privacy)
              telefam.company.shared.SharedPostPrivacy.entries.forEach { privOpt ->
                val mark = if (privOpt == activePriv) " ✓" else ""
                DesktopDialogButton("${privOpt.label}$mark") {
                  onChangePostPrivacy(targetMore.postId, privOpt.apiValue)
                  menuPost = null
                }
              }
            }

            else -> {
              Text("Options", fontWeight = FontWeight.Bold, fontSize = 17.sp)
              DesktopDialogButton(if (targetMore.isReposted) "Remove repost" else "Repost") {
                onToggleRepost(targetMore.postId)
                menuPost = null
              }
              DesktopDialogButton("Not interested") {
                onNotInterested(targetMore.postId)
                menuPost = null
              }
              DesktopDialogButton("Report") { menuDialogMode = "report" }
              if (targetMore.isOwner) {
                val activePriv = SharedPostPrivacy.fromApi(targetMore.privacy)
                DesktopDialogButton("Privacy (${activePriv.label})") { menuDialogMode = "privacy" }
                DesktopDialogButton("Edit post") {
                  val p = targetMore
                  menuPost = null
                  onEditOwnerPost(p)
                }
                DesktopDialogButton("Delete post") {
                  onDeleteOwnerPost(targetMore.postId)
                  menuPost = null
                }
              } else {
                DesktopDialogButton("Mute @${targetMore.authorUsername}") {
                  onMuteAuthor(targetMore.postId, targetMore.authorUserId)
                  menuPost = null
                }
                DesktopDialogButton("Block @${targetMore.authorUsername}") {
                  onBlockAuthor(targetMore.postId, targetMore.authorUserId)
                  menuPost = null
                }
              }
            }
          }
          DesktopDialogButton("Cancel") { menuPost = null }
        }
      }
    }
  }
}

@Composable
private fun DesktopHomeFeedSkeletonList() {
  val inf = rememberInfiniteTransition()
  val alpha by inf.animateFloat(
    initialValue = 0.35f,
    targetValue = 0.78f,
    animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
  )
  val bone = MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha)
  LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier.fillMaxSize(),
  ) {
    items(3) { idx ->
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(modifier = Modifier.size(42.dp).clip(CircleShape).background(bone))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Box(modifier = Modifier.width(140.dp).height(13.dp).clip(RoundedCornerShape(6.dp)).background(bone))
              Box(modifier = Modifier.width(100.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(bone))
            }
          }
          Box(modifier = Modifier.fillMaxWidth(0.85f).height(14.dp).clip(RoundedCornerShape(6.dp)).background(bone))
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(if (idx == 1) 110.dp else 210.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(bone),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesktopHomePostCard(
  apiClient: DesktopApiClient,
  isDark: Boolean,
  item: DesktopFeedPost,
  onOpenAuthorProfile: () -> Unit,
  onOpenMore: () -> Unit,
  onOpenGallery: (Int) -> Unit,
  onToggleLike: () -> Unit,
  onCommentClick: () -> Unit,
  onShareClick: () -> Unit,
  onToggleBookmark: () -> Unit,
  onTapHashtag: (String) -> Unit,
  onTapAudio: (SharedSongTrack) -> Unit,
) {
  val scope = rememberCoroutineScope()
  val cardBorderColor = if (isDark) Color(0xFF262A34) else Color(0xFFE5E7EB)
  val cardBg = if (isDark) Color(0xFF14161B) else Color.White
  val deviceLang = remember { Locale.getDefault().language.ifBlank { "en" } }

  var translatedText by remember(item.postId) { mutableStateOf<String?>(null) }
  var showTranslated by remember(item.postId) { mutableStateOf(false) }
  var isTranslating by remember(item.postId) { mutableStateOf(false) }
  var isTextExpanded by remember(item.postId) { mutableStateOf(false) }
  var textOverflowDetected by remember(item.postId) { mutableStateOf(false) }

  val rawBody = when {
    item.mode == SharedPostMode.TEXT -> item.textContent.ifBlank { item.caption }
    else -> item.caption.ifBlank { item.textContent }
  }.trim()
  val displayText = if (showTranslated && !translatedText.isNullOrBlank()) translatedText!! else rawBody

  val triggerTranslate: () -> Unit = {
    if (showTranslated) {
      showTranslated = false
    } else if (!translatedText.isNullOrBlank()) {
      showTranslated = true
    } else if (!isTranslating && rawBody.isNotBlank()) {
      isTranslating = true
      scope.launch {
        val res = withContext(Dispatchers.IO) {
          apiClient.translatePost(item.postId, deviceLang)
        }
        isTranslating = false
        if (res is DesktopApiOutcome.Ok && res.data.translatedText.isNotBlank()) {
          translatedText = res.data.translatedText
          showTranslated = true
        }
      }
    }
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardBg,
    border = BorderStroke(1.dp, cardBorderColor),
    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      // Author Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (isDark) Color(0xFF232732) else Color(0xFFF3F4F6))
            .clickable(onClick = onOpenAuthorProfile),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = TelefamContactsRules.initialsFor(item.authorFullName, item.authorUsername),
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
          )
          if (item.authorAvatarUrl.isNotBlank()) {
            DesktopRemoteCachedImage(
              apiClient = apiClient,
              pathOrUrl = item.authorAvatarUrl,
              modifier = Modifier.fillMaxSize(),
              contentScale = ContentScale.Crop,
              fallback = {},
            )
          }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).clickable(onClick = onOpenAuthorProfile)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = item.authorFullName.ifBlank { item.authorUsername },
              color = MaterialTheme.colorScheme.onSurface,
              fontWeight = FontWeight.Bold,
              fontSize = 15.5.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (item.isVerifiedAuthor) {
              DesktopVerifiedSealBadge(size = 15.dp)
            }
          }
          val relTime = remember(item.createdAtMs) {
            SharedFeedMath.formatRelativeTime(item.createdAtMs, System.currentTimeMillis())
          }
          val priv = SharedPostPrivacy.fromApi(item.privacy)
          val metaText = if (relTime.isNotBlank()) "$relTime · ${priv.label}" else priv.label
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Text(
              text = metaText,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 12.5.sp,
            )
            val privIcon = when (priv) {
              SharedPostPrivacy.PUBLIC -> DesktopIconKind.GLOBE
              SharedPostPrivacy.FRIENDS -> DesktopIconKind.FRIENDS_GROUP
              SharedPostPrivacy.PRIVATE -> DesktopIconKind.LOCK
              SharedPostPrivacy.SUBSCRIBERS -> DesktopIconKind.FRIENDS_GROUP
            }
            DesktopSvgIcon(privIcon, MaterialTheme.colorScheme.onSurfaceVariant, 12.5.dp)
          }
        }
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onOpenMore),
          contentAlignment = Alignment.Center,
        ) {
          DesktopSvgIcon(DesktopIconKind.MORE_DOTS, MaterialTheme.colorScheme.onSurfaceVariant, 18.dp)
        }
      }

      // Text / Caption body
      if (item.mode == SharedPostMode.TEXT && !SharedPostRules.isPlainTheme(item.themeId)) {
        val theme = SharedPostRules.themes.firstOrNull { it.id == item.themeId } ?: SharedPostRules.themes.first()
        DesktopPostThemeCanvas(
          theme = theme,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 240.dp)
            .clip(RoundedCornerShape(16.dp)),
        ) {
          val ink = if (theme.isLightInk) Color.White else Color(0xFF1A1C1E)
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 240.dp)
              .padding(22.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = displayText,
              style = desktopPostTextStyle(item.fontOption, ink).copy(
                fontSize = 22.sp,
                textAlign = TextAlign.Center,
              ),
              maxLines = if (isTextExpanded) Int.MAX_VALUE else 5,
              overflow = TextOverflow.Ellipsis,
              onTextLayout = { res ->
                if (res.hasVisualOverflow) textOverflowDetected = true
              },
            )
          }
        }
        val canExpand = textOverflowDetected || isTextExpanded || displayText.length > 140 || displayText.count { it == '\n' } >= 4
        if (rawBody.isNotBlank()) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (canExpand) {
              Text(
                text = if (isTextExpanded) "Read less" else "Read more",
                color = HomeBrandCrimson,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .clickable { isTextExpanded = !isTextExpanded }
                  .padding(vertical = 2.dp),
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(enabled = !isTranslating, onClick = triggerTranslate)
                .padding(vertical = 2.dp, horizontal = 2.dp),
            ) {
              DesktopCommentLucideIcon(DesktopCommentLucide.TRANSLATE, HomeBrandCrimson, 14.dp)
              Text(
                text = when {
                  isTranslating -> "Translating..."
                  showTranslated -> "See original"
                  else -> "Translate"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      } else if (rawBody.isNotBlank()) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
          Text(
            text = displayText,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            lineHeight = 21.5.sp,
            maxLines = if (isTextExpanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { res ->
              if (res.hasVisualOverflow) textOverflowDetected = true
            },
          )
          val canExpand = textOverflowDetected || isTextExpanded || displayText.length > 180 || displayText.count { it == '\n' } >= 4
          Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (canExpand) {
              Text(
                text = if (isTextExpanded) "Read less" else "Read more",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .clickable { isTextExpanded = !isTextExpanded }
                  .padding(vertical = 2.dp),
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(enabled = !isTranslating, onClick = triggerTranslate)
                .padding(vertical = 2.dp),
            ) {
              DesktopCommentLucideIcon(DesktopCommentLucide.TRANSLATE, HomeBrandCrimson, 14.dp)
              Text(
                text = when {
                  isTranslating -> "Translating..."
                  showTranslated -> "See original"
                  else -> "Translate"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }

      // Photos (adaptive single photo, 2-up, 3-up, >3 horizontal 4-tile grid strip with +N)
      if (item.photoUrls.isNotEmpty()) {
        val urls = item.photoUrls
        when (urls.size) {
          1 -> {
            val dim = item.photoSizes.firstOrNull()
            val ratio = SharedFeedMath.computeAdaptivePhotoRatio(
              width = dim?.width ?: item.mediaWidth,
              height = dim?.height ?: item.mediaHeight,
            )
            DesktopHomePhotoTile(
              apiClient = apiClient,
              url = urls.first(),
              modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(ratio)
                .clip(RoundedCornerShape(14.dp)),
              onClick = { onOpenGallery(0) },
            )
          }

          2 -> {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              urls.forEachIndexed { idx, url ->
                DesktopHomePhotoTile(
                  apiClient = apiClient,
                  url = url,
                  modifier = Modifier
                    .weight(1f)
                    .aspectRatio(0.92f)
                    .clip(RoundedCornerShape(12.dp)),
                  onClick = { onOpenGallery(idx) },
                )
              }
            }
          }

          3 -> {
            Row(
              modifier = Modifier.fillMaxWidth().height(260.dp),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              DesktopHomePhotoTile(
                apiClient = apiClient,
                url = urls[0],
                modifier = Modifier
                  .weight(1.1f)
                  .fillMaxHeight()
                  .clip(RoundedCornerShape(12.dp)),
                onClick = { onOpenGallery(0) },
              )
              Column(
                modifier = Modifier.weight(0.9f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                DesktopHomePhotoTile(
                  apiClient = apiClient,
                  url = urls[1],
                  modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp)),
                  onClick = { onOpenGallery(1) },
                )
                DesktopHomePhotoTile(
                  apiClient = apiClient,
                  url = urls[2],
                  modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp)),
                  onClick = { onOpenGallery(2) },
                )
              }
            }
          }

          else -> {
            // > 3 photos: 4 horizontal grid tiles, 4th showing +N overflow opening sideways swipeable gallery
            val extraCount = urls.size - 4
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              for (idx in 0 until 4) {
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .aspectRatio(0.84f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onOpenGallery(idx) },
                ) {
                  DesktopHomePhotoTile(
                    apiClient = apiClient,
                    url = urls[idx],
                    modifier = Modifier.fillMaxSize(),
                    onClick = { onOpenGallery(idx) },
                  )
                  if (idx == 3 && extraCount > 0) {
                    Box(
                      modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.56f)),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = "+$extraCount",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      if (item.hashtags.isNotEmpty() || item.song != null) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          item.hashtags.forEach { tag ->
            Text(
              text = "#$tag",
              color = HomeBrandCrimson,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { onTapHashtag(tag) }
                .padding(vertical = 2.dp),
            )
          }
          val s = item.song
          if (s != null) {
            Surface(
              onClick = { onTapAudio(s) },
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.background,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                DesktopSvgIcon(DesktopIconKind.MUSIC, HomeBrandCrimson, 13.dp)
                Text(
                  text = "${s.title} · ${s.artist}",
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  fontSize = 12.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }

      // Action Footer matching screenshot (Like · Comment · Share · Bookmark)
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        DesktopHomeMetricAction(
          icon = if (item.isLiked) DesktopIconKind.HEART_FILLED else DesktopIconKind.HEART,
          tint = if (item.isLiked) HomeBrandCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
          countLabel = SharedFeedMath.formatCompactCount(item.likesCount),
          onClick = onToggleLike,
        )
        DesktopHomeMetricAction(
          icon = DesktopIconKind.COMMENT,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          countLabel = SharedFeedMath.formatCompactCount(item.commentsCount),
          onClick = onCommentClick,
        )
        DesktopHomeMetricAction(
          icon = DesktopIconKind.SHARE_ARROW,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          countLabel = SharedFeedMath.formatCompactCount(item.sharesCount),
          onClick = onShareClick,
        )
        DesktopHomeMetricAction(
          icon = if (item.isFavourited) DesktopIconKind.BOOKMARK_FILLED else DesktopIconKind.BOOKMARK,
          tint = if (item.isFavourited) HomeBrandCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
          countLabel = SharedFeedMath.formatCompactCount(item.favouritesCount),
          onClick = onToggleBookmark,
        )
      }
    }
  }
}

@Composable
private fun DesktopHomePhotoTile(
  apiClient: DesktopApiClient,
  url: String,
  modifier: Modifier,
  onClick: () -> Unit,
) {
  Box(
    modifier = modifier
      .background(MaterialTheme.colorScheme.background)
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    DesktopRemoteCachedImage(
      apiClient = apiClient,
      pathOrUrl = url,
      modifier = Modifier.fillMaxSize(),
      contentScale = ContentScale.Crop,
      fallback = {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)))
      },
    )
  }
}

@Composable
private fun DesktopHomeMetricAction(
  icon: DesktopIconKind,
  tint: Color,
  countLabel: String,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    DesktopSvgIcon(icon, tint, 19.dp)
    Text(
      text = countLabel,
      color = tint,
      fontSize = 13.sp,
      fontWeight = FontWeight.Medium,
    )
  }
}

@Composable
internal fun DesktopPhotoGalleryModal(
  apiClient: DesktopApiClient,
  photoUrls: List<String>,
  initialIndex: Int,
  onDismiss: () -> Unit,
) {
  var currentIndex by remember(photoUrls, initialIndex) {
    mutableIntStateOf(initialIndex.coerceIn(0, (photoUrls.size - 1).coerceAtLeast(0)))
  }
  var zoomScale by remember(currentIndex) { mutableFloatStateOf(1f) }
  val focusRequester = remember { FocusRequester() }

  LaunchedEffect(Unit) {
    runCatching { focusRequester.requestFocus() }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black)
      .focusRequester(focusRequester)
      .focusable()
      .onPreviewKeyEvent { ev ->
        if (ev.type == KeyEventType.KeyDown) {
          when (ev.key) {
            Key.Escape -> {
              onDismiss()
              true
            }
            Key.DirectionLeft -> {
              if (currentIndex > 0) currentIndex--
              true
            }
            Key.DirectionRight -> {
              if (currentIndex < photoUrls.lastIndex) currentIndex++
              true
            }
            else -> false
          }
        } else {
          false
        }
      },
  ) {
    val activeUrl = photoUrls.getOrNull(currentIndex).orEmpty()
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 64.dp, vertical = 68.dp),
      contentAlignment = Alignment.Center,
    ) {
      DesktopRemoteCachedImage(
        apiClient = apiClient,
        pathOrUrl = activeUrl,
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer(
            scaleX = zoomScale,
            scaleY = zoomScale,
          ),
        contentScale = ContentScale.Fit,
        fallback = {},
      )
    }

    // Top controls bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .align(Alignment.TopCenter)
        .padding(18.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.16f),
      ) {
        Text(
          text = "${currentIndex + 1} / ${photoUrls.size.coerceAtLeast(1)}",
          color = Color.White,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
      }
      Spacer(modifier = Modifier.weight(1f))
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          onClick = { zoomScale = (zoomScale - 0.5f).coerceIn(1f, 3f) },
          shape = RoundedCornerShape(14.dp),
          color = Color.White.copy(alpha = 0.16f),
        ) {
          Text("−", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
        }
        Surface(
          onClick = { zoomScale = if (zoomScale > 1.05f) 1f else 2f },
          shape = RoundedCornerShape(14.dp),
          color = Color.White.copy(alpha = 0.16f),
        ) {
          Text("${String.format(Locale.US, "%.1f", zoomScale)}x", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
        }
        Surface(
          onClick = { zoomScale = (zoomScale + 0.5f).coerceIn(1f, 3f) },
          shape = RoundedCornerShape(14.dp),
          color = Color.White.copy(alpha = 0.16f),
        ) {
          Text("+", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
        }
        Spacer(modifier = Modifier.width(6.dp))
        Surface(
          onClick = onDismiss,
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.18f),
          modifier = Modifier.size(38.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            DesktopSvgIcon(DesktopIconKind.CLOSE, Color.White, 18.dp)
          }
        }
      }
    }

    if (currentIndex > 0) {
      Surface(
        onClick = { currentIndex-- },
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.18f),
        modifier = Modifier.align(Alignment.CenterStart).padding(start = 18.dp).size(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          DesktopSvgIcon(DesktopIconKind.BACK_ARROW, Color.White, 20.dp)
        }
      }
    }

    if (currentIndex < photoUrls.lastIndex) {
      Surface(
        onClick = { currentIndex++ },
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.18f),
        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 18.dp).size(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          DesktopSvgIcon(DesktopIconKind.CHEVRON_RIGHT, Color.White, 20.dp)
        }
      }
    }

    if (photoUrls.size > 1) {
      Row(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 22.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(Color.Black.copy(alpha = 0.55f))
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        repeat(photoUrls.size) { idx ->
          Box(
            modifier = Modifier
              .size(if (idx == currentIndex) 8.dp else 6.dp)
              .clip(CircleShape)
              .background(if (idx == currentIndex) Color.White else Color.White.copy(alpha = 0.4f))
              .clickable { currentIndex = idx },
          )
        }
      }
    }
  }
}

@Composable
internal fun DesktopNotificationsModal(
  apiClient: DesktopApiClient,
  isDark: Boolean,
  onDismiss: () -> Unit,
  onUnreadCountChanged: (Long) -> Unit,
  onNotificationSelected: (DesktopNotificationItem) -> Unit,
) {
  val scope = rememberCoroutineScope()
  var items by remember { mutableStateOf<List<DesktopNotificationItem>>(emptyList()) }
  var isLoading by remember { mutableStateOf(true) }
  var isLoadingMore by remember { mutableStateOf(false) }
  var page by remember { mutableIntStateOf(1) }
  var hasMore by remember { mutableStateOf(false) }
  var networkError by remember { mutableStateOf<String?>(null) }
  val listState = rememberLazyListState()

  val loadPage: (Int) -> Unit = { targetPage ->
    scope.launch {
      if (targetPage == 1) {
        isLoading = true
        networkError = null
      } else {
        isLoadingMore = true
      }
      val res = withContext(Dispatchers.IO) { apiClient.getNotifications(targetPage, 25) }
      if (targetPage == 1) isLoading = false else isLoadingMore = false
      when (res) {
        is DesktopApiOutcome.Ok -> {
          page = res.data.page
          hasMore = res.data.hasMore
          onUnreadCountChanged(res.data.unreadCount)
          items = if (targetPage == 1) {
            res.data.items
          } else {
            val seen = items.map { it.notificationId }.toHashSet()
            items + res.data.items.filter { seen.add(it.notificationId) }
          }
        }
        is DesktopApiOutcome.Fail -> {
          if (items.isEmpty()) networkError = res.message
        }
      }
    }
  }

  LaunchedEffect(Unit) {
    loadPage(1)
  }

  LaunchedEffect(listState, items.size, hasMore, isLoadingMore) {
    snapshotFlow {
      val layout = listState.layoutInfo
      val total = layout.totalItemsCount
      val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
      total to lastVisible
    }.collect { (total, lastVisible) ->
      if (hasMore && !isLoadingMore && total > 0 && lastVisible >= total - 3) {
        loadPage(page + 1)
      }
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      Surface(color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              onClick = onDismiss,
              shape = CircleShape,
              color = MaterialTheme.colorScheme.background,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.size(38.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                DesktopSvgIcon(DesktopIconKind.BACK_ARROW, MaterialTheme.colorScheme.onSurface, 18.dp)
              }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Text(
              text = "Notifications",
              color = MaterialTheme.colorScheme.onSurface,
              fontSize = 19.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.weight(1f),
            )
            if (items.any { !it.isRead }) {
              Text(
                text = "Mark all read",
                color = HomeBrandCrimson,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .clickable {
                    items = items.map { it.copy(isRead = true) }
                    onUnreadCountChanged(0L)
                    scope.launch {
                      val res = withContext(Dispatchers.IO) {
                        apiClient.markNotificationsRead(markAll = true)
                      }
                      if (res is DesktopApiOutcome.Ok) onUnreadCountChanged(res.data)
                    }
                  }
                  .padding(horizontal = 10.dp, vertical = 6.dp),
              )
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        }
      }

      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when {
          isLoading && items.isEmpty() -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              DesktopTricolorSpinner(size = 38.dp)
            }
          }

          networkError != null && items.isEmpty() -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              DesktopNetworkErrorPanel(message = networkError.orEmpty(), onRetry = { loadPage(1) })
            }
          }

          items.isEmpty() -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              Text(
                text = "No notifications yet",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
              )
            }
          }

          else -> {
            LazyColumn(
              state = listState,
              contentPadding = PaddingValues(16.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.fillMaxSize(),
            ) {
              items(items, key = { it.notificationId }) { n ->
                val unreadBg = if (isDark) HomeBrandCrimson.copy(alpha = 0.14f) else HomeBrandCrimson.copy(alpha = 0.06f)
                Surface(
                  onClick = {
                    if (!n.isRead) {
                      items = items.map { if (it.notificationId == n.notificationId) it.copy(isRead = true) else it }
                      scope.launch {
                        val res = withContext(Dispatchers.IO) {
                          apiClient.markNotificationsRead(notificationIds = listOf(n.notificationId))
                        }
                        if (res is DesktopApiOutcome.Ok) onUnreadCountChanged(res.data)
                      }
                    }
                    onNotificationSelected(n)
                  },
                  shape = RoundedCornerShape(14.dp),
                  color = if (n.isRead) MaterialTheme.colorScheme.surface else unreadBg,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                  modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Box(
                      modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = TelefamContactsRules.initialsFor(n.actorFullName, n.actorUsername),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                      )
                      if (n.actorAvatarUrl.isNotBlank()) {
                        DesktopRemoteCachedImage(
                          apiClient = apiClient,
                          pathOrUrl = n.actorAvatarUrl,
                          modifier = Modifier.fillMaxSize(),
                          contentScale = ContentScale.Crop,
                          fallback = {},
                        )
                      }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                      ) {
                        Text(
                          text = n.title.ifBlank { n.actorFullName.ifBlank { n.actorUsername } },
                          color = MaterialTheme.colorScheme.onSurface,
                          fontWeight = FontWeight.Bold,
                          fontSize = 14.sp,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        if (n.actorVerified) {
                          DesktopVerifiedSealBadge(size = 13.dp)
                        }
                      }
                      if (n.body.isNotBlank()) {
                        Text(
                          text = n.body,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          fontSize = 13.sp,
                          maxLines = 2,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      val t = SharedFeedMath.formatRelativeTime(n.createdAtMs, System.currentTimeMillis())
                      if (t.isNotBlank()) {
                        Text(
                          text = t,
                          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                          fontSize = 11.5.sp,
                        )
                      }
                    }
                    if (!n.isRead) {
                      Spacer(modifier = Modifier.width(10.dp))
                      Box(
                        modifier = Modifier
                          .size(9.dp)
                          .clip(CircleShape)
                          .background(HomeBrandCrimson),
                      )
                    }
                  }
                }
              }
              if (isLoadingMore) {
                item(key = "notif_loading_more") {
                  Box(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    DesktopTricolorSpinner(size = 26.dp)
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
