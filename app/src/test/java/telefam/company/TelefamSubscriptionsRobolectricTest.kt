package telefam.company

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import telefam.company.core.ActiveCreatorSubscription
import telefam.company.core.CreatorPublicPlans
import telefam.company.core.OwnerSubscriptionUiState
import telefam.company.core.SubscriptionOwnerTab
import telefam.company.core.SubscriptionPlanCycle
import telefam.company.core.SubscriptionUserInfo
import telefam.company.core.VisitorSubscribeUiState
import telefam.company.ui.screens.TelefamOwnerSubscriptionScreen
import telefam.company.ui.screens.TelefamProfileMenuScreen
import telefam.company.ui.screens.TelefamVisitorSubscribeScreen
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class TelefamSubscriptionsRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun profileMenuUnlocksSubscriptionAndRoutesTap() {
    var subscriptionTapped = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamProfileMenuScreen(
          onBack = {},
          onDashboardClick = {},
          onSubscriptionClick = { subscriptionTapped = true },
          onComingSoonItemClick = { _, _ -> },
        )
      }
    }
    composeRule.onNodeWithTag("profile_menu_item_subscription").assertIsDisplayed().performClick()
    assertTrue(subscriptionTapped)
  }

  @Test
  fun ownerSubscriptionDisplaysCrownHeroStatsEmptyStateAndMySubsOverflow() {
    var mySubsOpened = false
    var savedMonthly = 0L
    var savedAnnual = 0L
    var savedGoal = 0L
    var currentState = OwnerSubscriptionUiState()

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamOwnerSubscriptionScreen(
          state = currentState,
          onBack = {},
          onSelectTab = { tab -> currentState = currentState.copy(selectedTab = tab) },
          onSaveGoal = { m, a, g ->
            savedMonthly = m
            savedAnnual = a
            savedGoal = g
          },
          onLoadMoreSubscribers = {},
          onSelectAnalyticsRange = {},
          onOpenMySubscriptions = { mySubsOpened = true },
          onDismissMySubscriptions = {},
          onUnsubscribe = {},
          onOpenCreatorProfile = {},
          onRefresh = {},
          reducedMotion = true,
        )
      }
    }

    composeRule.onNodeWithTag("subscription_stats_card").assertIsDisplayed()
    composeRule.onNodeWithTag("subscription_create_goal_button").assertIsDisplayed()
    composeRule.onNodeWithTag("subscription_empty_state").assertIsDisplayed()
    composeRule.onNodeWithText("No Subscribers Yet").assertIsDisplayed()

    composeRule.onNodeWithTag("subscription_more_button").performClick()
    composeRule.onNodeWithTag("subscription_menu_my_subs").performClick()
    assertTrue(mySubsOpened)
    assertEquals(0L, savedMonthly)
    assertEquals(0L, savedAnnual)
    assertEquals(0L, savedGoal)
  }

  @Test
  fun ownerGoalsTabAcceptsPresetAndSeparateAnnualPrice() {
    var savedTriple: Triple<Long, Long, Long>? = null
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamOwnerSubscriptionScreen(
          state = OwnerSubscriptionUiState(selectedTab = SubscriptionOwnerTab.GOALS),
          onBack = {},
          onSelectTab = {},
          onSaveGoal = { m, a, g -> savedTriple = Triple(m, a, g) },
          onLoadMoreSubscribers = {},
          onSelectAnalyticsRange = {},
          onOpenMySubscriptions = {},
          onDismissMySubscriptions = {},
          onUnsubscribe = {},
          onOpenCreatorProfile = {},
          onRefresh = {},
          reducedMotion = true,
        )
      }
    }

    composeRule.onNodeWithTag("subscription_owner_list").performScrollToKey("goals_editor")
    composeRule.onNodeWithTag("goal_preset_299").performClick()
    composeRule.onNodeWithTag("goal_save_button").performClick()
    assertEquals(Triple(299L, 999L, 100L), savedTriple)
  }

  @Test
  fun visitorSubscribeShowsDefaultKes99And999PlansAndProviderSheet() {
    var selectedProvider = ""
    var sheetState = androidx.compose.runtime.mutableStateOf(false)
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamVisitorSubscribeScreen(
          state = VisitorSubscribeUiState(
            creatorId = "creator_1",
            plans = CreatorPublicPlans(
              creator = SubscriptionUserInfo(
                userId = "creator_1",
                fullName = "Collins Rono",
                username = "collinsrono",
                bio = "Building amazing content",
              ),
            ),
            showProviderSheet = sheetState.value,
          ),
          onBack = {},
          onSelectCycle = {},
          onToggleFollow = {},
          onOpenProviderSheet = { sheetState.value = true },
          onDismissProviderSheet = { sheetState.value = false },
          onStartCheckout = { selectedProvider = it },
          onOpenCheckoutUrl = {},
          onUnsubscribe = {},
          onRetry = {},
          reducedMotion = true,
        )
      }
    }

    composeRule.onNodeWithTag("subscribe_screen_list").performScrollToKey("plan_monthly")
    composeRule.onNodeWithText("Ksh 99").assertIsDisplayed()
    composeRule.onNodeWithTag("subscribe_screen_list").performScrollToKey("plan_annual")
    composeRule.onNodeWithText("Ksh 999").assertIsDisplayed()
    composeRule.onNodeWithTag("subscribe_screen_list").performScrollToKey("subscribe_cta")
    composeRule.onNodeWithTag("subscribe_now_button").performClick()
    composeRule.onNodeWithTag("subscribe_method_paystack").performClick()
    assertEquals("paystack", selectedProvider)
  }

  @Test
  fun visitorSubscribeShowsActiveStateWithUnsubscribeAndRenew() {
    var unsubId = ""
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamVisitorSubscribeScreen(
          state = VisitorSubscribeUiState(
            creatorId = "creator_1",
            plans = CreatorPublicPlans(
              creator = SubscriptionUserInfo(
                userId = "creator_1",
                fullName = "Jane Beauty",
                username = "jane_beauty",
              ),
              activeSubscription = ActiveCreatorSubscription(
                subscriptionId = "csub_1",
                creatorId = "creator_1",
                planCycle = SubscriptionPlanCycle.MONTHLY,
                status = "active",
                displayFormatted = "Ksh 99",
                expiresAtMs = 1_800_000_000_000L,
                autoRenew = true,
              ),
            ),
          ),
          onBack = {},
          onSelectCycle = {},
          onToggleFollow = {},
          onOpenProviderSheet = {},
          onDismissProviderSheet = {},
          onStartCheckout = {},
          onOpenCheckoutUrl = {},
          onUnsubscribe = { unsubId = it },
          onRetry = {},
          reducedMotion = true,
        )
      }
    }

    composeRule.onNodeWithTag("subscribe_screen_list").performScrollToKey("active_subscription_card")
    composeRule.onNodeWithTag("subscribe_active_state_card").assertIsDisplayed()
    composeRule.onNodeWithTag("subscribe_renew_button").assertIsDisplayed()
    composeRule.onNodeWithTag("subscribe_unsubscribe_button").performClick()
    composeRule.onNodeWithTag("subscribe_confirm_unsubscribe_button").performClick()
    assertEquals("csub_1", unsubId)
  }
}
