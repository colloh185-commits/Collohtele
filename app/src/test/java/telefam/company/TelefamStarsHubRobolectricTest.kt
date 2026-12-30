package telefam.company

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import telefam.company.data.network.StarPaymentIntentDto
import telefam.company.data.network.StarSenderSummaryDto
import telefam.company.data.network.StarTransactionDto
import telefam.company.data.network.StarWalletDto
import telefam.company.stars.StarScreenRoute
import telefam.company.stars.TelefamStarsCatalog
import telefam.company.stars.TelefamStarsUiState
import telefam.company.ui.screens.TelefamProfileMenuScreen
import telefam.company.ui.screens.TelefamStarsHubScreen
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class TelefamStarsHubRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun profileMenuUnlocksStarsAndRoutesTap() {
    var starsClicked = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamProfileMenuScreen(
          onBack = {},
          onDashboardClick = {},
          onStarsClick = { starsClicked = true },
          onComingSoonItemClick = { _, _ -> },
        )
      }
    }
    composeRule.onNodeWithTag("profile_menu_item_stars").assertIsDisplayed().performClick()
    assertTrue(starsClicked)
  }

  @Test
  fun darkHubEmptyStateMatchesReference() {
    composeRule.mainClock.autoAdvance = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamStarsHubScreen(
          state = TelefamStarsUiState(
            routeStack = listOf(StarScreenRoute.STARS_HUB),
            countryIso = "KE",
            wallet = StarWalletDto(availableBalance = 0L, totalReceived = 0L, totalSent = 0L),
          ),
          onBack = {},
          onRefresh = {},
          onOpenBuyStars = {},
          onClearError = {},
        )
      }
    }
    composeRule.mainClock.advanceTimeBy(16)
    composeRule.onNodeWithText("Stars").assertIsDisplayed()
    composeRule.onNodeWithText("Refresh").assertIsDisplayed()
    composeRule.onNodeWithText("Available Balance").assertIsDisplayed()
    composeRule.onNodeWithText("0 Stars").assertIsDisplayed()
    composeRule.onNodeWithText("Ksh 0").assertIsDisplayed()
    composeRule.onNodeWithText("Buy Stars").assertIsDisplayed()
    composeRule.onNodeWithText("Stars Received").assertIsDisplayed()
    composeRule.onNodeWithText("Stars Sent").assertIsDisplayed()
    composeRule.onNodeWithText("Senders (0)").assertIsDisplayed()
    composeRule.onNodeWithText("History (0)").assertIsDisplayed()
    composeRule.onNodeWithTag("stars_empty_card").assertIsDisplayed()
    composeRule.onNodeWithText("No star senders yet").assertIsDisplayed()
  }

  @Test
  fun populatedSenderRowClickCallsOnOpenSenderProfile() {
    composeRule.mainClock.autoAdvance = false
    var openedUserId = ""
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamStarsHubScreen(
          state = TelefamStarsUiState(
            routeStack = listOf(StarScreenRoute.STARS_HUB),
            countryIso = "KE",
            wallet = StarWalletDto(availableBalance = 250L, totalReceived = 250L, totalSent = 0L),
            senders = listOf(
              StarSenderSummaryDto(
                senderUserId = "usr_alex",
                senderName = "Alex Mwangi",
                senderUsername = "alexm",
                totalStars = 250L,
                giftsCount = 2,
                lastGiftedAtMs = 1_735_000_000_000L,
              ),
            ),
          ),
          onBack = {},
          onRefresh = {},
          onOpenBuyStars = {},
          onOpenSenderProfile = { openedUserId = it },
          onClearError = {},
        )
      }
    }
    composeRule.mainClock.advanceTimeBy(16)
    composeRule.onNodeWithTag("stars_sender_row_usr_alex").assertIsDisplayed().performClick()
    assertEquals("usr_alex", openedUserId)
  }

  @Test
  fun historyFilterPillsFilterAllReceivedAndSent() {
    composeRule.mainClock.autoAdvance = false
    val txs = listOf(
      StarTransactionDto(
        txId = "tx_rec",
        txType = "gift",
        direction = "received",
        senderUserId = "u1",
        senderName = "Grace",
        conversationId = "c1",
        starAmount = 50L,
        status = "completed",
        createdAtMs = 1_735_000_100_000L,
      ),
      StarTransactionDto(
        txId = "tx_sent",
        txType = "gift",
        direction = "sent",
        recipientUserId = "u2",
        recipientName = "Brian",
        postId = "p1",
        starAmount = 20L,
        status = "completed",
        createdAtMs = 1_735_000_200_000L,
      ),
      StarTransactionDto(
        txId = "tx_buy",
        txType = "purchase",
        direction = "purchased",
        provider = "paystack",
        currency = "KES",
        amountMinor = 10_000L,
        starAmount = 100L,
        status = "completed",
        createdAtMs = 1_735_000_300_000L,
      ),
    )
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamStarsHubScreen(
          state = TelefamStarsUiState(
            routeStack = listOf(StarScreenRoute.STARS_HUB),
            countryIso = "KE",
            wallet = StarWalletDto(availableBalance = 130L, totalReceived = 50L, totalSent = 20L),
            transactions = txs,
          ),
          onBack = {},
          onRefresh = {},
          onOpenBuyStars = {},
          onClearError = {},
        )
      }
    }
    composeRule.mainClock.advanceTimeBy(16)
    composeRule.onNodeWithTag("stars_hub_tab_history").performClick()
    composeRule.mainClock.advanceTimeBy(16)

    // All shows received + sent + purchased
    composeRule.onNodeWithTag("stars_tx_row_tx_rec").assertExists()
    composeRule.onNodeWithTag("stars_tx_row_tx_sent").assertExists()
    composeRule.onNodeWithTag("stars_tx_row_tx_buy").assertExists()
    composeRule.onNodeWithText("Ksh 100").assertIsDisplayed()

    // Received filter shows only received
    composeRule.onNodeWithTag("stars_history_filter_received").performClick()
    composeRule.mainClock.advanceTimeBy(16)
    composeRule.onNodeWithTag("stars_tx_row_tx_rec").assertExists()
    composeRule.onNodeWithTag("stars_tx_row_tx_sent").assertDoesNotExist()
    composeRule.onNodeWithTag("stars_tx_row_tx_buy").assertDoesNotExist()

    // Sent filter shows only sent
    composeRule.onNodeWithTag("stars_history_filter_sent").performClick()
    composeRule.mainClock.advanceTimeBy(16)
    composeRule.onNodeWithTag("stars_tx_row_tx_sent").assertExists()
    composeRule.onNodeWithTag("stars_tx_row_tx_rec").assertDoesNotExist()
    composeRule.onNodeWithTag("stars_tx_row_tx_buy").assertDoesNotExist()
  }

  @Test
  fun pendingPaymentBannerTriggersVerifyReference() {
    composeRule.mainClock.autoAdvance = false
    var capturedRef = ""
    var capturedIdemp = ""
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamStarsHubScreen(
          state = TelefamStarsUiState(
            routeStack = listOf(StarScreenRoute.STARS_HUB),
            countryIso = "US",
            pendingIntents = listOf(
              StarPaymentIntentDto(
                intentId = "sti_1",
                idempotencyKey = "chk_abc123",
                provider = "paypal",
                providerReference = "ORDER-999",
                starAmount = 100L,
                currency = "USD",
                expectedAmountMinor = 100L,
                amountDisplay = "$1.00",
                status = "pending",
                credited = false,
              ),
            ),
          ),
          onBack = {},
          onRefresh = {},
          onOpenBuyStars = {},
          onVerifyPendingReference = { ref, idemp ->
            capturedRef = ref
            capturedIdemp = idemp
          },
          onClearError = {},
        )
      }
    }
    composeRule.mainClock.advanceTimeBy(16)
    composeRule.onNodeWithTag("stars_pending_payment_banner").assertIsDisplayed()
    composeRule.onNodeWithTag("stars_pending_verify_button").assertIsDisplayed().performClick()
    assertEquals("ORDER-999", capturedRef)
    assertEquals("chk_abc123", capturedIdemp)
  }

  @Test
  fun lightThemeRendersStarsHubCleanly() {
    composeRule.mainClock.autoAdvance = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamStarsHubScreen(
          state = TelefamStarsUiState(
            routeStack = listOf(StarScreenRoute.STARS_HUB),
            countryIso = "US",
            wallet = StarWalletDto(availableBalance = 500L, totalReceived = 300L, totalSent = 100L),
          ),
          onBack = {},
          onRefresh = {},
          onOpenBuyStars = {},
          onClearError = {},
        )
      }
    }
    composeRule.mainClock.advanceTimeBy(16)
    composeRule.onNodeWithText("500 Stars").assertIsDisplayed()
    composeRule.onNodeWithText("$5").assertIsDisplayed()
  }

  @Test
  fun formatMinorAmountFormatsLocalCurrenciesAccurately() {
    assertEquals("Ksh 100", TelefamStarsCatalog.formatMinorAmount("KES", 10_000L))
    assertEquals("$1", TelefamStarsCatalog.formatMinorAmount("USD", 100L))
    assertEquals("$1.50", TelefamStarsCatalog.formatMinorAmount("USD", 150L))
    assertEquals("₦1,200", TelefamStarsCatalog.formatMinorAmount("NGN", 120_000L))
    assertEquals("", TelefamStarsCatalog.formatMinorAmount("USD", 0L))
  }
}
