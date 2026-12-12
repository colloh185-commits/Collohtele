package telefam.company

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import retrofit2.Response
import telefam.company.chat.ChatWsIncomingEvent
import telefam.company.chat.SignalE2eeManager
import telefam.company.core.NetworkTier
import telefam.company.data.local.ChatConversationEntity
import telefam.company.data.local.ChatMessageEntity
import telefam.company.data.local.DeviceIdentityStore
import telefam.company.data.local.TelefamDatabase
import telefam.company.data.network.AuthSessionResponseDto
import telefam.company.data.network.BatchConversationActionRequestDto
import telefam.company.data.network.ChatConversationDto
import telefam.company.data.network.ChatConversationsResponseDto
import telefam.company.data.network.ChatMessageDto
import telefam.company.data.network.ChatMessageSingleResponseDto
import telefam.company.data.network.ChatMessagesListResponseDto
import telefam.company.data.network.ChatPeerCapabilitiesDto
import telefam.company.data.network.ChatReceiptRequestDto
import telefam.company.data.network.ChatTypingRequestDto
import telefam.company.data.network.E2eeKeyBundleResponseDto
import telefam.company.data.network.E2eeKeyBundleUploadDto
import telefam.company.data.network.GenericSuccessDto
import telefam.company.data.network.LogoutRequestDto
import telefam.company.data.network.NetworkQualityMonitor
import telefam.company.data.network.OpenDirectConversationResponseDto
import telefam.company.data.network.SendChatMessageRequestDto
import telefam.company.data.network.UserProfileResponseDto
import telefam.company.data.network.VerifyOtpDto
import telefam.company.data.repository.TelefamRepository
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TelefamSessionIsolationAndMessagingTest {

  private lateinit var context: Context
  private lateinit var db: TelefamDatabase
  private lateinit var identityStore: DeviceIdentityStore
  private lateinit var networkMonitor: NetworkQualityMonitor
  private lateinit var fakeApi: SessionAndMessagingFakeApi
  private lateinit var repository: TelefamRepository

  @Before
  fun setup() = runBlocking {
    context = ApplicationProvider.getApplicationContext()
    setOnline(true)
    db = Room.inMemoryDatabaseBuilder(context, TelefamDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    identityStore = DeviceIdentityStore(context)
    networkMonitor = NetworkQualityMonitor(context)
    fakeApi = SessionAndMessagingFakeApi()
    repository = TelefamRepository(
      appContext = context,
      dao = db.telefamDao(),
      identityStore = identityStore,
      networkMonitor = networkMonitor,
      apiService = fakeApi,
    )
    identityStore.saveEncryptedSession(
      userId = "user_a",
      email = "a@telefam.test",
      accessToken = "tok_user_a",
      refreshToken = "ref_user_a",
      accessExpiresInSec = 900L,
      refreshExpiresInSec = 2_592_000L,
      profileCompleted = true,
    )
  }

  @After
  fun tearDown() {
    shadowOf(Looper.getMainLooper()).idle()
    db.close()
  }

  @Test
  fun `offline signOut wipes account A caches and flushes queued logout when account B logs in`() = runTest {
    // Seed account A messages, conversation, Signal state, and cached voice artifact
    val voiceDir = File(context.cacheDir, "telefam_chat_voice").apply { mkdirs() }
    val leakedVoice = File(voiceDir, "secret_a.m4a").apply { writeText("secret_audio") }
    db.telefamDao().upsertConversation(
      convEntity("conv_a_secret", "peer_x", "Secret Peer", lastMsgId = "msg_a_1", preview = "Confidential message A"),
    )
    db.telefamDao().upsertChatMessage(
      msgEntity("msg_a_1", "conv_a_secret", "user_a", "peer_x", "Confidential message A"),
    )
    repository.chatRepository.ensureSignalEngineReady(uploadIfNeeded = false)
    assertTrue(db.telefamDao().countAccountScopedRecords() > 0)
    assertTrue(leakedVoice.exists())

    // Go offline -> Account A logs out
    setOnline(false)
    assertEquals(NetworkTier.OFFLINE, repository.networkTier.value)
    repository.signOut(allDevices = false)

    // Session + Room + voice files must be completely wiped immediately even offline
    val clearedSess = identityStore.sessionFlow.first()
    assertNull(clearedSess.userId)
    assertNull(clearedSess.accessToken)
    assertEquals(0, db.telefamDao().countAccountScopedRecords())
    assertFalse(leakedVoice.exists())

    // Encrypted pending offline logout token must be queued
    val queued = identityStore.getPendingLogoutTokens()
    assertEquals(1, queued.size)
    assertEquals("tok_user_a", queued.first().first)

    // Reconnect and log in as Account B -> Account A's token is flushed remotely and B sees zero records from A
    setOnline(true)
    fakeApi.nextAuthUser = Triple("user_b", "b@telefam.test", "tok_user_b")
    val verifyResult = repository.verifyOtp("b@telefam.test", "123456")
    assertTrue(verifyResult is telefam.company.data.repository.AuthActionResult.Verified)
    assertTrue(fakeApi.loggedOutTokens.contains("Bearer tok_user_a"))
    assertTrue(identityStore.getPendingLogoutTokens().isEmpty())
    assertEquals(0, db.telefamDao().getAllActiveConversations().size)
    assertNull(db.telefamDao().getChatMessage("msg_a_1"))

    // Switch directly to Account C -> B's data is also purged and C starts clean
    fakeApi.nextAuthUser = Triple("user_c", "c@telefam.test", "tok_user_c")
    repository.signOut(allDevices = false)
    repository.verifyOtp("c@telefam.test", "654321")
    assertTrue(fakeApi.loggedOutTokens.contains("Bearer tok_user_b"))
    assertEquals("user_c", identityStore.sessionFlow.first().userId)
    assertEquals(0, db.telefamDao().countAccountScopedRecords())
  }

  @Test
  fun `message progresses sending to sent to delivered to seen and preserves Signal plaintext preview`() = runTest {
    val peerEngine = SignalE2eeManager("user_peer")
    fakeApi.peerBundle = peerEngine.exportPublicBundle()
    val convId = "conv_a_peer"
    fakeApi.conversations[convId] = ChatConversationDto(
      conversationId = convId,
      peerUserId = "user_peer",
      peerFullName = "Peer",
      peerUsername = "peer",
      permissions = ChatPeerCapabilitiesDto(showReadReceipts = true, showTypingIndicator = true, showOnlineIndicator = true),
    )
    db.telefamDao().upsertConversation(
      convEntity(convId, "user_peer", "Peer"),
    )

    val sent = repository.chatRepository.sendTextMessage(convId, "user_peer", "Meet at 5pm sharp")
    assertNotNull(sent)
    assertEquals("sent", sent?.deliveryStatus)

    val convAfterSend = db.telefamDao().getConversation(convId)
    assertEquals("Meet at 5pm sharp", convAfterSend?.lastMessagePreviewPlain)
    assertEquals("sent", convAfterSend?.lastDeliveryStatus)

    // Re-sync conversation list where server only carries opaque ciphertext for the last message:
    // client must NEVER replace cached decrypted plaintext with "Encrypted message"!
    fakeApi.conversations[convId] = fakeApi.conversations[convId]!!.copy(
      lastMessageId = sent!!.messageId,
      lastMessageType = "text",
      lastSenderId = "user_a",
      lastCiphertextB64 = "opaque_double_ratchet_cipher",
      lastSenderCiphertextB64 = "",
      lastDeliveryStatus = "delivered",
      lastMessageAtMs = sent.createdAtMs,
      updatedAtMs = System.currentTimeMillis(),
    )
    repository.chatRepository.refreshConversations()
    val refreshedConv = db.telefamDao().getConversation(convId)
    assertEquals("Meet at 5pm sharp", refreshedConv?.lastMessagePreviewPlain)
    assertEquals("delivered", refreshedConv?.lastDeliveryStatus)

    // Incoming WebSocket receipt transitions sent/delivered -> seen cleanly
    fakeApi.remoteMessages[convId] = listOf(
      ChatMessageDto(
        messageId = sent.messageId,
        conversationId = convId,
        senderUserId = "user_a",
        recipientUserId = "user_peer",
        clientOpId = sent.clientOpId,
        messageType = "text",
        deliveryStatus = "seen",
        createdAtMs = sent.createdAtMs,
        receiptUpdatedAtMs = System.currentTimeMillis(),
      ),
    )
    repository.chatRepository.loadConversationMessages(convId)
    val seenMsg = db.telefamDao().getChatMessage(sent.messageId)
    assertEquals("seen", seenMsg?.deliveryStatus)
    assertEquals("Meet at 5pm sharp", seenMsg?.plainText)
  }

  @Test
  fun `read receipts privacy disabled suppresses seen receipts while preserving delivered and mark unread`() = runTest {
    val convId = "conv_priv"
    db.telefamDao().upsertConversation(
      convEntity(
        id = convId,
        peerId = "user_peer",
        peerName = "Peer",
        showReadReceipts = false,
      ),
    )
    fakeApi.conversations[convId] = ChatConversationDto(
      conversationId = convId,
      peerUserId = "user_peer",
      peerFullName = "Peer",
      unreadCount = 1,
      permissions = ChatPeerCapabilitiesDto(showReadReceipts = false, showTypingIndicator = false),
    )
    fakeApi.remoteMessages[convId] = listOf(
      ChatMessageDto(
        messageId = "m_in_1",
        conversationId = convId,
        senderUserId = "user_peer",
        recipientUserId = "user_a",
        clientOpId = "op_in_1",
        messageType = "text",
        deliveryStatus = "sent",
        createdAtMs = 5_000L,
      ),
    )

    repository.chatRepository.setActiveOpenConversation(convId)
    repository.chatRepository.loadConversationMessages(convId)

    // Read receipts disabled -> must send "delivered" and NEVER "seen"
    assertFalse(fakeApi.receiptStatuses.any { it.second == "seen" })
    assertTrue(fakeApi.receiptStatuses.any { it.first == "m_in_1" && it.second == "delivered" })

    // Mark unread flips unreadCount >= 1
    repository.chatRepository.batchConversationAction(listOf(convId), "mark_unread")
    assertTrue((db.telefamDao().getConversation(convId)?.unreadCount ?: 0) >= 1)
  }

  private fun setOnline(online: Boolean) {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val active = cm.activeNetwork ?: return
    val caps = ShadowNetworkCapabilities.newInstance()
    if (online) {
      shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
      shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
    shadowOf(cm).setNetworkCapabilities(active, caps)
    if (::networkMonitor.isInitialized) {
      networkMonitor.refreshStatus()
    }
  }

  private fun convEntity(
    id: String,
    peerId: String,
    peerName: String,
    lastMsgId: String = "",
    preview: String = "",
    showReadReceipts: Boolean = true,
  ) = ChatConversationEntity(
    conversationId = id,
    peerUserId = peerId,
    peerFullName = peerName,
    peerUsername = peerName.lowercase().replace(" ", ""),
    peerAvatarUrl = "",
    lastMessageId = lastMsgId,
    lastMessageType = if (lastMsgId.isNotBlank()) "text" else "",
    lastSenderId = if (lastMsgId.isNotBlank()) peerId else "",
    lastMessagePreviewPlain = preview,
    lastDeliveryStatus = "sent",
    lastMessageAtMs = 1_000L,
    unreadCount = 0,
    isArchived = false,
    isMuted = false,
    isDeletedLocally = false,
    isOnline = true,
    lastSeenMs = 0L,
    lastSeenLabel = "online",
    canCall = true,
    canScreenshot = true,
    canShareChats = true,
    canCopyMessages = true,
    canDownloadMedia = true,
    showReadReceipts = showReadReceipts,
    showTypingIndicator = true,
    showOnlineIndicator = true,
    isBlocked = false,
    draftText = "",
    updatedAtMs = 1_000L,
  )

  private fun msgEntity(
    id: String,
    convId: String,
    senderId: String,
    recipientId: String,
    plain: String,
  ) = ChatMessageEntity(
    messageId = id,
    conversationId = convId,
    senderUserId = senderId,
    recipientUserId = recipientId,
    clientOpId = UUID.randomUUID().toString(),
    messageType = "text",
    plainText = plain,
    mediaUrl = "",
    mediaLocalPath = "",
    mediaId = "",
    voiceDurationMs = 0L,
    viewOnceTtlSec = 0,
    viewOnceOpenedAtMs = 0L,
    viewOnceExpiresAtMs = 0L,
    forwardedFromUserId = "",
    deliveryStatus = "sent",
    syncState = "synced",
    editedAtMs = 0L,
    isPendingUnsend = false,
    createdAtMs = 1_000L,
  )
}

private class SessionAndMessagingFakeApi : AbstractTestChatApiStub() {
  var peerBundle: telefam.company.chat.SignalPublicBundleSnapshot? = null
  var nextAuthUser = Triple("user_b", "b@telefam.test", "tok_user_b")
  val loggedOutTokens = mutableListOf<String>()
  val conversations = mutableMapOf<String, ChatConversationDto>()
  val remoteMessages = mutableMapOf<String, List<ChatMessageDto>>()
  val receiptStatuses = mutableListOf<Pair<String, String>>()

  override suspend fun logout(
    bearer: String,
    deviceFingerprint: String,
    body: LogoutRequestDto,
  ): Response<GenericSuccessDto> {
    loggedOutTokens.add(bearer)
    return Response.success(GenericSuccessDto(success = true))
  }

  override suspend fun verifyOtp(
    deviceFingerprint: String,
    ipFingerprint: String,
    body: VerifyOtpDto,
  ): Response<AuthSessionResponseDto> {
    val (uid, email, tok) = nextAuthUser
    return Response.success(
      AuthSessionResponseDto(
        success = true,
        userId = uid,
        email = email,
        sessionToken = tok,
        refreshToken = "ref_$uid",
        accessExpiresInSec = 900L,
        refreshExpiresInSec = 2_592_000L,
        profileCompleted = true,
      ),
    )
  }

  override suspend fun getUserProfile(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
  ): Response<UserProfileResponseDto> = Response.success(
    UserProfileResponseDto(success = true, userId = userId, fullName = userId, username = userId),
  )

  override suspend fun uploadE2eeKeys(
    bearer: String,
    deviceFingerprint: String,
    body: E2eeKeyBundleUploadDto,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun fetchPeerE2eeKeys(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
  ): Response<E2eeKeyBundleResponseDto> {
    val b = peerBundle
      ?: return Response.error(404, "{\"error\":\"missing\"}".toResponseBody("application/json".toMediaType()))
    val otk = b.oneTimePreKeys.firstOrNull()
    return Response.success(
      E2eeKeyBundleResponseDto(
        success = true,
        userId = userId,
        deviceId = 1,
        registrationId = b.registrationId,
        identityPubB64 = b.identityPubB64,
        signedPreKeyId = b.signedPreKeyId,
        signedPreKeyPubB64 = b.signedPreKeyPubB64,
        signedPreKeySigB64 = b.signedPreKeySigB64,
        kyberPreKeyId = b.kyberPreKeyId,
        kyberPreKeyPubB64 = b.kyberPreKeyPubB64,
        kyberPreKeySigB64 = b.kyberPreKeySigB64,
        preKeyId = otk?.first ?: 0,
        preKeyPubB64 = otk?.second.orEmpty(),
      ),
    )
  }

  override suspend fun listChatConversations(
    bearer: String,
    deviceFingerprint: String,
    archived: Boolean,
  ): Response<ChatConversationsResponseDto> = Response.success(
    ChatConversationsResponseDto(success = true, conversations = conversations.values.toList()),
  )

  override suspend fun openDirectConversation(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
  ): Response<OpenDirectConversationResponseDto> {
    val conv = conversations.values.firstOrNull { it.peerUserId == userId }
      ?: ChatConversationDto(conversationId = "conv_$userId", peerUserId = userId)
    return Response.success(OpenDirectConversationResponseDto(success = true, conversation = conv))
  }

  override suspend fun sendChatMessage(
    bearer: String,
    deviceFingerprint: String,
    conversationId: String,
    body: SendChatMessageRequestDto,
  ): Response<ChatMessageSingleResponseDto> {
    val now = System.currentTimeMillis()
    val dto = ChatMessageDto(
      messageId = "srv_${body.clientOpId}",
      conversationId = conversationId,
      senderUserId = "user_a",
      recipientUserId = "user_peer",
      clientOpId = body.clientOpId,
      messageType = body.messageType,
      compressionCodec = body.compressionCodec,
      encryptionScheme = body.encryptionScheme,
      ciphertextB64 = body.ciphertextB64,
      senderCiphertextB64 = body.senderCiphertextB64,
      signalMsgType = body.signalMsgType,
      deliveryStatus = "sent",
      createdAtMs = now,
      receiptUpdatedAtMs = now,
    )
    remoteMessages[conversationId] = remoteMessages[conversationId].orEmpty() + dto
    return Response.success(ChatMessageSingleResponseDto(success = true, message = dto))
  }

  override suspend fun listChatMessages(
    bearer: String,
    deviceFingerprint: String,
    conversationId: String,
    sinceMs: Long?,
  ): Response<ChatMessagesListResponseDto> = Response.success(
    ChatMessagesListResponseDto(
      success = true,
      conversation = conversations[conversationId] ?: ChatConversationDto(conversationId = conversationId),
      messages = remoteMessages[conversationId].orEmpty(),
    ),
  )

  override suspend fun sendChatReceipt(
    bearer: String,
    deviceFingerprint: String,
    messageId: String,
    body: ChatReceiptRequestDto,
  ): Response<ChatMessageSingleResponseDto> {
    receiptStatuses.add(messageId to body.status)
    return Response.success(ChatMessageSingleResponseDto(success = true))
  }

  override suspend fun batchConversationAction(
    bearer: String,
    deviceFingerprint: String,
    body: BatchConversationActionRequestDto,
  ): Response<ChatConversationsResponseDto> = Response.success(ChatConversationsResponseDto(success = true))

  override suspend fun sendChatTyping(
    bearer: String,
    deviceFingerprint: String,
    conversationId: String,
    body: ChatTypingRequestDto,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))
}
