package telefam.company.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.telefam.company.app.R
import telefam.company.comments.CommentPendingMedia
import telefam.company.comments.FeedCommentsController
import telefam.company.comments.FeedCommentsUiState
import telefam.company.data.local.FeedCommentEntity
import telefam.company.ui.components.CommentRepliesToggleRow
import telefam.company.ui.components.CommentThreadItemRow
import telefam.company.ui.components.FullScreenCommentMediaDialog
import telefam.company.ui.components.LucideChevronLeftIcon
import telefam.company.ui.components.LucideCloseIcon
import telefam.company.ui.components.LucideCommentSmileIcon
import telefam.company.ui.components.LucideImageIcon
import telefam.company.ui.components.LucideSendPlaneIcon
import telefam.company.ui.components.LucideSmileStickerIcon
import telefam.company.ui.components.ReportCommentReasonDialog
import telefam.company.ui.components.TelefamNetworkErrorView
import telefam.company.ui.components.formatCompactCount
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.theme.TelefamPureWhite
import java.io.File

private sealed interface CommentRenderRow {
  val key: String

  data class CommentItem(
    val comment: FeedCommentEntity,
    val indentLevel: Int,
    val hasContinuationBelow: Boolean,
  ) : CommentRenderRow {
    override val key: String = "cmt_${comment.commentId}_$indentLevel"
  }

  data class RepliesControl(
    val parentComment: FeedCommentEntity,
    val indentLevel: Int,
    val label: String,
    val isExpanded: Boolean,
    val isLoading: Boolean,
  ) : CommentRenderRow {
    override val key: String = "rep_ctrl_${parentComment.commentId}_${isExpanded}_$label"
  }
}

private fun buildThreadedRenderRows(state: FeedCommentsUiState): List<CommentRenderRow> {
  val byParent = state.comments.groupBy { it.parentCommentId }
  val topLevel = (byParent[""] ?: emptyList()).sortedWith(
    compareByDescending<FeedCommentEntity> { it.isPinned }
      .thenByDescending { it.likesCount }
      .thenByDescending { it.createdAtMs },
  )

  val rows = ArrayList<CommentRenderRow>(state.comments.size + 12)
  for (root in topLevel) {
    val hidden = root.commentId in state.hiddenReplyThreadIds
    val isExpanded = root.commentId in state.expandedReplyThreadIds && !hidden
    val allChildren = if (hidden) emptyList() else collectOrderedThreadDescendants(root.commentId, byParent)
    val visibleChildren = when {
      hidden -> emptyList()
      isExpanded -> allChildren
      else -> allChildren.take(1)
    }
    val totalDescendants = maxOf(root.repliesCount.toInt(), allChildren.size)
    val remaining = (totalDescendants - visibleChildren.size).coerceAtLeast(0)
    val canHide = !hidden && isExpanded && remaining == 0 && allChildren.isNotEmpty()
    val showToggle = (hidden && totalDescendants > 0) || remaining > 0 || canHide

    rows += CommentRenderRow.CommentItem(
      comment = root,
      indentLevel = 0,
      hasContinuationBelow = visibleChildren.isNotEmpty() || showToggle,
    )

    visibleChildren.forEachIndexed { idx, (child, depth) ->
      val hasMoreAfter = idx < visibleChildren.lastIndex || showToggle
      rows += CommentRenderRow.CommentItem(
        comment = child,
        indentLevel = depth.coerceIn(1, 2),
        hasContinuationBelow = hasMoreAfter,
      )
    }

    if (hidden && totalDescendants > 0) {
      val label = if (totalDescendants == 1) {
        "View 1 reply"
      } else {
        "View $totalDescendants replies"
      }
      rows += CommentRenderRow.RepliesControl(
        parentComment = root,
        indentLevel = 1,
        label = label,
        isExpanded = false,
        isLoading = root.commentId in state.loadingReplyParentIds,
      )
    } else if (remaining > 0) {
      val label = when {
        visibleChildren.isEmpty() && remaining == 1 -> "View 1 reply"
        visibleChildren.isEmpty() -> "View $remaining replies"
        remaining == 1 -> "View 1 more reply"
        else -> "View $remaining more replies"
      }
      rows += CommentRenderRow.RepliesControl(
        parentComment = root,
        indentLevel = 1,
        label = label,
        isExpanded = false,
        isLoading = root.commentId in state.loadingReplyParentIds,
      )
    } else if (canHide) {
      rows += CommentRenderRow.RepliesControl(
        parentComment = root,
        indentLevel = 1,
        label = "Hide replies",
        isExpanded = true,
        isLoading = false,
      )
    }
  }
  return rows
}

