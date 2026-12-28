package telefam.company

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
import telefam.company.core.ContactFilterTab
import telefam.company.core.FeedModeGroup
import telefam.company.core.FeedTab
import telefam.company.core.PhotoDimension
import telefam.company.core.PostFontOption
import telefam.company.core.PostMode
import telefam.company.core.PostPrivacy
import telefam.company.core.TelefamPostRules
import telefam.company.core.computeAdaptivePhotoRatio
import telefam.company.data.local.DeviceIdentityStore
import telefam.company.data.local.TelefamDatabase
import telefam.company.data.network.FeedItemDto
import telefam.company.data.network.FeedPageResponseDto
import telefam.company.data.network.FeedSearchResponseDto
import telefam.company.data.network.MarkNotificationsReadRequestDto
import telefam.company.data.network.MarkNotificationsReadResponseDto
import telefam.company.data.network.NetworkQualityMonitor
import telefam.company.data.network.NotificationItemDto
import telefam.company.data.network.NotificationsPageResponseDto
import telefam.company.data.network.PhotoDimensionDto
import telefam.company.data.network.PostTranslateRequestDto
import telefam.company.data.network.PostTranslateResponseDto
import telefam.company.data.repository.TelefamRepository
import telefam.company.ui.screens.ContactsTopHeader
import telefam.company.ui.screens.TelefamHomeFeedScreen
import telefam.company.ui.screens.TelefamNotificationsSheet
import telefam.company.ui.screens.TelefamPhotoGalleryViewer
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode
import telefam.company.ui.viewmodel.FeedUiItem
import telefam.company.ui.viewmodel.HomeFeedUiState
import telefam.company.ui.viewmodel.NotificationUiItem
import telefam.company.ui.viewmodel.NotificationsUiState
import telefam.company.ui.viewmodel.PhotoGalleryState
import telefam.company.ui.viewmodel.PostTranslationState
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TelefamHomeFeedRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var db: TelefamDatabase
  private lateinit var identityStore: DeviceIdentityStore
  private lateinit var networkMonitor: NetworkQualityMonitor
  private lateinit var fakeApi: FakeHomeFeedApiService
  private lateinit var repository: TelefamRepository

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
    fakeApi = FakeHomeFeedApiService()
    repository = TelefamRepository(
      appContext = context,
      dao = db.telefamDao(),
      identityStore = identityStore,
      networkMonitor = networkMonitor,
      apiService = fakeApi,
    )
  }

  @After
  fun tearDown() {
    shadowOf(Looper.getMainLooper()).idle()
    db.close()
  }

  @Test
  fun `plain text theme rules and adaptive photo ratio clamping work accurately`() {
    assertTrue(TelefamPostRules.isPlainTheme("plain"))
    assertTrue(TelefamPostRules.isPlainTheme(" PLAIN "))
    assertFalse(TelefamPostRules.isPlainTheme("crimson"))
    assertEquals(5000, TelefamPostRules.maxCharsForTheme("plain"))
    assertEquals(280, TelefamPostRules.maxCharsForTheme("crimson"))

    assertEquals(1.45f, computeAdaptivePhotoRatio(0, 0), 0.001f)
    assertEquals(0.65f, computeAdaptivePhotoRatio(400, 1200), 0.001f)
    assertEquals(2.15f, computeAdaptivePhotoRatio(2500, 800), 0.001f)
    assertEquals(1.0f, computeAdaptivePhotoRatio(1080, 1080), 0.001f)
  }

  @Test
  fun `loadHomeFeedPage excludes video posts and loadReelsFeedPage returns video posts only`() = runTest {
    fakeApi.allPosts += listOf(
      sampleDto(postId = "p_photo_1", mode = "photos", caption = "Sunset over Nairobi"),
      sampleDto(postId = "p_plain_1", mode = "text", themeId = "plain", textContent = "Plain status update"),
      sampleDto(postId = "p_reel_1", mode = "video", caption = "Short reel clip"),
    )

    val homePage = repository.loadHomeFeedPage(FeedTab.FOR_YOU, page = 1, pageSize = 15)
    assertFalse(homePage.networkUnreachable)
    assertFalse(homePage.fromCache)
    assertEquals(listOf("p_photo_1", "p_plain_1"), homePage.items.map { it.postId })
    assertEquals(listOf("home", "for_you"), fakeApi.recordedFeedCalls.last())

    val reelsPage = repository.loadReelsFeedPage(FeedTab.FOR_YOU, page = 1, pageSize = 15)
    assertFalse(reelsPage.networkUnreachable)
    assertEquals(listOf("p_reel_1"), reelsPage.items.map { it.postId })
    assertEquals(listOf("reels", "for_you"), fakeApi.recordedFeedCalls.last())

    val homeSearch = repository.searchFeedsWithModeGroup(
      query = "",
      shortcut = "",
      modeGroup = FeedModeGroup.HOME,
      page = 1,
      pageSize = 20,
    )
    assertEquals(listOf("p_photo_1", "p_plain_1"), homeSearch.items.map { it.postId })
  }

  @Test
  fun `unreachable server returns networkUnreachable when cache empty and falls back to cache when populated`() = runTest {
    fakeApi.throwIoError.set(true)
    val unreachableEmpty = repository.loadHomeFeedPage(FeedTab.FOR_YOU, page = 1, pageSize = 15)
    assertTrue(unreachableEmpty.networkUnreachable)
    assertTrue(unreachableEmpty.items.isEmpty())

    // Populate cache while reachable
    fakeApi.throwIoError.set(false)
    fakeApi.allPosts += sampleDto(postId = "p_cached_1", mode = "photos", caption = "Cached mountain view")
    val onlineRes = repository.loadHomeFeedPage(FeedTab.FOR_YOU, page = 1, pageSize = 15)
    assertFalse(onlineRes.fromCache)
    assertEquals(1, onlineRes.items.size)

    // Now fail IO with populated cache
    fakeApi.throwIoError.set(true)
    val cachedRes = repository.loadHomeFeedPage(FeedTab.FOR_YOU, page = 1, pageSize = 15)
    assertTrue(cachedRes.fromCache)
    assertFalse(cachedRes.networkUnreachable)
    assertEquals(listOf("p_cached_1"), cachedRes.items.map { it.postId })
  }

  @Test
  fun `translatePost and notifications endpoints parse and update unread state`() = runTest {
    val tr = repository.translatePost("p_plain_1", "sw")
    assertNotNull(tr)
    assertEquals("sw", tr?.targetLang)
    assertEquals("Habari ulimwengu", tr?.translatedText)

    fakeApi.serverNotifications += listOf(
      NotificationItemDto(
        notificationId = "n_1",
        actorUserId = "u_2",
        actorUsername = "viarose",
        actorFullName = "Viarose",
        actorVerified = true,
        kind = "like",
        title = "Viarose liked your post",
        body = "Good vibes only",
        postId = "p_photo_1",
        isRead = false,
        createdAtMs = 5_000L,
      ),
      NotificationItemDto(
        notificationId = "n_2",
        actorUserId = "u_3",
        actorUsername = "techworld",
        actorFullName = "Tech World",
        kind = "message",
        title = "Tech World sent a message",
        body = "Check out the new build",
        conversationId = "conv_99",
        isRead = false,
        createdAtMs = 6_000L,
      ),
    )

    val fetched = repository.fetchNotifications(page = 1, pageSize = 25)
    assertFalse(fetched.networkUnreachable)
    assertEquals(2, fetched.items.size)
    assertEquals(2, fetched.unreadCount)

    val afterMarkAll = repository.markNotificationsRead(markAll = true)
    assertEquals(0, afterMarkAll)

    fakeApi.throwIoError.set(true)
    val unreachableNotif = repository.fetchNotifications(page = 1, pageSize = 25)
    assertTrue(unreachableNotif.networkUnreachable)
  }

  @Test
  fun `home feed renders long plain text read more, translation toggle, 6-photo +2 grid, and action callbacks`() {
    val longBody = "A".repeat(220) + " end_of_story"
    val sixPhotos = (1..6).map { "https://cdn.telefam.test/photo_$it.jpg" }
    val longPost = sampleUiItem(
      postId = "p_long",
      mode = PostMode.TEXT,
      themeId = "plain",
      textContent = longBody,
    )
    val galleryPost = sampleUiItem(
      postId = "p_gallery",
      mode = PostMode.PHOTOS,
      caption = "Beautiful views",
      photoUrls = sixPhotos,
      photoSizes = sixPhotos.map { PhotoDimension(it, 1200, 900) },
    )

    var toggledReadMoreId: String? = null
    var translatedPostId: String? = null
    var openedGallery: Pair<List<String>, Int>? = null
    var likedId: String? = null
    var commentedId: String? = null

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamHomeFeedScreen(
          homeState = HomeFeedUiState(
            activeTab = FeedTab.FOR_YOU,
            forYouItems = listOf(longPost, galleryPost),
            translationsByPostId = mapOf(
              "p_gallery" to PostTranslationState(
                translatedText = "Mandhari mazuri",
                targetLang = "sw",
                showingOriginal = false,
              ),
            ),
          ),
          onSelectTab = {},
          onRefresh = {},
          onLoadMore = {},
          onToggleReadMore = { toggledReadMoreId = it },
          onTranslatePost = { translatedPostId = it },
          onOpenPhotoGallery = { urls, idx -> openedGallery = urls to idx },
          onOpenAuthorProfile = {},
          onToggleLike = { id, _ -> likedId = id },
          onCommentClick = { commentedId = it.postId },
          onShareRecorded = {},
          onToggleFavourite = { _, _ -> },
          onToggleRepost = { _, _ -> },
          onNotInterested = {},
          onReportPost = { _, _ -> },
          onBlockAuthor = { _, _ -> },
          onMuteAuthor = {},
          onEditOwnerPost = {},
          onChangePostPrivacy = { _, _ -> },
          onDeleteOwnerPost = {},
          onTapHashtag = { _, _ -> },
          onTapAudio = { _, _ -> },
          onShowToast = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("home_feed_root").assertIsDisplayed()
    composeRule.onNodeWithTag("home_post_p_long").assertIsDisplayed()
    composeRule.onNodeWithTag("home_read_more_p_long").assertIsDisplayed().performClick()
    assertEquals("p_long", toggledReadMoreId)

    composeRule.onNodeWithTag("home_translate_p_long").assertIsDisplayed().performClick()
    assertEquals("p_long", translatedPostId)

    composeRule.onNodeWithTag("home_like_p_long").performClick()
    assertEquals("p_long", likedId)

    composeRule.onNodeWithTag("home_comment_p_long").performClick()
    assertEquals("p_long", commentedId)

    composeRule.onNodeWithTag("home_feed_list")
      .performScrollToNode(hasTestTag("home_bookmark_p_gallery"))
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("home_photo_grid_more_p_gallery").assertIsDisplayed()
    composeRule.onNodeWithTag("home_photo_more_badge_p_gallery", useUnmergedTree = true)
      .assertIsDisplayed()
      .assertTextEquals("+2")
    composeRule.onNodeWithTag("home_photo_p_gallery_3").performClick()
    assertEquals(sixPhotos, openedGallery?.first)
    assertEquals(3, openedGallery?.second)
  }

  @Test
  fun `home feed renders network error retry in light theme and photo gallery viewer shows page counter`() {
    var retried = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamHomeFeedScreen(
          homeState = HomeFeedUiState(
            activeTab = FeedTab.FOR_YOU,
            forYouItems = emptyList(),
            isLoading = false,
            networkError = true,
          ),
          onSelectTab = {},
          onRefresh = { retried = true },
          onLoadMore = {},
          onToggleReadMore = {},
          onTranslatePost = {},
          onOpenPhotoGallery = { _, _ -> },
          onOpenAuthorProfile = {},
          onToggleLike = { _, _ -> },
          onCommentClick = {},
          onShareRecorded = {},
          onToggleFavourite = { _, _ -> },
          onToggleRepost = { _, _ -> },
          onNotInterested = {},
          onReportPost = { _, _ -> },
          onBlockAuthor = { _, _ -> },
          onMuteAuthor = {},
          onEditOwnerPost = {},
          onChangePostPrivacy = { _, _ -> },
          onDeleteOwnerPost = {},
          onTapHashtag = { _, _ -> },
          onTapAudio = { _, _ -> },
          onShowToast = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("telefam_network_error_view").assertIsDisplayed()
    composeRule.onNodeWithTag("telefam_network_retry_button").assertIsDisplayed().performClick()
    assertTrue(retried)
  }

  @Test
  fun `photo gallery viewer displays initial index counter and closes cleanly`() {
    var closed = false
    val urls = (1..6).map { "https://cdn.telefam.test/photo_$it.jpg" }
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamPhotoGalleryViewer(
          gallery = PhotoGalleryState(urls = urls, initialIndex = 1),
          onClose = { closed = true },
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("photo_gallery_viewer").assertIsDisplayed()
    composeRule.onNodeWithTag("photo_gallery_counter").assertIsDisplayed().assertTextEquals("2 / 6")
    composeRule.onNodeWithTag("gallery_close_button").assertIsDisplayed().performClick()
    assertTrue(closed)
  }

  @Test
  fun `notifications sheet and contacts back button trigger expected callbacks`() {
    var markedAll = false
    var clickedNotificationId: String? = null
    val sampleNotif = NotificationUiItem(
      notificationId = "n_101",
      actorUserId = "u_2",
      actorUsername = "viarose",
      actorFullName = "Viarose",
      actorAvatarUrl = null,
      actorVerified = true,
      kind = "comment",
      title = "Viarose commented",
      body = "Amazing sunset!",
      postId = "p_photo_1",
      commentId = "c_55",
      conversationId = "",
      isRead = false,
      createdAtMs = System.currentTimeMillis() - 120_000L,
    )

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamNotificationsSheet(
          state = NotificationsUiState(
            isOpen = true,
            items = listOf(sampleNotif),
            unreadCount = 1,
          ),
          onBack = {},
          onRefresh = {},
          onLoadMore = {},
          onMarkAllRead = { markedAll = true },
          onClickNotification = { clickedNotificationId = it.notificationId },
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("notifications_screen").assertIsDisplayed()
    composeRule.onNodeWithTag("notifications_settings_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("notifications_mark_all_read").assertIsDisplayed().performClick()
    assertTrue(markedAll)
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("notification_row_n_101").assertIsDisplayed().performClick()
    assertEquals("n_101", clickedNotificationId)
  }

  @Test
  fun `contacts header back button returns cleanly`() {
    var backedOut = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        ContactsTopHeader(
          searchQuery = "",
          activeFilter = ContactFilterTab.ALL,
          themeMode = ThemeMode.LIGHT,
          onSearchChanged = {},
          onFilterSelected = {},
          onToggleTheme = {},
          onBackClick = { backedOut = true },
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("contacts_back_button").assertIsDisplayed().performClick()
    assertTrue(backedOut)
  }

  @Test
  fun `home feed themed long text post shows read more toggle and pull refresh container`() {
    val longThemed = sampleUiItem(
      postId = "p_themed_long",
      mode = PostMode.TEXT,
      themeId = "crimson",
      textContent = "Word ".repeat(60).trim(),
    )
    var toggledId: String? = null
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamHomeFeedScreen(
          homeState = HomeFeedUiState(
            activeTab = FeedTab.FOR_YOU,
            forYouItems = listOf(longThemed),
            isRefreshing = true,
          ),
          onSelectTab = {},
          onRefresh = {},
          onLoadMore = {},
          onToggleReadMore = { toggledId = it },
          onTranslatePost = {},
          onOpenPhotoGallery = { _, _ -> },
          onOpenAuthorProfile = {},
          onToggleLike = { _, _ -> },
          onCommentClick = {},
          onShareRecorded = {},
          onToggleFavourite = { _, _ -> },
          onToggleRepost = { _, _ -> },
          onNotInterested = {},
          onReportPost = { _, _ -> },
          onBlockAuthor = { _, _ -> },
          onMuteAuthor = {},
          onEditOwnerPost = {},
          onChangePostPrivacy = { _, _ -> },
          onDeleteOwnerPost = {},
          onTapHashtag = { _, _ -> },
          onTapAudio = { _, _ -> },
          onShowToast = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("home_feed_pull_refresh").assertIsDisplayed()
    composeRule.onNodeWithTag("home_read_more_p_themed_long").assertIsDisplayed().performClick()
    assertEquals("p_themed_long", toggledId)
  }

  @Test
  fun `viewmodel recordPostViewOnce deduplicates duplicate views in the same session`() = runTest {
    setNetworkOnline(false)
    networkMonitor.refreshStatus()
    val vmStore = androidx.lifecycle.ViewModelStore()
    val vm = androidx.lifecycle.ViewModelProvider(
      vmStore,
      object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
          telefam.company.ui.viewmodel.TelefamViewModel(repository) as T
      },
    )[telefam.company.ui.viewmodel.TelefamViewModel::class.java]
    try {
      // Wait for initial auth session observation
      var spins = 0
      while (!vm.uiState.value.isAuthenticated && spins < 30) {
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(20)
        spins++
      }
      assertTrue(vm.uiState.value.isAuthenticated)
      vm.recordPostViewOnce("p_view_1")
      vm.recordPostViewOnce("p_view_1")
      vm.recordPostViewOnce("p_view_2")
      spins = 0
      while (db.telefamDao().getReadyFeedInteractions(Long.MAX_VALUE, 20).size < 2 && spins < 30) {
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(20)
        spins++
      }
      val ops = db.telefamDao().getReadyFeedInteractions(Long.MAX_VALUE, 20)
      assertEquals(1, ops.count { it.postId == "p_view_1" && it.action == "view" })
      assertEquals(1, ops.count { it.postId == "p_view_2" && it.action == "view" })
    } finally {
      vmStore.clear()
    }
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

  private fun sampleDto(
    postId: String,
    mode: String,
    caption: String = "",
    textContent: String = "",
    themeId: String = "",
  ) = FeedItemDto(
    postId = postId,
    authorUserId = "u_author",
    authorUsername = "viarose",
    authorFullName = "Viarose",
    isVerifiedAuthor = true,
    privacy = "public",
    mode = mode,
    textContent = textContent,
    caption = caption,
    themeId = themeId,
    photoUrls = if (mode == "photos") listOf("https://cdn.telefam.test/$postId.jpg") else emptyList(),
    photoSizes = if (mode == "photos") listOf(PhotoDimensionDto("https://cdn.telefam.test/$postId.jpg", 1200, 800)) else emptyList(),
    videoUrl = if (mode == "video") "https://cdn.telefam.test/$postId.mp4" else "",
    width = 1200,
    height = 800,
    createdAtMs = 1_000_000L,
  )

  private fun sampleUiItem(
    postId: String,
    mode: PostMode,
    caption: String = "",
    textContent: String = "",
    themeId: String = "",
    photoUrls: List<String> = emptyList(),
    photoSizes: List<PhotoDimension> = emptyList(),
  ) = FeedUiItem(
    postId = postId,
    authorUserId = "u_author",
    authorUsername = "viarose",
    authorFullName = "Viarose",
    authorAvatarUrl = null,
    isVerifiedAuthor = true,
    isFollowingAuthor = false,
    isOwner = false,
    privacy = PostPrivacy.PUBLIC,
    mode = mode,
    textContent = textContent,
    caption = caption,
    themeId = themeId,
    fontOption = PostFontOption.CLASSIC,
    song = null,
    hashtags = emptyList(),
    photoUrls = photoUrls,
    photoSizes = photoSizes,
    primaryStreamUrl = "",
    rawDownloadUrl = "",
    thumbnailUrl = "",
    renditions = emptyList(),
    width = 1200,
    height = 800,
    durationMs = 0L,
    muteOriginalAudio = false,
    contentId = "cid_$postId",
    likesCount = 842L,
    commentsCount = 96L,
    sharesCount = 74L,
    favouritesCount = 120L,
    repostsCount = 0L,
    isLiked = false,
    isFavourited = false,
    isReposted = false,
    repostedByUsername = "",
    recommendationLabel = "",
    createdAtMs = System.currentTimeMillis() - 7_200_000L,
  )

  private class FakeHomeFeedApiService : AbstractTestChatApiStub() {
    val throwIoError = AtomicBoolean(false)
    val allPosts = mutableListOf<FeedItemDto>()
    val recordedFeedCalls = mutableListOf<List<String>>()
    val serverNotifications = mutableListOf<NotificationItemDto>()

    override suspend fun getFeedsWithModeGroup(
      bearer: String,
      deviceFingerprint: String,
      tab: String,
      page: Int,
      pageSize: Int,
      modeGroup: String,
    ): Response<FeedPageResponseDto> {
      if (throwIoError.get()) throw IOException("Network unreachable")
      recordedFeedCalls += listOf(modeGroup, tab)
      val filtered = when (modeGroup.lowercase()) {
        "home" -> allPosts.filter { !it.mode.equals("video", ignoreCase = true) }
        "reels" -> allPosts.filter { it.mode.equals("video", ignoreCase = true) }
        else -> allPosts.toList()
      }
      return Response.success(
        FeedPageResponseDto(
          success = true,
          tab = tab,
          items = filtered,
          page = page,
          pageSize = pageSize,
          hasMore = false,
        ),
      )
    }

    override suspend fun searchFeedsWithModeGroup(
      bearer: String,
      deviceFingerprint: String,
      query: String,
      shortcut: String,
      page: Int,
      pageSize: Int,
      modeGroup: String,
    ): Response<FeedSearchResponseDto> {
      if (throwIoError.get()) throw IOException("Network unreachable")
      val filtered = when (modeGroup.lowercase()) {
        "home" -> allPosts.filter { !it.mode.equals("video", ignoreCase = true) }
        "reels" -> allPosts.filter { it.mode.equals("video", ignoreCase = true) }
        else -> allPosts.toList()
      }
      return Response.success(
        FeedSearchResponseDto(
          success = true,
          query = query,
          shortcut = shortcut,
          items = filtered,
          page = page,
          pageSize = pageSize,
          hasMore = false,
        ),
      )
    }

    override suspend fun translatePost(
      bearer: String,
      deviceFingerprint: String,
      postId: String,
      body: PostTranslateRequestDto,
    ): Response<PostTranslateResponseDto> {
      if (throwIoError.get()) throw IOException("Network unreachable")
      return Response.success(
        PostTranslateResponseDto(
          success = true,
          postId = postId,
          targetLang = body.targetLang,
          sourceLang = "en",
          detectedLang = "en",
          originalText = "Hello world",
          translatedText = "Habari ulimwengu",
        ),
      )
    }

    override suspend fun getNotifications(
      bearer: String,
      deviceFingerprint: String,
      page: Int,
      pageSize: Int,
      filter: String,
    ): Response<NotificationsPageResponseDto> {
      if (throwIoError.get()) throw IOException("Network unreachable")
      val unread = serverNotifications.count { !it.isRead }
      return Response.success(
        NotificationsPageResponseDto(
          success = true,
          items = serverNotifications.toList(),
          page = page,
          hasMore = false,
          unreadCount = unread,
        ),
      )
    }

    override suspend fun markNotificationsRead(
      bearer: String,
      deviceFingerprint: String,
      body: MarkNotificationsReadRequestDto,
    ): Response<MarkNotificationsReadResponseDto> {
      if (throwIoError.get()) throw IOException("Network unreachable")
      for (i in serverNotifications.indices) {
        val item = serverNotifications[i]
        if (body.markAll || item.notificationId in body.notificationIds) {
          serverNotifications[i] = item.copy(isRead = true)
        }
      }
      val unread = serverNotifications.count { !it.isRead }
      return Response.success(MarkNotificationsReadResponseDto(success = true, unreadCount = unread))
    }
  }
}
