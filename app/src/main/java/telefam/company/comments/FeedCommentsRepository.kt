package telefam.company.comments

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import telefam.company.core.NetworkTier
import telefam.company.data.local.DeviceIdentityStore
import telefam.company.data.local.FeedCommentEntity
import telefam.company.data.local.PendingCommentOpEntity
import telefam.company.data.local.TelefamDao
import telefam.company.data.network.CommentMediaUploadResponseDto
import telefam.company.data.network.CommentTranslateResponseDto
import telefam.company.data.network.CommentsPageResponseDto
import telefam.company.data.network.CreateCommentRequestDto
import telefam.company.data.network.EditCommentRequestDto
import telefam.company.data.network.FeedCommentDto
import telefam.company.data.network.NetworkQualityMonitor
import telefam.company.data.network.ReportCommentRequestDto
import telefam.company.data.network.TelefamApiService
import telefam.company.data.network.ToggleCommentBoolDto
import telefam.company.data.network.TranslateCommentRequestDto
import telefam.company.media.MediaUploadProcessor
import telefam.company.translation.OnDeviceTranslationOutcome
import telefam.company.translation.TelefamOnDeviceTranslator
import java.io.File
import java.io.IOException
import java.util.UUID

sealed class CommentsLoadResult {
  data class Loaded(
    val totalComments: Long,
    val canComment: Boolean,
    val whoCanComment: String,
    val page: Int,
    val hasMore: Boolean,
    val fromCacheOnly: Boolean,
    val networkReachable: Boolean,
  ) : CommentsLoadResult()

  data class Unreachable(val message: String, val hasCached: Boolean) : CommentsLoadResult()
}

data class CommentMediaUploadOutcome(
  val mediaType: String,
  val mediaId: String,
  val mediaUrl: String,
  val localFilePath: String,
  val transparentBg: Boolean,
)