private fun collectOrderedThreadDescendants(
  parentId: String,
  byParent: Map<String, List<FeedCommentEntity>>,
  depth: Int = 1,
): List<Pair<FeedCommentEntity, Int>> {
  val direct = (byParent[parentId] ?: emptyList()).sortedBy { it.createdAtMs }
  if (direct.isEmpty()) return emptyList()
  val out = ArrayList<Pair<FeedCommentEntity, Int>>()
  for (child in direct) {
    out += child to depth
    if (depth < 4) {
      out += collectOrderedThreadDescendants(child.commentId, byParent, depth + 1)
    }
  }
  return out
}

@Composable
fun TelefamCommentsOverlaySheet(
  state: FeedCommentsUiState,
  controller: FeedCommentsController,
  onOpenAuthorProfile: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val isDark = LocalTelefamDarkTheme.current

  LaunchedEffect(state.toastMessage) {
    val msg = state.toastMessage
    if (!msg.isNullOrBlank()) {
      Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
      controller.dismissToast()
    }
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      controller.onPhotoPicked(context, uri, asSticker = false)
    }
  }

  val isOpen = state.activePost != null
  if (isOpen) {
    BackHandler {
      when {
        state.fullScreenMediaUrl != null -> controller.openFullScreenMedia(null, false)
        state.showStickerSheet -> controller.toggleStickerSheet(false)
        else -> controller.close()
      }
    }
  }

  AnimatedVisibility(
    visible = isOpen,
    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 4 }),
    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 4 }),
    modifier = modifier.fillMaxSize(),
  ) {
    val sheetBg = if (isDark) Color(0xFF0B090B) else TelefamPureWhite
    val borderColor = if (isDark) TelefamCrimson.copy(alpha = 0.45f) else TelefamCrimson.copy(alpha = 0.28f)
    val circleButtonBg = if (isDark) Color(0xFF1A171B) else Color(0xFFF3F4F6)
    val primaryText = if (isDark) TelefamPureWhite else Color(0xFF13151A)
    val secondaryText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)

    val listState = rememberLazyListState()
    val renderRows = remember(
      state.comments,
      state.expandedReplyThreadIds,
      state.hiddenReplyThreadIds,
      state.loadingReplyParentIds,
    ) {
      buildThreadedRenderRows(state)
    }

    val shouldLoadMore by remember(renderRows.size, state.hasMore, state.isLoadingMore) {
      derivedStateOf {
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        state.hasMore && !state.isLoadingMore && renderRows.isNotEmpty() && lastVisible >= renderRows.size - 4
      }
    }
    LaunchedEffect(shouldLoadMore) {
      if (shouldLoadMore) controller.loadNextPage()
    }

    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.BottomCenter,
    ) {
      Box(
        modifier = Modifier
          .matchParentSize()
          .background(Color.Black.copy(alpha = 0.56f))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = controller::close,
          ),
      )
      Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = sheetBg,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 16.dp,
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 620.dp)
          .fillMaxHeight(0.84f)
          .pointerInput(Unit) { detectTapGestures { } }
          .imePadding()
          .navigationBarsPadding()
          .testTag("comments_sheet"),
      ) {
        Column(modifier = Modifier.fillMaxSize()) {
          // Header Row matching screenshot exactly
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 14.dp),
          ) {
            Box(
              modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(circleButtonBg)
                .clickable(onClick = controller::close)
                .testTag("comments_back_button"),
              contentAlignment = Alignment.Center,
            ) {
              LucideChevronLeftIcon(tint = primaryText, size = 20.dp)
            }

            Spacer(modifier = Modifier.width(12.dp))
            LucideCommentSmileIcon(tint = primaryText, size = 26.dp)
            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.comments_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = primaryText,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                val countNum = state.totalComments
                val suffix = if (countNum == 1L) {
                  stringResource(R.string.comments_count_singular)
                } else {
                  stringResource(R.string.comments_count_suffix)
                }
                Text(
                  text = "${formatCompactCount(countNum)} $suffix",
                  fontSize = 12.5.sp,
                  color = secondaryText,
                )
                Box(
                  modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(TelefamCrimson),
                )
                if (state.isOfflineCacheOnly) {
                  Text(
                    text = stringResource(R.string.comments_offline_badge),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = TelefamCrimson,
                  )
                }
              }
            }

            val closeCd = stringResource(R.string.cd_comments_close)
            Box(
              modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(TelefamCrimson)
                .clickable(onClick = controller::close)
                .semantics { contentDescription = closeCd }
                .testTag("comments_close_button"),
              contentAlignment = Alignment.Center,
            ) {
              LucideCloseIcon(tint = TelefamPureWhite, size = 16.dp)
            }
          }

          HorizontalDivider(color = borderColor.copy(alpha = 0.35f), thickness = 0.8.dp)

          // Middle List / Loading / Error Area
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
          ) {
            when {
              state.isLoading && renderRows.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                  CircularProgressIndicator(color = TelefamCrimson, strokeWidth = 2.6.dp)
                }
              }

              state.networkUnreachable && renderRows.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                  TelefamNetworkErrorView(
                    isRetrying = state.isLoading,
                    onRetry = controller::retry,
                  )
                }
              }

              renderRows.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                  Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LucideCommentSmileIcon(tint = secondaryText.copy(alpha = 0.65f), size = 38.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                      text = stringResource(R.string.comments_empty_title),
                      fontSize = 15.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = secondaryText,
                    )
                  }
                }
              }

              else -> {
                LazyColumn(
                  state = listState,
                  contentPadding = PaddingValues(top = 12.dp, bottom = 14.dp),
                  modifier = Modifier
                    .fillMaxSize()
                    .testTag("comments_lazy_list"),
                ) {
                  itemsIndexed(
                    items = renderRows,
                    key = { _, r -> r.key },
                  ) { _, row ->
                    when (row) {
                      is CommentRenderRow.CommentItem -> {
                        CommentThreadItemRow(
                          comment = row.comment,
                          indentLevel = row.indentLevel,
                          hasContinuationLineBelow = row.hasContinuationBelow,
                          canComment = state.canComment,
                          isTranslating = row.comment.commentId in state.translatingCommentIds,
                          isShowingOriginal = row.comment.commentId in state.showingOriginalIds,
                          translationError = state.translationErrorByCommentId[row.comment.commentId],
                          onToggleLike = controller::toggleLike,
                          onReplyClick = controller::setReplyingTo,
                          onCopyText = { textToCopy ->
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("comment", textToCopy))
                            Toast.makeText(context, context.getString(R.string.comments_copied), Toast.LENGTH_SHORT).show()
                          },
                          onTranslateClick = controller::translateComment,
                          onEditClick = controller::startEditComment,
                          onDeleteClick = controller::deleteComment,
                          onPinClick = controller::togglePin,
                          onReportClick = { controller.openReportDialog(it) },
                          onOpenAuthorProfile = { uid ->
                            controller.close()
                            onOpenAuthorProfile(uid)
                          },
                          onQuickFollowAuthor = controller::toggleFollowAuthor,
                          onOpenFullScreenMedia = controller::openFullScreenMedia,
                        )
                      }

                      is CommentRenderRow.RepliesControl -> {
                        val isHidden = row.parentComment.commentId in state.hiddenReplyThreadIds
                        CommentRepliesToggleRow(
                          indentLevel = row.indentLevel,
                          label = row.label,
                          isExpanded = row.isExpanded,
                          isLoading = row.isLoading,
                          onClick = {
                            if (row.isExpanded && !isHidden) {
                              controller.hideReplies(row.parentComment.commentId)
                            } else {
                              controller.toggleExpandReplies(row.parentComment)
                            }
                          },
                        )
                      }
                    }
                  }

                  if (state.isLoadingMore) {
                    item(key = "comments_load_more_spinner") {
                      Box(
                        modifier = Modifier
                          .fillMaxWidth()
                          .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                      ) {
                        CircularProgressIndicator(
                          modifier = Modifier.size(22.dp),
                          strokeWidth = 2.dp,
                          color = TelefamCrimson,
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          // Inline Gifly Sticker/GIF/Clip Sheet (attaches to composer so user adds caption before posting)
          AnimatedVisibility(visible = state.showStickerSheet) {
            GiflyStickerPickerPanel(
              activeTab = state.giflyTab,
              query = state.giflyQuery,
              items = state.giflyItems,
              hasNext = state.giflyHasNext,
              isLoading = state.isGiflyLoading,
              isLoadingMore = state.isGiflyLoadingMore,
              previewItem = state.giflyPreviewItem,
              accentColor = TelefamCrimson,
              isDark = isDark,
              onSelectTab = controller::selectGiflyTab,
              onQueryChanged = controller::onGiflyQueryChanged,
              onLoadNextPage = controller::loadNextGiflyPage,
              onPreviewItem = controller::previewGiflyItem,
              onSendPreviewItem = { controller.attachSelectedGiflyItem() },
              onClose = { controller.toggleStickerSheet(false) },
              sendActionLabel = stringResource(R.string.comments_action_attach),
            )
          }

          // Docked Always-Visible Composer Bar (above keyboard & nav bar)
          CommentsComposerDock(
            state = state,
            isDark = isDark,
            onPickPhoto = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
              )
            },
            onToggleStickerSheet = { controller.toggleStickerSheet() },
            onTogglePendingStickerCutout = { controller.togglePendingStickerCutout(context) },
            onClearPendingMedia = controller::clearPendingMedia,
            onCancelReplyOrEdit = controller::cancelEditOrReply,
            onComposerTextChanged = controller::setComposerText,
            onStarsClick = controller::sendStarsFromComposer,
            onSendClick = controller::submitComposer,
          )
        }
      }
    }

    val fsUrl = state.fullScreenMediaUrl
    if (!fsUrl.isNullOrBlank()) {
      FullScreenCommentMediaDialog(
        mediaUrl = fsUrl,
        isTransparent = state.fullScreenMediaTransparent,
        onDismiss = { controller.openFullScreenMedia(null, false) },
      )
    }

    val reportTarget = state.reportTargetComment
    if (reportTarget != null) {
      ReportCommentReasonDialog(
        onSubmit = { reason -> controller.submitReport(reportTarget.commentId, reason) },
        onDismiss = { controller.openReportDialog(null) },
      )
    }
  }
}

