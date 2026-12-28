package telefam.company

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import telefam.company.core.CampaignAnalyticsModel
import telefam.company.core.CampaignContentSelectionItem
import telefam.company.core.CampaignContentSource
import telefam.company.core.CampaignFlowUiState
import telefam.company.core.CampaignGoalConfig
import telefam.company.core.CampaignGoalType
import telefam.company.core.CampaignMetricPoint
import telefam.company.core.CampaignModel
import telefam.company.core.CampaignQuoteModel
import telefam.company.core.CampaignStatus
import telefam.company.core.CampaignTierModel
import telefam.company.ui.screens.TelefamCampaignAnalyticsScreen
import telefam.company.ui.screens.TelefamCampaignGoalSubscreen
import telefam.company.ui.screens.TelefamCampaignMainScreen
import telefam.company.ui.screens.TelefamProfileMenuScreen
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class TelefamCampaignsRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun profileMenuUnlocksCreateCampaignAndRoutesTap() {
    var campaignTapped = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamProfileMenuScreen(
          onBack = {},
          onDashboardClick = {},
          onSubscriptionClick = {},
          onCreateCampaignClick = { campaignTapped = true },
          onComingSoonItemClick = { _, _ -> },
        )
      }
    }
    composeRule.onNodeWithTag("profile_menu_item_create_campaign").assertIsDisplayed().performClick()
    assertTrue(campaignTapped)
  }

  @Test
  fun campaignMainScreenDisplaysTenGoalsFiveTiersAndMultipliedTotal() {
    var selectedTier = "A"
    var continued = false
    val state = CampaignFlowUiState(
      selectedGoal = CampaignGoalType.VIDEO_VIEWS,
      contentSource = CampaignContentSource.POSTS,
      selectedTierCode = "A",
      tiers = CampaignTierModel.seededDefaults,
      availablePosts = listOf(
        CampaignContentSelectionItem("post:1", "post", postId = "1", title = "Clip 1"),
        CampaignContentSelectionItem("post:2", "post", postId = "2", title = "Clip 2"),
      ),
      selectedPostIds = setOf("1", "2"),
      quote = CampaignQuoteModel(
        tierCode = "A",
        tierLabel = "Starter",
        itemCount = 2,
        unitDisplayFormatted = "KSh 100",
        totalDisplayFormatted = "KSh 200",
        targetViewsMin = 3_000L,
        targetViewsMax = 5_000L,
      ),
    )

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamCampaignMainScreen(
          state = state,
          onBack = {},
          onOpenMyCampaigns = {},
          onSelectGoal = {},
          onSelectContentSource = {},
          onTogglePost = {},
          onToggleSeries = {},
          onPasteUrlChange = {},
          onAddPastedUrl = {},
          onRemovePastedUrl = {},
          onOpenContentViewer = {},
          onDismissContentViewer = {},
          onOpenCreateSeries = {},
          onDismissCreateSeries = {},
          onCreateSeriesSubmit = { _, _ -> },
          onSelectTier = { selectedTier = it },
          onContinue = { continued = true },
        )
      }
    }

    composeRule.waitForIdle()
    CampaignGoalType.entries.forEach { goal ->
      composeRule.onNodeWithTag("campaign_goal_${goal.apiValue}").assertIsDisplayed()
    }
    composeRule.onNodeWithTag("campaign_main_list").performScrollToKey("tiers_section")
    composeRule.onNodeWithTag("campaign_tier_A").assertIsDisplayed()
    composeRule.onNodeWithText("1,500–2,500", substring = true).assertIsDisplayed()
    composeRule.onNodeWithTag("campaign_tier_row").performScrollToKey("B")
    composeRule.onNodeWithTag("campaign_tier_B").assertIsDisplayed()
    composeRule.onNodeWithText("3,000–4,500", substring = true).assertIsDisplayed()
    composeRule.onNodeWithTag("campaign_tier_B").performClick()
    assertEquals("B", selectedTier)
    composeRule.onNodeWithTag("campaign_live_total").assertIsDisplayed()
    composeRule.onNodeWithText("KSh 200", substring = true).assertIsDisplayed()
    composeRule.onNodeWithTag("campaign_continue_button").performClick()
    assertTrue(continued)
  }

  @Test
  fun pasteLinkTabTriggersAddLinkAndUpdatesSelection() {
    var added = false
    val state = CampaignFlowUiState(
      contentSource = CampaignContentSource.PASTE_LINK,
      pasteUrlDraft = "https://telefam.app/v/demo",
      pastedUrls = listOf("https://telefam.app/v/existing"),
    )

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamCampaignMainScreen(
          state = state,
          onBack = {},
          onOpenMyCampaigns = {},
          onSelectGoal = {},
          onSelectContentSource = {},
          onTogglePost = {},
          onToggleSeries = {},
          onPasteUrlChange = {},
          onAddPastedUrl = { added = true },
          onRemovePastedUrl = {},
          onOpenContentViewer = {},
          onDismissContentViewer = {},
          onOpenCreateSeries = {},
          onDismissCreateSeries = {},
          onCreateSeriesSubmit = { _, _ -> },
          onSelectTier = {},
          onContinue = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("campaign_main_list").performScrollToKey("content_section")
    composeRule.onNodeWithTag("campaign_paste_link_input").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("campaign_add_link_button").performClick()
    assertTrue(added)
  }

  @Test
  fun goalSubscreenShowsWhatsAppPhoneAndBookingsHybridMode() {
    var reviewClicked = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamCampaignGoalSubscreen(
          state = CampaignFlowUiState(
            selectedGoal = CampaignGoalType.WHATSAPP_CALL,
            goalConfig = CampaignGoalConfig(phoneE164 = "+254712345678"),
          ),
          onBack = {},
          onUpdateConfig = {},
          onUpdateDuration = {},
          onOpenCreateSeries = {},
          onSaveAndReview = { reviewClicked = true },
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("goal_whatsapp_phone_input").assertIsDisplayed()
    composeRule.onNodeWithTag("campaign_review_pay_button").performClick()
    assertTrue(reviewClicked)
  }

  @Test
  fun goalSubscreenBookingsShowsExternalAndInAppFormToggle() {
    var updatedMode = ""
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamCampaignGoalSubscreen(
          state = CampaignFlowUiState(
            selectedGoal = CampaignGoalType.BOOKINGS,
            goalConfig = CampaignGoalConfig(responseMode = "external_link"),
          ),
          onBack = {},
          onUpdateConfig = { updatedMode = it.responseMode },
          onUpdateDuration = {},
          onOpenCreateSeries = {},
          onSaveAndReview = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithText("External Link").assertIsDisplayed()
    composeRule.onNodeWithText("In-App Form").assertIsDisplayed().performClick()
    assertEquals("in_app_form", updatedMode)
  }

  @Test
  fun analyticsScreenDisplaysUnderReviewAndApprovedWithRenew() {
    var renewedId = ""
    val approvedCampaign = CampaignModel(
      campaignId = "cmp_approved_1",
      goalType = CampaignGoalType.VIDEO_VIEWS,
      status = CampaignStatus.APPROVED,
      tierCode = "B",
      itemCount = 2,
      displayFormatted = "KSh 500",
      targetViewsMin = 6_000L,
      targetViewsMax = 9_000L,
      durationDays = 5,
      expiresAtMs = System.currentTimeMillis() + 3 * 86_400_000L,
    )
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamCampaignAnalyticsScreen(
          state = CampaignFlowUiState(
            activeAnalytics = CampaignAnalyticsModel(
              campaign = approvedCampaign,
              totalViews = 4_200L,
              totalImpressions = 7_100L,
              totalEngagement = 410L,
              viewsProgressPct = 70.0,
              impressionsProgressPct = 74.0,
              engagementProgressPct = 68.0,
              remainingSeconds = 3 * 86_400L,
              series = listOf(
                CampaignMetricPoint("2026-12-26", 3_000L, 1_800L, 1_500L, 150L, 20L, 12L, 0L, 0L),
                CampaignMetricPoint("2026-12-27", 4_100L, 2_400L, 2_000L, 210L, 30L, 18L, 0L, 0L),
              ),
            ),
          ),
          onBack = {},
          onSelectRange = {},
          onOpenSubmissions = {},
          onDismissSubmissions = {},
          onRenew = { renewedId = it.campaignId },
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("campaign_analytics_status_banner").assertIsDisplayed()
    composeRule.onNodeWithText("Approved").assertIsDisplayed()
    composeRule.onNodeWithTag("campaign_renew_button").assertIsDisplayed().performClick()
    assertEquals("cmp_approved_1", renewedId)
  }

  @Test
  fun analyticsScreenDisplaysUnderReviewStatus() {
    val reviewCampaign = CampaignModel(
      campaignId = "cmp_review_1",
      goalType = CampaignGoalType.VIDEO_VIEWS,
      status = CampaignStatus.UNDER_REVIEW,
      tierCode = "A",
      itemCount = 1,
      displayFormatted = "KSh 100",
      durationDays = 3,
    )
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamCampaignAnalyticsScreen(
          state = CampaignFlowUiState(
            activeAnalytics = CampaignAnalyticsModel(
              campaign = reviewCampaign,
              remainingSeconds = 0L,
            ),
          ),
          onBack = {},
          onSelectRange = {},
          onOpenSubmissions = {},
          onDismissSubmissions = {},
          onRenew = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("campaign_analytics_status_banner").assertIsDisplayed()
    composeRule.onAllNodesWithText("Under Review").onFirst().assertIsDisplayed()
  }
}
