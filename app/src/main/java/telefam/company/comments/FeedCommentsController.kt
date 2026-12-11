package telefam.company.comments

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import telefam.company.core.NetworkTier
import telefam.company.data.local.FeedCommentEntity
import telefam.company.data.network.GiflyMediaItemDto
import telefam.company.data.repository.ContactToggleResult
import telefam.company.data.repository.TelefamRepository
import telefam.company.stars.StarsFeatureController
import telefam.company.ui.viewmodel.FeedUiItem
import telefam.company.ui.viewmodel.TelefamUiState
import java.util.Locale

data class CommentPendingMedia(
  val mediaType: String, // photo | sticker | gif | clip
  val mediaId: String = "",
  val mediaUrl: String = "",
  val previewUrl: String = "",
  val localFilePath: String = "",
  val localUri: Uri? = null,
  val transparentBg: Boolean = false,
  val canToggleStickerCutout: Boolean = false,
  val isPreparing: Boolean = false,
)

data class FeedCommentsUiState(
  val activePost: FeedUiItem? = null,
  val comments: List<FeedCommentEntity> = emptyList(),
  val totalComments: Long = 0L,
  val canComment: Boolean = true,
  val whoCanComment: String = "everyone",
  val isLoading: Boolean = false,
  val isLoadingMore: Boolean = false,
  val hasMore: Boolean = false,
  val currentPage: Int = 1,
  val isOfflineCacheOnly: Boolean = false,
  val networkUnreachable: Boolean = false,
  val errorMessage: String? = null,
  val toastMessage: String? = null,
  val composerText: String = "",
  val replyingToComment: FeedCommentEntity? = null,
  val editingComment: FeedCommentEntity? = null,
  val pendingMedia: CommentPendingMedia? = null,
  val isSending: Boolean = false,
  val showStickerSheet: Boolean = false,
  val giflyTab: String = "stickers",
  val giflyQuery: String = "",
  val giflyItems: List<GiflyMediaItemDto> = emptyList(),
  val giflyPage: Int = 1,
  val giflyHasNext: Boolean = false,
  val isGiflyLoading: Boolean = false,
  val isGiflyLoadingMore: Boolean = false,
  val giflyPreviewItem: GiflyMediaItemDto? = null,
  val expandedReplyThreadIds: Set<String> = emptySet(),
  val hiddenReplyThreadIds: Set<String> = emptySet(),
  val loadingReplyParentIds: Set<String> = emptySet(),
  val replyPageByParent: Map<String, Int> = emptyMap(),
  val hasMoreRepliesByParent: Map<String, Boolean> = emptyMap(),
  val translatingCommentIds: Set<String> = emptySet(),
  val showingOriginalIds: Set<String> = emptySet(),
  val translationErrorByCommentId: Map<String, String> = emptyMap(),
  val fullScreenMediaUrl: String? = null,
  val fullScreenMediaTransparent: Boolean = false,
  val reportTargetComment: FeedCommentEntity? = null,
)

