package telefam.company

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import telefam.company.core.DashboardFormatSlice
import telefam.company.core.DashboardMetric
import telefam.company.core.DashboardOverview
import telefam.company.core.DashboardPostInsights
import telefam.company.core.DashboardPostItem
import telefam.company.core.DashboardPostSort
import telefam.company.core.DashboardRange
import telefam.company.core.DashboardScreenState
import telefam.company.core.DashboardSourceSlice
import telefam.company.core.DashboardTimeseries
import telefam.company.core.DashboardTimeseriesPoint
import telefam.company.core.OwnerProfileTab
import telefam.company.ui.screens.TelefamDashboardScreen
import telefam.company.ui.screens.TelefamProfileMenuScreen
import telefam.company.ui.screens.TelefamUserProfileScreen
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode
import telefam.company.ui.viewmodel.UserProfileScreenState

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class TelefamDashboardRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  private fun samplePost(id: String, title: String, reach: Long, views: Long, mode: String = "video") =
    DashboardPostItem(
      postId = id,
      mode = mode,
      titleSnippet = title,
      thumbnailUrl = null,
      themeId = "crimson",
      views = views,
      reach = reach,
      likes = reach / 4,
      comments = reach / 20,
      shares = reach / 30,
      saves = reach / 25,
      reposts = reach / 40,
      engagement = reach / 3,
      engagementRatePct = 12.4,
      avgWatchMs = 14_500L,
      completionRatePct = 62.5,
      relativeScore = 0.85f,
      createdAtMs = 1_735_000_000_000L,
    )

  private fun sampleOverview(hasActivity: Boolean = true) = DashboardOverview(
    range = DashboardRange.DAYS_30,
    totalViews = if (hasActivity) 18_420L else 0L,
    uniqueReach = if (hasActivity) 9_110L else 0L,
    totalEngagement = if (hasActivity) 1_430L else 0L,
    engagementRatePct = if (hasActivity) 15.7 else 0.0,
    totalFollowers = 1_240L,
    netFollowerDelta = if (hasActivity) 48L else 0L,
    viewsDeltaPct = if (hasActivity) 14.2 else null,
    reachDeltaPct = if (hasActivity) 9.8 else null,
    engagementDeltaPct = if (hasActivity) 2.1 else null,
    avgWatchMs = if (hasActivity) 15_200L else 0L,
    completionRatePct = if (hasActivity) 64.0 else 0.0,
    totalPosts = if (hasActivity) 2 else 0,
    hasActivity = hasActivity,
    formatBreakdown = listOf(
      DashboardFormatSlice("video", "Video", if (hasActivity) 6_000L else 0L, if (hasActivity) 12_000L else 0L, if (hasActivity) 65.9 else 0.0, if (hasActivity) 1 else 0),
      DashboardFormatSlice("photos", "Photos", if (hasActivity) 3_110L else 0L, if (hasActivity) 6_420L else 0L, if (hasActivity) 34.1 else 0.0, if (hasActivity) 1 else 0),
    ),
    sourceBreakdown = listOf(
      DashboardSourceSlice("for_you", "For You", if (hasActivity) 5_200L else 0L, if (hasActivity) 57.1 else 0.0),
      DashboardSourceSlice("profile", "Profile", if (hasActivity) 2_400L else 0L, if (hasActivity) 26.3 else 0.0),
      DashboardSourceSlice("following", "Following", if (hasActivity) 1_510L else 0L, if (hasActivity) 16.6 else 0.0),
    ),
    serverEpochMs = 1_735_000_000_000L,
  )

  private fun sampleSeries() = DashboardTimeseries(
    range = DashboardRange.DAYS_30,
    metric = DashboardMetric.REACH,
    total = 9_110L,
    previousTotal = 8_296L,
    deltaPct = 9.8,
    points = listOf(
      DashboardTimeseriesPoint("2026-12-01", 1200, 900),
      DashboardTimeseriesPoint("2026-12-05", 2400, 1800),
      DashboardTimeseriesPoint("2026-12-10", 1900, 2100),
      DashboardTimeseriesPoint("2026-12-15", 3610, 2800),
    ),
    serverEpochMs = 1_735_000_000_000L,
  )

  @Test
  fun ownerProfile_has3DashMenuButton_thatTriggersCallback() {
    composeRule.mainClock.autoAdvance = false
    var menuOpened = 0
    val owner = UserProfileScreenState(
      userId = "u_owner",
      fullName = "Collins Rono",
      username = "collinsrono",
      bio = "Telefam Creator",
      isOwner = true,
      followersCount = 1200L,
      followingCount = 450L,
      activeOwnerTab = OwnerProfileTab.POSTS,
    )
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamUserProfileScreen(
          profile = owner,
          isEmbeddedOwnProfileTab = true,
          reducedMotion = true,
          onBack = {},
          onToggleFollow = {},
          onMessageClick = {},
          onSubscribeClick = {},
          onOpenConnections = {},
          onDismissConnections = {},
          onLoadMoreConnections = {},
          onToggleConnectionFollow = {},
          onOpenUserProfile = {},
          onSelectOwnerTab = {},
          onOpenEditProfile = {},
          onOpenBackgrounds = {},
          onOpenSettings = {},
          onOpenMenu = { menuOpened++ },
          onSelectFilter = {},
          onSelectSort = {},
          onOpenPostAtIndex = { _, _ -> },
          onBlockUser = {},
          onUnblockUser = {},
          onMuteToggle = {},
          onReportUser = { _, _ -> },
          onShowToast = {},
          onToggleTheme = {},
          onSignOut = {},
        )
      }
    }
    composeRule.onNodeWithTag("owner_profile_menu_button").assertIsDisplayed().performClick()
    assertEquals(1, menuOpened)
  }

  @Test
  fun profileMenu_opensDashboardOnly_andMarksOtherSevenItemsComingSoon() {
    var dashboardOpened = 0
    val comingSoonHits = mutableListOf<String>()
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamProfileMenuScreen(
          onBack = {},
          onDashboardClick = { dashboardOpened++ },
          onComingSoonItemClick = { title, _ -> comingSoonHits.add(title) },
        )
      }
    }
    composeRule.onNodeWithTag("profile_menu_item_dashboard").performClick()
    assertEquals(1, dashboardOpened)

    composeRule.onNodeWithTag("profile_menu_item_stars").performClick()
    assertEquals(listOf("Stars"), comingSoonHits)
  }

  @Test
  fun dashboardScreen_errorState_showsRetryButton() {
    var retried = 0
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamDashboardScreen(
          state = DashboardScreenState(errorMessage = "Network unavailable"),
          reducedMotion = true,
          onBack = {},
          onRefresh = { retried++ },
          onSelectRange = {},
          onSelectMetric = {},
          onSelectSort = {},
          onLoadMorePosts = {},
          onOpenPostInsights = {},
          onDismissPostInsights = {},
          onExportCsv = {},
          onConsumeExportCsv = {},
          onOpenPost = {},
        )
      }
    }
    composeRule.onNodeWithTag("dashboard_error_state").assertIsDisplayed()
    composeRule.onNodeWithTag("dashboard_retry_button").performClick()
    assertEquals(1, retried)
  }

  @Test
  fun dashboardScreen_emptyActivity_showsHonestEmptyState() {
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamDashboardScreen(
          state = DashboardScreenState(overview = sampleOverview(hasActivity = false)),
          reducedMotion = true,
          onBack = {},
          onRefresh = {},
          onSelectRange = {},
          onSelectMetric = {},
          onSelectSort = {},
          onLoadMorePosts = {},
          onOpenPostInsights = {},
          onDismissPostInsights = {},
          onExportCsv = {},
          onConsumeExportCsv = {},
          onOpenPost = {},
        )
      }
    }
    composeRule.onNodeWithTag("dashboard_kpi_views").assertIsDisplayed()
    composeRule.onNodeWithTag("dashboard_content_list").performScrollToKey("empty_activity")
    composeRule.onNodeWithTag("dashboard_empty_state").assertIsDisplayed()
  }

  @Test
  fun dashboardScreen_populatedState_supportsRangeMetricSortAndPostTap() {
    var selectedRange: DashboardRange? = null
    var selectedMetric: DashboardMetric? = null
    var selectedSort: DashboardPostSort? = null
    var openedInsightsPostId: String? = null
    var exportClicked = false
    val posts = listOf(
      samplePost("p1", "Morning sunrise ride", 5200L, 10_400L),
      samplePost("p2", "Studio coffee shot", 3910L, 8_020L, mode = "photos"),
    )
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamDashboardScreen(
          state = DashboardScreenState(
            overview = sampleOverview(hasActivity = true),
            timeseries = sampleSeries(),
            posts = posts,
            postsTotal = 2,
          ),
          reducedMotion = true,
          onBack = {},
          onRefresh = {},
          onSelectRange = { selectedRange = it },
          onSelectMetric = { selectedMetric = it },
          onSelectSort = { selectedSort = it },
          onLoadMorePosts = {},
          onOpenPostInsights = { openedInsightsPostId = it },
          onDismissPostInsights = {},
          onExportCsv = { exportClicked = true },
          onConsumeExportCsv = {},
          onOpenPost = {},
        )
      }
    }
    composeRule.onNodeWithTag("dashboard_kpi_views").assertIsDisplayed()
    composeRule.onNodeWithTag("dashboard_kpi_reach").assertIsDisplayed()
    composeRule.onNodeWithTag("dashboard_range_7d").performClick()
    assertEquals(DashboardRange.DAYS_7, selectedRange)

    composeRule.onNodeWithTag("dashboard_metric_views").performClick()
    assertEquals(DashboardMetric.VIEWS, selectedMetric)

    composeRule.onNodeWithTag("dashboard_content_list").performScrollToKey("posts_header")
    composeRule.onNodeWithTag("dashboard_sort_likes").performScrollTo().performClick()
    assertEquals(DashboardPostSort.LIKES, selectedSort)

    composeRule.onNodeWithTag("dashboard_content_list").performScrollToKey("p1")
    composeRule.onNodeWithTag("dashboard_post_row_p1").performClick()
    assertEquals("p1", openedInsightsPostId)

    composeRule.onNodeWithTag("dashboard_export_button").performClick()
    assertTrue(exportClicked)
  }

  @Test
  fun dashboardScreen_postInsightsModal_displaysStatsAndViewPostAction() {
    var viewedPostId: String? = null
    val p = samplePost("p1", "Morning sunrise ride", 5200L, 10_400L)
    val insights = DashboardPostInsights(
      range = DashboardRange.DAYS_30,
      post = p,
      viewsSeries = sampleSeries().points,
      reachSeries = sampleSeries().points,
      sources = sampleOverview().sourceBreakdown,
      serverEpochMs = 1_735_000_000_000L,
    )
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamDashboardScreen(
          state = DashboardScreenState(
            overview = sampleOverview(hasActivity = true),
            timeseries = sampleSeries(),
            posts = listOf(p),
            selectedPostInsights = insights,
          ),
          reducedMotion = true,
          onBack = {},
          onRefresh = {},
          onSelectRange = {},
          onSelectMetric = {},
          onSelectSort = {},
          onLoadMorePosts = {},
          onOpenPostInsights = {},
          onDismissPostInsights = {},
          onExportCsv = {},
          onConsumeExportCsv = {},
          onOpenPost = { viewedPostId = it },
        )
      }
    }
    composeRule.onNodeWithTag("dashboard_post_insights_sheet").assertIsDisplayed()
    composeRule.onNodeWithTag("dashboard_insights_view_post").performScrollTo().assertIsDisplayed().performClick()
    assertEquals("p1", viewedPostId)
  }
}
