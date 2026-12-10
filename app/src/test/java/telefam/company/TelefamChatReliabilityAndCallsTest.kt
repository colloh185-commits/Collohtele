package telefam.company

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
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
import retrofit2.Response
import telefam.company.chat.ChatCallManager
import telefam.company.chat.ChatWsIncomingEvent
import telefam.company.chat.SignalE2eeManager
import telefam.company.data.local.ChatConversationEntity
import telefam.company.data.local.ChatMessageEntity
import telefam.company.data.local.DeviceIdentityStore
import telefam.company.data.local.TelefamDatabase
import telefam.company.data.network.BatchConversationActionRequestDto
import telefam.company.data.network.CallActionRequestDto
import telefam.company.data.network.ChatCallResponseDto
import telefam.company.data.network.ChatCallSessionDto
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
import telefam.company.data.network.NetworkQualityMonitor
import telefam.company.data.network.OpenDirectConversationResponseDto
import telefam.company.data.network.SendChatMessageRequestDto
import telefam.company.data.network.StartChatCallRequestDto
import telefam.company.data.repository.TelefamRepository
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TelefamChatReliabilityAndCallsTest {

  private lateinit var context: Context
  private lateinit var db: TelefamDatabase
  private lateinit var identityStore: DeviceIdentityStore
  private lateinit var networkMonitor: NetworkQualityMonitor
  private lateinit var fakeApi: ReliabilityCallsFakeApi
  private lateinit var repository: TelefamRepository

  @Before
  fun setup() = runBlocking {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, TelefamDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    identityStore = DeviceIdentityStore(context)
    identityStore.saveEncryptedSession(
      userId = "user_alice",
      email = "alice@telefam.test",
      accessToken = "acc_alice",
      refreshToken = "ref_alice",
      accessExpiresInSec = 900L,
      refreshExpiresInSec = 2_592_000L,
      profileCompleted = true,
    )
    networkMonitor = NetworkQualityMonitor(context)
    fakeApi = ReliabilityCallsFakeApi()
    repository = TelefamRepository(
      appContext = context,
      dao = db.telefamDao(),
      identityStore = identityStore,
      networkMonitor = networkMonitor,
      apiService = fakeApi,
    )
  }

  @After
  fun tearDown() {
    shadowOf(Looper.getMainLooper()).idle()
    db.close()
  }

  @Test
  fun `e2ee uploads keys every session and migrates local_dm to canonical conversation on send`() = runTest {
    val bob = SignalE2eeManager("user_bob")
    fakeApi.peerBundle = bob.exportPublicBundle()
    // Simulate first send hitting 400 invalid cipher once so client invalidates peer session and retries cleanly
    fakeApi.failFirstSendWith400 = true

    val localId = "local_dm_user_bob"
    db.telefamDao().upsertConversation(
      sampleConv(
        id = localId,
        peerId = "user_bob",
        peerName = "Bob",
      ),
    )

    val sent = repository.chatRepository.sendTextMessage(localId, "user_bob", "Hello Bob after retry")
    assertNotNull(sent)
    assertTrue(fakeApi.keyUploadCount >= 1)
    assertEquals(2, fakeApi.sendAttempts)
    val persisted = db.telefamDao().getMessagesForConversation("conv_user_bob").lastOrNull()
    assertNotNull(persisted)
    assertEquals("conv_user_bob", persisted?.conversationId)
    assertEquals("synced", persisted?.syncState)
    assertEquals("sent", persisted?.deliveryStatus)
    assertEquals(true, db.telefamDao().getConversation(localId)?.isDeletedLocally)
    assertNotNull(db.telefamDao().getConversation("conv_user_bob"))
  }

  @Test
  fun `mark_unread reverts trailing peer seen receipts to delivered and background sync never marks unopened chat seen`() = runTest {
    val convId = "conv_unread"
    db.telefamDao().upsertConversation(
      sampleConv(
        id = convId,
        peerId = "user_bob",
        peerName = "Bob",
        unreadCount = 0,
        lastMessageId = "m2",
        lastSenderId = "user_bob",
        lastDeliveryStatus = "seen",
        updatedAtMs = 2000L,
      ),
    )
    db.telefamDao().upsertChatMessage(
      ChatMessageEntity(
        messageId = "m1",
        conversationId = convId,
        senderUserId = "user_alice",
        recipientUserId = "user_bob",
        clientOpId = "op1",
        messageType = "text",
        plainText = "hi",
        mediaUrl = "",
        mediaLocalPath = "",
        mediaId = "",
        voiceDurationMs = 0L,
        viewOnceTtlSec = 0,
        viewOnceOpenedAtMs = 0L,
        viewOnceExpiresAtMs = 0L,
        forwardedFromUserId = "",
        deliveryStatus = "seen",
        syncState = "synced",
        editedAtMs = 0L,
        isPendingUnsend = false,
        createdAtMs = 1000L,
      ),
    )
    db.telefamDao().upsertChatMessage(
      ChatMessageEntity(
        messageId = "m2",
        conversationId = convId,
        senderUserId = "user_bob",
        recipientUserId = "user_alice",
        clientOpId = "op2",
        messageType = "text",
        plainText = "hey there",
        mediaUrl = "",
        mediaLocalPath = "",
        mediaId = "",
        voiceDurationMs = 0L,
        viewOnceTtlSec = 0,
        viewOnceOpenedAtMs = 0L,
        viewOnceExpiresAtMs = 0L,
        forwardedFromUserId = "",
        deliveryStatus = "seen",
        syncState = "synced",
        editedAtMs = 0L,
        isPendingUnsend = false,
        createdAtMs = 2000L,
      ),
    )

    repository.chatRepository.batchConversationAction(listOf(convId), "mark_unread")
    assertEquals("mark_unread", fakeApi.lastBatchAction)
    val convAfter = db.telefamDao().getConversation(convId)
    assertEquals(1, convAfter?.unreadCount)
    assertEquals("delivered", convAfter?.lastDeliveryStatus)
    assertEquals("delivered", db.telefamDao().getChatMessage("m2")?.deliveryStatus)
    assertEquals("seen", db.telefamDao().getChatMessage("m1")?.deliveryStatus)

    // Unopened chat background sync must emit "delivered" receipt, NOT "seen", and keep unreadCount = 1
    repository.chatRepository.setActiveOpenConversation(null)
    fakeApi.remoteMessagesForConv[convId] = listOf(
      ChatMessageDto(
        messageId = "m3",
        conversationId = convId,
        senderUserId = "user_bob",
        recipientUserId = "user_alice",
        clientOpId = "op3",
        deliveryStatus = "sent",
        createdAtMs = 3000L,
      ),
    )
    fakeApi.conversations[convId] = ChatConversationDto(
      conversationId = convId,
      peerUserId = "user_bob",
      peerFullName = "Bob",
      unreadCount = 1,
      permissions = ChatPeerCapabilitiesDto(showOnlineIndicator = true, showTypingIndicator = true),
    )
    repository.chatRepository.loadConversationMessages(convId)
    assertEquals("delivered", fakeApi.receiptHistory.lastOrNull()?.second)
    assertFalse(fakeApi.receiptHistory.any { it.second == "seen" })
    assertTrue((db.telefamDao().getConversation(convId)?.unreadCount ?: 0) >= 1)
  }

  @Test
  fun `typing signal falls back to HTTP when websocket is disconnected`() = runTest {
    repository.chatRepository.sendTypingIndicator("conv_typing", "typing")
    val deadline = System.currentTimeMillis() + 1500L
    while (fakeApi.typingHttpRequests.isEmpty() && System.currentTimeMillis() < deadline) {
      Thread.sleep(25L)
    }
    assertTrue(fakeApi.typingHttpRequests.any { it.first == "conv_typing" && it.second == "typing" })
  }

  @Test
  fun `call manager transitions outgoing ringing to connected on call_accepted and callee accepts incoming call`() {
    val callManager = ChatCallManager(
      appContext = context,
      chatRepo = repository.chatRepository,
      ownerUserIdProvider = { "user_alice" },
      peerLookupProvider = { Triple("Bob", "", "conv_user_bob") },
      baseHttpUrl = "https://telefam.test",
    )

    // Caller starts video call -> enters ringing
    var callError: String? = null
    callManager.startCall(
      peerUserId = "user_bob",
      peerName = "Bob",
      peerAvatarUrl = "",
      conversationId = "conv_user_bob",
      callType = "video",
      onError = { callError = it },
    )
    val startDeadline = System.currentTimeMillis() + 2000L
    while ((callManager.callState.value?.callId?.startsWith("pending_") != false) && System.currentTimeMillis() < startDeadline) {
      Thread.sleep(25L)
    }
    assertNull(callError)
    val started = callManager.callState.value
    assertNotNull(started)
    assertEquals("ringing", started?.state)

    // Callee accepts -> WS call_accepted arrives -> caller must leave ringing -> connected immediately!
    callManager.handleWsEvent(
      ChatWsIncomingEvent(
        event = "call_accepted",
        callId = started!!.callId,
        conversationId = "conv_user_bob",
        callType = "video",
        callState = "connected",
      ),
    )
    assertEquals("connected", callManager.callState.value?.state)

    callManager.endActiveCall()
    assertEquals("ended", callManager.callState.value?.state)

    // Incoming call flow: callee receives call_incoming -> acceptIncomingCall -> connected
    callManager.handleWsEvent(
      ChatWsIncomingEvent(
        event = "call_incoming",
        conversationId = "conv_user_bob",
        userId = "user_bob",
        callId = "call_in_1",
        callType = "audio",
        callState = "ringing",
      ),
    )
    assertEquals("ringing", callManager.callState.value?.state)
    assertFalse(callManager.callState.value?.isOutgoing ?: true)

    callManager.acceptIncomingCall()
    val accDeadline = System.currentTimeMillis() + 2000L
    while (callManager.callState.value?.state != "connected" && System.currentTimeMillis() < accDeadline) {
      Thread.sleep(25L)
    }
    assertEquals("connected", callManager.callState.value?.state)
    assertEquals("call_in_1", fakeApi.acceptedCallIds.lastOrNull())
    callManager.cleanup()
  }

  @Test
  fun `privacy restricted user rejects startCall cleanly without sticking in ringing`() {
    fakeApi.blockCallStart = true
    val callManager = ChatCallManager(
      appContext = context,
      chatRepo = repository.chatRepository,
      ownerUserIdProvider = { "user_alice" },
      peerLookupProvider = { Triple("Bob", "", "conv_user_bob") },
      baseHttpUrl = "https://telefam.test",
    )

    var errMsg: String? = null
    callManager.startCall(
      peerUserId = "user_bob",
      peerName = "Bob",
      peerAvatarUrl = "",
      conversationId = "conv_user_bob",
      callType = "audio",
      onError = { errMsg = it },
    )
    val deadline = System.currentTimeMillis() + 2000L
    while (errMsg == null && System.currentTimeMillis() < deadline) {
      Thread.sleep(25L)
    }
    assertNotNull(errMsg)
    assertNull(callManager.callState.value)
    callManager.cleanup()
  }

  private fun sampleConv(
    id: String,
    peerId: String,
    peerName: String,
    unreadCount: Int = 0,
    lastMessageId: String = "",
    lastSenderId: String = "",
    lastDeliveryStatus: String = "sent",
    updatedAtMs: Long = System.currentTimeMillis(),
  ) = ChatConversationEntity(
    conversationId = id,
    peerUserId = peerId,
    peerFullName = peerName,
    peerUsername = peerName.lowercase(),
    peerAvatarUrl = "",
    lastMessageId = lastMessageId,
    lastMessageType = "",
    lastSenderId = lastSenderId,
    lastMessagePreviewPlain = "",
    lastDeliveryStatus = lastDeliveryStatus,
    lastMessageAtMs = updatedAtMs,
    unreadCount = unreadCount,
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
    showReadReceipts = true,
    showTypingIndicator = true,
    showOnlineIndicator = true,
    isBlocked = false,
    draftText = "",
    updatedAtMs = updatedAtMs,
  )
}

