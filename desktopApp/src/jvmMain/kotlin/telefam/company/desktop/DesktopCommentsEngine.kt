package telefam.company.desktop

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.awt.Color as AwtColor
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.ArrayDeque
import java.util.Locale
import java.util.UUID
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class DesktopFeedComment(
  val commentId: String,
  val postId: String,
  val parentCommentId: String = "",
  val rootCommentId: String = "",
  val depth: Int = 0,
  val authorUserId: String,
  val authorUsername: String,
  val authorFullName: String,
  val authorAvatarUrl: String = "",
  val authorVerified: Boolean = false,
  val isFollowingAuthor: Boolean = false,
  val isOwnComment: Boolean = false,
  val isPostOwner: Boolean = false,
  val text: String = "",
  val mediaType: String = "", // "" | photo | sticker | gif | clip
  val mediaId: String = "",
  val mediaUrl: String = "",
  val previewUrl: String = "",
  val localMediaPath: String = "",
  val transparentBg: Boolean = false,
  val starGiftAmount: Long = 0L,
  val starGiftTxId: String = "",
  val starGiftSenderName: String = "",
  val starGiftVerified: Boolean = false,
  val isPinned: Boolean = false,
  val pinnedAtMs: Long = 0L,
  val likesCount: Long = 0L,
  val repliesCount: Long = 0L,
  val isLiked: Boolean = false,
  val isEdited: Boolean = false,
  val isDeleted: Boolean = false,
  val syncState: String = "synced", // pending | synced
  val translatedText: String = "",
  val translatedLang: String = "",
  val createdAtMs: Long = 0L,
  val updatedAtMs: Long = 0L,
)

data class DesktopCommentPendingMedia(
  val mediaType: String, // photo | sticker | gif | clip
  val mediaId: String = "",
  val mediaUrl: String = "",
  val previewUrl: String = "",
  val localFilePath: String = "",
  val sourceFile: File? = null,
  val transparentBg: Boolean = false,
  val canToggleStickerCutout: Boolean = false,
  val isPreparing: Boolean = false,
)

data class DesktopPendingCommentOp(
  val opId: String,
  val opKind: String, // create | edit | delete | pin | like | report
  val postId: String,
  val commentId: String,
  val parentCommentId: String = "",
  val text: String = "",
  val mediaType: String = "",
  val mediaId: String = "",
  val mediaUrl: String = "",
  val previewUrl: String = "",
  val localFilePath: String = "",
  val transparentBg: Boolean = false,
  val boolFlag: Boolean = false,
  val createdAtMs: Long = 0L,
)

data class DesktopCommentsUiState(
  val activePost: DesktopFeedPost? = null,
  val comments: List<DesktopFeedComment> = emptyList(),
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
  val composerText: String = "",
  val replyingToComment: DesktopFeedComment? = null,
  val editingComment: DesktopFeedComment? = null,
  val pendingMedia: DesktopCommentPendingMedia? = null,
  val isSending: Boolean = false,
  val showStickerSheet: Boolean = false,
  val expandedReplyThreadIds: Set<String> = emptySet(),
  val hiddenReplyThreadIds: Set<String> = emptySet(),
  val loadingReplyParentIds: Set<String> = emptySet(),
  val replyPageByParent: Map<String, Int> = emptyMap(),
  val hasMoreRepliesByParent: Map<String, Boolean> = emptyMap(),
  val translatingCommentIds: Set<String> = emptySet(),
  val showingOriginalIds: Set<String> = emptySet(),
  val fullScreenMediaUrl: String? = null,
  val fullScreenMediaTransparent: Boolean = false,
  val reportTargetComment: DesktopFeedComment? = null,
  val toastMessage: String? = null,
)

