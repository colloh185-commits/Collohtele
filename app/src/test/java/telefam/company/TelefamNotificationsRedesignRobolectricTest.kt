package telefam.company

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import telefam.company.notifications.TelefamDeepLink
import telefam.company.notifications.TelefamDeepLinkRouter
import telefam.company.ui.screens.TelefamMatchPreviewScreen
import telefam.company.ui.screens.TelefamNotificationsSheet
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode
import telefam.company.ui.viewmodel.MatchPreviewUiState
import telefam.company.ui.viewmodel.NotificationFilterTab
import telefam.company.ui.viewmodel.NotificationUiItem
import telefam.company.ui.viewmodel.NotificationsUiState

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class TelefamNotificationsRedesignRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun deepLinkRouter_parsesAllowedLinks_andRejectsInvalidSchemesOrIds() {
    val postLink = TelefamDeepLinkRouter.parse("telefam://post/post_123?commentId=cmt_9")
    assertEquals(TelefamDeepLink.Post("post_123", "cmt_9", false), postLink)

    val reelLink = TelefamDeepLinkRouter.parse("telefam://reel/vid_55")
    assertEquals(TelefamDeepLink.Post("vid_55", "", true), reelLink)

    val matchLink = TelefamDeepLinkRouter.parse("telefam://match/clm_abc123")
    assertEquals(TelefamDeepLink.MatchPreview("clm_abc123"), matchLink)

    val chatLink = TelefamDeepLinkRouter.parse("telefam://chat/conv_1?peer=usr_9")
    assertEquals(TelefamDeepLink.Chat("conv_1", "usr_9"), chatLink)

    assertNotNull(TelefamDeepLinkRouter.parse("telefam://notifications"))
    assertNull(TelefamDeepLinkRouter.parse("https://evil.example/post/1"))
    assertNull(TelefamDeepLinkRouter.parse("telefam://post/bad id with spaces!"))
  }

  @Test
  fun notificationsScreen_rendersFilterPillsGroupedLikesWelcomeFollowAndSettingsSheet() {
    var selectedFilter = NotificationFilterTab.ALL
    var followToggledId = ""
    val sampleItems = listOf(
      NotificationUiItem(
        notificationId = "n_like_group",
        actorUserId = "u1",
        actorUsername = "Diana254",
        actorFullName = "Diana",
        actorAvatarUrl = null,
        actorVerified = false,
        kind = "like",
        title = "Liked",
        body = "liked your video",
        postId = "p1",
        commentId = "",
        conversationId = "",
        targetMode = "video",
        groupCount = 28,
        isRead = false,
        createdAtMs = System.currentTimeMillis() - 60_000L,
      ),
      NotificationUiItem(
        notificationId = "n_welcome",
        actorUserId = "telefam_official",
        actorUsername = "Telefam",
        actorFullName = "Telefam",
        actorAvatarUrl = null,
        actorVerified = true,
        kind = "welcome",
        title = "Telefam",
        body = "Welcome to Telefam!",
        postId = "",
        commentId = "",
        conversationId = "",
        isRead = false,
        createdAtMs = System.currentTimeMillis() - 120_000L,
      ),
      NotificationUiItem(
        notificationId = "n_follow",
        actorUserId = "u_linda",
        actorUsername = "linda_kiptoo",
        actorFullName = "Linda Kiptoo",
        actorAvatarUrl = null,
        actorVerified = false,
        actorIsFollowing = false,
        kind = "follow",
        title = "New follower",
        body = "started following you",
        postId = "",
        commentId = "",
        conversationId = "",
        isRead = true,
        createdAtMs = System.currentTimeMillis() - 180_000L,
      ),
    )

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamNotificationsSheet(
          state = NotificationsUiState(
            isOpen = true,
            selectedFilter = NotificationFilterTab.ALL,
            items = sampleItems,
          ),
          showBackButton = false,
          onBack = {},
          onRefresh = {},
          onLoadMore = {},
          onSelectFilter = { selectedFilter = it },
          onMarkAllRead = {},
          onToggleFollowBack = { followToggledId = it.actorUserId },
          onClickNotification = {},
        )
      }
    }

    composeRule.onNodeWithTag("notifications_screen").assertIsDisplayed()
    composeRule.onNodeWithTag("notifications_back_button").assertDoesNotExist()
    composeRule.onNodeWithTag("notifications_settings_button").assertIsDisplayed()
    composeRule.onNodeWithTag("notifications_filter_likes").performClick()
    assertEquals(NotificationFilterTab.LIKES, selectedFilter)
    composeRule.onNodeWithTag("notification_row_n_like_group").assertExists()
    composeRule.onNodeWithTag("notification_row_n_welcome").assertExists()
    composeRule.onNodeWithTag("notification_follow_button_n_follow").performClick()
    assertEquals("u_linda", followToggledId)
  }

  @Test
  fun matchPreviewScreen_watchAndAppealActionsWork() {
    var watchedPostId = ""
    var appealedClaim = ""
    var appealedReason = ""

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamMatchPreviewScreen(
          state = MatchPreviewUiState(
            isOpen = true,
            isLoading = false,
            claimId = "clm_99",
            originalPostId = "vid_orig_1",
            matchKind = "exact",
            similarityPct = 98.0,
            reason = "Exact video content match detected against your uploaded video.",
            matchedOwnerName = "Dennis",
          ),
          onBack = {},
          onWatchMatched = { watchedPostId = it },
          onSubmitAppeal = { cid, reason ->
            appealedClaim = cid
            appealedReason = reason
          },
        )
      }
    }

    composeRule.onNodeWithTag("match_watch_button").performClick()
    assertEquals("vid_orig_1", watchedPostId)

    composeRule.onNodeWithTag("match_appeal_button").performClick()
    composeRule.onNodeWithTag("match_appeal_input").performTextInput("This is my original recording.")
    composeRule.onNodeWithTag("match_appeal_submit").performClick()
    assertEquals("clm_99", appealedClaim)
    assertTrue(appealedReason.contains("original recording"))
  }
}