class FeedCommentsRepository(
  private val appContext: Context,
  private val dao: TelefamDao,
  private val identityStore: DeviceIdentityStore,
  private val networkMonitor: NetworkQualityMonitor,
  private val apiService: TelefamApiService?,
  private val baseHttpUrl: String,
  private val deviceFingerprintProvider: suspend () -> String,
) {
  private val onDeviceTranslator by lazy { TelefamOnDeviceTranslator(appContext) }

  fun observeCommentsForPost(postId: String): Flow<List<FeedCommentEntity>> =
    dao.observeCommentsForPost(postId)

  suspend fun loadCommentsPage(
    postId: String,
    page: Int,
    pageSize: Int = 20,
  ): CommentsLoadResult = withContext(Dispatchers.IO) {
    val cleanPage = page.coerceAtLeast(1)
    val api = apiService
    val sess = identityStore.sessionFlow.first()
    val token = sess.accessToken?.trim().orEmpty()
    val cachedCount = dao.countCommentsForPost(postId)

    if (api == null || token.isBlank() || networkMonitor.networkTier.value == NetworkTier.OFFLINE) {
      return@withContext if (cachedCount > 0) {
        CommentsLoadResult.Loaded(
          totalComments = cachedCount.toLong(),
          canComment = true,
          whoCanComment = "everyone",
          page = cleanPage,
          hasMore = false,
          fromCacheOnly = true,
          networkReachable = false,
        )
      } else {
        CommentsLoadResult.Unreachable("Unable to connect to Telefam", hasCached = false)
      }
    }

    flushPendingCommentOps()

    val fp = deviceFingerprintProvider()
    val resp = runCatching {
      api.listPostComments("Bearer $token", fp, postId, cleanPage, pageSize)
    }.getOrElse { err ->
      return@withContext if (cachedCount > 0) {
        CommentsLoadResult.Loaded(
          totalComments = cachedCount.toLong(),
          canComment = true,
          whoCanComment = "everyone",
          page = cleanPage,
          hasMore = false,
          fromCacheOnly = true,
          networkReachable = false,
        )
      } else {
        val msg = if (err is IOException) "Unable to reach server" else (err.message ?: "Connection failed")
        CommentsLoadResult.Unreachable(msg, hasCached = false)
      }
    }

    val body: CommentsPageResponseDto? = resp.body()
    if (!resp.isSuccessful || body == null || !body.success) {
      return@withContext if (cachedCount > 0) {
        CommentsLoadResult.Loaded(
          totalComments = cachedCount.toLong(),
          canComment = true,
          whoCanComment = "everyone",
          page = cleanPage,
          hasMore = false,
          fromCacheOnly = true,
          networkReachable = resp.code() in 400..499,
        )
      } else {
        CommentsLoadResult.Unreachable(
          if (resp.code() == 403) "Comments are restricted on this post" else "Unable to load comments",
          hasCached = false,
        )
      }
    }

    if (cleanPage == 1) {
      dao.clearSyncedCommentsForPost(postId)
    }
    val existingMap = dao.getCommentsForPost(postId).associateBy { it.commentId }
    val entities = flattenWithPreviewReplies(body.items, existingMap)
    if (entities.isNotEmpty()) {
      dao.upsertFeedComments(entities)
    }
    dao.setCachedFeedPostCommentCount(postId, body.totalComments)

    CommentsLoadResult.Loaded(
      totalComments = body.totalComments,
      canComment = body.canComment,
      whoCanComment = body.whoCanComment,
      page = body.page,
      hasMore = body.hasMore,
      fromCacheOnly = false,
      networkReachable = true,
    )
  }

  suspend fun loadRepliesPage(
    postId: String,
    parentCommentId: String,
    page: Int = 1,
    pageSize: Int = 20,
  ): Result<Boolean> = withContext(Dispatchers.IO) {
    val api = apiService ?: return@withContext Result.failure(IllegalStateException("Network unavailable"))
    val token = identityStore.sessionFlow.first().accessToken?.trim().orEmpty()
    if (token.isBlank()) return@withContext Result.failure(IllegalStateException("Sign in required"))
    val fp = deviceFingerprintProvider()

    val resp = runCatching {
      api.listCommentReplies("Bearer $token", fp, parentCommentId, page.coerceAtLeast(1), pageSize)
    }.getOrElse { return@withContext Result.failure(it) }

    val body = resp.body()
    if (!resp.isSuccessful || body == null || !body.success) {
      return@withContext Result.failure(IllegalStateException("Unable to load replies"))
    }
    val existingMap = dao.getCommentsForPost(postId).associateBy { it.commentId }
    val entities = body.items.map { mapDtoToEntity(it, existingMap[it.commentId]) }
    if (entities.isNotEmpty()) {
      dao.upsertFeedComments(entities)
    }
    Result.success(body.hasMore)
  }

  suspend fun uploadCommentMedia(
    uri: Uri,
    asSticker: Boolean,
  ): Result<CommentMediaUploadOutcome> = withContext(Dispatchers.IO) {
    val processed = MediaUploadProcessor.compressCommentPhotoOrSticker(appContext, uri, asSticker)
      ?: return@withContext Result.failure(IllegalStateException("Unable to prepare selected image"))
    val file = File(processed.localFilePath)
    val api = apiService
    val token = identityStore.sessionFlow.first().accessToken?.trim().orEmpty()
    if (api == null || token.isBlank() || networkMonitor.networkTier.value == NetworkTier.OFFLINE) {
      return@withContext Result.success(
        CommentMediaUploadOutcome(
          mediaType = if (asSticker) "sticker" else "photo",
          mediaId = processed.localId,
          mediaUrl = "",
          localFilePath = processed.localFilePath,
          transparentBg = asSticker,
        ),
      )
    }

    val fp = deviceFingerprintProvider()
    val reqBody = file.asRequestBody(processed.mimeType.toMediaTypeOrNull())
    val resp = runCatching {
      api.uploadCommentPhoto("Bearer $token", fp, asSticker, reqBody)
    }.getOrElse {
      return@withContext Result.success(
        CommentMediaUploadOutcome(
          mediaType = if (asSticker) "sticker" else "photo",
          mediaId = processed.localId,
          mediaUrl = "",
          localFilePath = processed.localFilePath,
          transparentBg = asSticker,
        ),
      )
    }
    val body: CommentMediaUploadResponseDto? = resp.body()
    if (resp.isSuccessful && body != null && body.success) {
      Result.success(
        CommentMediaUploadOutcome(
          mediaType = body.mediaType.ifBlank { if (asSticker) "sticker" else "photo" },
          mediaId = body.mediaId,
          mediaUrl = resolveMediaUrl(body.mediaUrl),
          localFilePath = processed.localFilePath,
          transparentBg = body.transparentBg,
        ),
      )
    } else {
      Result.failure(IllegalStateException("Media upload failed"))
    }
  }

  suspend fun createCommentOfflineFirst(
    postId: String,
    isPostOwner: Boolean,
    parentCommentId: String = "",
    text: String,
    mediaType: String = "",
    mediaId: String = "",
    mediaUrl: String = "",
    previewUrl: String = "",
    localMediaPath: String = "",
    transparentBg: Boolean = false,
  ): Result<FeedCommentEntity> = withContext(Dispatchers.IO) {
    val cleanText = text.trim()
    if (cleanText.isBlank() && mediaUrl.isBlank() && localMediaPath.isBlank()) {
      return@withContext Result.failure(IllegalArgumentException("Comment cannot be empty"))
    }
    val sess = identityStore.sessionFlow.first()
    val userId = sess.userId.orEmpty().ifBlank { "local" }
    val prof = dao.getProfileByUserId(userId)
    val now = System.currentTimeMillis()
    val clientOpId = "cmt_op_${UUID.randomUUID()}"
    val localId = "local_$clientOpId"

    val parent = if (parentCommentId.isNotBlank()) dao.getFeedComment(parentCommentId) else null
    val depth = if (parent != null) (parent.depth + 1).coerceAtMost(4) else 0
    val rootId = if (parent != null) parent.rootCommentId.ifBlank { parent.commentId } else localId

    val resolvedType = mediaType.trim().lowercase()
    val resolvedMediaUrl = mediaUrl.trim()
    val optimistic = FeedCommentEntity(
      commentId = localId,
      postId = postId,
      parentCommentId = parentCommentId.trim(),
      rootCommentId = rootId,
      depth = depth,
      clientOpId = clientOpId,
      authorUserId = userId,
      authorUsername = prof?.username.orEmpty().ifBlank { "you" },
      authorFullName = prof?.fullName.orEmpty().ifBlank { "You" },
      authorAvatarUrl = prof?.avatarLocalPath.orEmpty(),
      authorIsVerified = true,
      authorIsFollowing = false,
      authorFollowsYou = false,
      text = cleanText,
      mediaType = resolvedType,
      mediaId = mediaId.trim(),
      mediaUrl = resolvedMediaUrl,
      previewUrl = previewUrl.trim().ifBlank { resolvedMediaUrl },
      localMediaPath = localMediaPath.trim(),
      transparentBg = transparentBg || resolvedType == "sticker" || resolvedType == "gif" || resolvedType == "clip",
      starAmount = 0L,
      starTxId = "",
      starVerified = false,
      isPinned = false,
      pinnedByUserId = "",
      likesCount = 0L,
      repliesCount = 0L,
      isLiked = false,
      isOwner = true,
      isPostOwner = isPostOwner,
      canEdit = true,
      canDelete = true,
      canPin = isPostOwner && parentCommentId.isBlank(),
      isEdited = false,
      hasMoreReplies = false,
      syncState = "pending",
      translatedText = "",
      translatedLang = "",
      createdAtMs = now,
      updatedAtMs = now,
    )
    dao.upsertFeedComment(optimistic)
    dao.adjustCachedFeedPostCommentCount(postId, 1L)
    if (parent != null) {
      dao.upsertFeedComment(parent.copy(repliesCount = parent.repliesCount + 1L))
    }

    val payload = JSONObject().apply {
      put("client_op_id", clientOpId)
      put("parent_comment_id", parentCommentId)
      put("text", cleanText)
      put("media_type", resolvedType)
      put("media_id", mediaId)
      put("media_url", resolvedMediaUrl)
      put("preview_url", previewUrl)
      put("local_media_path", localMediaPath)
      put("transparent_bg", transparentBg)
    }
    dao.enqueueCommentOp(
      PendingCommentOpEntity(
        opId = clientOpId,
        opKind = "create",
        postId = postId,
        commentId = localId,
        payloadJson = payload.toString(),
        createdAtMs = now,
        retryCount = 0,
        nextRetryAtMs = now,
      ),
    )

    val syncErr = flushSingleOpInternal(clientOpId)
    val latest = dao.getFeedComment(localId)
    if (syncErr != null && latest != null && syncErr.contains("restricted", ignoreCase = true)) {
      dao.deleteFeedCommentTree(localId)
      dao.deleteCommentOp(clientOpId)
      dao.adjustCachedFeedPostCommentCount(postId, -1L)
      return@withContext Result.failure(IllegalStateException(syncErr))
    }
    Result.success(latest ?: optimistic)
  }

  suspend fun editCommentOfflineFirst(commentId: String, newText: String): Result<Unit> = withContext(Dispatchers.IO) {
    val clean = newText.trim()
    val existing = dao.getFeedComment(commentId) ?: return@withContext Result.failure(IllegalStateException("Comment not found"))
    if (clean.isBlank() && existing.mediaUrl.isBlank()) {
      return@withContext Result.failure(IllegalArgumentException("Comment text cannot be empty"))
    }
    val now = System.currentTimeMillis()
    dao.upsertFeedComment(existing.copy(text = clean, isEdited = true, updatedAtMs = now, translatedText = "", translatedLang = ""))
    val opId = "edit_${UUID.randomUUID()}"
    dao.enqueueCommentOp(
      PendingCommentOpEntity(
        opId = opId,
        opKind = "edit",
        postId = existing.postId,
        commentId = commentId,
        payloadJson = JSONObject().put("text", clean).toString(),
        createdAtMs = now,
        retryCount = 0,
        nextRetryAtMs = now,
      ),
    )
    flushSingleOpInternal(opId)
    Result.success(Unit)
  }

  suspend fun deleteCommentOfflineFirst(commentId: String): Result<Unit> = withContext(Dispatchers.IO) {
    val existing = dao.getFeedComment(commentId) ?: return@withContext Result.success(Unit)
    dao.deleteFeedCommentTree(commentId)
    dao.adjustCachedFeedPostCommentCount(existing.postId, -1L)
    if (commentId.startsWith("local_")) {
      dao.deleteCommentOp(existing.clientOpId)
      return@withContext Result.success(Unit)
    }
    val opId = "del_${UUID.randomUUID()}"
    val now = System.currentTimeMillis()
    dao.enqueueCommentOp(
      PendingCommentOpEntity(
        opId = opId,
        opKind = "delete",
        postId = existing.postId,
        commentId = commentId,
        payloadJson = "{}",
        createdAtMs = now,
        retryCount = 0,
        nextRetryAtMs = now,
      ),
    )
    flushSingleOpInternal(opId)
    Result.success(Unit)
  }

  suspend fun toggleLikeOfflineFirst(commentId: String): Result<Unit> = withContext(Dispatchers.IO) {
    val existing = dao.getFeedComment(commentId) ?: return@withContext Result.failure(IllegalStateException("Comment not found"))
    val wantLike = !existing.isLiked
    val nextCount = (existing.likesCount + if (wantLike) 1L else -1L).coerceAtLeast(0L)
    dao.upsertFeedComment(existing.copy(isLiked = wantLike, likesCount = nextCount))
    if (commentId.startsWith("local_")) return@withContext Result.success(Unit)

    val opId = "like_${UUID.randomUUID()}"
    val now = System.currentTimeMillis()
    dao.enqueueCommentOp(
      PendingCommentOpEntity(
        opId = opId,
        opKind = "like",
        postId = existing.postId,
        commentId = commentId,
        payloadJson = JSONObject().put("like", wantLike).toString(),
        createdAtMs = now,
        retryCount = 0,
        nextRetryAtMs = now,
      ),
    )
    flushSingleOpInternal(opId)
    Result.success(Unit)
  }

  suspend fun togglePinOfflineFirst(commentId: String): Result<Unit> = withContext(Dispatchers.IO) {
    val existing = dao.getFeedComment(commentId) ?: return@withContext Result.failure(IllegalStateException("Comment not found"))
    if (!existing.canPin || existing.parentCommentId.isNotBlank()) {
      return@withContext Result.failure(IllegalStateException("Only top-level comments can be pinned by post owner"))
    }
    val wantPin = !existing.isPinned
    val now = System.currentTimeMillis()
    if (wantPin) {
      dao.unpinOtherCommentsForPost(existing.postId, commentId)
    }
    dao.upsertFeedComment(existing.copy(isPinned = wantPin, updatedAtMs = now))
    val opId = "pin_${UUID.randomUUID()}"
    dao.enqueueCommentOp(
      PendingCommentOpEntity(
        opId = opId,
        opKind = "pin",
        postId = existing.postId,
        commentId = commentId,
        payloadJson = JSONObject().put("pinned", wantPin).toString(),
        createdAtMs = now,
        retryCount = 0,
        nextRetryAtMs = now,
      ),
    )
    flushSingleOpInternal(opId)
    Result.success(Unit)
  }

  suspend fun reportComment(commentId: String, reason: String): Result<Unit> = withContext(Dispatchers.IO) {
    val existing = dao.getFeedComment(commentId) ?: return@withContext Result.failure(IllegalStateException("Comment not found"))
    val opId = "rep_${UUID.randomUUID()}"
    val now = System.currentTimeMillis()
    dao.enqueueCommentOp(
      PendingCommentOpEntity(
        opId = opId,
        opKind = "report",
        postId = existing.postId,
        commentId = commentId,
        payloadJson = JSONObject().put("reason", reason.ifBlank { "Inappropriate content" }).toString(),
        createdAtMs = now,
        retryCount = 0,
        nextRetryAtMs = now,
      ),
    )
    flushSingleOpInternal(opId)
    Result.success(Unit)
  }

  suspend fun translateComment(commentId: String, targetLang: String): Result<CommentTranslateResponseDto> = withContext(Dispatchers.IO) {
    val cleanLang = targetLang.trim().lowercase().take(16).ifBlank { "en" }
    val api = apiService
    val token = identityStore.sessionFlow.first().accessToken?.trim().orEmpty()
    if (api != null && token.isNotBlank() && networkMonitor.networkTier.value != NetworkTier.OFFLINE) {
      val fp = deviceFingerprintProvider()
      val resp = runCatching {
        api.translatePostComment("Bearer $token", fp, commentId, TranslateCommentRequestDto(targetLang = cleanLang))
      }.getOrNull()
      val body = resp?.body()
      if (resp != null && resp.isSuccessful && body != null && body.success && body.translatedText.isNotBlank()) {
        dao.updateCommentTranslation(commentId, body.translatedText, body.targetLang.ifBlank { cleanLang })
        return@withContext Result.success(body)
      }
    }

    val existingComment = dao.getFeedComment(commentId)
      ?: return@withContext Result.failure(IllegalStateException("Translation service unavailable"))
    val sourceText = existingComment.text.trim()
    if (sourceText.isBlank()) {
      return@withContext Result.failure(IllegalStateException("No text to translate"))
    }
    when (val localRes = onDeviceTranslator.translateOnDemand(sourceText, cleanLang, wifiOnlyDownloads = false)) {
      is OnDeviceTranslationOutcome.Success -> {
        dao.updateCommentTranslation(commentId, localRes.translatedText, localRes.targetLang)
        Result.success(
          CommentTranslateResponseDto(
            success = true,
            commentId = commentId,
            targetLang = localRes.targetLang,
            detectedLang = localRes.detectedLang,
            originalText = sourceText,
            translatedText = localRes.translatedText,
            cached = !localRes.downloadedOnDemand,
            serverEpochMs = System.currentTimeMillis(),
          ),
        )
      }
      is OnDeviceTranslationOutcome.Failed -> {
        Result.failure(IllegalStateException(localRes.reason.ifBlank { "Translation service unavailable" }))
      }
    }
  }

  suspend fun ingestVerifiedStarComment(dto: FeedCommentDto) = withContext(Dispatchers.IO) {
    val existing = dao.getFeedComment(dto.commentId)
    dao.upsertFeedComment(mapDtoToEntity(dto, existing))
    dao.adjustCachedFeedPostCommentCount(dto.postId, 1L)
  }

  suspend fun markAuthorFollowedLocally(authorUserId: String, isFollowing: Boolean) = withContext(Dispatchers.IO) {
    dao.updateCommentAuthorFollowing(authorUserId, isFollowing)
  }

  suspend fun flushPendingCommentOps() = withContext(Dispatchers.IO) {
    val api = apiService ?: return@withContext
    val token = identityStore.sessionFlow.first().accessToken?.trim().orEmpty()
    if (token.isBlank() || networkMonitor.networkTier.value == NetworkTier.OFFLINE) return@withContext
    val ready = dao.getReadyCommentOps(System.currentTimeMillis(), 20)
    for (op in ready) {
      flushOp(api, token, op)
    }
  }

  private suspend fun flushSingleOpInternal(opId: String): String? {
    val api = apiService ?: return null
    val token = identityStore.sessionFlow.first().accessToken?.trim().orEmpty()
    if (token.isBlank() || networkMonitor.networkTier.value == NetworkTier.OFFLINE) return null
    val op = dao.getReadyCommentOps(Long.MAX_VALUE, 50).firstOrNull { it.opId == opId } ?: return null
    return flushOp(api, token, op)
  }

  private suspend fun flushOp(api: TelefamApiService, token: String, op: PendingCommentOpEntity): String? {
    val fp = deviceFingerprintProvider()
    val payload = runCatching { JSONObject(op.payloadJson) }.getOrNull() ?: JSONObject()
    val now = System.currentTimeMillis()
    val retryDelay = minOf(60_000L, 2_000L shl op.retryCount.coerceAtMost(5))

    return when (op.opKind) {
      "create" -> {
        var mediaType = payload.optString("media_type")
        var mediaId = payload.optString("media_id")
        var mediaUrl = payload.optString("media_url")
        val localPath = payload.optString("local_media_path")
        val asSticker = mediaType == "sticker"
        if (mediaUrl.isBlank() && localPath.isNotBlank()) {
          val file = File(localPath)
          if (file.exists()) {
            val mime = if (asSticker) "image/png" else "image/jpeg"
            val upResp = runCatching {
              api.uploadCommentPhoto("Bearer $token", fp, asSticker, file.asRequestBody(mime.toMediaTypeOrNull()))
            }.getOrNull()
            val upBody = upResp?.body()
            if (upResp?.isSuccessful == true && upBody != null && upBody.success) {
              mediaType = upBody.mediaType.ifBlank { mediaType }
              mediaId = upBody.mediaId
              mediaUrl = upBody.mediaUrl
            } else {
              dao.scheduleCommentOpRetry(op.opId, op.retryCount + 1, now + retryDelay)
              return null
            }
          }
        }
        val req = CreateCommentRequestDto(
          clientOpId = payload.optString("client_op_id", op.opId),
          parentCommentId = payload.optString("parent_comment_id"),
          text = payload.optString("text"),
          mediaType = mediaType,
          mediaId = mediaId,
          mediaUrl = mediaUrl,
          previewUrl = payload.optString("preview_url"),
          transparentBg = payload.optBoolean("transparent_bg"),
        )
        val resp = runCatching { api.createPostComment("Bearer $token", fp, op.postId, req) }.getOrNull()
        val body = resp?.body()
        if (resp?.isSuccessful == true && body?.comment != null) {
          dao.deleteFeedCommentTree(op.commentId)
          dao.upsertFeedComment(mapDtoToEntity(body.comment, null))
          dao.setCachedFeedPostCommentCount(op.postId, body.totalComments)
          dao.deleteCommentOp(op.opId)
          null
        } else if (resp != null && resp.code() in 400..499) {
          dao.deleteCommentOp(op.opId)
          if (resp.code() == 403) "Comments restricted by privacy settings" else "Comment rejected"
        } else {
          dao.scheduleCommentOpRetry(op.opId, op.retryCount + 1, now + retryDelay)
          null
        }
      }

      "edit" -> {
        val resp = runCatching {
          api.editPostComment("Bearer $token", fp, op.commentId, EditCommentRequestDto(payload.optString("text")))
        }.getOrNull()
        if (resp?.isSuccessful == true && resp.body()?.comment != null) {
          val existing = dao.getFeedComment(op.commentId)
          dao.upsertFeedComment(mapDtoToEntity(resp.body()!!.comment!!, existing))
          dao.deleteCommentOp(op.opId)
        } else if (resp != null && resp.code() in 400..499) {
          dao.deleteCommentOp(op.opId)
        } else {
          dao.scheduleCommentOpRetry(op.opId, op.retryCount + 1, now + retryDelay)
        }
        null
      }

      "delete" -> {
        val resp = runCatching { api.deletePostComment("Bearer $token", fp, op.commentId) }.getOrNull()
        if (resp?.isSuccessful == true) {
          resp.body()?.let { dao.setCachedFeedPostCommentCount(op.postId, it.totalComments) }
          dao.deleteCommentOp(op.opId)
        } else if (resp != null && resp.code() in 400..499) {
          dao.deleteCommentOp(op.opId)
        } else {
          dao.scheduleCommentOpRetry(op.opId, op.retryCount + 1, now + retryDelay)
        }
        null
      }

      "like" -> {
        val wantLike = payload.optBoolean("like")
        val resp = runCatching {
          api.toggleCommentLike("Bearer $token", fp, op.commentId, ToggleCommentBoolDto(like = wantLike))
        }.getOrNull()
        if (resp?.isSuccessful == true && resp.body()?.comment != null) {
          val existing = dao.getFeedComment(op.commentId)
          dao.upsertFeedComment(mapDtoToEntity(resp.body()!!.comment!!, existing))
          dao.deleteCommentOp(op.opId)
        } else if (resp != null && resp.code() in 400..499) {
          dao.deleteCommentOp(op.opId)
        } else {
          dao.scheduleCommentOpRetry(op.opId, op.retryCount + 1, now + retryDelay)
        }
        null
      }

      "pin" -> {
        val wantPin = payload.optBoolean("pinned")
        val resp = runCatching {
          api.toggleCommentPin("Bearer $token", fp, op.commentId, ToggleCommentBoolDto(pinned = wantPin))
        }.getOrNull()
        if (resp?.isSuccessful == true && resp.body()?.comment != null) {
          val serverComment = resp.body()!!.comment!!
          if (serverComment.isPinned) {
            dao.unpinOtherCommentsForPost(op.postId, op.commentId)
          }
          val existing = dao.getFeedComment(op.commentId)
          dao.upsertFeedComment(mapDtoToEntity(serverComment, existing))
          dao.deleteCommentOp(op.opId)
        } else if (resp != null && resp.code() in 400..499) {
          dao.deleteCommentOp(op.opId)
        } else {
          dao.scheduleCommentOpRetry(op.opId, op.retryCount + 1, now + retryDelay)
        }
        null
      }

      "report" -> {
        val resp = runCatching {
          api.reportPostComment("Bearer $token", fp, op.commentId, ReportCommentRequestDto(payload.optString("reason")))
        }.getOrNull()
        if (resp?.isSuccessful == true || (resp != null && resp.code() in 400..499)) {
          dao.deleteCommentOp(op.opId)
        } else {
          dao.scheduleCommentOpRetry(op.opId, op.retryCount + 1, now + retryDelay)
        }
        null
      }

      else -> {
        dao.deleteCommentOp(op.opId)
        null
      }
    }
  }

  private fun flattenWithPreviewReplies(
    topLevel: List<FeedCommentDto>,
    existingMap: Map<String, FeedCommentEntity>,
  ): List<FeedCommentEntity> {
    val out = ArrayList<FeedCommentEntity>(topLevel.size * 2)
    for (dto in topLevel) {
      out += mapDtoToEntity(dto, existingMap[dto.commentId])
      for (reply in dto.previewReplies) {
        out += mapDtoToEntity(reply, existingMap[reply.commentId])
      }
    }
    return out
  }

  private fun mapDtoToEntity(dto: FeedCommentDto, existing: FeedCommentEntity?): FeedCommentEntity {
    return FeedCommentEntity(
      commentId = dto.commentId,
      postId = dto.postId,
      parentCommentId = dto.parentCommentId,
      rootCommentId = dto.rootCommentId.ifBlank { dto.commentId },
      depth = dto.depth,
      clientOpId = dto.clientOpId,
      authorUserId = dto.author.userId,
      authorUsername = dto.author.username,
      authorFullName = dto.author.fullName,
      authorAvatarUrl = resolveMediaUrl(dto.author.avatarUrl),
      authorIsVerified = dto.author.isVerified,
      authorIsFollowing = dto.author.isFollowing,
      authorFollowsYou = dto.author.followsYou,
      text = dto.text,
      mediaType = dto.mediaType,
      mediaId = dto.mediaId,
      mediaUrl = resolveMediaUrl(dto.mediaUrl),
      previewUrl = resolveMediaUrl(dto.previewUrl),
      localMediaPath = existing?.localMediaPath.orEmpty(),
      transparentBg = dto.transparentBg,
      starAmount = dto.starAmount,
      starTxId = dto.starTxId,
      starVerified = dto.starVerified,
      isPinned = dto.isPinned,
      pinnedByUserId = dto.pinnedByUserId,
      likesCount = dto.likesCount,
      repliesCount = dto.repliesCount,
      isLiked = dto.isLiked,
      isOwner = dto.isOwner,
      isPostOwner = dto.isPostOwner,
      canEdit = dto.canEdit,
      canDelete = dto.canDelete,
      canPin = dto.canPin,
      isEdited = dto.isEdited,
      hasMoreReplies = dto.hasMoreReplies,
      syncState = "synced",
      translatedText = existing?.translatedText.orEmpty(),
      translatedLang = existing?.translatedLang.orEmpty(),
      createdAtMs = dto.createdAtMs,
      updatedAtMs = dto.updatedAtMs,
    )
  }

  private fun resolveMediaUrl(raw: String): String {
    val clean = raw.trim()
    if (clean.isBlank()) return ""
    if (clean.startsWith("http://") || clean.startsWith("https://")) return clean
    val base = baseHttpUrl.trimEnd('/')
    return if (clean.startsWith("/")) "$base$clean" else "$base/$clean"
  }
}
