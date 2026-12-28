package telefam.company.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.outlined.DynamicFeed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.telefam.company.app.BuildConfig
import com.telefam.company.app.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import telefam.company.core.FeedTab
import telefam.company.core.PostMode
import telefam.company.core.PostPrivacy
import telefam.company.core.PostSongTrack
import telefam.company.core.TelefamPostRules
import telefam.company.core.computeAdaptivePhotoRatio
import telefam.company.core.formatProfileMetricCount
import telefam.company.core.formatRelativeTime
import telefam.company.ui.components.FeedMoreOptionsSheet
import telefam.company.ui.components.FeedPrivacySvgIcon
import telefam.company.ui.components.FeedReportReasonDialog
import telefam.company.ui.components.FeedShareBottomSheet
import telefam.company.ui.components.LucideHeartIcon
import telefam.company.ui.components.PostThemeCanvasBox
import telefam.company.ui.components.TelefamNetworkErrorView
import telefam.company.ui.components.postCardTextStyle
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.theme.TelefamPureWhite
import telefam.company.ui.viewmodel.FeedUiItem
import telefam.company.ui.viewmodel.HomeFeedUiState
import telefam.company.ui.viewmodel.PostTranslationState
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelefamHomeFeedScreen(
  homeState: HomeFeedUiState,
  bottomChromePadding: Dp = 0.dp,
  onSelectTab: (FeedTab) -> Unit,
  onRefresh: () -> Unit,
  onLoadMore: () -> Unit,
  onToggleReadMore: (String) -> Unit,
  onTranslatePost: (String) -> Unit,
  onOpenPhotoGallery: (List<String>, Int) -> Unit,
  onOpenAuthorProfile: (String) -> Unit,
  onToggleLike: (String, Boolean) -> Unit,
  onCommentClick: (FeedUiItem) -> Unit,
  onShareRecorded: (String) -> Unit,
  onToggleFavourite: (String, Boolean) -> Unit,
  onToggleRepost: (String, Boolean) -> Unit,
  onNotInterested: (String) -> Unit,
  onReportPost: (String, String) -> Unit,
  onBlockAuthor: (String, String) -> Unit,
  onMuteAuthor: (String) -> Unit,
  onEditOwnerPost: (FeedUiItem) -> Unit,
  onChangePostPrivacy: (String, PostPrivacy) -> Unit,
  onDeleteOwnerPost: (String) -> Unit,
  onTapHashtag: (String, PostMode) -> Unit,
  onTapAudio: (PostSongTrack, PostMode) -> Unit,
  onPostViewed: (String) -> Unit = {},
  onShowToast: (String) -> Unit,
) {
  val context = LocalContext.current
  val items = homeState.activeItems
  val listState = rememberLazyListState()
  val latestOnPostViewed by rememberUpdatedState(onPostViewed)

  var shareSheetItem by remember { mutableStateOf<FeedUiItem?>(null) }
  var moreSheetItem by remember { mutableStateOf<FeedUiItem?>(null) }
  var reportTargetPostId by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(listState, items.size, homeState.hasMoreActive, homeState.isLoadingMore) {
    snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
      .distinctUntilChanged()
      .collect { lastVisible ->
        if (homeState.hasMoreActive &&
          !homeState.isLoadingMore &&
          items.isNotEmpty() &&
          lastVisible >= items.size - 4
        ) {
          onLoadMore()
        }
      }
  }

  LaunchedEffect(listState, items) {
    if (items.isEmpty()) return@LaunchedEffect
    snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.index } }
      .distinctUntilChanged()
      .collect { indices ->
        if (indices.isNotEmpty()) {
          delay(450L)
          listState.layoutInfo.visibleItemsInfo.forEach { info ->
            items.getOrNull(info.index)?.let { latestOnPostViewed(it.postId) }
          }
        }
      }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .testTag("home_feed_root"),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Concise For You / Following segmented pill strip
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 640.dp)
        .padding(horizontal = 14.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      listOf(FeedTab.FOR_YOU, FeedTab.FOLLOWING).forEach { tab ->
        val selected = homeState.activeTab == tab
        val label = if (tab == FeedTab.FOLLOWING) {
          stringResource(R.string.feed_tab_following)
        } else {
          stringResource(R.string.feed_tab_for_you)
        }
        Surface(
          onClick = { onSelectTab(tab) },
          shape = RoundedCornerShape(18.dp),
          color = if (selected) TelefamCrimson else MaterialTheme.colorScheme.surfaceVariant,
          border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.testTag("home_feed_tab_${tab.apiParam}"),
        ) {
          Text(
            text = label,
            color = if (selected) TelefamPureWhite else MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
          )
        }
      }
      Spacer(modifier = Modifier.weight(1f))
      IconButton(
        onClick = onRefresh,
        modifier = Modifier
          .size(36.dp)
          .testTag("home_feed_refresh_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(19.dp),
        )
      }
    }

    PullToRefreshBox(
      isRefreshing = homeState.isRefreshing,
      onRefresh = onRefresh,
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .testTag("home_feed_pull_refresh"),
    ) {
      BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
      ) {
        val contentMaxWidth = if (maxWidth >= 680.dp) 640.dp else maxWidth
        val minViewportHeight = maxHeight

        when {
          homeState.isLoading && items.isEmpty() -> {
            HomeFeedSkeletonList(
              bottomChromePadding = bottomChromePadding,
              modifier = Modifier.widthIn(max = contentMaxWidth),
            )
          }

          homeState.networkError && items.isEmpty() -> {
            TelefamNetworkErrorView(
              isRetrying = homeState.isLoading || homeState.isRefreshing,
              onRetry = onRefresh,
              modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomChromePadding),
            )
          }

          items.isEmpty() -> {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            ) {
              HomeFeedEmptyState(
                onRefresh = onRefresh,
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = minViewportHeight)
                  .padding(bottom = bottomChromePadding),
              )
            }
          }

        else -> {
          LazyColumn(
            state = listState,
            modifier = Modifier
              .fillMaxSize()
              .widthIn(max = contentMaxWidth)
              .testTag("home_feed_list"),
            contentPadding = PaddingValues(
              start = 10.dp,
              end = 10.dp,
              top = 4.dp,
              bottom = bottomChromePadding + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(items, key = { it.postId }) { item ->
              HomeFeedPostCard(
                item = item,
                isExpanded = item.postId in homeState.expandedPostIds,
                translationState = homeState.translationsByPostId[item.postId],
                onToggleReadMore = { onToggleReadMore(item.postId) },
                onTranslate = { onTranslatePost(item.postId) },
                onOpenPhotoGallery = { idx -> onOpenPhotoGallery(item.photoUrls, idx) },
                onOpenAuthorProfile = { onOpenAuthorProfile(item.authorUserId) },
                onMoreClick = { moreSheetItem = item },
                onToggleLike = { onToggleLike(item.postId, item.isLiked) },
                onCommentClick = { onCommentClick(item) },
                onShareClick = { shareSheetItem = item },
                onToggleFavourite = { onToggleFavourite(item.postId, item.isFavourited) },
                onTapHashtag = { tag -> onTapHashtag(tag, item.mode) },
                onTapAudio = { song -> onTapAudio(song, item.mode) },
              )
            }

            if (homeState.isLoadingMore) {
              item(key = "home_feed_pagination_loader") {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  CircularProgressIndicator(
                    color = TelefamCrimson,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

  shareSheetItem?.let { item ->
    val configuredBase = BuildConfig.TELEFAM_API_BASE_URL.trim().trimEnd('/')
    val shareLink = if (configuredBase.startsWith("https://") || configuredBase.startsWith("http://")) {
      "$configuredBase/post/${item.postId}"
    } else {
      "telefam://post/${item.postId}"
    }
    FeedShareBottomSheet(
      item = item,
      onShareViaApps = {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_TEXT, "${item.caption.ifBlank { item.textContent }.ifBlank { item.authorFullName }} $shareLink".trim())
        }
        context.startActivity(Intent.createChooser(sendIntent, null))
        onShareRecorded(item.postId)
      },
      onCopyLink = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Telefam Link", shareLink))
        onShareRecorded(item.postId)
        onShowToast(context.getString(R.string.feed_link_copied))
      },
      onToggleRepost = { onToggleRepost(item.postId, item.isReposted) },
      onDismiss = { shareSheetItem = null },
    )
  }

  moreSheetItem?.let { item ->
    FeedMoreOptionsSheet(
      item = item,
      onRepost = { onToggleRepost(item.postId, item.isReposted) },
      onDownload = {},
      onNotInterested = { onNotInterested(item.postId) },
      onMute = { onMuteAuthor(item.authorUserId) },
      onReport = { reportTargetPostId = item.postId },
      onBlock = { onBlockAuthor(item.postId, item.authorUserId) },
      onEdit = { onEditOwnerPost(item) },
      onChangePrivacy = { newPrivacy -> onChangePostPrivacy(item.postId, newPrivacy) },
      onDelete = { onDeleteOwnerPost(item.postId) },
      onDismiss = { moreSheetItem = null },
    )
  }

  reportTargetPostId?.let { targetId ->
    FeedReportReasonDialog(
      onSelectReason = { reason -> onReportPost(targetId, reason) },
      onDismiss = { reportTargetPostId = null },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeFeedPostCard(
  item: FeedUiItem,
  isExpanded: Boolean,
  translationState: PostTranslationState?,
  onToggleReadMore: () -> Unit,
  onTranslate: () -> Unit,
  onOpenPhotoGallery: (Int) -> Unit,
  onOpenAuthorProfile: () -> Unit,
  onMoreClick: () -> Unit,
  onToggleLike: () -> Unit,
  onCommentClick: () -> Unit,
  onShareClick: () -> Unit,
  onToggleFavourite: () -> Unit,
  onTapHashtag: (String) -> Unit,
  onTapAudio: (PostSongTrack) -> Unit,
) {
  val isDark = LocalTelefamDarkTheme.current
  val cardShape = RoundedCornerShape(16.dp)
  val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.55f else 0.7f)

  Surface(
    shape = cardShape,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, borderColor),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("home_post_${item.postId}"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (item.repostedByUsername.isNotBlank()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Repeat,
            contentDescription = null,
            tint = TelefamCrimson,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = "${stringResource(R.string.feed_reposted)} · @${item.repostedByUsername}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Header: Avatar | Full Name + Verified Badge | 2h ago · Public [Globe] | MoreVert
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(onClick = onOpenAuthorProfile)
            .testTag("home_post_avatar_${item.postId}"),
          contentAlignment = Alignment.Center,
        ) {
          val initial = item.authorFullName.ifBlank { item.authorUsername }.trim().firstOrNull()?.uppercase() ?: "T"
          Text(
            text = initial,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
          )
          if (!item.authorAvatarUrl.isNullOrBlank()) {
            AsyncImage(
              model = item.authorAvatarUrl,
              contentDescription = item.authorFullName,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onOpenAuthorProfile),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Text(
              text = item.authorFullName.ifBlank { item.authorUsername },
              style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
              ),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            val feedBadgeTier = telefam.company.ui.components.LocalTelefamVerificationBadges.current[item.authorUserId]
              ?: if (item.isVerifiedAuthor) telefam.company.core.VerificationTier.CREATOR else telefam.company.core.VerificationTier.NONE
            if (feedBadgeTier != telefam.company.core.VerificationTier.NONE) {
              telefam.company.ui.components.TelefamVerificationBadge(
                tier = feedBadgeTier,
                size = 16.dp,
              )
            }
          }

          Spacer(modifier = Modifier.height(1.dp))

          val relTime = formatRelativeTime(item.createdAtMs)
          val privacyLabel = when (item.privacy) {
            PostPrivacy.PUBLIC -> stringResource(R.string.feed_privacy_public)
            PostPrivacy.FRIENDS -> stringResource(R.string.feed_privacy_friends)
            PostPrivacy.PRIVATE -> stringResource(R.string.feed_privacy_private)
            PostPrivacy.SUBSCRIBERS -> PostPrivacy.SUBSCRIBERS.label
          }
          val metaText = if (relTime.isNotBlank()) "$relTime · $privacyLabel" else privacyLabel
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Text(
              text = metaText,
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
            )
            FeedPrivacySvgIcon(
              privacy = item.privacy,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              size = 13.dp,
            )
          }
        }

        IconButton(
          onClick = onMoreClick,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("home_post_more_${item.postId}"),
        ) {
          Icon(
            imageVector = Icons.Filled.MoreVert,
            contentDescription = stringResource(R.string.cd_feed_more),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
        }
      }

      // Body text (themed card for TEXT with non-plain theme; plain readable copy otherwise)
      val sourceText = when (item.mode) {
        PostMode.TEXT -> item.textContent.ifBlank { item.caption }
        else -> item.caption.ifBlank { item.textContent }
      }.trim()

      val isTranslatedActive = translationState != null &&
        translationState.translatedText.isNotBlank() &&
        !translationState.showingOriginal
      val activeBodyText = if (isTranslatedActive) translationState!!.translatedText else sourceText

      if (item.mode == PostMode.TEXT && !TelefamPostRules.isPlainTheme(item.themeId)) {
        val theme = TelefamPostRules.findTheme(item.themeId)
        val ink = if (theme.isLightInk) Color.White else Color(0xFF1C1F26)
        var hasOverflow by remember(item.postId, activeBodyText) { mutableStateOf(false) }
        val shouldShowToggle = isExpanded ||
          hasOverflow ||
          activeBodyText.length > 140 ||
          activeBodyText.count { it == '\n' } >= 4

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          PostThemeCanvasBox(
            theme = theme,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 200.dp)
              .clip(RoundedCornerShape(14.dp)),
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 200.dp)
                .padding(20.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = activeBodyText,
                style = postCardTextStyle(item.fontOption, ink).copy(
                  fontSize = 22.sp,
                  lineHeight = 30.sp,
                  textAlign = TextAlign.Center,
                ),
                maxLines = if (isExpanded) Int.MAX_VALUE else 5,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                  if (result.hasVisualOverflow) hasOverflow = true
                },
                modifier = Modifier.testTag("home_post_text_${item.postId}"),
              )
            }
          }
          if (shouldShowToggle) {
            Text(
              text = if (isExpanded) {
                stringResource(R.string.feed_read_less)
              } else {
                stringResource(R.string.feed_read_more)
              },
              color = TelefamCrimson,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onToggleReadMore)
                .padding(vertical = 2.dp, horizontal = 2.dp)
                .testTag("home_read_more_${item.postId}"),
            )
          }
        }
      } else if (activeBodyText.isNotBlank()) {
        var hasOverflow by remember(item.postId, activeBodyText) { mutableStateOf(false) }
        val shouldShowToggle = isExpanded ||
          hasOverflow ||
          activeBodyText.length > 160 ||
          activeBodyText.count { it == '\n' } >= 4

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = activeBodyText,
            style = MaterialTheme.typography.bodyLarge.copy(
              fontSize = 15.sp,
              lineHeight = 21.sp,
              fontWeight = FontWeight.Normal,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = if (isExpanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result ->
              if (result.hasVisualOverflow) hasOverflow = true
            },
            modifier = Modifier.testTag("home_post_text_${item.postId}"),
          )

          if (shouldShowToggle) {
            Text(
              text = if (isExpanded) {
                stringResource(R.string.feed_read_less)
              } else {
                stringResource(R.string.feed_read_more)
              },
              color = TelefamCrimson,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onToggleReadMore)
                .padding(vertical = 2.dp, horizontal = 2.dp)
                .testTag("home_read_more_${item.postId}"),
            )
          }
        }
      }

      // Translate / Translating... / See original
      if (sourceText.isNotBlank()) {
        val translateLabel = when {
          translationState?.isTranslating == true -> stringResource(R.string.feed_translating)
          isTranslatedActive -> stringResource(R.string.feed_see_original)
          else -> stringResource(R.string.feed_translate)
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = translateLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .clickable(enabled = translationState?.isTranslating != true, onClick = onTranslate)
              .padding(vertical = 2.dp, horizontal = 2.dp)
              .testTag("home_translate_${item.postId}"),
          )
          if (translationState?.isTranslating == true) {
            CircularProgressIndicator(
              modifier = Modifier.size(12.dp),
              strokeWidth = 1.6.dp,
              color = TelefamCrimson,
            )
          }
        }
      }

      // Photos: 1 adaptive ratio, 2 side-by-side, 3 (1 hero + 2 stacked), >3 horizontal 4-tile grid with +N
      if (item.photoUrls.isNotEmpty()) {
        HomeFeedPhotosSection(
          item = item,
          onOpenPhotoGallery = onOpenPhotoGallery,
        )
      }

      // Hashtags / optional Song chip
      if (item.hashtags.isNotEmpty() || item.song != null) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          item.hashtags.forEach { raw ->
            val clean = raw.removePrefix("#")
            Text(
              text = "#$clean",
              color = TelefamCrimson,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { onTapHashtag(clean) }
                .padding(vertical = 2.dp),
            )
          }
          item.song?.let { song ->
            Row(
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                .clickable { onTapAudio(song) }
                .padding(horizontal = 8.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                tint = TelefamCrimson,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = if (song.artist.isNotBlank()) "${song.title} · ${song.artist}" else song.title,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      // Footer interaction bar: Like, Comment, Share, Bookmark
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        HomeCardActionButton(
          count = item.likesCount,
          active = item.isLiked,
          activeTint = TelefamCrimson,
          contentDescription = stringResource(R.string.cd_feed_like),
          onClick = onToggleLike,
          testTag = "home_like_${item.postId}",
        ) { tint ->
          LucideHeartIcon(filled = item.isLiked, tint = tint, size = 20.dp)
        }

        HomeCardActionButton(
          count = item.commentsCount,
          active = false,
          activeTint = TelefamCrimson,
          contentDescription = stringResource(R.string.cd_feed_comment),
          onClick = onCommentClick,
          testTag = "home_comment_${item.postId}",
        ) { tint ->
          LucideHomeCommentBubbleIcon(tint = tint, size = 20.dp)
        }

        HomeCardActionButton(
          count = item.sharesCount,
          active = false,
          activeTint = TelefamCrimson,
          contentDescription = stringResource(R.string.cd_feed_share),
          onClick = onShareClick,
          testTag = "home_share_${item.postId}",
        ) { tint ->
          LucideHomeShareArrowIcon(tint = tint, size = 20.dp)
        }

        HomeCardActionButton(
          count = item.favouritesCount,
          active = item.isFavourited,
          activeTint = TelefamCrimson,
          contentDescription = stringResource(R.string.cd_feed_favourite),
          onClick = onToggleFavourite,
          testTag = "home_bookmark_${item.postId}",
        ) { tint ->
          LucideHomeBookmarkIcon(filled = item.isFavourited, tint = tint, size = 20.dp)
        }
      }
    }
  }
}

