package telefam.company

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import telefam.company.core.OwnerProfileTab
import telefam.company.core.PostFontOption
import telefam.company.core.PostMode
import telefam.company.core.ProfileBackgroundItem
import telefam.company.ui.screens.TelefamUserProfileScreen
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode
import telefam.company.ui.viewmodel.FeedUiItem
import telefam.company.ui.viewmodel.UserProfileScreenState

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class TelefamOwnerProfileRedesignRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  private fun samplePost(
    postId: String,
    mode: PostMode,
    caption: String,
    likesCount: Long,
  ): FeedUiItem = FeedUiItem(
    postId = postId,
    authorUserId = "u_owner",
    authorUsername = "collinsrono",
    authorFullName = "Collins Rono",
    authorAvatarUrl = null,
    isFollowingAuthor = false,
    isOwner = true,
    mode = mode,
    textContent = "",
    caption = caption,
    themeId = "plain_light",
    fontOption = PostFontOption.CLASSIC,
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
    contentId = postId,
    likesCount = likesCount,
    commentsCount = 0L,
    sharesCount = 0L,
    favouritesCount = 0L,
    repostsCount = 0L,
    isLiked = false,
    isFavourited = false,
    isReposted = false,
    repostedByUsername = "",
    recommendationLabel = "",
    createdAtMs = 1_700_000_000_000L,
  )

  private fun sampleOwnerProfile(
    backgrounds: List<ProfileBackgroundItem> = emptyList(),
  ): UserProfileScreenState = UserProfileScreenState(
    userId = "u_owner",
    fullName = "Collins Rono",
    username = "collinsrono",
    bio = "Software Developer | Telefam User",
    isOwner = true,
    followersCount = 1200L,
    followingCount = 768L,
    backgrounds = backgrounds,
    posts = listOf(
      samplePost("p_vid", PostMode.VIDEO, "Sunset ride", 2500L),
      samplePost("p_pic", PostMode.PHOTOS, "Rose", 1800L),
    ),
  )

  @Test
  fun ownerProfile_lightMode_noBackgrounds_showsSunriseCanvasAndAllRedesignControls() {
    composeRule.mainClock.autoAdvance = false
    var editClicks = 0
    var settingsClicks = 0
    var bgClicks = 0
    var selectedTab: OwnerProfileTab? = null
    var connectionsIsFollowers: Boolean? = null

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamUserProfileScreen(
          profile = sampleOwnerProfile(backgrounds = emptyList()),
          isEmbeddedOwnProfileTab = true,
          reducedMotion = true,
          onBack = {},
          onToggleFollow = {},
          onMessageClick = {},
          onSubscribeClick = {},
          onOpenConnections = { connectionsIsFollowers = it },
          onDismissConnections = {},
          onLoadMoreConnections = {},
          onToggleConnectionFollow = {},
          onOpenUserProfile = {},
          onSelectOwnerTab = { selectedTab = it },
          onOpenEditProfile = { editClicks++ },
          onOpenBackgrounds = { bgClicks++ },
          onOpenSettings = { settingsClicks++ },
          onSelectFilter = {},
          onSelectSort = {},
          onOpenPostAtIndex = { _, _ -> },
          onBlockUser = {},
          onUnblockUser = {},
          onReportUser = { _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeRule.mainClock.advanceTimeBy(120L)

    composeRule.onNodeWithTag("owner_profile_sunrise_canvas").assertIsDisplayed()
    composeRule.onNodeWithTag("owner_change_background_button").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("owner_avatar_camera_button").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_edit_button").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("profile_settings_button").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("profile_display_name").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_username").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_bio").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_stat_followers").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("profile_stat_following").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_share_button").assertIsDisplayed()

    composeRule.onNodeWithTag("profile_tab_posts").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_tab_reposts").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("profile_tab_locked").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_tab_saved").assertIsDisplayed()

    // Ensure top-bar 3-dash menu button and verification badge are omitted
    composeRule.onNodeWithTag("profile_menu_button").assertDoesNotExist()
    composeRule.onNodeWithTag("profile_verified_badge").assertDoesNotExist()

    assertEquals(1, bgClicks)
    assertEquals(1, editClicks)
    assertEquals(1, settingsClicks)
    assertEquals(true, connectionsIsFollowers)
    assertEquals(OwnerProfileTab.REPOSTS, selectedTab)
  }

  @Test
  fun ownerProfile_darkMode_withBackgroundPhotos_showsPhotoCanvasAndMediaGrid() {
    composeRule.mainClock.autoAdvance = false
    val backgrounds = listOf(
      ProfileBackgroundItem(mediaId = "bg_1", url = "https://example.com/1.jpg"),
      ProfileBackgroundItem(mediaId = "bg_2", url = "https://example.com/2.jpg"),
    )

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamUserProfileScreen(
          profile = sampleOwnerProfile(backgrounds = backgrounds),
          isEmbeddedOwnProfileTab = true,
          reducedMotion = false,
          onBack = {},
          onToggleFollow = {},
          onMessageClick = {},
          onSubscribeClick = {},
          onOpenConnections = {},
          onDismissConnections = {},
          onLoadMoreConnections = {},
          onToggleConnectionFollow = {},
          onOpenUserProfile = {},
          onSelectFilter = {},
          onSelectSort = {},
          onOpenPostAtIndex = { _, _ -> },
          onBlockUser = {},
          onUnblockUser = {},
          onReportUser = { _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeRule.mainClock.advanceTimeBy(120L)

    composeRule.onNodeWithTag("owner_profile_photo_canvas").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_post_tile_p_vid").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_post_tile_p_pic").assertIsDisplayed()
    assertTrue(true)
  }

  @Test
  fun visitorProfile_lightMode_noBackgrounds_showsSunriseCanvasAndVisitorControls() {
    composeRule.mainClock.autoAdvance = false
    var backClicks = 0
    var followClicks = 0
    var messageClicks = 0
    var subscribeClicks = 0
    var selectedTab: OwnerProfileTab? = null
    val visitor = UserProfileScreenState(
      userId = "u_jane",
      fullName = "Jane Beauty",
      username = "jane_beauty",
      bio = "Life is beautiful | Dream big",
      isOwner = false,
      followersCount = 125_000L,
      followingCount = 732L,
      likesCount = 28_500L,
      posts = listOf(samplePost("v_post_1", PostMode.VIDEO, "Rose bouquet", 72_100L).copy(isOwner = false)),
      repostedPosts = listOf(samplePost("v_repost_1", PostMode.PHOTOS, "Sunset", 36_500L).copy(isOwner = false)),
    )

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamUserProfileScreen(
          profile = visitor,
          isEmbeddedOwnProfileTab = false,
          reducedMotion = true,
          onBack = { backClicks++ },
          onToggleFollow = { followClicks++ },
          onMessageClick = { messageClicks++ },
          onSubscribeClick = { subscribeClicks++ },
          onOpenConnections = {},
          onDismissConnections = {},
          onLoadMoreConnections = {},
          onToggleConnectionFollow = {},
          onOpenUserProfile = {},
          onSelectOwnerTab = { selectedTab = it },
          onSelectFilter = {},
          onSelectSort = {},
          onOpenPostAtIndex = { _, _ -> },
          onBlockUser = {},
          onUnblockUser = {},
          onReportUser = { _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeRule.mainClock.advanceTimeBy(120L)

    composeRule.onNodeWithTag("visitor_profile_sunrise_canvas").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_back_button").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("profile_more_button").assertIsDisplayed()
    composeRule.onNodeWithTag("visitor_profile_avatar").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_display_name").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_username").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_bio").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_stat_followers").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_stat_following").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_stat_likes").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_follow_button").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("profile_message_button").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("profile_subscribe_button").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("profile_tab_posts").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_tab_reposts").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("profile_tab_saved").assertDoesNotExist()
    composeRule.onNodeWithTag("profile_tab_locked").assertDoesNotExist()

    assertEquals(1, backClicks)
    assertEquals(1, followClicks)
    assertEquals(1, messageClicks)
    assertEquals(1, subscribeClicks)
    assertEquals(OwnerProfileTab.REPOSTS, selectedTab)
    assertEquals(listOf("v_repost_1"), visitor.copy(activeOwnerTab = OwnerProfileTab.REPOSTS).filteredAndSortedPosts.map { it.postId })
  }

  @Test
  fun visitorProfile_darkMode_withBackgroundPhotos_showsPhotoCanvasAndMediaGrid() {
    composeRule.mainClock.autoAdvance = false
    val visitor = UserProfileScreenState(
      userId = "u_jane",
      fullName = "Jane Beauty",
      username = "jane_beauty",
      isOwner = false,
      backgrounds = listOf(
        ProfileBackgroundItem(mediaId = "bg_a", url = "https://example.com/a.jpg"),
        ProfileBackgroundItem(mediaId = "bg_b", url = "https://example.com/b.jpg"),
      ),
      posts = listOf(samplePost("v_vid_1", PostMode.VIDEO, "Beach", 40_900L).copy(isOwner = false)),
    )

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamUserProfileScreen(
          profile = visitor,
          isEmbeddedOwnProfileTab = false,
          reducedMotion = false,
          onBack = {},
          onToggleFollow = {},
          onMessageClick = {},
          onSubscribeClick = {},
          onOpenConnections = {},
          onDismissConnections = {},
          onLoadMoreConnections = {},
          onToggleConnectionFollow = {},
          onOpenUserProfile = {},
          onSelectFilter = {},
          onSelectSort = {},
          onOpenPostAtIndex = { _, _ -> },
          onBlockUser = {},
          onUnblockUser = {},
          onReportUser = { _, _ -> },
          onShowToast = {},
        )
      }
    }
    composeRule.mainClock.advanceTimeBy(120L)

    composeRule.onNodeWithTag("visitor_profile_photo_canvas").assertIsDisplayed()
    composeRule.onNodeWithTag("profile_post_tile_v_vid_1").assertIsDisplayed()
  }
}
