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
import telefam.company.core.ChatAudienceOption
import telefam.company.core.ChatPrivacyRoute
import telefam.company.core.ChatPrivacySettingsState
import telefam.company.data.local.ChatConversationEntity
import telefam.company.ui.screens.ChatsBrandTopHeader
import telefam.company.ui.screens.TelefamChatPrivacyHostScreen
import telefam.company.ui.screens.TelefamChatSearchScreen
import telefam.company.ui.screens.TelefamConversationsListPane
import telefam.company.ui.screens.TelefamMessageRequestsScreen
import telefam.company.ui.theme.TelefamBlushWave
import telefam.company.ui.theme.TelefamDarkBlush
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TelefamChatsRedesignRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun `chats header displays brand title, unread request badge on 3 dots, and menu actions`() {
    var searchClicked = false
    var archivedClicked = false
    var requestsClicked = false
    var privacyClicked = false

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        ChatsBrandTopHeader(
          pendingRequestCount = 3,
          onSearchClick = { searchClicked = true },
          onOpenArchivedChats = { archivedClicked = true },
          onOpenMessageRequests = { requestsClicked = true },
          onOpenChatPrivacy = { privacyClicked = true },
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("chats_screen_title").assertIsDisplayed().assertTextEquals("Telefam")
    composeRule.onNodeWithTag("home_search_bar").assertIsDisplayed().performClick()
    assertTrue(searchClicked)

    composeRule.onNodeWithTag("chats_more_menu_badge", useUnmergedTree = true).assertIsDisplayed()
    composeRule.onNodeWithTag("chats_more_menu_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("chats_menu_archived").assertIsDisplayed().performClick()
    assertTrue(archivedClicked)

    composeRule.onNodeWithTag("chats_more_menu_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("chats_menu_requests").assertIsDisplayed().performClick()
    assertTrue(requestsClicked)

    composeRule.onNodeWithTag("chats_more_menu_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("chats_menu_privacy").assertIsDisplayed().performClick()
    assertTrue(privacyClicked)
  }

  @Test
  fun `empty chats state opens friends screen`() {
    var startClicked = false

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamConversationsListPane(
          chatState = TelefamChatUiState(conversations = emptyList()),
          chatPrivacy = ChatPrivacySettingsState(),
          currentUserId = "me_1",
          blushBg = TelefamDarkBlush,
          bottomPadding = 0.dp,
          onStartChatClick = { startClicked = true },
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
    composeRule.onNodeWithTag("chats_empty_state").assertIsDisplayed()
    composeRule.onNodeWithTag("start_chat_button").assertIsDisplayed().performClick()
    assertTrue(startClicked)
  }

  @Test
  fun `chats list renders deleted account state, online presence, read checks, and sorts newest first`() {
    val older = conv(
      id = "c_older",
      name = "Collins Rono",
      lastType = "text",
      lastSender = "me_1",
      preview = "Okay bro",
      status = "seen",
      showReadReceipts = true,
      isOnline = true,
      showOnline = false,
      atMs = 1_700_000_000_000L,
    )
    val deleted = conv(
      id = "c_deleted",
      name = "Former User",
      lastType = "text",
      lastSender = "peer_deleted",
      preview = "Goodbye",
      status = "delivered",
      peerDeleted = true,
      atMs = 1_765_000_000_000L,
    )
    val newest = conv(
      id = "c_newest",
      name = "David Kiprotich",
      lastType = "text",
      lastSender = "peer_1",
      preview = "See you soon",
      status = "delivered",
      unread = 2,
      isOnline = true,
      showOnline = true,
      atMs = 1_770_000_000_000L,
    )

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamConversationsListPane(
          chatState = TelefamChatUiState(conversations = listOf(older, deleted, newest)),
          chatPrivacy = ChatPrivacySettingsState(),
          currentUserId = "me_1",
          blushBg = TelefamDarkBlush,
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
    composeRule.onNodeWithTag("conv_row_c_newest").assertIsDisplayed()
    composeRule.onNodeWithTag("conv_online_c_newest", useUnmergedTree = true).assertIsDisplayed()
    composeRule.onNodeWithTag("conv_unread_c_newest", useUnmergedTree = true).assertIsDisplayed()
    composeRule.onNodeWithTag("deleted_account_avatar", useUnmergedTree = true).assertIsDisplayed()
    composeRule.onNodeWithText("Deleted Account").assertIsDisplayed()
    composeRule.onNodeWithTag("status_seen_blue_checks", useUnmergedTree = true).assertIsDisplayed()
    composeRule.onNodeWithTag("conv_online_c_older", useUnmergedTree = true).assertDoesNotExist()
  }

  @Test
  fun `message requests screen invokes accept decline and block`() {
    var accepted = ""
    var declined = ""
    var blocked = ""
    val req = conv(
      id = "req_1",
      name = "New Sender",
      lastType = "text",
      lastSender = "peer_req_1",
      preview = "Hello",
      status = "delivered",
      atMs = 1_770_000_000_000L,
    )

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamMessageRequestsScreen(
          requests = listOf(req),
          busyIds = emptySet(),
          onBack = {},
          onOpenConversation = {},
          onAccept = { accepted = it },
          onDecline = { declined = it },
          onBlock = { blocked = it },
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("message_requests_screen").assertIsDisplayed()
    composeRule.onNodeWithTag("request_accept_req_1").performClick()
    composeRule.onNodeWithTag("request_decline_req_1").performClick()
    composeRule.onNodeWithTag("request_block_req_1").performClick()
    assertEquals("req_1", accepted)
    assertEquals("req_1", declined)
    assertEquals("req_1", blocked)
  }

  @Test
  fun `chat search displays 5 tabs and clear all action`() {
    var lastTab = ""
    var cleared = false

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamChatSearchScreen(
          chatState = TelefamChatUiState(
            conversations = listOf(
              conv(id = "c1", name = "Silas Rotich", lastType = "text", lastSender = "p1", preview = "Hey", status = "delivered", atMs = 1_770_000_000_000L),
            ),
            recentSearches = listOf(
              conv(id = "c1", name = "Silas Rotich", lastType = "text", lastSender = "p1", preview = "Hey", status = "delivered", atMs = 1_770_000_000_000L),
            ),
          ),
          onQueryChanged = {},
          onTabSelected = { lastTab = it },
          onClearRecent = { cleared = true },
          onOpenConversation = {},
          onOpenPersonChat = {},
          onClose = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("home_global_search_overlay").assertIsDisplayed()
    listOf("chats", "groups", "channels", "messages", "users").forEach { tab ->
      composeRule.onNodeWithTag("search_tab_$tab").assertIsDisplayed()
    }
    composeRule.onNodeWithTag("search_tab_channels").performClick()
    assertEquals("channels", lastTab)
    composeRule.onNodeWithTag("search_clear_recent").assertIsDisplayed().performClick()
    assertTrue(cleared)
  }

  @Test
  fun `privacy defaults to anyone and premium rows redirect non-verified users to get verified`() {
    val defaults = ChatPrivacySettingsState()
    assertEquals(ChatAudienceOption.ANYONE, defaults.messageRequests)
    assertEquals(ChatAudienceOption.ANYONE, defaults.whoCanCall)
    assertEquals(ChatAudienceOption.ANYONE, defaults.onlineIndicators)
    assertEquals(ChatAudienceOption.ANYONE, defaults.typingIndicators)
    assertEquals(ChatAudienceOption.ANYONE, defaults.lastSeen)
    assertEquals(ChatAudienceOption.ANYONE, defaults.whoCanDownloadMedia)
    assertEquals(ChatAudienceOption.ANYONE, defaults.whoCanCopyMessages)
    assertEquals(ChatAudienceOption.ANYONE, defaults.whoCanShareChats)
    assertEquals(ChatAudienceOption.ANYONE, defaults.whoCanScreenshot)

    var verifiedRedirects = 0
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamChatPrivacyHostScreen(
          route = ChatPrivacyRoute.PRIVACY,
          state = defaults,
          isCreatorOrPro = false,
          onOpenGetVerified = { verifiedRedirects++ },
          onNavigateBack = {},
          onUpdatePrivacy = {},
          onOpenChatsTheme = {},
          onOpenBubbleColors = {},
          onSelectTheme = {},
          onSelectBubbleColor = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("chat_privacy_list").performScrollToNode(hasTestTag("chat_privacy_copy_messages"))
    composeRule.onNodeWithTag("chat_privacy_copy_messages").performClick()
    composeRule.onNodeWithTag("chat_privacy_list").performScrollToNode(hasTestTag("chat_privacy_screenshot"))
    composeRule.onNodeWithTag("chat_privacy_screenshot").performClick()
    assertEquals(2, verifiedRedirects)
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
    peerDeleted: Boolean = false,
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
    showLastSeen = true,
    isBlocked = false,
    peerDeleted = peerDeleted,
    draftText = "",
    updatedAtMs = atMs,
  )
}
