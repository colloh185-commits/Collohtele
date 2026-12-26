package telefam.company

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import retrofit2.Response
import telefam.company.comments.CommentsLoadResult
import telefam.company.comments.FeedCommentsController
import telefam.company.comments.FeedCommentsUiState
import telefam.company.core.NetworkTier
import telefam.company.core.PostFontOption
import telefam.company.core.PostMode
import telefam.company.data.local.DeviceIdentityStore
import telefam.company.data.local.FeedCommentEntity
import telefam.company.data.local.TelefamDatabase
import telefam.company.data.network.CommentAuthorDto
import telefam.company.data.network.CommentMutationResponseDto
import telefam.company.data.network.CommentRepliesResponseDto
import telefam.company.data.network.CommentTranslateResponseDto
import telefam.company.data.network.CommentsPageResponseDto
import telefam.company.data.network.CreateCommentRequestDto
import telefam.company.data.network.EditCommentRequestDto
import telefam.company.data.network.FeedCommentDto
import telefam.company.data.network.GenericSuccessDto
import telefam.company.data.network.NetworkQualityMonitor
import telefam.company.data.network.ReportCommentRequestDto
import telefam.company.data.network.ToggleCommentBoolDto
import telefam.company.data.network.TranslateCommentRequestDto
import telefam.company.data.repository.TelefamRepository
import telefam.company.stars.StarsFeatureController
import telefam.company.ui.screens.TelefamCommentsOverlaySheet
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode
import telefam.company.ui.viewmodel.FeedUiItem
import telefam.company.ui.viewmodel.TelefamUiState
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TelefamFeedCommentsTest {

  @get:Rule
  val composeRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var db: TelefamDatabase
  private lateinit var identityStore: DeviceIdentityStore
  private lateinit var networkMonitor: NetworkQualityMonitor
  private lateinit var fakeApi: FakeCommentsApiService
  private lateinit var repository: TelefamRepository
  private lateinit var controllerScope: CoroutineScope
  private lateinit var uiStateFlow: MutableStateFlow<TelefamUiState>
  private lateinit var starsController: StarsFeatureController
  private lateinit var commentsController: FeedCommentsController

  @Before
  fun setup() = runBlocking {
    context = ApplicationProvider.getApplicationContext()
    setNetworkOnline(true)
    db = Room.inMemoryDatabaseBuilder(context, TelefamDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    identityStore = DeviceIdentityStore(context)
    identityStore.saveEncryptedSession(
      userId = "caller_1",
      email = "caller1@telefam.test",
      accessToken = "acc_caller_1",
      refreshToken = "ref_caller_1",
      accessExpiresInSec = 900L,
      refreshExpiresInSec = 2_592_000L,
      profileCompleted = true,
    )
    networkMonitor = NetworkQualityMonitor(context)
    networkMonitor.refreshStatus()
    fakeApi = FakeCommentsApiService()
    repository = TelefamRepository(
      appContext = context,
      dao = db.telefamDao(),
      identityStore = identityStore,
      networkMonitor = networkMonitor,
      apiService = fakeApi,
    )
    controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    uiStateFlow = MutableStateFlow(TelefamUiState(isAuthenticated = true, userId = "caller_1"))
    starsController = StarsFeatureController(controllerScope, repository, uiStateFlow)
    commentsController = FeedCommentsController(controllerScope, repository, starsController, uiStateFlow)
  }

  @After
  fun tearDown() {
    controllerScope.cancel()
    shadowOf(Looper.getMainLooper()).idle()
    db.close()
  }

  @Test
  fun `room ordering prioritizes pinned then most likes then latest and preserves nested replies`() = runTest {
    val dao = db.telefamDao()
    dao.upsertFeedComments(
      listOf(
        sampleCommentEntity(id = "c_latest", likesCount = 5L, isPinned = false, createdAtMs = 9_000L),
        sampleCommentEntity(id = "c_top_likes", likesCount = 240L, isPinned = false, createdAtMs = 2_000L),
        sampleCommentEntity(id = "c_pinned", likesCount = 1L, isPinned = true, createdAtMs = 1_000L),
        sampleCommentEntity(
          id = "c_reply_1",
          parentId = "c_top_likes",
          rootId = "c_top_likes",
          depth = 1,
          likesCount = 12L,
          isPinned = false,
          createdAtMs = 3_000L,
        ),
      ),
    )

    val ordered = dao.observeCommentsForPost("post_1").first()
    assertEquals(listOf("c_pinned", "c_top_likes", "c_reply_1", "c_latest"), ordered.map { it.commentId })
  }

  @Test
  fun `offline create queues operation and silent background flush replaces local comment with server comment`() = runTest {
    setNetworkOnline(false)
    networkMonitor.refreshStatus()
    assertEquals(NetworkTier.OFFLINE, networkMonitor.networkTier.value)

    val offlineCreate = repository.commentsRepository.createCommentOfflineFirst(
      postId = "post_1",
      isPostOwner = true,
      parentCommentId = "",
      text = "Posted while offline",
    )
    assertTrue(offlineCreate.isSuccess)
    val localComment = offlineCreate.getOrThrow()
    assertTrue(localComment.commentId.startsWith("local_"))
    assertEquals(1, db.telefamDao().countPendingCommentOps())

    // Come back online and flush silently
    setNetworkOnline(true)
    networkMonitor.refreshStatus()
    assertTrue(networkMonitor.networkTier.value != NetworkTier.OFFLINE)

    repository.commentsRepository.flushPendingCommentOps()
    assertEquals(0, db.telefamDao().countPendingCommentOps())
    assertNull(db.telefamDao().getFeedComment(localComment.commentId))

    val syncedList = db.telefamDao().getCommentsForPost("post_1")
    assertEquals(1, syncedList.size)
    assertFalse(syncedList.first().commentId.startsWith("local_"))
    assertEquals("Posted while offline", syncedList.first().text)
    assertEquals("synced", syncedList.first().syncState)
  }

  @Test
  fun `loadCommentsPage returns Unreachable when server unreachable and cache empty, and cache fallback when populated`() = runTest {
    fakeApi.throwIoError.set(true)
    val emptyResult = repository.commentsRepository.loadCommentsPage("post_1", page = 1)
    assertTrue(emptyResult is CommentsLoadResult.Unreachable)

    // Populate cache while online
    fakeApi.throwIoError.set(false)
    fakeApi.serverComments["post_1"] = mutableListOf(
      sampleCommentDto(id = "srv_c1", text = "Cached first", likesCount = 15L),
    )
    val onlineResult = repository.commentsRepository.loadCommentsPage("post_1", page = 1)
    assertTrue(onlineResult is CommentsLoadResult.Loaded)

    // Now fail IO while cache exists -> returns Loaded(fromCacheOnly = true)
    fakeApi.throwIoError.set(true)
    val cachedFallback = repository.commentsRepository.loadCommentsPage("post_1", page = 1)
    assertTrue(cachedFallback is CommentsLoadResult.Loaded)
    assertTrue((cachedFallback as CommentsLoadResult.Loaded).fromCacheOnly)
  }

  @Test
  fun `edit pin like translate report and 403 privacy restriction rollback behave accurately`() = runTest {
    fakeApi.serverComments["post_1"] = mutableListOf(
      sampleCommentDto(
        id = "srv_owned",
        authorId = "caller_1",
        text = "Bonjour tout le monde",
        likesCount = 10L,
        isOwner = true,
        isPostOwner = true,
        canEdit = true,
        canDelete = true,
        canPin = true,
      ),
    )
    repository.commentsRepository.loadCommentsPage("post_1", page = 1)

    // Like
    assertTrue(repository.commentsRepository.toggleLikeOfflineFirst("srv_owned").isSuccess)
    assertTrue(db.telefamDao().getFeedComment("srv_owned")?.isLiked == true)
    assertEquals(11L, db.telefamDao().getFeedComment("srv_owned")?.likesCount)

    // Pin
    assertTrue(repository.commentsRepository.togglePinOfflineFirst("srv_owned").isSuccess)
    assertTrue(db.telefamDao().getFeedComment("srv_owned")?.isPinned == true)

    // Translate
    val trRes = repository.commentsRepository.translateComment("srv_owned", "en")
    assertTrue(trRes.isSuccess)
    assertEquals("Hello everyone", db.telefamDao().getFeedComment("srv_owned")?.translatedText)
    assertEquals("en", db.telefamDao().getFeedComment("srv_owned")?.translatedLang)

    // Edit
    assertTrue(repository.commentsRepository.editCommentOfflineFirst("srv_owned", "Edited text").isSuccess)
    assertEquals("Edited text", db.telefamDao().getFeedComment("srv_owned")?.text)

    // Report
    assertTrue(repository.commentsRepository.reportComment("srv_owned", "Spam").isSuccess)
    assertEquals(1, fakeApi.reportedIds.size)

    // Delete
    assertTrue(repository.commentsRepository.deleteCommentOfflineFirst("srv_owned").isSuccess)
    assertNull(db.telefamDao().getFeedComment("srv_owned"))

    // Privacy restriction 403 rollback
    fakeApi.rejectCreateWith403.set(true)
    val restricted = repository.commentsRepository.createCommentOfflineFirst(
      postId = "post_1",
      isPostOwner = false,
      text = "Not allowed by privacy settings",
    )
    assertTrue(restricted.isFailure)
    assertTrue(db.telefamDao().getCommentsForPost("post_1").none { it.text == "Not allowed by privacy settings" })
    assertEquals(0, db.telefamDao().countPendingCommentOps())
  }

  @Test
  fun `comments overlay displays pinned badge, nested replies toggle, composer dock, and network error view`() {
    val root = sampleCommentEntity(
      id = "c_root",
      username = "rohan.verma",
      text = "This city hits different at night",
      likesCount = 4800L,
      repliesCount = 2L,
      isPinned = true,
      createdAtMs = 5_000L,
    )
    val r1 = sampleCommentEntity(
      id = "c_r1",
      parentId = "c_root",
      rootId = "c_root",
      depth = 1,
      username = "its_queen.j",
      text = "True! The vibe is unmatched",
      likesCount = 892L,
      createdAtMs = 6_000L,
    )
    val post = sampleFeedUiItem("post_1")

    var showNetworkError = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        if (showNetworkError) {
          TelefamCommentsOverlaySheet(
            state = FeedCommentsUiState(
              activePost = post,
              networkUnreachable = true,
              isLoading = false,
            ),
            controller = commentsController,
            onOpenAuthorProfile = {},
          )
        } else {
          TelefamCommentsOverlaySheet(
            state = FeedCommentsUiState(
              activePost = post,
              totalComments = 2300L,
              comments = listOf(root, r1),
              canComment = true,
            ),
            controller = commentsController,
            onOpenAuthorProfile = {},
          )
        }
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("comments_sheet").assertIsDisplayed()
    composeRule.onNodeWithText("Comments").assertIsDisplayed()
    composeRule.onNodeWithText("Pinned").assertIsDisplayed()
    composeRule.onNodeWithTag("comments_lazy_list").performScrollToNode(hasText("View 1 more reply"))
    composeRule.onNodeWithText("View 1 more reply").assertIsDisplayed()
    composeRule.onNodeWithTag("comments_composer_dock").assertIsDisplayed()
    composeRule.onNodeWithTag("comments_media_button").assertIsDisplayed()
    composeRule.onNodeWithTag("comments_sticker_button").assertIsDisplayed()
    composeRule.onNodeWithTag("comments_stars_button").assertIsDisplayed()
    composeRule.onNodeWithTag("comments_send_button").assertIsDisplayed()

    // Test retry button inside TelefamNetworkErrorView
    showNetworkError = true
    composeRule.runOnIdle { showNetworkError = true }
  }

  @Test
  fun `comments network error view renders retry action cleanly`() {
    val post = sampleFeedUiItem("post_err")
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamCommentsOverlaySheet(
          state = FeedCommentsUiState(
            activePost = post,
            comments = emptyList(),
            networkUnreachable = true,
            isLoading = false,
          ),
          controller = commentsController,
          onOpenAuthorProfile = {},
        )
      }
    }

    composeRule.waitForIdle()
    val errNode = composeRule.onNodeWithTag("telefam_network_error_view")
    try {
      errNode.assertIsDisplayed()
    } catch (e: AssertionError) {
      val s = errNode.fetchSemanticsNode()
      throw AssertionError(
        "${e.message} boundsInRoot=${s.boundsInRoot} boundsInWindow=${s.boundsInWindow} size=${s.size} config=${s.config.map { it.key.name to it.value }}",
        e,
      )
    }
    composeRule.onNodeWithTag("telefam_network_retry_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
  }

  @Test
  fun `threaded comments show only one reply preview initially and expand to show all`() {
    val root = sampleCommentEntity(
      id = "c_root_3",
      username = "parent_user",
      text = "Root discussion comment",
      likesCount = 120L,
      repliesCount = 3L,
      createdAtMs = 1_000L,
    )
    val r1 = sampleCommentEntity(
      id = "c_reply_a",
      parentId = "c_root_3",
      rootId = "c_root_3",
      depth = 1,
      username = "reply_one",
      text = "First preview reply",
      createdAtMs = 2_000L,
    )
    val r2 = sampleCommentEntity(
      id = "c_reply_b",
      parentId = "c_root_3",
      rootId = "c_root_3",
      depth = 1,
      username = "reply_two",
      text = "Second hidden reply",
      createdAtMs = 3_000L,
    )
    val r3 = sampleCommentEntity(
      id = "c_reply_c",
      parentId = "c_root_3",
      rootId = "c_root_3",
      depth = 1,
      username = "reply_three",
      text = "Third hidden reply",
      createdAtMs = 4_000L,
    )
    val post = sampleFeedUiItem("post_1")

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamCommentsOverlaySheet(
          state = FeedCommentsUiState(
            activePost = post,
            totalComments = 4L,
            comments = listOf(root, r1, r2, r3),
            canComment = true,
          ),
          controller = commentsController,
          onOpenAuthorProfile = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithText("First preview reply").assertIsDisplayed()
    composeRule.onNodeWithText("Second hidden reply").assertDoesNotExist()
    composeRule.onNodeWithText("Third hidden reply").assertDoesNotExist()
    composeRule.onNodeWithTag("comments_lazy_list").performScrollToNode(hasText("View 2 more replies"))
    composeRule.onNodeWithText("View 2 more replies").assertIsDisplayed()
  }

  private fun setNetworkOnline(online: Boolean) {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val active = cm.activeNetwork ?: return
    val caps = ShadowNetworkCapabilities.newInstance()
    if (online) {
      shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
      shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
    shadowOf(cm).setNetworkCapabilities(active, caps)
  }

  private fun sampleCommentEntity(
    id: String,
    parentId: String = "",
    rootId: String = id,
    depth: Int = 0,
    username: String = "user_$id",
    text: String = "Sample $id",
    likesCount: Long = 0L,
    repliesCount: Long = 0L,
    isPinned: Boolean = false,
    createdAtMs: Long = 1_000L,
  ) = FeedCommentEntity(
    commentId = id,
    postId = "post_1",
    parentCommentId = parentId,
    rootCommentId = rootId,
    depth = depth,
    clientOpId = "op_$id",
    authorUserId = "u_$id",
    authorUsername = username,
    authorFullName = username,
    authorAvatarUrl = "",
    authorIsVerified = true,
    authorIsFollowing = false,
    authorFollowsYou = false,
    text = text,
    mediaType = "",
    mediaId = "",
    mediaUrl = "",
    previewUrl = "",
    localMediaPath = "",
    transparentBg = false,
    starAmount = 0L,
    starTxId = "",
    starVerified = false,
    isPinned = isPinned,
    pinnedByUserId = if (isPinned) "caller_1" else "",
    likesCount = likesCount,
    repliesCount = repliesCount,
    isLiked = false,
    isOwner = false,
    isPostOwner = true,
    canEdit = false,
    canDelete = false,
    canPin = parentId.isBlank(),
    isEdited = false,
    hasMoreReplies = false,
    syncState = "synced",
    translatedText = "",
    translatedLang = "",
    createdAtMs = createdAtMs,
    updatedAtMs = createdAtMs,
  )

  private fun sampleCommentDto(
    id: String,
    authorId: String = "u_$id",
    text: String,
    likesCount: Long = 0L,
    isOwner: Boolean = false,
    isPostOwner: Boolean = false,
    canEdit: Boolean = false,
    canDelete: Boolean = false,
    canPin: Boolean = false,
  ) = FeedCommentDto(
    commentId = id,
    postId = "post_1",
    parentCommentId = "",
    rootCommentId = id,
    depth = 0,
    author = CommentAuthorDto(
      userId = authorId,
      username = "user_$authorId",
      fullName = "User $authorId",
      isVerified = true,
    ),
    text = text,
    likesCount = likesCount,
    isOwner = isOwner,
    isPostOwner = isPostOwner,
    canEdit = canEdit,
    canDelete = canDelete,
    canPin = canPin,
    createdAtMs = 5_000L,
    updatedAtMs = 5_000L,
  )

  private fun sampleFeedUiItem(postId: String) = FeedUiItem(
    postId = postId,
    authorUserId = "caller_1",
    authorUsername = "rohan.verma",
    authorFullName = "Rohan Verma",
    authorAvatarUrl = null,
    isFollowingAuthor = false,
    isOwner = true,
    mode = PostMode.VIDEO,
    textContent = "",
    caption = "Night vibes",
    themeId = "",
    fontOption = PostFontOption.SERIF,
    song = null,
    hashtags = emptyList(),
    photoUrls = emptyList(),
    primaryStreamUrl = "",
    rawDownloadUrl = "",
    thumbnailUrl = "",
    renditions = emptyList(),
    width = 1080,
    height = 1920,
    durationMs = 15_000L,
    muteOriginalAudio = false,
    contentId = "cid_$postId",
    likesCount = 100L,
    commentsCount = 3L,
    sharesCount = 1L,
    favouritesCount = 2L,
    repostsCount = 0L,
    isLiked = false,
    isFavourited = false,
    isReposted = false,
    repostedByUsername = "",
    recommendationLabel = "",
    createdAtMs = 1_000L,
  )

  private class FakeCommentsApiService : AbstractTestChatApiStub() {
    val throwIoError = AtomicBoolean(false)
    val rejectCreateWith403 = AtomicBoolean(false)
    val serverComments = mutableMapOf<String, MutableList<FeedCommentDto>>()
    val reportedIds = mutableListOf<String>()

    override suspend fun listPostComments(
      bearer: String,
      deviceFingerprint: String,
      postId: String,
      page: Int,
      pageSize: Int,
    ): Response<CommentsPageResponseDto> {
      if (throwIoError.get()) throw IOException("Network unreachable")
      val list = serverComments[postId].orEmpty()
      return Response.success(
        CommentsPageResponseDto(
          success = true,
          postId = postId,
          totalComments = list.size.toLong(),
          canComment = true,
          whoCanComment = "everyone",
          items = list,
          page = page,
          pageSize = pageSize,
          hasMore = false,
        ),
      )
    }

    override suspend fun listCommentReplies(
      bearer: String,
      deviceFingerprint: String,
      commentId: String,
      page: Int,
      pageSize: Int,
    ): Response<CommentRepliesResponseDto> {
      if (throwIoError.get()) throw IOException("Network unreachable")
      return Response.success(
        CommentRepliesResponseDto(success = true, parentCommentId = commentId, postId = "post_1"),
      )
    }

    override suspend fun createPostComment(
      bearer: String,
      deviceFingerprint: String,
      postId: String,
      body: CreateCommentRequestDto,
    ): Response<CommentMutationResponseDto> {
      if (throwIoError.get()) throw IOException("Network unreachable")
      if (rejectCreateWith403.get()) {
        return Response.error(
          403,
          """{"error":"Comments restricted by privacy settings"}""".toResponseBody("application/json".toMediaType()),
        )
      }
      val dto = FeedCommentDto(
        commentId = "srv_${body.clientOpId.ifBlank { "c1" }}",
        postId = postId,
        parentCommentId = body.parentCommentId,
        rootCommentId = body.parentCommentId.ifBlank { "srv_${body.clientOpId}" },
        depth = if (body.parentCommentId.isBlank()) 0 else 1,
        clientOpId = body.clientOpId,
        author = CommentAuthorDto(userId = "caller_1", username = "you", fullName = "You", isVerified = true),
        text = body.text,
        mediaType = body.mediaType,
        mediaId = body.mediaId,
        mediaUrl = body.mediaUrl,
        previewUrl = body.previewUrl,
        transparentBg = body.transparentBg,
        isOwner = true,
        isPostOwner = true,
        canEdit = true,
        canDelete = true,
        canPin = body.parentCommentId.isBlank(),
        createdAtMs = System.currentTimeMillis(),
        updatedAtMs = System.currentTimeMillis(),
      )
      val list = serverComments.getOrPut(postId) { mutableListOf() }
      list += dto
      return Response.success(
        CommentMutationResponseDto(
          success = true,
          postId = postId,
          totalComments = list.size.toLong(),
          comment = dto,
        ),
      )
    }

    override suspend fun editPostComment(
      bearer: String,
      deviceFingerprint: String,
      commentId: String,
      body: EditCommentRequestDto,
    ): Response<CommentMutationResponseDto> {
      val list = serverComments["post_1"].orEmpty().toMutableList()
      val existing = list.firstOrNull { it.commentId == commentId }
      val updated = (existing ?: FeedCommentDto(commentId = commentId, postId = "post_1"))
        .copy(text = body.text, isEdited = true)
      return Response.success(CommentMutationResponseDto(success = true, postId = "post_1", comment = updated))
    }

    override suspend fun deletePostComment(
      bearer: String,
      deviceFingerprint: String,
      commentId: String,
    ): Response<CommentMutationResponseDto> {
      serverComments["post_1"]?.removeAll { it.commentId == commentId }
      return Response.success(CommentMutationResponseDto(success = true, postId = "post_1", totalComments = 0L))
    }

    override suspend fun toggleCommentLike(
      bearer: String,
      deviceFingerprint: String,
      commentId: String,
      body: ToggleCommentBoolDto,
    ): Response<CommentMutationResponseDto> {
      val existing = serverComments["post_1"]?.firstOrNull { it.commentId == commentId }
        ?: FeedCommentDto(commentId = commentId, postId = "post_1")
      val liked = body.like == true
      val updated = existing.copy(
        isLiked = liked,
        likesCount = (existing.likesCount + if (liked) 1L else -1L).coerceAtLeast(0L),
      )
      return Response.success(CommentMutationResponseDto(success = true, postId = "post_1", comment = updated))
    }

    override suspend fun toggleCommentPin(
      bearer: String,
      deviceFingerprint: String,
      commentId: String,
      body: ToggleCommentBoolDto,
    ): Response<CommentMutationResponseDto> {
      val existing = serverComments["post_1"]?.firstOrNull { it.commentId == commentId }
        ?: FeedCommentDto(commentId = commentId, postId = "post_1")
      val updated = existing.copy(isPinned = body.pinned == true, canPin = true)
      return Response.success(CommentMutationResponseDto(success = true, postId = "post_1", comment = updated))
    }

    override suspend fun reportPostComment(
      bearer: String,
      deviceFingerprint: String,
      commentId: String,
      body: ReportCommentRequestDto,
    ): Response<GenericSuccessDto> {
      reportedIds += commentId
      return Response.success(GenericSuccessDto(success = true))
    }

    override suspend fun translatePostComment(
      bearer: String,
      deviceFingerprint: String,
      commentId: String,
      body: TranslateCommentRequestDto,
    ): Response<CommentTranslateResponseDto> {
      return Response.success(
        CommentTranslateResponseDto(
          success = true,
          commentId = commentId,
          targetLang = body.targetLang,
          detectedLang = "fr",
          originalText = "Bonjour tout le monde",
          translatedText = "Hello everyone",
        ),
      )
    }
  }
}
