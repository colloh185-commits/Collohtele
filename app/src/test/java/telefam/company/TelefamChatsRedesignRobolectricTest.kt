package telefam.company

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import telefam.company.chat.TelefamChatUiState
import telefam.company.core.ChatPrivacySettingsState
import telefam.company.data.local.ChatConversationEntity
import telefam.company.ui.screens.ChatsBrandTopHeader
import telefam.company.ui.screens.TelefamConversationsListPane
import telefam.company.ui.theme.TelefamBlushWave
import telefam.company.ui.theme.TelefamDarkBlush
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TelefamChatsRedesignRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun `chats header renders brand mark and triggers search and settings callbacks`() {
    var searchClicked = false
    var settingsClicked = false

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        ChatsBrandTopHeader(
          onSearchClick = { searchClicked = true },
          onSettingsClick = { settingsClicked = true },
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("home_search_bar").assertIsDisplayed().performClick()
    composeRule.onNodeWithTag("chats_settings_button").assertIsDisplayed().performClick()
    assertTrue(searchClicked)
    assertTrue(settingsClicked)
  }

  @Test
  fun `chats screen renders filter pills, real presence, blue read checks, photo preview, unread badge, and coming soon tabs`() {
    var newChatClicks = 0
    val now = 1_700_000_000_000L

    val onlineUnread = conv(
      id = "c_online",
      name = "David Kiprotich",
      lastType = "text",
      lastSender = "peer_1",
      preview = "Alright, see you later",
      status = "delivered",
      unread = 2,
      isOnline = true,
      showOnline = true,
      atMs = now,
    )
    val hiddenPresenceSeen = conv(
      id = "c_seen",
      name = "Collins Rono",
      lastType = "text",
      lastSender = "me_1",
      preview = "Okay bro",
      status = "seen",
      showReadReceipts = true,
      isOnline = true,
      showOnline = false,
      atMs = now - 60_000L,
    )
    val photoRow = conv(
      id = "c_photo",
      name = "Nature Kenya",
      lastType = "photo",
      lastSender = "peer_3",
      preview = "",
      status = "delivered",
      unread = 0,
      atMs = now - 120_000L,
    )
    val readReceiptPrivate = conv(
      id = "c_private_seen",
      name = "Brian Kiptoo",
      lastType = "text",
      lastSender = "me_1",
      preview = "Good evening",
      status = "seen",
      showReadReceipts = false,
      atMs = now - 180_000L,
    )

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamConversationsListPane(
          chatState = TelefamChatUiState(conversations = listOf(onlineUnread, hiddenPresenceSeen, photoRow, readReceiptPrivate)),
          chatPrivacy = ChatPrivacySettingsState(),
          currentUserId = "me_1",
          blushBg = TelefamDarkBlush,
          bottomPadding = 0.dp,
          onStartChatClick = { newChatClicks++ },
          onOpenConversation = {},
          onEnterMultiSelect = {},
          onToggleSelection = {},
          onSelectAll = {},
          onExitMultiSelect = {},
          onBatchAction = {},
          onUndoBatch = {},
          onDismissUndo = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("chats_screen_title").assertIsDisplayed().assertTextEquals("Chats")
    composeRule.onNodeWithTag("chats_filter_all").assertIsDisplayed()
    composeRule.onNodeWithTag("chats_filter_groups").assertIsDisplayed()
    composeRule.onNodeWithTag("chats_filter_channels").assertIsDisplayed()

    // Real online dot shown only when showOnlineIndicator && isOnline
    composeRule.onNodeWithTag("conv_online_c_online", useUnmergedTree = true).assertIsDisplayed()
    composeRule.onNodeWithTag("conv_online_c_seen", useUnmergedTree = true).assertDoesNotExist()

    // Unread crimson badge
    composeRule.onNodeWithTag("conv_unread_c_online", useUnmergedTree = true).assertIsDisplayed()

    // Outgoing blue double-check respects showReadReceipts
    composeRule.onNodeWithTag("status_seen_blue_checks", useUnmergedTree = true).assertIsDisplayed()

    // Media preview label
    composeRule.onNodeWithText("Photo").assertIsDisplayed()

    // Scroll to 4th row (below default Robolectric viewport) for read-receipt-off check
    composeRule.onNodeWithTag("chats_conversation_list").performScrollToNode(hasTestTag("conv_row_c_private_seen"))
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("status_delivered_checks", useUnmergedTree = true).assertIsDisplayed()

    // Compact New Chat FAB
    composeRule.onNodeWithTag("new_chat_fab").assertIsDisplayed().performClick()
    assertEquals(1, newChatClicks)

    // Groups and Channels show concise Coming soon empty states and hide FAB
    composeRule.onNodeWithTag("chats_filter_groups").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("chats_groups_coming_soon").assertIsDisplayed()
    composeRule.onNodeWithTag("new_chat_fab").assertDoesNotExist()

    composeRule.onNodeWithTag("chats_filter_channels").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("chats_channels_coming_soon").assertIsDisplayed()
    composeRule.onNodeWithTag("new_chat_fab").assertDoesNotExist()
  }

  @Test
  fun `chats screen renders cleanly in light theme`() {
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamConversationsListPane(
          chatState = TelefamChatUiState(
            conversations = listOf(
              conv(
                id = "c_light",
                name = "Grace Chebet",
                lastType = "text",
                lastSender = "peer_2",
                preview = "Thanks for the support",
                status = "delivered",
                unread = 1,
                isOnline = true,
                showOnline = true,
                atMs = 1_700_000_000_000L,
              ),
            ),
          ),
          chatPrivacy = ChatPrivacySettingsState(),
          currentUserId = "me_1",
          blushBg = TelefamBlushWave,
          bottomPadding = 0.dp,
          onStartChatClick = {},
          onOpenConversation = {},
          onEnterMultiSelect = {},
          onToggleSelection = {},
          onSelectAll = {},
          onExitMultiSelect = {},
          onBatchAction = {},
          onUndoBatch = {},
          onDismissUndo = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("chats_screen_title").assertIsDisplayed()
    composeRule.onNodeWithTag("conv_row_c_light").assertIsDisplayed()
    composeRule.onNodeWithTag("conv_online_c_light", useUnmergedTree = true).assertIsDisplayed()
    composeRule.onNodeWithTag("new_chat_fab").assertIsDisplayed()
  }

  private fun conv(
    id: String,
    name: String,
    lastType: String,
    lastSender: String,
    preview: String,
    status: String,
    unread: Int = 0,
    isOnline: Boolean = false,
    showOnline: Boolean = true,
    showReadReceipts: Boolean = true,
    atMs: Long = 0L,
  ) = ChatConversationEntity(
    conversationId = id,
    peerUserId = "peer_$id",
    peerFullName = name,
    peerUsername = id,
    peerAvatarUrl = "",
    lastMessageId = "msg_$id",
    lastMessageType = lastType,
    lastSenderId = lastSender,
    lastMessagePreviewPlain = preview,
    lastDeliveryStatus = status,
    lastMessageAtMs = atMs,
    unreadCount = unread,
    isArchived = false,
    isMuted = false,
    isDeletedLocally = false,
    isOnline = isOnline,
    lastSeenMs = 0L,
    lastSeenLabel = "",
    canCall = true,
    canScreenshot = true,
    canShareChats = true,
    canCopyMessages = true,
    canDownloadMedia = true,
    showReadReceipts = showReadReceipts,
    showTypingIndicator = true,
    showOnlineIndicator = showOnline,
    isBlocked = false,
    draftText = "",
    updatedAtMs = atMs,
  )
}