class FeedCommentsController(
  private val scope: CoroutineScope,
  private val repository: TelefamRepository,
  private val starsController: StarsFeatureController,
  private val uiStateFlow: MutableStateFlow<TelefamUiState>,
) {
  private val commentsRepo = repository.commentsRepository
  private val chatRepo = repository.chatRepository

  private var observeJob: Job? = null
  private var giflySearchJob: Job? = null

  init {
    // Silent background sync when returning online or signing in
    scope.launch {
      uiStateFlow
        .map { (it.isAuthenticated && it.networkTier != NetworkTier.OFFLINE) to it.commentsState.activePost?.postId }
        .distinctUntilChanged()
        .collect { (online, openPostId) ->
          if (online) {
            commentsRepo.flushPendingCommentOps()
            if (!openPostId.isNullOrBlank()) {
              fetchPage(openPostId, page = 1, append = false)
            }
          }
        }
    }

    // Real-time WebSocket listeners for comment creation/deletion/pin/like if broadcast by backend
    scope.launch {
      chatRepo.wsEvents.collect { ev ->
        val openPostId = uiStateFlow.value.commentsState.activePost?.postId ?: return@collect
        if (ev.event.contains("comment", ignoreCase = true) || ev.event == "star_gift_received") {
          fetchPage(openPostId, page = 1, append = false)
        }
      }
    }
  }

  private inline fun updateComments(crossinline transform: (FeedCommentsUiState) -> FeedCommentsUiState) {
    uiStateFlow.update { cur -> cur.copy(commentsState = transform(cur.commentsState)) }
  }

  fun openForPost(post: FeedUiItem) {
    observeJob?.cancel()
    val prevPostId = uiStateFlow.value.commentsState.activePost?.postId
    updateComments {
      FeedCommentsUiState(
        activePost = post,
        totalComments = post.commentsCount,
        isLoading = true,
        comments = if (prevPostId == post.postId) it.comments else emptyList(),
      )
    }

    observeJob = scope.launch {
      commentsRepo.observeCommentsForPost(post.postId).collect { list ->
        updateComments { s ->
          if (s.activePost?.postId != post.postId) return@updateComments s
          val computedTotal = maxOf(s.totalComments, list.count { it.parentCommentId.isBlank() }.toLong())
          s.copy(comments = list, totalComments = computedTotal)
        }
      }
    }
    scope.launch {
      fetchPage(post.postId, page = 1, append = false)
    }
  }

  fun close() {
    observeJob?.cancel()
    observeJob = null
    giflySearchJob?.cancel()
    updateComments { FeedCommentsUiState() }
  }

  fun retry() {
    val post = uiStateFlow.value.commentsState.activePost ?: return
    updateComments { it.copy(isLoading = true, networkUnreachable = false, errorMessage = null) }
    scope.launch {
      commentsRepo.flushPendingCommentOps()
      fetchPage(post.postId, page = 1, append = false)
    }
  }

  fun loadNextPage() {
    val cur = uiStateFlow.value.commentsState
    val post = cur.activePost ?: return
    if (cur.isLoading || cur.isLoadingMore || !cur.hasMore) return
    val nextPage = cur.currentPage + 1
    updateComments { it.copy(isLoadingMore = true) }
    scope.launch {
      fetchPage(post.postId, page = nextPage, append = true)
    }
  }

  private suspend fun fetchPage(postId: String, page: Int, append: Boolean) {
    when (val res = commentsRepo.loadCommentsPage(postId, page = page, pageSize = 20)) {
      is CommentsLoadResult.Loaded -> {
        updateComments { s ->
          if (s.activePost?.postId != postId) return@updateComments s
          val nextTotal = maxOf(res.totalComments, s.comments.count { it.parentCommentId.isBlank() }.toLong())
          s.copy(
            totalComments = nextTotal,
            canComment = res.canComment,
            whoCanComment = res.whoCanComment,
            currentPage = res.page,
            hasMore = res.hasMore,
            isLoading = false,
            isLoadingMore = false,
            isOfflineCacheOnly = res.fromCacheOnly,
            networkUnreachable = false,
            errorMessage = null,
          )
        }
        syncPostCommentCountInUi(postId, res.totalComments)
      }

      is CommentsLoadResult.Unreachable -> {
        updateComments { s ->
          if (s.activePost?.postId != postId) return@updateComments s
          s.copy(
            isLoading = false,
            isLoadingMore = false,
            networkUnreachable = s.comments.isEmpty() && !res.hasCached,
            errorMessage = if (append) null else res.message,
          )
        }
      }
    }
  }

  fun toggleExpandReplies(parentComment: FeedCommentEntity) {
    val cur = uiStateFlow.value.commentsState
    val postId = cur.activePost?.postId ?: return
    val pid = parentComment.commentId
    val loadedChildren = cur.comments.count { it.parentCommentId == pid || it.rootCommentId == pid && it.commentId != pid }
    val isCurrentlyExpanded = pid in cur.expandedReplyThreadIds && pid !in cur.hiddenReplyThreadIds

    // If user wants to hide already expanded replies
    if (isCurrentlyExpanded && loadedChildren >= parentComment.repliesCount) {
      updateComments { s ->
        s.copy(
          expandedReplyThreadIds = s.expandedReplyThreadIds - pid,
          hiddenReplyThreadIds = s.hiddenReplyThreadIds + pid,
        )
      }
      return
    }

    updateComments { s ->
      s.copy(
        expandedReplyThreadIds = s.expandedReplyThreadIds + pid,
        hiddenReplyThreadIds = s.hiddenReplyThreadIds - pid,
      )
    }

    val needsServerFetch = loadedChildren < parentComment.repliesCount || (cur.hasMoreRepliesByParent[pid] == true)
    if (needsServerFetch && pid !in cur.loadingReplyParentIds) {
      val nextPage = (cur.replyPageByParent[pid] ?: 0) + 1
      updateComments { it.copy(loadingReplyParentIds = it.loadingReplyParentIds + pid) }
      scope.launch {
        val result = commentsRepo.loadRepliesPage(postId, pid, page = nextPage, pageSize = 20)
        updateComments { s ->
          s.copy(
            loadingReplyParentIds = s.loadingReplyParentIds - pid,
            replyPageByParent = s.replyPageByParent + (pid to nextPage),
            hasMoreRepliesByParent = s.hasMoreRepliesByParent + (pid to (result.getOrNull() ?: false)),
          )
        }
      }
    }
  }

  fun hideReplies(parentCommentId: String) {
    updateComments { s ->
      s.copy(
        expandedReplyThreadIds = s.expandedReplyThreadIds - parentCommentId,
        hiddenReplyThreadIds = s.hiddenReplyThreadIds + parentCommentId,
      )
    }
  }

  fun setComposerText(text: String) {
    updateComments { it.copy(composerText = text) }
  }

  fun setReplyingTo(comment: FeedCommentEntity?) {
    updateComments {
      it.copy(
        replyingToComment = comment,
        editingComment = null,
      )
    }
  }

  fun startEditComment(comment: FeedCommentEntity) {
    updateComments {
      it.copy(
        editingComment = comment,
        replyingToComment = null,
        pendingMedia = null,
        showStickerSheet = false,
        composerText = comment.text,
      )
    }
  }

  fun cancelEditOrReply() {
    updateComments {
      it.copy(
        replyingToComment = null,
        editingComment = null,
        composerText = if (it.editingComment != null) "" else it.composerText,
      )
    }
  }

  fun onPhotoPicked(context: Context, uri: Uri, asSticker: Boolean = false) {
    updateComments {
      it.copy(
        showStickerSheet = false,
        editingComment = null,
        pendingMedia = CommentPendingMedia(
          mediaType = if (asSticker) "sticker" else "photo",
          localUri = uri,
          transparentBg = asSticker,
          canToggleStickerCutout = true,
          isPreparing = true,
        ),
      )
    }
    scope.launch {
      val res = commentsRepo.uploadCommentMedia(uri, asSticker)
      res.onSuccess { outcome ->
        updateComments { s ->
          val curMedia = s.pendingMedia ?: return@updateComments s
          if (curMedia.localUri != uri) return@updateComments s
          s.copy(
            pendingMedia = curMedia.copy(
              mediaType = outcome.mediaType,
              mediaId = outcome.mediaId,
              mediaUrl = outcome.mediaUrl,
              previewUrl = outcome.mediaUrl.ifBlank { outcome.localFilePath },
              localFilePath = outcome.localFilePath,
              transparentBg = outcome.transparentBg,
              isPreparing = false,
            ),
          )
        }
      }.onFailure { err ->
        updateComments { s ->
          s.copy(
            pendingMedia = null,
            toastMessage = err.message ?: "Unable to prepare image",
          )
        }
      }
    }
  }

  fun togglePendingStickerCutout(context: Context) {
    val media = uiStateFlow.value.commentsState.pendingMedia ?: return
    val uri = media.localUri ?: return
    val nextSticker = media.mediaType != "sticker"
    onPhotoPicked(context, uri, asSticker = nextSticker)
  }

  fun clearPendingMedia() {
    updateComments { it.copy(pendingMedia = null) }
  }

  fun toggleStickerSheet(open: Boolean? = null) {
    val cur = uiStateFlow.value.commentsState
    val wantOpen = open ?: !cur.showStickerSheet
    updateComments { it.copy(showStickerSheet = wantOpen, giflyPreviewItem = null) }
    if (wantOpen && cur.giflyItems.isEmpty()) {
      loadGifly(tab = cur.giflyTab, query = cur.giflyQuery, page = 1, append = false)
    }
  }

  fun selectGiflyTab(tab: String) {
    val cleanTab = tab.trim().lowercase().takeIf { it in listOf("stickers", "gifs", "clips") } ?: "stickers"
    updateComments { it.copy(giflyTab = cleanTab, giflyPage = 1, giflyItems = emptyList()) }
    loadGifly(tab = cleanTab, query = uiStateFlow.value.commentsState.giflyQuery, page = 1, append = false)
  }

  fun onGiflyQueryChanged(query: String) {
    updateComments { it.copy(giflyQuery = query, giflyPage = 1) }
    giflySearchJob?.cancel()
    giflySearchJob = scope.launch {
      delay(280L)
      loadGifly(tab = uiStateFlow.value.commentsState.giflyTab, query = query, page = 1, append = false)
    }
  }

  fun loadNextGiflyPage() {
    val cur = uiStateFlow.value.commentsState
    if (cur.isGiflyLoading || cur.isGiflyLoadingMore || !cur.giflyHasNext) return
    loadGifly(tab = cur.giflyTab, query = cur.giflyQuery, page = cur.giflyPage + 1, append = true)
  }

  fun previewGiflyItem(item: GiflyMediaItemDto?) {
    updateComments { it.copy(giflyPreviewItem = item) }
  }

  fun attachSelectedGiflyItem(item: GiflyMediaItemDto? = null) {
    val cur = uiStateFlow.value.commentsState
    val chosen = item ?: cur.giflyPreviewItem ?: return
    val resolvedType = when {
      cur.giflyTab == "gifs" || chosen.type.equals("gif", ignoreCase = true) -> "gif"
      cur.giflyTab == "clips" || chosen.type.equals("clip", ignoreCase = true) -> "clip"
      else -> "sticker"
    }
    val url = chosen.url.ifBlank { chosen.urlHd }.ifBlank { chosen.previewWebp }.ifBlank { chosen.preview }
    val preview = chosen.previewWebp.ifBlank { chosen.preview }.ifBlank { url }
    updateComments {
      it.copy(
        giflyPreviewItem = null,
        showStickerSheet = false,
        editingComment = null,
        pendingMedia = CommentPendingMedia(
          mediaType = resolvedType,
          mediaId = chosen.id.toString(),
          mediaUrl = url,
          previewUrl = preview,
          transparentBg = resolvedType == "sticker" || resolvedType == "gif" || resolvedType == "clip",
          canToggleStickerCutout = false,
          isPreparing = false,
        ),
      )
    }
  }

  private fun loadGifly(tab: String, query: String, page: Int, append: Boolean) {
    updateComments {
      if (append) it.copy(isGiflyLoadingMore = true) else it.copy(isGiflyLoading = true)
    }
    scope.launch {
      val resp = chatRepo.searchGiflyMedia(tab, query, page, perPage = 24)
      updateComments { s ->
        val merged = if (append) {
          (s.giflyItems + resp.items).distinctBy { "${it.id}_${it.slug}_${it.url}" }
        } else {
          resp.items
        }
        s.copy(
          giflyItems = merged,
          giflyPage = page,
          giflyHasNext = resp.hasNext,
          isGiflyLoading = false,
          isGiflyLoadingMore = false,
        )
      }
    }
  }

  fun submitComposer() {
    val cur = uiStateFlow.value.commentsState
    val post = cur.activePost ?: return
    if (cur.isSending || cur.pendingMedia?.isPreparing == true) return
    val text = cur.composerText.trim()

    val editTarget = cur.editingComment
    if (editTarget != null) {
      if (text.isBlank() && editTarget.mediaUrl.isBlank()) return
      updateComments { it.copy(isSending = true, composerText = "", editingComment = null) }
      scope.launch {
        val res = commentsRepo.editCommentOfflineFirst(editTarget.commentId, text)
        updateComments {
          it.copy(
            isSending = false,
            toastMessage = res.exceptionOrNull()?.message,
          )
        }
      }
      return
    }

    val media = cur.pendingMedia
    if (text.isBlank() && media == null) return
    val parentId = cur.replyingToComment?.commentId.orEmpty()

    updateComments {
      it.copy(
        isSending = true,
        composerText = "",
        replyingToComment = null,
        pendingMedia = null,
        showStickerSheet = false,
      )
    }

    scope.launch {
      val res = commentsRepo.createCommentOfflineFirst(
        postId = post.postId,
        isPostOwner = post.isOwner,
        parentCommentId = parentId,
        text = text,
        mediaType = media?.mediaType.orEmpty(),
        mediaId = media?.mediaId.orEmpty(),
        mediaUrl = media?.mediaUrl.orEmpty(),
        previewUrl = media?.previewUrl.orEmpty(),
        localMediaPath = media?.localFilePath.orEmpty(),
        transparentBg = media?.transparentBg == true,
      )
      res.onSuccess { created ->
        val nextCount = uiStateFlow.value.commentsState.totalComments
        syncPostCommentCountInUi(post.postId, nextCount)
        if (parentId.isNotBlank()) {
          val rootId = created.rootCommentId.ifBlank { parentId }
          updateComments { s ->
            s.copy(
              expandedReplyThreadIds = s.expandedReplyThreadIds + parentId + rootId,
              hiddenReplyThreadIds = s.hiddenReplyThreadIds - parentId - rootId,
            )
          }
        }
      }.onFailure { err ->
        updateComments { it.copy(toastMessage = err.message ?: "Unable to post comment") }
      }
      updateComments { it.copy(isSending = false) }
    }
  }

  fun sendStarsFromComposer() {
    val cur = uiStateFlow.value.commentsState
    val post = cur.activePost ?: return
    updateComments { it.copy(showStickerSheet = false) }
    starsController.openSendStarsForComment(
      postId = post.postId,
      recipientUserId = post.authorUserId,
      recipientFullName = post.authorFullName.ifBlank { post.authorUsername },
      recipientUsername = post.authorUsername,
      recipientAvatarUrl = post.authorAvatarUrl.orEmpty(),
      parentCommentId = cur.replyingToComment?.commentId.orEmpty(),
      commentText = cur.composerText.trim(),
      onVerified = { dto ->
        updateComments {
          it.copy(
            composerText = "",
            replyingToComment = null,
            pendingMedia = null,
            editingComment = null,
          )
        }
        syncPostCommentCountInUi(dto.postId, uiStateFlow.value.commentsState.totalComments + 1L)
      },
    )
  }

  fun toggleLike(commentId: String) {
    scope.launch {
      commentsRepo.toggleLikeOfflineFirst(commentId)
    }
  }

  fun togglePin(commentId: String) {
    scope.launch {
      val res = commentsRepo.togglePinOfflineFirst(commentId)
      res.onFailure { err ->
        updateComments { it.copy(toastMessage = err.message) }
      }
    }
  }

  fun deleteComment(commentId: String) {
    val postId = uiStateFlow.value.commentsState.activePost?.postId.orEmpty()
    scope.launch {
      commentsRepo.deleteCommentOfflineFirst(commentId)
      if (postId.isNotBlank()) {
        val next = (uiStateFlow.value.commentsState.totalComments - 1L).coerceAtLeast(0L)
        updateComments { it.copy(totalComments = next) }
        syncPostCommentCountInUi(postId, next)
      }
    }
  }

  fun openReportDialog(comment: FeedCommentEntity?) {
    updateComments { it.copy(reportTargetComment = comment) }
  }

  fun submitReport(commentId: String, reason: String) {
    updateComments { it.copy(reportTargetComment = null) }
    scope.launch {
      commentsRepo.reportComment(commentId, reason)
      updateComments { it.copy(toastMessage = "Reported") }
    }
  }

  fun translateComment(comment: FeedCommentEntity) {
    val targetLang = Locale.getDefault().language.ifBlank { "en" }
    val cid = comment.commentId
    val cur = uiStateFlow.value.commentsState
    if (cid in cur.translatingCommentIds) return

    if (comment.translatedText.isNotBlank() && comment.translatedLang.equals(targetLang, ignoreCase = true)) {
      val showingOriginal = cid in cur.showingOriginalIds
      updateComments { s ->
        s.copy(
          showingOriginalIds = if (showingOriginal) s.showingOriginalIds - cid else s.showingOriginalIds + cid,
        )
      }
      return
    }

    updateComments { s ->
      s.copy(
        translatingCommentIds = s.translatingCommentIds + cid,
        translationErrorByCommentId = s.translationErrorByCommentId - cid,
        showingOriginalIds = s.showingOriginalIds - cid,
      )
    }
    scope.launch {
      val res = commentsRepo.translateComment(cid, targetLang)
      updateComments { s ->
        s.copy(
          translatingCommentIds = s.translatingCommentIds - cid,
          translationErrorByCommentId = if (res.isFailure) {
            s.translationErrorByCommentId + (cid to (res.exceptionOrNull()?.message ?: "Translation unavailable"))
          } else {
            s.translationErrorByCommentId - cid
          },
        )
      }
    }
  }

  fun toggleFollowAuthor(authorUserId: String, currentlyFollowing: Boolean) {
    if (authorUserId.isBlank() || authorUserId == uiStateFlow.value.userId) return
    scope.launch {
      commentsRepo.markAuthorFollowedLocally(authorUserId, !currentlyFollowing)
      when (val res = repository.toggleFollowAuthorFromFeed(authorUserId, currentlyFollowing)) {
        is ContactToggleResult.RateLimited -> {
          commentsRepo.markAuthorFollowedLocally(authorUserId, currentlyFollowing)
          updateComments { it.copy(toastMessage = res.message) }
        }
        else -> Unit
      }
    }
  }

  fun openFullScreenMedia(url: String?, transparentBg: Boolean) {
    updateComments {
      it.copy(
        fullScreenMediaUrl = url,
        fullScreenMediaTransparent = transparentBg,
      )
    }
  }

  fun dismissToast() {
    updateComments { it.copy(toastMessage = null) }
  }

  private fun syncPostCommentCountInUi(postId: String, count: Long) {
    val clean = count.coerceAtLeast(0L)
    uiStateFlow.update { s ->
      s.copy(
        commentsState = if (s.commentsState.activePost?.postId == postId) {
          s.commentsState.copy(activePost = s.commentsState.activePost.copy(commentsCount = clean))
        } else {
          s.commentsState
        },
        homeFeedState = s.homeFeedState.copy(
          forYouItems = s.homeFeedState.forYouItems.map { if (it.postId == postId) it.copy(commentsCount = clean) else it },
          followingItems = s.homeFeedState.followingItems.map { if (it.postId == postId) it.copy(commentsCount = clean) else it },
        ),
        feedsState = s.feedsState.copy(
          searchResults = s.feedsState.searchResults.map { if (it.postId == postId) it.copy(commentsCount = clean) else it },
          searchViewerItems = s.feedsState.searchViewerItems?.map { if (it.postId == postId) it.copy(commentsCount = clean) else it },
        ),
        profileViewerItems = s.profileViewerItems?.map { if (it.postId == postId) it.copy(commentsCount = clean) else it },
      )
    }
  }
}
