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
import telefam.company.core.UserVerificationStateModel
import telefam.company.core.VerificationApplicationModel
import telefam.company.core.VerificationBillingCycle
import telefam.company.core.VerificationFlowUiState
import telefam.company.core.VerificationStatus
import telefam.company.core.VerificationTier
import telefam.company.ui.screens.TelefamGetVerifiedScreen
import telefam.company.ui.screens.TelefamProfileMenuScreen
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class TelefamVerificationRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun profileMenuUnlocksGetVerifiedAndRoutesTap() {
    var verifiedTapped = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamProfileMenuScreen(
          onBack = {},
          onDashboardClick = {},
          onSubscriptionClick = {},
          onCreateCampaignClick = {},
          onGetVerifiedClick = { verifiedTapped = true },
          onComingSoonItemClick = { _, _ -> },
        )
      }
    }
    composeRule.onNodeWithTag("profile_menu_item_get_verified").assertIsDisplayed().performClick()
    assertTrue(verifiedTapped)
  }

  @Test
  fun getVerifiedHeroAndBasicTierHidePeriodSelectorAndShowApply() {
    var appliedTier: VerificationTier? = null
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamGetVerifiedScreen(
          userFullName = "Collins Rono",
          userUsername = "collinsrono",
          userAvatarUrl = "",
          state = VerificationFlowUiState(
            selectedTier = VerificationTier.BASIC,
            selectedCycle = VerificationBillingCycle.NONE,
          ),
          onBack = {},
          onSelectTier = {},
          onSelectCycle = {},
          onPrimaryAction = { appliedTier = it },
          onOpenProviderSheet = {},
          onDismissProviderSheet = {},
          onStartCheckout = {},
          onOpenCheckoutUrl = {},
          onStartSelfieVerification = {},
          onRetryVerification = {},
          onStartRenew = {},
          onOpenCancelDialog = {},
          onDismissCancelDialog = {},
          onConfirmCancel = {},
          onRefresh = {},
          onOpenUpgradeOverview = {},
        )
      }
    }

    composeRule.onNodeWithTag("verify_hero_card").assertIsDisplayed()
    composeRule.onNodeWithText("Collins Rono").assertIsDisplayed()
    composeRule.onNodeWithText("@collinsrono").assertIsDisplayed()
    composeRule.onNodeWithTag("verify_tier_card_basic").assertIsDisplayed()
    composeRule.onNodeWithTag("verify_tier_card_creator").assertIsDisplayed()
    composeRule.onNodeWithTag("verify_tier_card_pro").assertIsDisplayed()
    composeRule.onNodeWithText("Most Popular").assertIsDisplayed()
    composeRule.onNodeWithText("Apply").assertIsDisplayed()
    composeRule.onNodeWithTag("verify_period_section").assertDoesNotExist()
    composeRule.onNodeWithTag("get_verified_list").performScrollToKey("primary_cta")
    composeRule.onNodeWithText("Apply & Verify").assertIsDisplayed().performClick()
    assertEquals(VerificationTier.BASIC, appliedTier)
  }

  @Test
  fun creatorTierShowsMonthlyAnnualToggleAndSaveBadge() {
    var selectedCycle = VerificationBillingCycle.MONTHLY
    var openedSheet = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamGetVerifiedScreen(
          userFullName = "Collins Rono",
          userUsername = "collinsrono",
          userAvatarUrl = "",
          state = VerificationFlowUiState(
            selectedTier = VerificationTier.CREATOR,
            selectedCycle = VerificationBillingCycle.MONTHLY,
          ),
          onBack = {},
          onSelectTier = {},
          onSelectCycle = { selectedCycle = it },
          onPrimaryAction = {},
          onOpenProviderSheet = { openedSheet = true },
          onDismissProviderSheet = {},
          onStartCheckout = {},
          onOpenCheckoutUrl = {},
          onStartSelfieVerification = {},
          onRetryVerification = {},
          onStartRenew = {},
          onOpenCancelDialog = {},
          onDismissCancelDialog = {},
          onConfirmCancel = {},
          onRefresh = {},
          onOpenUpgradeOverview = {},
        )
      }
    }

    composeRule.onNodeWithTag("get_verified_list").performScrollToKey("period_section")
    composeRule.onNodeWithTag("verify_period_section").assertIsDisplayed()
    composeRule.onNodeWithText("Save 50%").assertIsDisplayed()
    composeRule.onNodeWithTag("verify_period_annual").performClick()
    assertEquals(VerificationBillingCycle.ANNUAL, selectedCycle)

    composeRule.onNodeWithTag("get_verified_list").performScrollToKey("primary_cta")
    composeRule.onNodeWithText("Subscribe & Verify").assertIsDisplayed().performClick()
    assertTrue(openedSheet)
  }

  @Test
  fun approvedPaidStatusShowsBadgeRenewAndCancel() {
    var renewTapped = false
    var cancelTapped = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamGetVerifiedScreen(
          userFullName = "Collins Rono",
          userUsername = "collinsrono",
          userAvatarUrl = "",
          state = VerificationFlowUiState(
            userState = UserVerificationStateModel(
              userId = "u1",
              tier = VerificationTier.CREATOR,
              badgeColor = "red",
              applicationId = "app_1",
              billingCycle = VerificationBillingCycle.MONTHLY,
              autoRenew = true,
              neverExpires = false,
              expiresAtMs = 1_893_456_000_000L,
            ),
            activeApplication = VerificationApplicationModel(
              applicationId = "app_1",
              tier = VerificationTier.CREATOR,
              badgeColor = "red",
              billingCycle = VerificationBillingCycle.MONTHLY,
              status = VerificationStatus.APPROVED,
              paymentSettled = true,
              autoRenew = true,
              expiresAtMs = 1_893_456_000_000L,
            ),
          ),
          onBack = {},
          onSelectTier = {},
          onSelectCycle = {},
          onPrimaryAction = {},
          onOpenProviderSheet = {},
          onDismissProviderSheet = {},
          onStartCheckout = {},
          onOpenCheckoutUrl = {},
          onStartSelfieVerification = {},
          onRetryVerification = {},
          onStartRenew = { renewTapped = true },
          onOpenCancelDialog = { cancelTapped = true },
          onDismissCancelDialog = {},
          onConfirmCancel = {},
          onRefresh = {},
          onOpenUpgradeOverview = {},
        )
      }
    }

    composeRule.onNodeWithTag("verify_status_card_approved").assertIsDisplayed()
    composeRule.onNodeWithText("Creator Verified Active").assertIsDisplayed()
    composeRule.onNodeWithTag("verify_renew_button").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("verify_cancel_button").assertIsDisplayed().performClick()
    assertTrue(renewTapped)
    assertTrue(cancelTapped)
  }

  @Test
  fun rejectedStatusShowsReasonAndRetryAndManualReviewBanner() {
    var retryTapped = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamGetVerifiedScreen(
          userFullName = "Alice",
          userUsername = "alice",
          userAvatarUrl = "",
          state = VerificationFlowUiState(
            activeApplication = VerificationApplicationModel(
              applicationId = "app_2",
              tier = VerificationTier.PRO,
              badgeColor = "gold",
              billingCycle = VerificationBillingCycle.ANNUAL,
              status = VerificationStatus.REJECTED,
              paymentSettled = true,
              rejectionReason = "Glare obscured ID number.",
            ),
          ),
          onBack = {},
          onSelectTier = {},
          onSelectCycle = {},
          onPrimaryAction = {},
          onOpenProviderSheet = {},
          onDismissProviderSheet = {},
          onStartCheckout = {},
          onOpenCheckoutUrl = {},
          onStartSelfieVerification = {},
          onRetryVerification = { retryTapped = true },
          onStartRenew = {},
          onOpenCancelDialog = {},
          onDismissCancelDialog = {},
          onConfirmCancel = {},
          onRefresh = {},
          onOpenUpgradeOverview = {},
        )
      }
    }

    composeRule.onNodeWithTag("verify_status_card_rejected").assertIsDisplayed()
    composeRule.onNodeWithText("Glare obscured ID number.").assertIsDisplayed()
    composeRule.onNodeWithTag("verify_retry_button").assertIsDisplayed().performClick()
    assertTrue(retryTapped)
  }

  @Test
  fun manualReviewFallbackStatusRendersCorrectly() {
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamGetVerifiedScreen(
          userFullName = "Bob",
          userUsername = "bob",
          userAvatarUrl = "",
          state = VerificationFlowUiState(
            activeApplication = VerificationApplicationModel(
              applicationId = "app_3",
              tier = VerificationTier.BASIC,
              badgeColor = "grey",
              billingCycle = VerificationBillingCycle.NONE,
              status = VerificationStatus.MANUAL_REVIEW,
              paymentSettled = true,
              aiSummary = "Low confidence match routed to admin team.",
            ),
          ),
          onBack = {},
          onSelectTier = {},
          onSelectCycle = {},
          onPrimaryAction = {},
          onOpenProviderSheet = {},
          onDismissProviderSheet = {},
          onStartCheckout = {},
          onOpenCheckoutUrl = {},
          onStartSelfieVerification = {},
          onRetryVerification = {},
          onStartRenew = {},
          onOpenCancelDialog = {},
          onDismissCancelDialog = {},
          onConfirmCancel = {},
          onRefresh = {},
          onOpenUpgradeOverview = {},
        )
      }
    }

    composeRule.onNodeWithTag("verify_status_card_manual_review").assertIsDisplayed()
    composeRule.onNodeWithText("Manual Admin Review").assertIsDisplayed()
    composeRule.onNodeWithText("Low confidence match routed to admin team.").assertIsDisplayed()
  }
}