@Composable
private fun HomeFeedPhotosSection(
  item: FeedUiItem,
  onOpenPhotoGallery: (Int) -> Unit,
) {
  val photos = item.photoUrls
  when (photos.size) {
    1 -> {
      val firstDim = item.photoSizes.firstOrNull()
      val w = firstDim?.width?.takeIf { it > 0 } ?: item.width
      val h = firstDim?.height?.takeIf { it > 0 } ?: item.height
      val ratio = computeAdaptivePhotoRatio(w, h, fallback = 1.45f)
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(ratio)
          .clip(RoundedCornerShape(14.dp))
          .background(MaterialTheme.colorScheme.surfaceVariant)
          .clickable { onOpenPhotoGallery(0) }
          .testTag("home_photo_single_${item.postId}"),
      ) {
        AsyncImage(
          model = photos[0],
          contentDescription = item.caption.ifBlank { item.authorFullName },
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }

    2 -> {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        for (idx in 0..1) {
          Box(
            modifier = Modifier
              .weight(1f)
              .aspectRatio(1f)
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .clickable { onOpenPhotoGallery(idx) }
              .testTag("home_photo_${item.postId}_$idx"),
          ) {
            AsyncImage(
              model = photos[idx],
              contentDescription = item.caption.ifBlank { item.authorFullName },
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
      }
    }

    3 -> {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(224.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Box(
          modifier = Modifier
            .weight(1.25f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onOpenPhotoGallery(0) }
            .testTag("home_photo_${item.postId}_0"),
        ) {
          AsyncImage(
            model = photos[0],
            contentDescription = item.caption.ifBlank { item.authorFullName },
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        Column(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
          verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          for (idx in 1..2) {
            Box(
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onOpenPhotoGallery(idx) }
                .testTag("home_photo_${item.postId}_$idx"),
            ) {
              AsyncImage(
                model = photos[idx],
                contentDescription = item.caption.ifBlank { item.authorFullName },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            }
          }
        }
      }
    }

    else -> {
      val remainingCount = photos.size - 4
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(114.dp)
          .testTag("home_photo_grid_more_${item.postId}"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        for (idx in 0 until 4) {
          val isLastOverflow = idx == 3 && remainingCount > 0
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .clip(RoundedCornerShape(10.dp))
              .background(MaterialTheme.colorScheme.surfaceVariant)
              .clickable { onOpenPhotoGallery(idx) }
              .testTag("home_photo_${item.postId}_$idx"),
            contentAlignment = Alignment.Center,
          ) {
            AsyncImage(
              model = photos[idx],
              contentDescription = item.caption.ifBlank { item.authorFullName },
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            if (isLastOverflow) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(Color.Black.copy(alpha = 0.48f)),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "+$remainingCount",
                  color = Color.White,
                  fontSize = 18.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.testTag("home_photo_more_badge_${item.postId}"),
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
private fun HomeCardActionButton(
  count: Long,
  active: Boolean,
  activeTint: Color,
  contentDescription: String,
  onClick: () -> Unit,
  testTag: String,
  icon: @Composable (Color) -> Unit,
) {
  val tint = if (active) activeTint else MaterialTheme.colorScheme.onSurfaceVariant
  Row(
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 6.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier = Modifier.size(20.dp),
      contentAlignment = Alignment.Center,
    ) {
      icon(tint)
    }
    Text(
      text = formatProfileMetricCount(count),
      color = if (active) activeTint else MaterialTheme.colorScheme.onSurfaceVariant,
      fontSize = 13.sp,
      fontWeight = FontWeight.Medium,
    )
  }
}

@Composable
private fun HomeFeedSkeletonList(
  bottomChromePadding: Dp,
  modifier: Modifier = Modifier,
) {
  val infinite = rememberInfiniteTransition(label = "home_feed_skeleton")
  val shift by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 1000f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1150, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "skeleton_shift",
  )
  val isDark = LocalTelefamDarkTheme.current
  val baseColor = if (isDark) Color(0xFF1E232E) else Color(0xFFE5E7EB)
  val highlightColor = if (isDark) Color(0xFF2B3242) else Color(0xFFF3F4F6)
  val brush = Brush.linearGradient(
    colors = listOf(baseColor, highlightColor, baseColor),
    start = Offset(shift - 280f, 0f),
    end = Offset(shift, 280f),
  )

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = bottomChromePadding + 16.dp)
      .testTag("home_feed_skeleton"),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    repeat(3) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(brush),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Box(
                modifier = Modifier
                  .width(136.dp)
                  .height(13.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(brush),
              )
              Box(
                modifier = Modifier
                  .width(88.dp)
                  .height(10.dp)
                  .clip(RoundedCornerShape(5.dp))
                  .background(brush),
              )
            }
          }
          Box(
            modifier = Modifier
              .fillMaxWidth(0.75f)
              .height(12.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(brush),
          )
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(180.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(brush),
          )
        }
      }
    }
  }
}

@Composable
private fun HomeFeedEmptyState(
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier, contentAlignment = Alignment.Center) {
    Column(
      modifier = Modifier
        .padding(horizontal = 32.dp)
        .widthIn(max = 320.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(
        modifier = Modifier
          .size(60.dp)
          .clip(CircleShape)
          .background(TelefamCrimson.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Outlined.DynamicFeed,
          contentDescription = null,
          tint = TelefamCrimson,
          modifier = Modifier.size(28.dp),
        )
      }
      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = stringResource(R.string.home_feed_empty_title),
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = stringResource(R.string.home_feed_empty_subtitle),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(14.dp))
      Button(
        onClick = onRefresh,
        shape = RoundedCornerShape(22.dp),
        colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson, contentColor = TelefamPureWhite),
        modifier = Modifier.height(42.dp),
      ) {
        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = stringResource(R.string.comments_retry), fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
fun VerifiedCrimsonSealBadge(
  contentDescription: String?,
  size: Dp = 16.dp,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.size(size)) {
    val cx = this.size.width / 2f
    val cy = this.size.height / 2f
    val outerR = this.size.minDimension * 0.48f
    val innerR = this.size.minDimension * 0.37f
    val points = 16
    val seal = Path()
    for (i in 0 until points) {
      val rad = Math.toRadians(i * (360.0 / points) - 90.0)
      val r = if (i % 2 == 0) outerR else innerR
      val x = cx + (r * cos(rad)).toFloat()
      val y = cy + (r * sin(rad)).toFloat()
      if (i == 0) seal.moveTo(x, y) else seal.lineTo(x, y)
    }
    seal.close()
    drawPath(seal, color = TelefamCrimson, style = Fill)

    val check = Path().apply {
      moveTo(this@Canvas.size.width * 0.30f, this@Canvas.size.height * 0.52f)
      lineTo(this@Canvas.size.width * 0.45f, this@Canvas.size.height * 0.67f)
      lineTo(this@Canvas.size.width * 0.72f, this@Canvas.size.height * 0.36f)
    }
    drawPath(
      path = check,
      color = Color.White,
      style = Stroke(width = this.size.width * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }
}

@Composable
private fun LucideHomeCommentBubbleIcon(tint: Color, size: Dp = 20.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val st = w * 0.09f
    val path = Path().apply {
      moveTo(w * 0.22f, h * 0.74f)
      cubicTo(w * 0.14f, h * 0.64f, w * 0.12f, h * 0.50f, w * 0.14f, h * 0.38f)
      cubicTo(w * 0.17f, h * 0.22f, w * 0.33f, h * 0.14f, w * 0.50f, h * 0.14f)
      cubicTo(w * 0.72f, h * 0.14f, w * 0.88f, h * 0.28f, w * 0.88f, h * 0.48f)
      cubicTo(w * 0.88f, h * 0.68f, w * 0.72f, h * 0.82f, w * 0.50f, h * 0.82f)
      cubicTo(w * 0.42f, h * 0.82f, w * 0.35f, h * 0.80f, w * 0.29f, h * 0.77f)
      lineTo(w * 0.14f, h * 0.86f)
      close()
    }
    drawPath(path, color = tint, style = Stroke(width = st, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun LucideHomeShareArrowIcon(tint: Color, size: Dp = 20.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val st = w * 0.09f
    val arrow = Path().apply {
      moveTo(w * 0.56f, h * 0.20f)
      lineTo(w * 0.86f, h * 0.46f)
      lineTo(w * 0.56f, h * 0.72f)
      lineTo(w * 0.56f, h * 0.56f)
      cubicTo(w * 0.34f, h * 0.56f, w * 0.20f, h * 0.65f, w * 0.14f, h * 0.82f)
      cubicTo(w * 0.16f, h * 0.54f, w * 0.30f, h * 0.36f, w * 0.56f, h * 0.36f)
      close()
    }
    drawPath(arrow, color = tint, style = Stroke(width = st, cap = StrokeCap.Round, join = StrokeJoin.Round))
  }
}

@Composable
private fun LucideHomeBookmarkIcon(filled: Boolean, tint: Color, size: Dp = 20.dp) {
  Canvas(modifier = Modifier.size(size)) {
    val w = this.size.width
    val h = this.size.height
    val st = w * 0.09f
    val path = Path().apply {
      moveTo(w * 0.24f, h * 0.16f)
      lineTo(w * 0.76f, h * 0.16f)
      lineTo(w * 0.76f, h * 0.86f)
      lineTo(w * 0.50f, h * 0.68f)
      lineTo(w * 0.24f, h * 0.86f)
      close()
    }
    if (filled) {
      drawPath(path, color = tint, style = Fill)
    } else {
      drawPath(path, color = tint, style = Stroke(width = st, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
  }
}