class DesktopCommentsController(
  private val apiClient: DesktopApiClient,
  private val starsController: DesktopStarsController,
  private val onPostCommentCountChanged: (String, Long) -> Unit = { _, _ -> },
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val _state = MutableStateFlow(DesktopCommentsUiState())
  val state: StateFlow<DesktopCommentsUiState> = _state.asStateFlow()

  private val outboxOps = mutableListOf<DesktopPendingCommentOp>()
  private var ownerUserId: String = ""
  private var syncJob: Job? = null

  fun attachSession(userId: String) {
    val clean = userId.trim()
    if (clean.isBlank()) {
      detachSession()
      return
    }
    if (ownerUserId == clean && syncJob != null) return
    ownerUserId = clean
    loadOutboxFromDisk()
    syncJob?.cancel()
    syncJob = scope.launch {
      while (isActive) {
        flushPendingOutbox()
        delay(8_000L)
      }
    }
  }

  fun detachSession() {
    syncJob?.cancel()
    syncJob = null
    ownerUserId = ""
    synchronized(outboxOps) { outboxOps.clear() }
    _state.value = DesktopCommentsUiState()
  }

  fun openForPost(post: DesktopFeedPost) {
    val cached = loadPostCommentsCache(post.postId)
    val sortedCached = sortCommentsForDisplay(cached)
    _state.value = DesktopCommentsUiState(
      activePost = post,
      comments = sortedCached,
      totalComments = maxOf(post.commentsCount, sortedCached.count { it.parentCommentId.isBlank() }.toLong()),
      isLoading = true,
    )
    scope.launch {
      flushPendingOutbox()
      fetchPage(post.postId, page = 1, append = false)
    }
  }

  fun close() {
    _state.value = DesktopCommentsUiState()
  }

  fun retry() {
    val post = _state.value.activePost ?: return
    _state.update { it.copy(isLoading = true, networkUnreachable = false, errorMessage = null) }
    scope.launch {
      flushPendingOutbox()
      fetchPage(post.postId, page = 1, append = false)
    }
  }

  fun loadMoreComments() {
    val cur = _state.value
    val post = cur.activePost ?: return
    if (cur.isLoading || cur.isLoadingMore || !cur.hasMore) return
    _state.update { it.copy(isLoadingMore = true) }
    scope.launch {
      fetchPage(post.postId, page = cur.currentPage + 1, append = true)
    }
  }

  private fun fetchPage(postId: String, page: Int, append: Boolean) {
    val res = apiClient.executeChatRaw("GET", "/v1/feeds/posts/$postId/comments?page=$page&page_size=20")
    if (res != null && res.first in 200..299) {
      val map = runCatching { DesktopJson.parseObject(res.second) }.getOrNull() ?: emptyMap()
      if (DesktopJson.bool(map, "success")) {
        val rawItems = DesktopJson.objList(map, "items")
        val existingMap = _state.value.comments.associateBy { it.commentId }
        val flattened = flattenDtoList(rawItems, existingMap)
        val merged = if (append) {
          val byId = _state.value.comments.associateBy { it.commentId }.toMutableMap()
          flattened.forEach { byId[it.commentId] = it }
          byId.values.toList()
        } else {
          // Keep unsynced local pending comments while replacing synced set
          val pending = _state.value.comments.filter { it.syncState == "pending" }
          val byId = flattened.associateBy { it.commentId }.toMutableMap()
          pending.forEach { p ->
            if (!byId.containsKey(p.commentId)) byId[p.commentId] = p
          }
          byId.values.toList()
        }
        val sorted = sortCommentsForDisplay(merged)
        savePostCommentsCache(postId, sorted)

        val total = DesktopJson.long(map, "total_comments", sorted.size.toLong())
        val canComment = if (map.containsKey("can_comment")) DesktopJson.bool(map, "can_comment") else true
        val whoCan = DesktopJson.str(map, "who_can_comment").ifBlank { "everyone" }
        val hasMore = DesktopJson.bool(map, "has_more")

        onPostCommentCountChanged(postId, total)
        _state.update { s ->
          if (s.activePost?.postId != postId) return@update s
          s.copy(
            comments = sorted,
            totalComments = total,
            canComment = canComment,
            whoCanComment = whoCan,
            isLoading = false,
            isLoadingMore = false,
            hasMore = hasMore,
            currentPage = page,
            isOfflineCacheOnly = false,
            networkUnreachable = false,
            errorMessage = null,
          )
        }
        return
      }
    }

    val statusCode = res?.first ?: 0
    val hasCached = _state.value.comments.isNotEmpty()
    _state.update { s ->
      if (s.activePost?.postId != postId) return@update s
      if (statusCode == 403) {
        s.copy(
          isLoading = false,
          isLoadingMore = false,
          canComment = false,
          whoCanComment = "nobody",
          networkUnreachable = !hasCached,
          errorMessage = if (!hasCached) "Comments are restricted on this post" else null,
        )
      } else {
        s.copy(
          isLoading = false,
          isLoadingMore = false,
          isOfflineCacheOnly = hasCached,
          networkUnreachable = !hasCached,
          errorMessage = if (!hasCached) "Unable to reach Telefam servers. Check your internet connection." else null,
        )
      }
    }
  }

  fun loadMoreReplies(parentCommentId: String) {
    val cur = _state.value
    val post = cur.activePost ?: return
    if (cur.loadingReplyParentIds.contains(parentCommentId)) return
    val nextPage = (cur.replyPageByParent[parentCommentId] ?: 0) + 1
    _state.update {
      it.copy(
        expandedReplyThreadIds = it.expandedReplyThreadIds + parentCommentId,
        hiddenReplyThreadIds = it.hiddenReplyThreadIds - parentCommentId,
        loadingReplyParentIds = it.loadingReplyParentIds + parentCommentId,
      )
    }
    scope.launch {
      val res = apiClient.executeChatRaw("GET", "/v1/feeds/comments/$parentCommentId/replies?page=$nextPage&page_size=20")
      if (res != null && res.first in 200..299) {
        val map = runCatching { DesktopJson.parseObject(res.second) }.getOrNull() ?: emptyMap()
        if (DesktopJson.bool(map, "success")) {
          val hasMore = DesktopJson.bool(map, "has_more")
          val existingMap = _state.value.comments.associateBy { it.commentId }
          val items = DesktopJson.objList(map, "items").map { parseCommentDto(it, existingMap[DesktopJson.str(it, "comment_id")]) }
          _state.update { s ->
            val byId = s.comments.associateBy { it.commentId }.toMutableMap()
            items.forEach { byId[it.commentId] = it }
            val nextList = sortCommentsForDisplay(byId.values.toList())
            savePostCommentsCache(post.postId, nextList)
            s.copy(
              comments = nextList,
              loadingReplyParentIds = s.loadingReplyParentIds - parentCommentId,
              replyPageByParent = s.replyPageByParent + (parentCommentId to nextPage),
              hasMoreRepliesByParent = s.hasMoreRepliesByParent + (parentCommentId to hasMore),
            )
          }
          return@launch
        }
      }
      _state.update { s ->
        s.copy(loadingReplyParentIds = s.loadingReplyParentIds - parentCommentId)
      }
    }
  }

  fun hideReplies(parentCommentId: String) {
    _state.update {
      it.copy(
        expandedReplyThreadIds = it.expandedReplyThreadIds - parentCommentId,
        hiddenReplyThreadIds = it.hiddenReplyThreadIds + parentCommentId,
      )
    }
  }

  fun updateComposerText(text: String) {
    _state.update { it.copy(composerText = text.take(1000)) }
  }

  fun startReplyTo(comment: DesktopFeedComment) {
    _state.update { it.copy(replyingToComment = comment, editingComment = null) }
  }

  fun clearReplyTarget() {
    _state.update { it.copy(replyingToComment = null) }
  }

  fun startEditComment(comment: DesktopFeedComment) {
    _state.update {
      it.copy(
        editingComment = comment,
        replyingToComment = null,
        composerText = comment.text,
        pendingMedia = null,
      )
    }
  }

  fun cancelEditComment() {
    _state.update { it.copy(editingComment = null, composerText = "") }
  }

  fun openStickerSheet() {
    _state.update { it.copy(showStickerSheet = true) }
  }

  fun closeStickerSheet() {
    _state.update { it.copy(showStickerSheet = false) }
  }

  fun attachGiflyMedia(item: DesktopGiflyMediaItem, tab: DesktopGiflyTab) {
    val bestUrl = item.bestAnimatedUrl
    val isSticker = tab == DesktopGiflyTab.STICKERS || item.type.equals("sticker", ignoreCase = true)
    val mediaType = when (tab) {
      DesktopGiflyTab.STICKERS -> "sticker"
      DesktopGiflyTab.GIFS -> "gif"
      DesktopGiflyTab.CLIPS -> "clip"
    }
    _state.update {
      it.copy(
        showStickerSheet = false,
        pendingMedia = DesktopCommentPendingMedia(
          mediaType = mediaType,
          mediaId = if (item.id > 0) "gifly_${item.id}" else "",
          mediaUrl = bestUrl,
          previewUrl = item.preview.ifBlank { bestUrl },
          transparentBg = isSticker || mediaType == "gif" || mediaType == "clip",
          canToggleStickerCutout = false,
          isPreparing = false,
        ),
      )
    }
  }

  fun prepareImageFile(file: File, asSticker: Boolean) {
    _state.update {
      it.copy(
        pendingMedia = DesktopCommentPendingMedia(
          mediaType = if (asSticker) "sticker" else "photo",
          sourceFile = file,
          localFilePath = file.absolutePath,
          transparentBg = asSticker,
          canToggleStickerCutout = true,
          isPreparing = true,
        ),
      )
    }
    scope.launch {
      val prepared = processAndUploadImageFile(file, asSticker)
      _state.update { cur ->
        if (prepared == null) {
          cur.copy(pendingMedia = null, toastMessage = "Unable to process selected image")
        } else {
          cur.copy(pendingMedia = prepared)
        }
      }
    }
  }

  fun toggleStickerCutoutMode() {
    val pending = _state.value.pendingMedia ?: return
    val src = pending.sourceFile ?: return
    if (!pending.canToggleStickerCutout) return
    val nextSticker = !pending.transparentBg
    prepareImageFile(src, asSticker = nextSticker)
  }

  fun clearPendingMedia() {
    _state.update { it.copy(pendingMedia = null) }
  }

  private fun processAndUploadImageFile(file: File, asSticker: Boolean): DesktopCommentPendingMedia? {
    val orig = runCatching { ImageIO.read(file) }.getOrNull() ?: return null
    val maxDim = if (asSticker) 512 else 1080
    val scale = max(orig.width, orig.height).let { m -> if (m > maxDim) maxDim.toDouble() / m else 1.0 }
    val w = max(1, (orig.width * scale).roundToInt())
    val h = max(1, (orig.height * scale).roundToInt())

    val resized = BufferedImage(w, h, if (asSticker) BufferedImage.TYPE_INT_ARGB else BufferedImage.TYPE_INT_RGB)
    val g = resized.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
    if (!asSticker) {
      g.color = AwtColor.WHITE
      g.fillRect(0, 0, w, h)
    }
    g.drawImage(orig, 0, 0, w, h, null)
    g.dispose()

    if (asSticker) {
      stripSolidBorderBackground(resized)
    }

    val tmpDir = File(System.getProperty("user.home", "."), ".telefam/comment_media").apply { mkdirs() }
    val ext = if (asSticker) "png" else "jpg"
    val mime = if (asSticker) "image/png" else "image/jpeg"
    val outFile = File(tmpDir, "cmt_${UUID.randomUUID()}.$ext")

    val baos = ByteArrayOutputStream()
    if (asSticker) {
      ImageIO.write(resized, "png", baos)
    } else {
      val writer = ImageIO.getImageWritersByFormatName("jpg").next()
      val param = writer.defaultWriteParam.apply {
        compressionMode = ImageWriteParam.MODE_EXPLICIT
        compressionQuality = 0.84f
      }
      ImageIO.createImageOutputStream(baos).use { ios ->
        writer.output = ios
        writer.write(null, IIOImage(resized, null, null), param)
      }
      writer.dispose()
    }
    val bytes = baos.toByteArray()
    outFile.writeBytes(bytes)

    val uploadRes = apiClient.uploadCommentPhotoMultipart(bytes, outFile.name, mime, asSticker)
    if (uploadRes != null && uploadRes.first in 200..299) {
      val m = runCatching { DesktopJson.parseObject(uploadRes.second) }.getOrNull() ?: emptyMap()
      if (DesktopJson.bool(m, "success")) {
        return DesktopCommentPendingMedia(
          mediaType = DesktopJson.str(m, "media_type").ifBlank { if (asSticker) "sticker" else "photo" },
          mediaId = DesktopJson.str(m, "media_id"),
          mediaUrl = apiClient.resolveMediaUrl(DesktopJson.str(m, "media_url")),
          previewUrl = apiClient.resolveMediaUrl(DesktopJson.str(m, "media_url")),
          localFilePath = outFile.absolutePath,
          sourceFile = file,
          transparentBg = asSticker,
          canToggleStickerCutout = true,
          isPreparing = false,
        )
      }
    }

    // Offline fallback: keep local file so silent outbox sync uploads when reconnected
    return DesktopCommentPendingMedia(
      mediaType = if (asSticker) "sticker" else "photo",
      mediaId = "local_${UUID.randomUUID()}",
      mediaUrl = "",
      previewUrl = "",
      localFilePath = outFile.absolutePath,
      sourceFile = file,
      transparentBg = asSticker,
      canToggleStickerCutout = true,
      isPreparing = false,
    )
  }

  private fun stripSolidBorderBackground(img: BufferedImage) {
    val w = img.width
    val h = img.height
    if (w < 8 || h < 8) return
    val corners = listOf(
      img.getRGB(0, 0),
      img.getRGB(w - 1, 0),
      img.getRGB(0, h - 1),
      img.getRGB(w - 1, h - 1),
    )
    // Skip if already transparent
    if (corners.any { ((it ushr 24) and 0xFF) < 200 }) return

    val c0 = corners[0]
    val r0 = (c0 ushr 16) and 0xFF
    val g0 = (c0 ushr 8) and 0xFF
    val b0 = c0 and 0xFF
    val uniformBorder = corners.all { c ->
      val r = (c ushr 16) and 0xFF
      val g = (c ushr 8) and 0xFF
      val b = c and 0xFF
      abs(r - r0) < 28 && abs(g - g0) < 28 && abs(b - b0) < 28
    }
    if (!uniformBorder) return

    val visited = BooleanArray(w * h)
    val q = ArrayDeque<Int>()
    for (x in 0 until w) {
      q.add(x)
      q.add((h - 1) * w + x)
    }
    for (y in 1 until h - 1) {
      q.add(y * w)
      q.add(y * w + (w - 1))
    }
    while (q.isNotEmpty()) {
      val idx = q.removeFirst()
      if (visited[idx]) continue
      visited[idx] = true
      val x = idx % w
      val y = idx / w
      val px = img.getRGB(x, y)
      val r = (px ushr 16) and 0xFF
      val g = (px ushr 8) and 0xFF
      val b = px and 0xFF
      val dist = abs(r - r0) + abs(g - g0) + abs(b - b0)
      if (dist <= 75) {
        img.setRGB(x, y, 0x00000000)
        if (x > 0) q.add(idx - 1)
        if (x + 1 < w) q.add(idx + 1)
        if (y > 0) q.add(idx - w)
        if (y + 1 < h) q.add(idx + w)
      }
    }
  }

  fun submitComposer() {
    val cur = _state.value
    val post = cur.activePost ?: return
    if (!cur.canComment) {
      _state.update { it.copy(toastMessage = "Comments are turned off on this post") }
      return
    }
    val editTarget = cur.editingComment
    val text = cur.composerText.trim()
    val pending = cur.pendingMedia

    if (editTarget != null) {
      if (text.isBlank()) {
        _state.update { it.copy(toastMessage = "Comment cannot be empty") }
        return
      }
      applyLocalEdit(editTarget, text)
      return
    }

    if (pending?.isPreparing == true) {
      _state.update { it.copy(toastMessage = "Preparing media...") }
      return
    }
    if (text.isBlank() && pending == null) return

    val parent = cur.replyingToComment
    val now = System.currentTimeMillis()
    val opId = "cmt_op_${UUID.randomUUID()}"
    val localId = "local_$opId"
    val depth = if (parent != null) (parent.depth + 1).coerceAtMost(4) else 0

    val optimistic = DesktopFeedComment(
      commentId = localId,
      postId = post.postId,
      parentCommentId = parent?.commentId.orEmpty(),
      rootCommentId = if (parent != null) parent.rootCommentId.ifBlank { parent.commentId } else localId,
      depth = depth,
      authorUserId = ownerUserId.ifBlank { apiClient.session.userId },
      authorUsername = apiClient.session.username.ifBlank { "me" },
      authorFullName = apiClient.session.fullName.ifBlank { apiClient.session.username.ifBlank { "You" } },
      isOwnComment = true,
      isPostOwner = post.isOwner,
      text = text,
      mediaType = pending?.mediaType.orEmpty(),
      mediaId = pending?.mediaId.orEmpty(),
      mediaUrl = pending?.mediaUrl.orEmpty(),
      previewUrl = pending?.previewUrl.orEmpty(),
      localMediaPath = pending?.localFilePath.orEmpty(),
      transparentBg = pending?.transparentBg == true,
      syncState = "pending",
      createdAtMs = now,
      updatedAtMs = now,
    )

    _state.update { s ->
      var baseList = s.comments
      if (parent != null) {
        baseList = baseList.map { c ->
          if (c.commentId == parent.commentId) c.copy(repliesCount = c.repliesCount + 1) else c
        }
      }
      val nextList = sortCommentsForDisplay(baseList + optimistic)
      savePostCommentsCache(post.postId, nextList)
      val nextTotal = if (parent == null) s.totalComments + 1 else s.totalComments
      onPostCommentCountChanged(post.postId, nextTotal)
      s.copy(
        comments = nextList,
        totalComments = nextTotal,
        composerText = "",
        replyingToComment = null,
        pendingMedia = null,
        expandedReplyThreadIds = if (parent != null) s.expandedReplyThreadIds + parent.commentId else s.expandedReplyThreadIds,
        hiddenReplyThreadIds = if (parent != null) s.hiddenReplyThreadIds - parent.commentId else s.hiddenReplyThreadIds,
      )
    }

    val op = DesktopPendingCommentOp(
      opId = opId,
      opKind = "create",
      postId = post.postId,
      commentId = localId,
      parentCommentId = parent?.commentId.orEmpty(),
      text = text,
      mediaType = pending?.mediaType.orEmpty(),
      mediaId = pending?.mediaId.orEmpty(),
      mediaUrl = pending?.mediaUrl.orEmpty(),
      previewUrl = pending?.previewUrl.orEmpty(),
      localFilePath = pending?.localFilePath.orEmpty(),
      transparentBg = pending?.transparentBg == true,
      createdAtMs = now,
    )
    enqueueOp(op)
    scope.launch { flushPendingOutbox() }
  }

  private fun applyLocalEdit(target: DesktopFeedComment, newText: String) {
    val now = System.currentTimeMillis()
    _state.update { s ->
      val nextList = s.comments.map {
        if (it.commentId == target.commentId) it.copy(text = newText, isEdited = true, updatedAtMs = now, syncState = "pending") else it
      }
      s.activePost?.let { savePostCommentsCache(it.postId, nextList) }
      s.copy(comments = nextList, editingComment = null, composerText = "")
    }
    enqueueOp(
      DesktopPendingCommentOp(
        opId = "edit_${UUID.randomUUID()}",
        opKind = "edit",
        postId = target.postId,
        commentId = target.commentId,
        text = newText,
        createdAtMs = now,
      ),
    )
    scope.launch { flushPendingOutbox() }
  }

  fun toggleLike(comment: DesktopFeedComment) {
    val want = !comment.isLiked
    _state.update { s ->
      val next = s.comments.map {
        if (it.commentId == comment.commentId) {
          it.copy(
            isLiked = want,
            likesCount = if (want) it.likesCount + 1 else (it.likesCount - 1).coerceAtLeast(0L),
          )
        } else it
      }
      val sorted = sortCommentsForDisplay(next)
      s.activePost?.let { savePostCommentsCache(it.postId, sorted) }
      s.copy(comments = sorted)
    }
    enqueueOp(
      DesktopPendingCommentOp(
        opId = "like_${UUID.randomUUID()}",
        opKind = "like",
        postId = comment.postId,
        commentId = comment.commentId,
        boolFlag = want,
        createdAtMs = System.currentTimeMillis(),
      ),
    )
    scope.launch { flushPendingOutbox() }
  }

  fun togglePin(comment: DesktopFeedComment) {
    val post = _state.value.activePost ?: return
    if (!post.isOwner || comment.parentCommentId.isNotBlank()) return
    val wantPin = !comment.isPinned
    val now = System.currentTimeMillis()
    _state.update { s ->
      val next = s.comments.map { c ->
        when {
          c.commentId == comment.commentId -> c.copy(isPinned = wantPin, pinnedAtMs = if (wantPin) now else 0L)
          wantPin && c.parentCommentId.isBlank() && c.isPinned -> c.copy(isPinned = false, pinnedAtMs = 0L)
          else -> c
        }
      }
      val sorted = sortCommentsForDisplay(next)
      savePostCommentsCache(post.postId, sorted)
      s.copy(comments = sorted, toastMessage = if (wantPin) "Pinned" else "Unpinned")
    }
    enqueueOp(
      DesktopPendingCommentOp(
        opId = "pin_${UUID.randomUUID()}",
        opKind = "pin",
        postId = post.postId,
        commentId = comment.commentId,
        boolFlag = wantPin,
        createdAtMs = now,
      ),
    )
    scope.launch { flushPendingOutbox() }
  }

  fun deleteComment(comment: DesktopFeedComment) {
    val post = _state.value.activePost ?: return
    _state.update { s ->
      val next = s.comments.filterNot {
        it.commentId == comment.commentId || it.parentCommentId == comment.commentId
      }
      savePostCommentsCache(post.postId, next)
      val nextTotal = if (comment.parentCommentId.isBlank()) (s.totalComments - 1).coerceAtLeast(0L) else s.totalComments
      onPostCommentCountChanged(post.postId, nextTotal)
      s.copy(comments = next, totalComments = nextTotal, toastMessage = "Deleted")
    }
    enqueueOp(
      DesktopPendingCommentOp(
        opId = "del_${UUID.randomUUID()}",
        opKind = "delete",
        postId = post.postId,
        commentId = comment.commentId,
        createdAtMs = System.currentTimeMillis(),
      ),
    )
    scope.launch { flushPendingOutbox() }
  }

  fun openReportDialog(comment: DesktopFeedComment) {
    _state.update { it.copy(reportTargetComment = comment) }
  }

  fun dismissReportDialog() {
    _state.update { it.copy(reportTargetComment = null) }
  }

  fun submitReport(comment: DesktopFeedComment, reason: String) {
    _state.update { it.copy(reportTargetComment = null, toastMessage = "Reported") }
    enqueueOp(
      DesktopPendingCommentOp(
        opId = "rep_${UUID.randomUUID()}",
        opKind = "report",
        postId = comment.postId,
        commentId = comment.commentId,
        text = reason,
        createdAtMs = System.currentTimeMillis(),
      ),
    )
    scope.launch { flushPendingOutbox() }
  }

  fun toggleTranslateComment(comment: DesktopFeedComment) {
    val cur = _state.value
    if (comment.translatedText.isNotBlank()) {
      _state.update { s ->
        val showOrig = s.showingOriginalIds.contains(comment.commentId)
        s.copy(
          showingOriginalIds = if (showOrig) s.showingOriginalIds - comment.commentId else s.showingOriginalIds + comment.commentId,
        )
      }
      return
    }
    if (cur.translatingCommentIds.contains(comment.commentId)) return
    val targetLang = Locale.getDefault().language.trim().lowercase().ifBlank { "en" }
    _state.update { it.copy(translatingCommentIds = it.translatingCommentIds + comment.commentId) }

    scope.launch {
      val body = "{\"target_lang\":\"${DesktopJson.escape(targetLang)}\"}"
      val res = apiClient.executeChatRaw("POST", "/v1/feeds/comments/${comment.commentId}/translate", body)
      if (res != null && res.first in 200..299) {
        val m = runCatching { DesktopJson.parseObject(res.second) }.getOrNull() ?: emptyMap()
        if (DesktopJson.bool(m, "success")) {
          val translated = DesktopJson.str(m, "translated_text")
          val lang = DesktopJson.str(m, "target_lang")
            .ifBlank { DesktopJson.str(m, "target_language") }
            .ifBlank { targetLang }
          _state.update { s ->
            val next = s.comments.map {
              if (it.commentId == comment.commentId) it.copy(translatedText = translated, translatedLang = lang) else it
            }
            s.copy(
              comments = next,
              translatingCommentIds = s.translatingCommentIds - comment.commentId,
              showingOriginalIds = s.showingOriginalIds - comment.commentId,
            )
          }
          return@launch
        }
      }
      _state.update { s ->
        s.copy(
          translatingCommentIds = s.translatingCommentIds - comment.commentId,
          toastMessage = "Translation unavailable",
        )
      }
    }
  }

  fun toggleFollowCommentAuthor(comment: DesktopFeedComment) {
    if (comment.isOwnComment) return
    val want = !comment.isFollowingAuthor
    _state.update { s ->
      val next = s.comments.map {
        if (it.authorUserId == comment.authorUserId) it.copy(isFollowingAuthor = want) else it
      }
      s.copy(comments = next)
    }
    scope.launch {
      apiClient.setFollowContact(comment.authorUserId, want)
    }
  }

  fun openStarGiftFlow() {
    val cur = _state.value
    val post = cur.activePost ?: return
    if (!cur.canComment) {
      _state.update { it.copy(toastMessage = "Comments are turned off on this post") }
      return
    }
    if (post.isOwner) {
      _state.update { it.copy(toastMessage = "Select another creator's post to send Stars") }
      return
    }
    starsController.openSendStarsForComment(
      target = DesktopStarGiftRecipientTarget(
        userId = post.authorUserId,
        fullName = post.authorFullName.ifBlank { post.authorUsername },
        username = post.authorUsername,
        avatarUrl = post.authorAvatarUrl,
        isOnline = false,
        postId = post.postId,
        parentCommentId = cur.replyingToComment?.commentId.orEmpty(),
        commentText = cur.composerText.trim(),
      ),
    ) { commentDtoMap ->
      val created = parseCommentDto(commentDtoMap, null)
      _state.update { s ->
        if (s.activePost?.postId != created.postId) return@update s
        val byId = s.comments.associateBy { it.commentId }.toMutableMap()
        byId[created.commentId] = created
        val sorted = sortCommentsForDisplay(byId.values.toList())
        savePostCommentsCache(created.postId, sorted)
        val nextTotal = s.totalComments + if (created.parentCommentId.isBlank()) 1 else 0
        onPostCommentCountChanged(created.postId, nextTotal)
        s.copy(
          comments = sorted,
          totalComments = nextTotal,
          composerText = "",
          replyingToComment = null,
        )
      }
    }
  }

  fun openFullScreenMedia(url: String, transparentBg: Boolean) {
    _state.update { it.copy(fullScreenMediaUrl = url, fullScreenMediaTransparent = transparentBg) }
  }

  fun closeFullScreenMedia() {
    _state.update { it.copy(fullScreenMediaUrl = null) }
  }

  fun clearToast() {
    _state.update { it.copy(toastMessage = null) }
  }

  private fun enqueueOp(op: DesktopPendingCommentOp) {
    synchronized(outboxOps) {
      outboxOps.add(op)
      saveOutboxToDiskLocked()
    }
  }

  private fun flushPendingOutbox() {
    if (apiClient.session.accessToken.isBlank()) return
    val snapshot = synchronized(outboxOps) { outboxOps.toList() }
    if (snapshot.isEmpty()) return

    var changed = false
    for (op in snapshot) {
      val succeeded = when (op.opKind) {
        "create" -> executeCreateOp(op)
        "edit" -> {
          val r = apiClient.executeChatRaw(
            "PUT",
            "/v1/feeds/comments/${op.commentId}",
            "{\"text\":\"${DesktopJson.escape(op.text)}\"}",
          )
          r != null && (r.first in 200..299 || r.first == 404)
        }
        "delete" -> {
          val r = apiClient.executeChatRaw("DELETE", "/v1/feeds/comments/${op.commentId}")
          r != null && (r.first in 200..299 || r.first == 404)
        }
        "pin" -> {
          val r = apiClient.executeChatRaw(
            "POST",
            "/v1/feeds/comments/${op.commentId}/pin",
            "{\"pinned\":${op.boolFlag}}",
          )
          r != null && r.first in 200..299
        }
        "like" -> {
          val r = apiClient.executeChatRaw(
            "POST",
            "/v1/feeds/comments/${op.commentId}/like",
            "{\"like\":${op.boolFlag}}",
          )
          r != null && r.first in 200..299
        }
        "report" -> {
          val r = apiClient.executeChatRaw(
            "POST",
            "/v1/feeds/comments/${op.commentId}/report",
            "{\"reason\":\"${DesktopJson.escape(op.text)}\"}",
          )
          r != null && r.first in 200..299
        }
        else -> true
      }

      if (succeeded) {
        synchronized(outboxOps) {
          outboxOps.removeAll { it.opId == op.opId }
          changed = true
        }
      } else {
        break
      }
    }

    if (changed) {
      synchronized(outboxOps) { saveOutboxToDiskLocked() }
    }
  }

  private fun executeCreateOp(op: DesktopPendingCommentOp): Boolean {
    var mediaUrl = op.mediaUrl
    var mediaId = op.mediaId
    var mediaType = op.mediaType
    if (mediaUrl.isBlank() && op.localFilePath.isNotBlank()) {
      val f = File(op.localFilePath)
      if (f.exists()) {
        val mime = if (op.transparentBg || f.name.endsWith(".png", true)) "image/png" else "image/jpeg"
        val upRes = apiClient.uploadCommentPhotoMultipart(f.readBytes(), f.name, mime, op.transparentBg)
        if (upRes == null || upRes.first !in 200..299) return false
        val um = runCatching { DesktopJson.parseObject(upRes.second) }.getOrNull() ?: emptyMap()
        if (!DesktopJson.bool(um, "success")) return false
        mediaUrl = apiClient.resolveMediaUrl(DesktopJson.str(um, "media_url"))
        mediaId = DesktopJson.str(um, "media_id")
        mediaType = DesktopJson.str(um, "media_type").ifBlank { op.mediaType }
      }
    }

    val body = buildString {
      append('{')
      append("\"client_op_id\":\"").append(DesktopJson.escape(op.opId)).append("\",")
      if (op.parentCommentId.isNotBlank()) {
        append("\"parent_comment_id\":\"").append(DesktopJson.escape(op.parentCommentId)).append("\",")
      }
      append("\"text\":\"").append(DesktopJson.escape(op.text)).append("\",")
      if (mediaType.isNotBlank()) append("\"media_type\":\"").append(DesktopJson.escape(mediaType)).append("\",")
      if (mediaId.isNotBlank()) append("\"media_id\":\"").append(DesktopJson.escape(mediaId)).append("\",")
      if (mediaUrl.isNotBlank()) append("\"media_url\":\"").append(DesktopJson.escape(mediaUrl)).append("\",")
      if (op.previewUrl.isNotBlank()) append("\"preview_url\":\"").append(DesktopJson.escape(op.previewUrl)).append("\",")
      append("\"transparent_bg\":").append(op.transparentBg)
      append('}')
    }
    val res = apiClient.executeChatRaw("POST", "/v1/feeds/posts/${op.postId}/comments", body) ?: return false
    if (res.first == 403) {
      // Privacy blocked -> roll back optimistic local comment
      _state.update { s ->
        val filtered = s.comments.filterNot { it.commentId == op.commentId }
        savePostCommentsCache(op.postId, filtered)
        s.copy(comments = filtered, canComment = false, toastMessage = "Comments restricted by post privacy")
      }
      return true
    }
    if (res.first !in 200..299) return false
    val m = runCatching { DesktopJson.parseObject(res.second) }.getOrNull() ?: return true
    val serverObj = DesktopJson.objOrNull(m, "comment") ?: return true
    val synced = parseCommentDto(serverObj, null).copy(localMediaPath = op.localFilePath)
    _state.update { s ->
      if (s.activePost?.postId != op.postId) return@update s
      val updated = sortCommentsForDisplay(s.comments.filterNot { it.commentId == op.commentId || it.commentId == synced.commentId } + synced)
      savePostCommentsCache(op.postId, updated)
      s.copy(comments = updated)
    }
    return true
  }

  private fun flattenDtoList(
    dtos: List<Map<String, Any?>>,
    existing: Map<String, DesktopFeedComment>,
  ): List<DesktopFeedComment> {
    val out = mutableListOf<DesktopFeedComment>()
    dtos.forEach { d ->
      val parentId = DesktopJson.str(d, "comment_id")
      out.add(parseCommentDto(d, existing[parentId]))
      DesktopJson.objList(d, "preview_replies").forEach { r ->
        val rid = DesktopJson.str(r, "comment_id")
        out.add(parseCommentDto(r, existing[rid]))
      }
    }
    return out
  }

  private fun parseCommentDto(m: Map<String, Any?>, existing: DesktopFeedComment?): DesktopFeedComment =
    DesktopFeedComment(
      commentId = DesktopJson.str(m, "comment_id"),
      postId = DesktopJson.str(m, "post_id"),
      parentCommentId = DesktopJson.str(m, "parent_comment_id"),
      rootCommentId = DesktopJson.str(m, "root_comment_id"),
      depth = DesktopJson.long(m, "depth", 0L).toInt(),
      authorUserId = DesktopJson.str(m, "author_user_id"),
      authorUsername = DesktopJson.str(m, "author_username"),
      authorFullName = DesktopJson.str(m, "author_full_name"),
      authorAvatarUrl = apiClient.resolveMediaUrl(DesktopJson.str(m, "author_avatar_url")),
      authorVerified = DesktopJson.bool(m, "author_verified"),
      isFollowingAuthor = DesktopJson.bool(m, "is_following_author"),
      isOwnComment = DesktopJson.bool(m, "is_own_comment"),
      isPostOwner = DesktopJson.bool(m, "is_post_owner"),
      text = DesktopJson.str(m, "text"),
      mediaType = DesktopJson.str(m, "media_type"),
      mediaId = DesktopJson.str(m, "media_id"),
      mediaUrl = apiClient.resolveMediaUrl(DesktopJson.str(m, "media_url")),
      previewUrl = apiClient.resolveMediaUrl(DesktopJson.str(m, "preview_url")),
      localMediaPath = existing?.localMediaPath.orEmpty(),
      transparentBg = DesktopJson.bool(m, "transparent_bg"),
      starGiftAmount = DesktopJson.long(m, "star_gift_amount", 0L),
      starGiftTxId = DesktopJson.str(m, "star_gift_tx_id"),
      starGiftSenderName = DesktopJson.str(m, "star_gift_sender_name"),
      starGiftVerified = DesktopJson.bool(m, "star_gift_verified"),
      isPinned = DesktopJson.bool(m, "is_pinned"),
      pinnedAtMs = DesktopJson.long(m, "pinned_at_ms", 0L),
      likesCount = DesktopJson.long(m, "likes_count", 0L),
      repliesCount = DesktopJson.long(m, "replies_count", 0L),
      isLiked = DesktopJson.bool(m, "is_liked"),
      isEdited = DesktopJson.bool(m, "is_edited"),
      isDeleted = DesktopJson.bool(m, "is_deleted"),
      syncState = "synced",
      translatedText = existing?.translatedText.orEmpty(),
      translatedLang = existing?.translatedLang.orEmpty(),
      createdAtMs = DesktopJson.long(m, "created_at_ms", 0L),
      updatedAtMs = DesktopJson.long(m, "updated_at_ms", 0L),
    )

  private fun sortCommentsForDisplay(list: List<DesktopFeedComment>): List<DesktopFeedComment> {
    val top = list.filter { it.parentCommentId.isBlank() }
      .sortedWith(
        compareByDescending<DesktopFeedComment> { it.isPinned }
          .thenByDescending { it.likesCount }
          .thenByDescending { it.createdAtMs },
      )
    val replies = list.filter { it.parentCommentId.isNotBlank() }
      .sortedBy { it.createdAtMs }
    return top + replies
  }

  private fun savePostCommentsCache(postId: String, comments: List<DesktopFeedComment>) {
    val json = buildString {
      append("{\"items\":[")
      comments.forEachIndexed { idx, c ->
        if (idx > 0) append(',')
        append('{')
        append("\"comment_id\":\"").append(DesktopJson.escape(c.commentId)).append("\",")
        append("\"post_id\":\"").append(DesktopJson.escape(c.postId)).append("\",")
        append("\"parent_comment_id\":\"").append(DesktopJson.escape(c.parentCommentId)).append("\",")
        append("\"root_comment_id\":\"").append(DesktopJson.escape(c.rootCommentId)).append("\",")
        append("\"depth\":").append(c.depth).append(',')
        append("\"author_user_id\":\"").append(DesktopJson.escape(c.authorUserId)).append("\",")
        append("\"author_username\":\"").append(DesktopJson.escape(c.authorUsername)).append("\",")
        append("\"author_full_name\":\"").append(DesktopJson.escape(c.authorFullName)).append("\",")
        append("\"author_avatar_url\":\"").append(DesktopJson.escape(c.authorAvatarUrl)).append("\",")
        append("\"author_verified\":").append(c.authorVerified).append(',')
        append("\"is_following_author\":").append(c.isFollowingAuthor).append(',')
        append("\"is_own_comment\":").append(c.isOwnComment).append(',')
        append("\"is_post_owner\":").append(c.isPostOwner).append(',')
        append("\"text\":\"").append(DesktopJson.escape(c.text)).append("\",")
        append("\"media_type\":\"").append(DesktopJson.escape(c.mediaType)).append("\",")
        append("\"media_id\":\"").append(DesktopJson.escape(c.mediaId)).append("\",")
        append("\"media_url\":\"").append(DesktopJson.escape(c.mediaUrl)).append("\",")
        append("\"preview_url\":\"").append(DesktopJson.escape(c.previewUrl)).append("\",")
        append("\"local_media_path\":\"").append(DesktopJson.escape(c.localMediaPath)).append("\",")
        append("\"transparent_bg\":").append(c.transparentBg).append(',')
        append("\"star_gift_amount\":").append(c.starGiftAmount).append(',')
        append("\"star_gift_tx_id\":\"").append(DesktopJson.escape(c.starGiftTxId)).append("\",")
        append("\"star_gift_sender_name\":\"").append(DesktopJson.escape(c.starGiftSenderName)).append("\",")
        append("\"star_gift_verified\":").append(c.starGiftVerified).append(',')
        append("\"is_pinned\":").append(c.isPinned).append(',')
        append("\"pinned_at_ms\":").append(c.pinnedAtMs).append(',')
        append("\"likes_count\":").append(c.likesCount).append(',')
        append("\"replies_count\":").append(c.repliesCount).append(',')
        append("\"is_liked\":").append(c.isLiked).append(',')
        append("\"is_edited\":").append(c.isEdited).append(',')
        append("\"sync_state\":\"").append(DesktopJson.escape(c.syncState)).append("\",")
        append("\"created_at_ms\":").append(c.createdAtMs).append(',')
        append("\"updated_at_ms\":").append(c.updatedAtMs)
        append('}')
      }
      append("]}")
    }
    apiClient.saveCachedText("comments_cache_$postId.json", json)
  }

  private fun loadPostCommentsCache(postId: String): List<DesktopFeedComment> {
    val raw = apiClient.loadCachedText("comments_cache_$postId.json") ?: return emptyList()
    val map = runCatching { DesktopJson.parseObject(raw) }.getOrNull() ?: return emptyList()
    return DesktopJson.objList(map, "items").map { m ->
      parseCommentDto(m, null).copy(
        localMediaPath = DesktopJson.str(m, "local_media_path"),
        syncState = DesktopJson.str(m, "sync_state").ifBlank { "synced" },
      )
    }
  }

  private fun saveOutboxToDiskLocked() {
    val uid = ownerUserId.ifBlank { return }
    val json = buildString {
      append("{\"ops\":[")
      outboxOps.forEachIndexed { idx, o ->
        if (idx > 0) append(',')
        append('{')
        append("\"op_id\":\"").append(DesktopJson.escape(o.opId)).append("\",")
        append("\"op_kind\":\"").append(DesktopJson.escape(o.opKind)).append("\",")
        append("\"post_id\":\"").append(DesktopJson.escape(o.postId)).append("\",")
        append("\"comment_id\":\"").append(DesktopJson.escape(o.commentId)).append("\",")
        append("\"parent_comment_id\":\"").append(DesktopJson.escape(o.parentCommentId)).append("\",")
        append("\"text\":\"").append(DesktopJson.escape(o.text)).append("\",")
        append("\"media_type\":\"").append(DesktopJson.escape(o.mediaType)).append("\",")
        append("\"media_id\":\"").append(DesktopJson.escape(o.mediaId)).append("\",")
        append("\"media_url\":\"").append(DesktopJson.escape(o.mediaUrl)).append("\",")
        append("\"preview_url\":\"").append(DesktopJson.escape(o.previewUrl)).append("\",")
        append("\"local_file_path\":\"").append(DesktopJson.escape(o.localFilePath)).append("\",")
        append("\"transparent_bg\":").append(o.transparentBg).append(',')
        append("\"bool_flag\":").append(o.boolFlag).append(',')
        append("\"created_at_ms\":").append(o.createdAtMs)
        append('}')
      }
      append("]}")
    }
    apiClient.saveCachedText("comments_outbox_$uid.json", json)
  }

  private fun loadOutboxFromDisk() {
    val uid = ownerUserId.ifBlank { return }
    val raw = apiClient.loadCachedText("comments_outbox_$uid.json") ?: return
    val map = runCatching { DesktopJson.parseObject(raw) }.getOrNull() ?: return
    synchronized(outboxOps) {
      outboxOps.clear()
      DesktopJson.objList(map, "ops").forEach { m ->
        outboxOps.add(
          DesktopPendingCommentOp(
            opId = DesktopJson.str(m, "op_id"),
            opKind = DesktopJson.str(m, "op_kind"),
            postId = DesktopJson.str(m, "post_id"),
            commentId = DesktopJson.str(m, "comment_id"),
            parentCommentId = DesktopJson.str(m, "parent_comment_id"),
            text = DesktopJson.str(m, "text"),
            mediaType = DesktopJson.str(m, "media_type"),
            mediaId = DesktopJson.str(m, "media_id"),
            mediaUrl = DesktopJson.str(m, "media_url"),
            previewUrl = DesktopJson.str(m, "preview_url"),
            localFilePath = DesktopJson.str(m, "local_file_path"),
            transparentBg = DesktopJson.bool(m, "transparent_bg"),
            boolFlag = DesktopJson.bool(m, "bool_flag"),
            createdAtMs = DesktopJson.long(m, "created_at_ms", 0L),
          ),
        )
      }
    }
  }
}
