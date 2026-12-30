package telefam.company

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import telefam.company.chat.ChatReplyDraft
import telefam.company.chat.E2eeVerificationResult
import telefam.company.chat.PeerBundleInput
import telefam.company.chat.SignalE2eeManager
import telefam.company.chat.TelefamChatUiState
import telefam.company.chat.VoicePlaybackState
import telefam.company.core.ChatPrivacySettingsState
import telefam.company.core.TelefamChatPrivacyCatalog
import telefam.company.data.local.ChatConversationEntity
import telefam.company.data.local.ChatMessageEntity
import telefam.company.ui.screens.TelefamOneOnOneChatScreen
import telefam.company.ui.screens.TelefamVerifyE2eeScreen
import telefam.company.ui.screens.interpolateScrollBubbleGradient
import telefam.company.ui.screens.resolveThemeScrollPalette
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class TelefamChatRedesignFeaturesRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun `E2EE safety numbers are null before key exchange and match symmetrically after session init`() {
    val alice = SignalE2eeManager("user_alice")
    val bob = SignalE2eeManager("user_bob")

    // Before key exchange there must be no fake/hardcoded safety number
    assertNull(alice.computeSafetyVerification("user_alice", "user_bob"))
    assertNull(bob.computeSafetyVerification("user_bob", "user_alice"))

    val bobSnap = bob.exportPublicBundle()
    alice.initSessionWithPeer(
      PeerBundleInput(
        peerUserId = "user_bob",
        deviceId = 1,
        registrationId = bobSnap.registrationId,
        identityPubB64 = bobSnap.identityPubB64,
        signedPreKeyId = bobSnap.signedPreKeyId,
        signedPreKeyPubB64 = bobSnap.signedPreKeyPubB64,
        signedPreKeySigB64 = bobSnap.signedPreKeySigB64,
        kyberPreKeyId = bobSnap.kyberPreKeyId,
        kyberPreKeyPubB64 = bobSnap.kyberPreKeyPubB64,
        kyberPreKeySigB64 = bobSnap.kyberPreKeySigB64,
        preKeyId = bobSnap.oneTimePreKeys.first().first,
        preKeyPubB64 = bobSnap.oneTimePreKeys.first().second,
      ),
    )

    val aliceSnap = alice.exportPublicBundle()
    bob.initSessionWithPeer(
      PeerBundleInput(
        peerUserId = "user_alice",
        deviceId = 1,
        registrationId = aliceSnap.registrationId,
        identityPubB64 = aliceSnap.identityPubB64,
        signedPreKeyId = aliceSnap.signedPreKeyId,
        signedPreKeyPubB64 = aliceSnap.signedPreKeyPubB64,
        signedPreKeySigB64 = aliceSnap.signedPreKeySigB64,
        kyberPreKeyId = aliceSnap.kyberPreKeyId,
        kyberPreKeyPubB64 = aliceSnap.kyberPreKeyPubB64,
        kyberPreKeySigB64 = aliceSnap.kyberPreKeySigB64,
        preKeyId = aliceSnap.oneTimePreKeys.first().first,
        preKeyPubB64 = aliceSnap.oneTimePreKeys.first().second,
      ),
    )

    val aliceFp = alice.computeSafetyVerification("user_alice", "user_bob")
    val bobFp = bob.computeSafetyVerification("user_bob", "user_alice")
    assertNotNull(aliceFp)
    assertNotNull(bobFp)

    requireNotNull(aliceFp)
    requireNotNull(bobFp)

    assertEquals(12, aliceFp.groups.size)
    assertTrue(aliceFp.groups.all { it.length == 5 && it.all(Char::isDigit) })
    assertEquals(aliceFp.fullDigits, bobFp.fullDigits)
    assertEquals(aliceFp.qrPayload, bobFp.qrPayload)
    assertTrue(aliceFp.qrPayload.startsWith("telefam-e2ee-v1:"))
    assertTrue(aliceFp.matchesScannedQr(bobFp.qrPayload))
    assertFalse(aliceFp.matchesScannedQr(bobFp.qrPayload + "x"))
    assertFalse(aliceFp.matchesScannedQr(""))
  }

  @Test
  fun `scroll-reactive bubble palette adapts per theme and interpolates from top to bottom`() {
    val defaultBubble = TelefamChatPrivacyCatalog.bubbleColorById("violet_indigo")
    val violet = resolveThemeScrollPalette(
      TelefamChatPrivacyCatalog.themeById("doodle_violet"),
      defaultBubble,
      isDark = true,
    )
    val crimson = resolveThemeScrollPalette(
      TelefamChatPrivacyCatalog.themeById("doodle_crimson"),
      defaultBubble,
      isDark = true,
    )
    val amber = resolveThemeScrollPalette(
      TelefamChatPrivacyCatalog.themeById("doodle_amber"),
      defaultBubble,
      isDark = true,
    )

    assertNotEquals(violet.first(), crimson.first())
    assertNotEquals(crimson.first(), amber.first())

    val topGrad = interpolateScrollBubbleGradient(violet, 0f)
    val bottomGrad = interpolateScrollBubbleGradient(violet, 1f)
    assertNotEquals(topGrad.first, bottomGrad.first)
    assertNotEquals(topGrad.second, bottomGrad.second)
  }

  @Test
  fun `verify E2EE screen shows not-started prompt when conversation has no keys`() {
    var startedClicked = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamVerifyE2eeScreen(
          peerName = "Ann Sim",
          accentColor = androidx.compose.ui.graphics.Color(0xFF7C3AED),
          hasMessages = false,
          onLoadVerification = { E2eeVerificationResult.NotStarted },
          onStartConversation = { startedClicked = true },
          onBack = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("verify_e2ee_not_started").assertIsDisplayed()
    composeRule.onNodeWithTag("verify_e2ee_start_conversation_button").assertIsDisplayed().performClick()
    assertTrue(startedClicked)
  }

  @Test
  fun `verify E2EE screen renders real QR code and 60-digit safety groups when ready`() {
    val alice = SignalE2eeManager("user_alice")
    val bob = SignalE2eeManager("user_bob")
    val bobSnap = bob.exportPublicBundle()
    alice.initSessionWithPeer(
      PeerBundleInput(
        peerUserId = "user_bob",
        deviceId = 1,
        registrationId = bobSnap.registrationId,
        identityPubB64 = bobSnap.identityPubB64,
        signedPreKeyId = bobSnap.signedPreKeyId,
        signedPreKeyPubB64 = bobSnap.signedPreKeyPubB64,
        signedPreKeySigB64 = bobSnap.signedPreKeySigB64,
        kyberPreKeyId = bobSnap.kyberPreKeyId,
        kyberPreKeyPubB64 = bobSnap.kyberPreKeyPubB64,
        kyberPreKeySigB64 = bobSnap.kyberPreKeySigB64,
        preKeyId = bobSnap.oneTimePreKeys.first().first,
        preKeyPubB64 = bobSnap.oneTimePreKeys.first().second,
      ),
    )
    val fp = requireNotNull(alice.computeSafetyVerification("user_alice", "user_bob"))

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamVerifyE2eeScreen(
          peerName = "Ann Sim",
          accentColor = androidx.compose.ui.graphics.Color(0xFF7C3AED),
          hasMessages = true,
          onLoadVerification = { E2eeVerificationResult.Ready(fp) },
          onStartConversation = {},
          onBack = {},
        )
      }
    }

    composeRule.waitForIdle()
    composeRule.onNodeWithTag("verify_e2ee_qr_code").assertIsDisplayed()
    composeRule.onNodeWithTag("verify_e2ee_digits_card").assertIsDisplayed()
    composeRule.onNodeWithTag("verify_e2ee_scan_button").assertIsDisplayed()
    composeRule.onNodeWithText(fp.groups.first()).assertIsDisplayed()
    composeRule.onNodeWithText(fp.groups.last()).assertIsDisplayed()
  }

  @Test
  fun `chat screen hides noisy banner, shows reply preview bar, playing label, and opens Verify E2EE`() {
    val conv = ChatConversationEntity(
      conversationId = "conv_redesign",
      peerUserId = "user_bob",
      peerFullName = "Ann Sim",
      peerUsername = "annsim",
      peerAvatarUrl = "",
      lastMessageId = "m_voice",
      lastMessageType = "voice",
      lastSenderId = "user_bob",
      lastMessagePreviewPlain = "Voice message",
      lastDeliveryStatus = "delivered",
      lastMessageAtMs = 1_761_475_200_000L,
      unreadCount = 0,
      isArchived = false,
      isMuted = false,
      isDeletedLocally = false,
      isOnline = true,
      lastSeenMs = 0L,
      lastSeenLabel = "online",
      canCall = true,
      canScreenshot = false,
      canShareChats = true,
      canCopyMessages = true,
      canDownloadMedia = true,
      showReadReceipts = true,
      showTypingIndicator = true,
      showOnlineIndicator = true,
      isBlocked = false,
      draftText = "",
      updatedAtMs = 1_761_475_200_000L,
    )
    val voiceMsg = ChatMessageEntity(
      messageId = "m_voice",
      conversationId = "conv_redesign",
      senderUserId = "user_bob",
      recipientUserId = "user_alice",
      clientOpId = "op_voice",
      messageType = "voice",
      plainText = "",
      mediaUrl = "https://example.com/v.m4a",
      mediaLocalPath = "",
      mediaId = "mv_1",
      voiceDurationMs = 12_000L,
      viewOnceTtlSec = 0,
      viewOnceOpenedAtMs = 0L,
      viewOnceExpiresAtMs = 0L,
      forwardedFromUserId = "",
      deliveryStatus = "delivered",
      syncState = "synced",
      editedAtMs = 0L,
      isPendingUnsend = false,
      createdAtMs = 1_761_475_200_000L,
    )

    var replyDraft by mutableStateOf<ChatReplyDraft?>(
      ChatReplyDraft(messageId = "m_voice", senderName = "Ann Sim", preview = "Voice message"),
    )

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamOneOnOneChatScreen(
          conversation = conv,
          chatState = TelefamChatUiState(
            activeConversationId = conv.conversationId,
            conversations = listOf(conv),
            activeMessages = listOf(voiceMsg),
            replyingToMessage = replyDraft,
            voicePlayback = VoicePlaybackState(
              activeMessageId = "m_voice",
              isPlaying = true,
              positionMs = 3_000L,
              durationMs = 12_000L,
            ),
          ),
          chatPrivacy = ChatPrivacySettingsState(chatThemeId = "doodle_violet"),
          currentUserId = "user_alice",
          onBack = {},
          onOpenPeerProfile = {},
          onComposerTextChanged = {},
          onSendTextOrEdit = {},
          onSendGreetingSticker = {},
          onStartEditMessage = {},
          onCancelEditMessage = {},
          onUnsendMessage = {},
          onDeleteMessageForSelf = {},
          onStartForwardMessage = {},
          onDismissForwardMessage = {},
          onConfirmForwardMessage = {},
          onStartVoiceRecording = {},
          onStopVoiceRecording = {},
          onDiscardVoiceRecording = {},
          onToggleVoicePlayback = { _, _ -> },
          onToggleVoicePreviewViewOnce = {},
          onSelectVoicePreviewTtl = {},
          onSendVoiceNote = {},
          onOpenViewOnceVoice = {},
          onBurnViewOnceVoice = {},
          onOpenGiflyPicker = {},
          onCloseGiflyPicker = {},
          onSelectGiflyTab = {},
          onGiflyQueryChanged = {},
          onLoadMoreGifly = {},
          onPreviewGiflyItem = {},
          onSendPreviewGifly = {},
          onToggleMuteConversation = {},
          onBlockPeer = {},
          onReportPeer = { _, _ -> },
          onOpenSharedMediaTab = {},
          onOpenSendStars = {},
          onTriggerComingSoon = { _, _ -> },
          onDismissToast = {},
          onStartReply = { replyDraft = it },
          onCancelReply = { replyDraft = null },
          onLoadE2eeVerification = { E2eeVerificationResult.NotStarted },
        )
      }
    }

    composeRule.waitForIdle()
    // Noisy activity-logged wording must be gone
    assertTrue(composeRule.onAllNodesWithText("Activity logged", substring = true).fetchSemanticsNodes().isEmpty())
    // Playing label replaces "opened"
    composeRule.onNodeWithText("Playing · 0:03", useUnmergedTree = true).assertIsDisplayed()
    // Reply preview bar shows and clears cleanly
    composeRule.onNodeWithTag("chat_reply_preview_bar").assertIsDisplayed()
    composeRule.onNodeWithTag("chat_reply_cancel_button").performClick()
    composeRule.waitForIdle()
    assertTrue(composeRule.onAllNodesWithTag("chat_reply_preview_bar").fetchSemanticsNodes().isEmpty())

    // 3-dots menu contains Verify E2EE and navigates to it
    composeRule.onNodeWithTag("chat_more_menu_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("chat_action_verify_e2ee").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("verify_e2ee_screen").assertIsDisplayed()
  }
}