@Composable
private fun CommentsComposerDock(
  state: FeedCommentsUiState,
  isDark: Boolean,
  onPickPhoto: () -> Unit,
  onToggleStickerSheet: () -> Unit,
  onTogglePendingStickerCutout: () -> Unit,
  onClearPendingMedia: () -> Unit,
  onCancelReplyOrEdit: () -> Unit,
  onComposerTextChanged: (String) -> Unit,
  onStarsClick: () -> Unit,
  onSendClick: () -> Unit,
) {
  val borderTopColor = if (isDark) TelefamCrimson.copy(alpha = 0.55f) else TelefamCrimson.copy(alpha = 0.30f)
  val dockBg = if (isDark) Color(0xFF0E0B0E) else TelefamPureWhite
  val pillBg = if (isDark) Color(0xFF1B191E) else Color(0xFFF3F4F6)
  val iconBtnBg = if (isDark) Color(0xFF1B191E) else Color(0xFFF3F4F6)
  val primaryText = if (isDark) TelefamPureWhite else Color(0xFF14161B)
  val secondaryText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)

  Surface(
    color = dockBg,
    border = BorderStroke(0.9.dp, borderTopColor),
    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("comments_composer_dock"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      // Reply / Edit Context Chip
      if (state.editingComment != null || state.replyingToComment != null) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
          Text(
            text = if (state.editingComment != null) {
              stringResource(R.string.comments_editing)
            } else {
              "${stringResource(R.string.comments_replying_to)} @${state.replyingToComment?.authorUsername.orEmpty()}"
            },
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = TelefamCrimson,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Box(
            modifier = Modifier
              .size(26.dp)
              .clip(CircleShape)
              .clickable(onClick = onCancelReplyOrEdit),
            contentAlignment = Alignment.Center,
          ) {
            LucideCloseIcon(tint = secondaryText, size = 14.dp)
          }
        }
      }

      // Pending Photo / Sticker Cutout / Gifly Preview Strip before posting
      state.pendingMedia?.let { media ->
        PendingMediaPreviewStrip(
          media = media,
          isDark = isDark,
          onToggleStickerCutout = onTogglePendingStickerCutout,
          onClear = onClearPendingMedia,
        )
        Spacer(modifier = Modifier.height(8.dp))
      }

      if (!state.canComment) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(pillBg)
            .padding(vertical = 12.dp, horizontal = 16.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = stringResource(R.string.comments_restricted_notice),
            fontSize = 13.sp,
            color = secondaryText,
          )
        }
      } else {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          // Media Photo/Sticker Picker Icon
          val mediaCd = stringResource(R.string.cd_comments_media)
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(iconBtnBg)
              .border(1.dp, TelefamCrimson.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
              .clickable(onClick = onPickPhoto)
              .semantics { contentDescription = mediaCd }
              .testTag("comments_media_button"),
            contentAlignment = Alignment.Center,
          ) {
            LucideImageIcon(tint = primaryText, size = 20.dp)
          }

          // Sticker Sheet Button
          val stickerCd = stringResource(R.string.cd_comments_sticker)
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(if (state.showStickerSheet) TelefamCrimson.copy(alpha = 0.18f) else iconBtnBg)
              .border(
                1.dp,
                if (state.showStickerSheet) TelefamCrimson else TelefamCrimson.copy(alpha = 0.25f),
                RoundedCornerShape(14.dp),
              )
              .clickable(onClick = onToggleStickerSheet)
              .semantics { contentDescription = stickerCd }
              .testTag("comments_sticker_button"),
            contentAlignment = Alignment.Center,
          ) {
            LucideSmileStickerIcon(
              tint = if (state.showStickerSheet) TelefamCrimson else primaryText,
              size = 20.dp,
            )
          }

          // Input Pill with Middle-right Star Gift Button
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .weight(1f)
              .height(42.dp)
              .clip(RoundedCornerShape(21.dp))
              .background(pillBg)
              .border(0.8.dp, if (isDark) Color(0xFF2B2830) else Color(0xFFE5E7EB), RoundedCornerShape(21.dp))
              .padding(start = 14.dp, end = 6.dp),
          ) {
            Box(
              modifier = Modifier.weight(1f),
              contentAlignment = Alignment.CenterStart,
            ) {
              if (state.composerText.isEmpty()) {
                Text(
                  text = if (state.pendingMedia != null) {
                    stringResource(R.string.comments_caption_hint)
                  } else {
                    stringResource(R.string.comments_input_hint)
                  },
                  fontSize = 13.5.sp,
                  color = secondaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              BasicTextField(
                value = state.composerText,
                onValueChange = onComposerTextChanged,
                singleLine = false,
                maxLines = 3,
                textStyle = TextStyle(fontSize = 14.sp, color = primaryText),
                cursorBrush = SolidColor(TelefamCrimson),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("comments_composer_input"),
              )
            }

            // Middle Star icon inside input bar -> launches existing Stars flow!
            val starCd = stringResource(R.string.cd_comments_stars)
            Box(
              modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable(onClick = onStarsClick)
                .semantics { contentDescription = starCd }
                .testTag("comments_stars_button"),
              contentAlignment = Alignment.Center,
            ) {
              StaticStarGoldIcon(size = 24.dp)
            }
          }

          // Crimson Send Button
          val canSubmit = !state.isSending &&
            state.pendingMedia?.isPreparing != true &&
            (state.composerText.trim().isNotEmpty() || state.pendingMedia != null)
          val sendCd = stringResource(R.string.cd_comments_send)
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(if (canSubmit) TelefamCrimson else TelefamCrimson.copy(alpha = 0.45f))
              .clickable(enabled = canSubmit, onClick = onSendClick)
              .semantics { contentDescription = sendCd }
              .testTag("comments_send_button"),
            contentAlignment = Alignment.Center,
          ) {
            if (state.isSending) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = TelefamPureWhite,
              )
            } else {
              LucideSendPlaneIcon(tint = TelefamPureWhite, size = 19.dp)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PendingMediaPreviewStrip(
  media: CommentPendingMedia,
  isDark: Boolean,
  onToggleStickerCutout: () -> Unit,
  onClear: () -> Unit,
) {
  val cardBg = if (isDark) Color(0xFF19171C) else Color(0xFFF3F4F6)
  val thumbModel: Any? = remember(media.localFilePath, media.previewUrl, media.mediaUrl, media.localUri) {
    when {
      media.localFilePath.isNotBlank() && File(media.localFilePath).exists() -> File(media.localFilePath)
      media.previewUrl.isNotBlank() -> media.previewUrl
      media.mediaUrl.isNotBlank() -> media.mediaUrl
      else -> media.localUri
    }
  }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(cardBg)
      .padding(horizontal = 10.dp, vertical = 7.dp),
  ) {
    Box(
      modifier = Modifier
        .size(48.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(if (media.transparentBg) Color.Transparent else Color.Black.copy(alpha = 0.08f)),
      contentAlignment = Alignment.Center,
    ) {
      if (thumbModel != null) {
        AsyncImage(
          model = thumbModel,
          contentDescription = null,
          contentScale = if (media.transparentBg) ContentScale.Fit else ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      if (media.isPreparing) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TelefamCrimson)
      }
    }

    if (media.canToggleStickerCutout) {
      val isSticker = media.mediaType == "sticker"
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSticker) TelefamCrimson else Color.Transparent,
        border = BorderStroke(1.dp, if (isSticker) TelefamCrimson else Color.Gray.copy(alpha = 0.45f)),
        modifier = Modifier
          .clip(RoundedCornerShape(14.dp))
          .clickable(enabled = !media.isPreparing, onClick = onToggleStickerCutout)
          .testTag("comments_toggle_sticker_cutout"),
      ) {
        Text(
          text = stringResource(R.string.comments_sticker_cutout),
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = if (isSticker) TelefamPureWhite else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    } else {
      Text(
        text = media.mediaType.replaceFirstChar { it.uppercase() },
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }

    Spacer(modifier = Modifier.weight(1f))
    Box(
      modifier = Modifier
        .size(28.dp)
        .clip(CircleShape)
        .clickable(onClick = onClear),
      contentAlignment = Alignment.Center,
    ) {
      LucideCloseIcon(tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 14.dp)
    }
  }
}