private class ReliabilityCallsFakeApi : AbstractTestChatApiStub() {
  var peerBundle: telefam.company.chat.SignalPublicBundleSnapshot? = null
  var failFirstSendWith400: Boolean = false
  var blockCallStart: Boolean = false
  var keyUploadCount: Int = 0
  var sendAttempts: Int = 0
  var lastBatchAction: String = ""
  val conversations = mutableMapOf<String, ChatConversationDto>()
  val remoteMessagesForConv = mutableMapOf<String, List<ChatMessageDto>>()
  val receiptHistory = mutableListOf<Pair<String, String>>()
  val typingHttpRequests = mutableListOf<Pair<String, String>>()
  val acceptedCallIds = mutableListOf<String>()
  private val callSeq = AtomicInteger(1)
  private var activeCall: ChatCallSessionDto? = null

  override suspend fun uploadE2eeKeys(
    bearer: String,
    deviceFingerprint: String,
    body: E2eeKeyBundleUploadDto,
  ): Response<GenericSuccessDto> {
    keyUploadCount++
    return Response.success(GenericSuccessDto(success = true))
  }

  override suspend fun fetchPeerE2eeKeys(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
  ): Response<E2eeKeyBundleResponseDto> {
    val b = peerBundle
      ?: return Response.error(404, "{\"error\":\"not found\"}".toResponseBody("application/json".toMediaType()))
    val firstOtk = b.oneTimePreKeys.firstOrNull()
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
        preKeyId = firstOtk?.first ?: 0,
        preKeyPubB64 = firstOtk?.second.orEmpty(),
      ),
    )
  }

  override suspend fun openDirectConversation(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
  ): Response<OpenDirectConversationResponseDto> {
    val conv = conversations.values.firstOrNull { it.peerUserId == userId }
      ?: ChatConversationDto(conversationId = "conv_$userId", peerUserId = userId, peerFullName = "Bob", peerUsername = "bob")
    conversations[conv.conversationId] = conv
    return Response.success(OpenDirectConversationResponseDto(success = true, conversation = conv))
  }

  override suspend fun sendChatMessage(
    bearer: String,
    deviceFingerprint: String,
    conversationId: String,
    body: SendChatMessageRequestDto,
  ): Response<ChatMessageSingleResponseDto> {
    sendAttempts++
    if (failFirstSendWith400 && sendAttempts == 1) {
      return Response.error(400, "{\"error\":\"stale_key\"}".toResponseBody("application/json".toMediaType()))
    }
    return Response.success(
      ChatMessageSingleResponseDto(
        success = true,
        message = ChatMessageDto(
          messageId = "srv_${body.clientOpId}",
          conversationId = conversationId,
          senderUserId = "user_alice",
          recipientUserId = "user_bob",
          clientOpId = body.clientOpId,
          messageType = body.messageType,
          compressionCodec = body.compressionCodec,
          encryptionScheme = body.encryptionScheme,
          ciphertextB64 = body.ciphertextB64,
          senderCiphertextB64 = body.senderCiphertextB64,
          signalMsgType = body.signalMsgType,
          deliveryStatus = "sent",
          createdAtMs = System.currentTimeMillis(),
        ),
      ),
    )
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
      messages = remoteMessagesForConv[conversationId].orEmpty(),
    ),
  )

  override suspend fun sendChatReceipt(
    bearer: String,
    deviceFingerprint: String,
    messageId: String,
    body: ChatReceiptRequestDto,
  ): Response<ChatMessageSingleResponseDto> {
    receiptHistory.add(messageId to body.status)
    return Response.success(ChatMessageSingleResponseDto(success = true))
  }

  override suspend fun batchConversationAction(
    bearer: String,
    deviceFingerprint: String,
    body: BatchConversationActionRequestDto,
  ): Response<ChatConversationsResponseDto> {
    lastBatchAction = body.action
    return Response.success(ChatConversationsResponseDto(success = true))
  }

  override suspend fun listChatConversations(
    bearer: String,
    deviceFingerprint: String,
    archived: Boolean,
  ): Response<ChatConversationsResponseDto> = Response.success(
    ChatConversationsResponseDto(success = true, conversations = conversations.values.toList()),
  )

  override suspend fun sendChatTyping(
    bearer: String,
    deviceFingerprint: String,
    conversationId: String,
    body: ChatTypingRequestDto,
  ): Response<GenericSuccessDto> {
    typingHttpRequests.add(conversationId to body.typingMode)
    return Response.success(GenericSuccessDto(success = true))
  }

  override suspend fun startChatCall(
    bearer: String,
    deviceFingerprint: String,
    body: StartChatCallRequestDto,
  ): Response<ChatCallResponseDto> {
    if (blockCallStart) {
      return Response.error(403, "{\"error\":\"Calls restricted by privacy\"}".toResponseBody("application/json".toMediaType()))
    }
    val cid = "call_${callSeq.getAndIncrement()}"
    val dto = ChatCallSessionDto(
      callId = cid,
      conversationId = body.conversationId.ifBlank { "conv_${body.peerUserId}" },
      callerUserId = "user_alice",
      calleeUserId = body.peerUserId,
      callerName = "Alice",
      calleeName = "Bob",
      callType = body.callType,
      state = "ringing",
      startedAtMs = System.currentTimeMillis(),
    )
    activeCall = dto
    return Response.success(ChatCallResponseDto(success = true, call = dto))
  }

  override suspend fun acceptChatCall(
    bearer: String,
    deviceFingerprint: String,
    callId: String,
  ): Response<ChatCallResponseDto> {
    acceptedCallIds.add(callId)
    val connected = (activeCall ?: ChatCallSessionDto(
      callId = callId,
      conversationId = "conv_user_bob",
      callerUserId = "user_bob",
      calleeUserId = "user_alice",
      callType = "audio",
    )).copy(state = "connected", connectedAtMs = System.currentTimeMillis())
    activeCall = connected
    return Response.success(ChatCallResponseDto(success = true, call = connected))
  }

  override suspend fun endChatCall(
    bearer: String,
    deviceFingerprint: String,
    callId: String,
    body: CallActionRequestDto,
  ): Response<ChatCallResponseDto> {
    val ended = (activeCall ?: ChatCallSessionDto(callId = callId)).copy(state = "ended", endReason = body.reason)
    activeCall = null
    return Response.success(ChatCallResponseDto(success = true, call = ended))
  }

  override suspend fun getActiveChatCall(
    bearer: String,
    deviceFingerprint: String,
  ): Response<ChatCallResponseDto> = Response.success(ChatCallResponseDto(success = true, call = activeCall))
}
