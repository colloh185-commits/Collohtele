package telefam.company.chat

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import telefam.company.data.local.ChatConversationEntity
import telefam.company.data.local.ChatMessageEntity
import telefam.company.data.network.GiflyMediaItemDto
import telefam.company.data.repository.ChatSearchBundleResult
import telefam.company.data.repository.TelefamRepository
import telefam.company.ui.viewmodel.TelefamUiState

@OptIn(ExperimentalCoroutinesApi::class)
class ChatFeatureController(
  private val scope: CoroutineScope,
  private val repository: TelefamRepository,
  private val uiStateFlow: MutableStateFlow<TelefamUiState>,
) {
  private val chatRepo = repository.chatRepository
  private val voiceAudio = ChatVoiceAudioManager(repository.applicationContext())
  private val callManager = ChatCallManager(
    appContext = repository.applicationContext(),
    chatRepo = chatRepo,
    ownerUserIdProvider = { uiStateFlow.value.userId },
    peerLookupProvider = { peerUid ->
      val conv = uiStateFlow.value.chatState.conversations.firstOrNull { it.peerUserId == peerUid }
      Triple(
        conv?.peerFullName?.ifBlank { conv.peerUsername }.orEmpty(),
        conv?.peerAvatarUrl.orEmpty(),
        conv?.conversationId.orEmpty(),
      )
    },
    baseHttpUrl = com.telefam.company.app.BuildConfig.TELEFAM_API_BASE_URL,
  )

  private var typingDebounceJob: Job? = null
  private var lastSentTypingMs: Long = 0L
  private var lastIncomingTypingSoundMs: Long = 0L
  private var giflySearchJob: Job? = null
  private var homeSearchJob: Job? = null
  private var viewOnceTimerJob: Job? = null
  private var undoTimeoutJob: Job? = null
  private val typingExpiryJobs = mutableMapOf<String, Job>()

  private val seenIncomingMessageIds = mutableSetOf<String>()

  init {
    // 1. Sync Signal keys & WebSocket lifecycle with authentication & network changes
    scope.launch {
      uiStateFlow
        .map { it.isAuthenticated to it.userId }
        .distinctUntilChanged()
        .collect { (authed, uid) ->
          if (authed && uid.isNotBlank()) {
            chatRepo.ensureSignalEngineReady(uploadIfNeeded = true, forceUpload = true)
            chatRepo.connectWebSocket()
            chatRepo.flushPendingChatOps()
            chatRepo.refreshConversations()
            callManager.syncActiveCallFromServer()
          } else {
            resetForSignOut()
          }
        }
    }

    // 1b. Weak-network live delta sync heartbeat so incoming chats & block state update without manual refresh
    scope.launch {
      while (isActive) {
        delay(5_000L)
        val snap = uiStateFlow.value
        if (snap.isAuthenticated && snap.userId.isNotBlank()) {
          chatRepo.flushPendingChatOps()
          chatRepo.refreshConversations()
          callManager.syncActiveCallFromServer()
          val activeConvId = snap.chatState.activeConversationId
          if (!activeConvId.isNullOrBlank()) {
            chatRepo.loadConversationMessages(activeConvId)
          }
        }
      }
    }

    // 2. Observe active 1-on-1 conversations from Room cache
    scope.launch {
      uiStateFlow
        .map { it.isAuthenticated && it.userId.isNotBlank() }
        .distinctUntilChanged()
        .flatMapLatest { ready ->
          if (!ready) flowOf(emptyList()) else chatRepo.observeActiveConversations()
        }
        .collect { list ->
          updateChat { s ->
            val recents = if (s.recentSearches.isEmpty()) list.take(10) else s.recentSearches
            s.copy(conversations = list, recentSearches = recents)
          }
        }
    }

    // 2b. Observe archived conversations and inbound message requests + count badge
    scope.launch {
      uiStateFlow
        .map { it.isAuthenticated && it.userId.isNotBlank() }
        .distinctUntilChanged()
        .flatMapLatest { ready ->
          if (!ready) flowOf(emptyList()) else chatRepo.observeArchivedConversations()
        }
        .collect { list ->
          updateChat { it.copy(archivedConversations = list) }
        }
    }

    scope.launch {
      uiStateFlow
        .map { it.isAuthenticated && it.userId.isNotBlank() }
        .distinctUntilChanged()
        .flatMapLatest { ready ->
          if (!ready) flowOf(emptyList()) else chatRepo.observeMessageRequests()
        }
        .collect { list ->
          updateChat { it.copy(messageRequests = list, pendingRequestCount = list.size) }
        }
    }

    // 3. Observe messages & persistent security flags for active open 1-on-1 conversation
    scope.launch {
      uiStateFlow
        .map { it.chatState.activeConversationId }
        .distinctUntilChanged()
        .flatMapLatest { convId ->
          if (convId.isNullOrBlank()) flowOf(emptyList()) else chatRepo.observeMessagesForConversation(convId)
        }
        .collect { msgs ->
          val ownerUid = uiStateFlow.value.userId
          val activeConv = uiStateFlow.value.chatState.activeConversation
          msgs.filter { it.senderUserId != ownerUid }.forEach { incoming ->
            if (seenIncomingMessageIds.add(incoming.messageId)) {
              // Play chime only if live arrival while chat was already open
              if (uiStateFlow.value.chatState.activeMessages.isNotEmpty() && incoming.createdAtMs > System.currentTimeMillis() - 10_000L) {
                ChatSoundEffects.playIncomingChime(soundAllowed(activeConv?.isMuted == true))
              }
            }
          }
          updateChat { it.copy(activeMessages = msgs) }
        }
    }

    scope.launch {
      uiStateFlow
        .map { it.chatState.activeConversationId }
        .distinctUntilChanged()
        .flatMapLatest { convId ->
          if (convId.isNullOrBlank()) flowOf(emptyList()) else chatRepo.observeSecurityFlags(convId)
        }
        .collect { flags ->
          updateChat { it.copy(activeSecurityFlags = flags) }
        }
    }

    // 4. Observe WebSocket typing indicators & real-time events
    scope.launch {
      chatRepo.wsEvents.collect { ev ->
        when (ev.event) {
          "typing" -> {
            val mode = ev.typingMode
            val convId = ev.conversationId
            val ownerUid = uiStateFlow.value.userId
            if (convId.isNotBlank() && ev.userId != ownerUid) {
              typingExpiryJobs.remove(convId)?.cancel()
              updateChat { s ->
                val map = s.typingModesByConversation.toMutableMap()
                if (mode.isBlank()) map.remove(convId) else map[convId] = mode
                s.copy(typingModesByConversation = map)
              }
              if (mode.isNotBlank()) {
                typingExpiryJobs[convId] = scope.launch {
                  delay(4_500L)
                  updateChat { s ->
                    val map = s.typingModesByConversation.toMutableMap()
                    map.remove(convId)
                    s.copy(typingModesByConversation = map)
                  }
                  typingExpiryJobs.remove(convId)
                }
              }
              if (mode == "typing" && convId == uiStateFlow.value.chatState.activeConversationId) {
                val conv = uiStateFlow.value.chatState.activeConversation
                val now = System.currentTimeMillis()
                if (now - lastIncomingTypingSoundMs > 1800L) {
                  lastIncomingTypingSoundMs = now
                  ChatSoundEffects.playTypingTick(soundAllowed(conv?.isMuted == true))
                }
              }
            }
          }
          "new_message", "message_new" -> {
            val ownerUid = uiStateFlow.value.userId
            if (ev.userId != ownerUid && ev.conversationId != uiStateFlow.value.chatState.activeConversationId) {
              val conv = uiStateFlow.value.chatState.conversations.firstOrNull { it.conversationId == ev.conversationId }
              ChatSoundEffects.playIncomingChime(soundAllowed(conv?.isMuted == true))
            }
          }
          "message_request_updated" -> {
            scope.launch { chatRepo.refreshMessageRequests() }
          }
          "call_incoming", "call_state", "call_accepted", "call_connected", "call_rejected", "call_ended", "call_signal", "call_media" -> {
            callManager.handleWsEvent(ev)
          }
        }
      }
    }

    // 4b. Seamless local_dm_ -> conv_ migration listener
    scope.launch {
      chatRepo.migratedConversations.collect { (oldId, newId) ->
        if (uiStateFlow.value.chatState.activeConversationId == oldId) {
          updateChat { it.copy(activeConversationId = newId) }
        }
      }
    }

    // 5. Observe voice recording, playback, and active call states
    scope.launch {
      voiceAudio.recording.collect { rec ->
        updateChat { it.copy(voiceRecording = rec) }
      }
    }
    scope.launch {
      voiceAudio.playback.collect { pb ->
        updateChat { it.copy(voicePlayback = pb) }
      }
    }
    scope.launch {
      callManager.callState.collect { call ->
        updateChat { it.copy(activeCall = call) }
      }
    }
  }

  private fun soundAllowed(conversationMuted: Boolean): Boolean {
    if (conversationMuted) return false
    val notif = uiStateFlow.value.settings.notifications
    if (notif.masterPause) return false
    return notif.typeMessages
  }

  private inline fun updateChat(crossinline transform: (TelefamChatUiState) -> TelefamChatUiState) {
    uiStateFlow.update { current ->
      current.copy(chatState = transform(current.chatState))
    }
  }

  fun refreshConversations() {
    scope.launch { chatRepo.refreshConversations() }
  }

  fun openDirectChat(
    peerUserId: String,
    peerFullName: String = "",
    peerUsername: String = "",
    peerAvatarUrl: String = "",
  ) {
    scope.launch {
      updateChat { it.copy(isLoadingMessages = true, isHomeSearchOpen = false, isMultiSelectMode = false, selectedConversationIds = emptySet()) }
      val conv = chatRepo.openDirectChat(peerUserId, peerFullName, peerUsername, peerAvatarUrl)
      if (conv == null) {
        updateChat { it.copy(isLoadingMessages = false, toastMessage = "Unable to open conversation") }
        return@launch
      }
      openConversation(conv.conversationId, conv.peerUserId)
    }
  }

  fun openConversation(conversationId: String, peerUserId: String = "") {
    seenIncomingMessageIds.clear()
    chatRepo.setActiveOpenConversation(conversationId)
    updateChat {
      it.copy(
        activeConversationId = conversationId,
        composerText = it.conversations.firstOrNull { c -> c.conversationId == conversationId }?.draftText.orEmpty(),
        editingMessageId = null,
        giflyPickerOpen = false,
        giflyPreviewItem = null,
        isLoadingMessages = true,
      )
    }
    scope.launch {
      val resolvedPeer = peerUserId.ifBlank {
        uiStateFlow.value.chatState.conversations.firstOrNull { it.conversationId == conversationId }?.peerUserId.orEmpty()
      }
      val greeting = chatRepo.fetchGreetingSticker(resolvedPeer)
      updateChat { it.copy(greetingSticker = greeting) }
      chatRepo.loadConversationMessages(conversationId)
      updateChat { it.copy(isLoadingMessages = false) }
    }
  }

  fun closeActiveConversation() {
    val activeId = uiStateFlow.value.chatState.activeConversationId
    chatRepo.setActiveOpenConversation(null)
    if (!activeId.isNullOrBlank()) {
      chatRepo.sendTypingIndicator(activeId, "")
    }
    voiceAudio.stopPlayback()
    voiceAudio.discardRecording()
    viewOnceTimerJob?.cancel()
    updateChat {
      it.copy(
        activeConversationId = null,
        activeMessages = emptyList(),
        activeSecurityFlags = emptyList(),
        composerText = "",
        editingMessageId = null,
        giflyPickerOpen = false,
        giflyPreviewItem = null,
        forwardingMessage = null,
        sharedMediaTab = null,
        activeViewOnceOverlay = null,
      )
    }
  }

  fun onComposerTextChanged(newText: String) {
    val activeId = uiStateFlow.value.chatState.activeConversationId ?: return
    val oldText = uiStateFlow.value.chatState.composerText
    updateChat { it.copy(composerText = newText) }

    val canEmitTyping = uiStateFlow.value.chatPrivacy.typingIndicators != telefam.company.core.ChatAudienceOption.NOBODY
    val now = System.currentTimeMillis()
    if (canEmitTyping && newText.isNotBlank() && now - lastSentTypingMs > 2200L) {
      lastSentTypingMs = now
      chatRepo.sendTypingIndicator(activeId, "typing")
    } else if (newText.isBlank() && oldText.isNotBlank()) {
      chatRepo.sendTypingIndicator(activeId, "")
    }
    typingDebounceJob?.cancel()
    if (canEmitTyping && newText.isNotBlank()) {
      typingDebounceJob = scope.launch {
        delay(3500L)
        chatRepo.sendTypingIndicator(activeId, "")
      }
    }
  }

  fun startReplyingToMessage(draft: ChatReplyDraft) {
    updateChat { it.copy(replyingToMessage = draft, editingMessageId = null) }
  }

  fun cancelReplyingToMessage() {
    updateChat { it.copy(replyingToMessage = null) }
  }

  suspend fun loadE2eeVerification(conversationId: String, peerUserId: String): E2eeVerificationResult =
    chatRepo.loadE2eeVerification(conversationId, peerUserId)

  fun sendCurrentTextOrSaveEdit() {
    val chat = uiStateFlow.value.chatState
    val conv = chat.activeConversation ?: return
    if (conv.isBlocked) {
      updateChat { it.copy(toastMessage = "You cannot message this user") }
      return
    }
    val text = chat.composerText.trim()
    if (text.isBlank()) return
    val editingId = chat.editingMessageId
    val replyDraft = chat.replyingToMessage
    val outgoingText = if (editingId.isNullOrBlank() && replyDraft != null) {
      val cleanSender = replyDraft.senderName.replace("\n", " ").trim().ifBlank { "Telefam" }.take(40)
      val cleanPreview = replyDraft.preview.replace("\n", " ").trim().ifBlank { "Message" }.take(120)
      "$cleanSender\n> $cleanPreview\n$text"
    } else {
      text
    }

    updateChat { it.copy(composerText = "", editingMessageId = null, replyingToMessage = null) }
    chatRepo.sendTypingIndicator(conv.conversationId, "")
    ChatSoundEffects.playSentPop(soundAllowed(conv.isMuted))

    scope.launch {
      if (!editingId.isNullOrBlank()) {
        chatRepo.editMessage(editingId, conv.conversationId, conv.peerUserId, text)
      } else {
        chatRepo.sendTextMessage(conv.conversationId, conv.peerUserId, outgoingText)
      }
    }
  }

  fun sendGreetingSticker() {
    val chat = uiStateFlow.value.chatState
    val conv = chat.activeConversation ?: return
    if (conv.isBlocked) {
      updateChat { it.copy(toastMessage = "You cannot message this user") }
      return
    }
    val greeting = chat.greetingSticker ?: return
    ChatSoundEffects.playSentPop(soundAllowed(conv.isMuted))
    scope.launch {
      chatRepo.sendGiflyMediaMessage(conv.conversationId, conv.peerUserId, greeting, "sticker")
    }
  }

  fun startEditingMessage(msg: ChatMessageEntity) {
    if (msg.messageType != "text") return
    updateChat { it.copy(editingMessageId = msg.messageId, composerText = msg.plainText) }
  }

  fun cancelEditingMessage() {
    updateChat { it.copy(editingMessageId = null, composerText = "") }
  }

  fun unsendMessageWithSparkles(msg: ChatMessageEntity) {
    val convId = msg.conversationId
    updateChat { it.copy(unsendingMessageIds = it.unsendingMessageIds + msg.messageId) }
    scope.launch {
      // Allow sparkle dissolve animation to play smoothly before removing all traces
      delay(460L)
      chatRepo.unsendMessage(msg.messageId, convId)
      updateChat { it.copy(unsendingMessageIds = it.unsendingMessageIds - msg.messageId) }
    }
  }

  fun deleteMessageForSelf(msg: ChatMessageEntity) {
    scope.launch {
      chatRepo.deleteMessageForSelf(msg.messageId, msg.conversationId)
    }
  }

  fun startForwardMessage(msg: ChatMessageEntity) {
    updateChat { it.copy(forwardingMessage = msg) }
  }

  fun dismissForwardMessage() {
    updateChat { it.copy(forwardingMessage = null) }
  }

  fun confirmForwardMessage(targetConv: ChatConversationEntity) {
    val msg = uiStateFlow.value.chatState.forwardingMessage ?: return
    updateChat { it.copy(forwardingMessage = null, toastMessage = "Forwarded to ${targetConv.peerFullName.ifBlank { targetConv.peerUsername }}") }
    ChatSoundEffects.playSentPop(soundAllowed(targetConv.isMuted))
    scope.launch {
      if (msg.messageType == "text") {
        chatRepo.sendTextMessage(targetConv.conversationId, targetConv.peerUserId, msg.plainText, forwardedFromUserId = msg.senderUserId)
      } else if (msg.messageType == "sticker" || msg.messageType == "gif" || msg.messageType == "clip") {
        chatRepo.sendGiflyMediaMessage(
          targetConv.conversationId,
          targetConv.peerUserId,
          GiflyMediaItemDto(url = msg.mediaUrl, title = msg.messageType),
          msg.messageType,
        )
      }
    }
  }

  // Voice Note Recording & View-Once Countdown Engine
  fun startVoiceRecording() {
    val activeId = uiStateFlow.value.chatState.activeConversationId ?: return
    if (voiceAudio.startRecording()) {
      if (uiStateFlow.value.chatPrivacy.typingIndicators != telefam.company.core.ChatAudienceOption.NOBODY) {
        chatRepo.sendTypingIndicator(activeId, "recording_voice")
      }
    }
  }

  fun stopVoiceRecordingForPreview() {
    val activeId = uiStateFlow.value.chatState.activeConversationId
    if (!activeId.isNullOrBlank()) {
      chatRepo.sendTypingIndicator(activeId, "")
    }
    voiceAudio.finishRecording()
  }

  fun discardRecordedVoiceNote() {
    val activeId = uiStateFlow.value.chatState.activeConversationId
    if (!activeId.isNullOrBlank()) {
      chatRepo.sendTypingIndicator(activeId, "")
    }
    voiceAudio.discardRecording()
    updateChat { it.copy(voicePreviewViewOnce = false, voicePreviewTtlSec = 10) }
  }

  fun setVoicePreviewViewOnce(enabled: Boolean) {
    updateChat { it.copy(voicePreviewViewOnce = enabled) }
  }

  fun setVoicePreviewTtlSec(seconds: Int) {
    updateChat { it.copy(voicePreviewTtlSec = seconds.coerceIn(0, 120)) }
  }

  fun toggleVoicePlayback(messageId: String, source: String) {
    if (source.isBlank()) return
    voiceAudio.playFileOrUrl(messageId, source)
  }

  fun stopVoicePlayback() {
    voiceAudio.stopPlayback()
  }

  fun sendRecordedVoiceNote() {
    val chat = uiStateFlow.value.chatState
    val conv = chat.activeConversation ?: return
    if (conv.isBlocked) {
      voiceAudio.discardRecording()
      updateChat { it.copy(voiceRecording = VoiceRecordingState(), voicePreviewViewOnce = false, toastMessage = "You cannot message this user") }
      return
    }
    val rec = chat.voiceRecording
    if (rec.recordedFilePath.isBlank()) return
    val filePath = rec.recordedFilePath
    val duration = rec.recordedDurationMs
    val viewOnce = chat.voicePreviewViewOnce
    val ttl = chat.voicePreviewTtlSec
    // Clear UI preview immediately without deleting file before repo uploads it
    updateChat { it.copy(voiceRecording = VoiceRecordingState(), voicePreviewViewOnce = false) }
    ChatSoundEffects.playSentPop(soundAllowed(conv.isMuted))

    scope.launch {
      chatRepo.sendVoiceNoteMessage(conv.conversationId, conv.peerUserId, filePath, duration, viewOnce, ttl)
    }
  }

  fun openViewOnceVoiceMessage(msg: ChatMessageEntity) {
    val ownerUid = uiStateFlow.value.userId
    if (msg.senderUserId == ownerUid) {
      updateChat { it.copy(toastMessage = "Only the recipient can open a view-once message") }
      return
    }
    val source = msg.mediaLocalPath.ifBlank { msg.mediaUrl }
    if (source.isBlank()) return

    val ttl = msg.viewOnceTtlSec.coerceAtLeast(0)
    val initialRemaining = if (ttl > 0) ttl else ((msg.voiceDurationMs / 1000L).toInt().coerceAtLeast(1) + 1)

    viewOnceTimerJob?.cancel()
    updateChat {
      it.copy(
        activeViewOnceOverlay = ViewOnceActiveOverlayState(
          messageId = msg.messageId,
          conversationId = msg.conversationId,
          mediaSource = source,
          durationMs = msg.voiceDurationMs,
          ttlSec = ttl,
          remainingSec = initialRemaining,
          startedAtMs = System.currentTimeMillis(),
        ),
      )
    }

    scope.launch {
      chatRepo.openViewOnceVoice(msg.messageId, msg.conversationId)
    }

    voiceAudio.playFileOrUrl(
      messageId = msg.messageId,
      source = source,
      onCompleted = {
        if (ttl == 0) {
          finishAndBurnViewOnce(msg.messageId, msg.conversationId)
        }
      },
    )

    if (ttl > 0) {
      viewOnceTimerJob = scope.launch {
        var left = ttl
        while (isActive && left > 0) {
          delay(1000L)
          left--
          updateChat { s ->
            val ov = s.activeViewOnceOverlay
            if (ov?.messageId == msg.messageId) s.copy(activeViewOnceOverlay = ov.copy(remainingSec = left)) else s
          }
        }
        finishAndBurnViewOnce(msg.messageId, msg.conversationId)
      }
    }
  }

  fun closeAndBurnActiveViewOnce() {
    val active = uiStateFlow.value.chatState.activeViewOnceOverlay ?: return
    finishAndBurnViewOnce(active.messageId, active.conversationId)
  }

  private fun finishAndBurnViewOnce(messageId: String, conversationId: String) {
    viewOnceTimerJob?.cancel()
    viewOnceTimerJob = null
    voiceAudio.stopPlayback()
    updateChat { it.copy(activeViewOnceOverlay = null) }
    scope.launch {
      chatRepo.consumeViewOnceVoice(messageId, conversationId)
    }
  }

  fun recordScreenshotOrSecurityCapture() {
    val chat = uiStateFlow.value.chatState
    val conv = chat.activeConversation ?: return
    val activeVo = chat.activeViewOnceOverlay
    val blocksShot = uiStateFlow.value.chatPrivacy.blocksScreenshots || !conv.canScreenshot || activeVo != null
    if (!blocksShot) return

    val flagType = if (activeVo != null) "view_once_capture_attempt" else "screenshot_disallowed"
    val details = if (activeVo != null) {
      "Screen capture detected while view-once voice message was open"
    } else {
      "Screenshot capture attempt detected while screenshots are restricted"
    }
    scope.launch {
      chatRepo.recordSecurityFlag(conv.conversationId, activeVo?.messageId.orEmpty(), flagType, details)
    }
  }

  // Gifly Sticker / GIF / Clip Picker
  fun openGiflyPicker(initialTab: String = "stickers") {
    updateChat { it.copy(giflyPickerOpen = true, giflyActiveTab = initialTab, giflyPreviewItem = null) }
    if (uiStateFlow.value.chatState.giflyItems.isEmpty() || uiStateFlow.value.chatState.giflyActiveTab != initialTab) {
      loadGiflyPage(tab = initialTab, query = uiStateFlow.value.chatState.giflyQuery, page = 1, append = false)
    }
  }

  fun closeGiflyPicker() {
    updateChat { it.copy(giflyPickerOpen = false, giflyPreviewItem = null) }
  }

  fun selectGiflyTab(tab: String) {
    updateChat { it.copy(giflyActiveTab = tab, giflyPreviewItem = null) }
    loadGiflyPage(tab = tab, query = uiStateFlow.value.chatState.giflyQuery, page = 1, append = false)
  }

  fun onGiflyQueryChanged(query: String) {
    updateChat { it.copy(giflyQuery = query) }
    giflySearchJob?.cancel()
    giflySearchJob = scope.launch {
      delay(300L)
      loadGiflyPage(tab = uiStateFlow.value.chatState.giflyActiveTab, query = query, page = 1, append = false)
    }
  }

  fun loadNextGiflyPage() {
    val chat = uiStateFlow.value.chatState
    if (!chat.giflyHasNext || chat.giflyIsLoadingMore || chat.giflyIsLoading) return
    loadGiflyPage(chat.giflyActiveTab, chat.giflyQuery, chat.giflyPage + 1, append = true)
  }

  private fun loadGiflyPage(tab: String, query: String, page: Int, append: Boolean) {
    scope.launch {
      updateChat {
        if (append) it.copy(giflyIsLoadingMore = true) else it.copy(giflyIsLoading = true)
      }
      val res = chatRepo.searchGiflyMedia(tab, query, page, 24)
      updateChat { cur ->
        val merged = if (append) (cur.giflyItems + res.items).distinctBy { it.id } else res.items
        cur.copy(
          giflyItems = merged,
          giflyPage = res.page,
          giflyHasNext = res.hasNext,
          giflyIsLoading = false,
          giflyIsLoadingMore = false,
        )
      }
    }
  }

  fun previewGiflyItem(item: GiflyMediaItemDto?) {
    updateChat { it.copy(giflyPreviewItem = item) }
  }

  fun sendPreviewedGiflyItem() {
    val chat = uiStateFlow.value.chatState
    val conv = chat.activeConversation ?: return
    if (conv.isBlocked) {
      updateChat { it.copy(giflyPreviewItem = null, giflyPickerOpen = false, toastMessage = "You cannot message this user") }
      return
    }
    val item = chat.giflyPreviewItem ?: return
    val msgType = when (chat.giflyActiveTab) {
      "gifs" -> "gif"
      "clips" -> "clip"
      else -> "sticker"
    }
    updateChat { it.copy(giflyPreviewItem = null, giflyPickerOpen = false) }
    ChatSoundEffects.playSentPop(soundAllowed(conv.isMuted))
    scope.launch {
      chatRepo.sendGiflyMediaMessage(conv.conversationId, conv.peerUserId, item, msgType)
    }
  }

  // Multi-Select Home Conversations + Undo
  fun enterConversationMultiSelect(initialConvId: String) {
    updateChat { it.copy(isMultiSelectMode = true, selectedConversationIds = setOf(initialConvId)) }
  }

  fun toggleConversationSelection(convId: String) {
    updateChat { s ->
      val next = if (s.selectedConversationIds.contains(convId)) {
        s.selectedConversationIds - convId
      } else {
        s.selectedConversationIds + convId
      }
      if (next.isEmpty()) {
        s.copy(isMultiSelectMode = false, selectedConversationIds = emptySet())
      } else {
        s.copy(selectedConversationIds = next)
      }
    }
  }

  fun selectAllConversations() {
    updateChat { s ->
      s.copy(
        isMultiSelectMode = true,
        selectedConversationIds = s.conversations.map { it.conversationId }.toSet(),
      )
    }
  }

  fun exitConversationMultiSelect() {
    updateChat { it.copy(isMultiSelectMode = false, selectedConversationIds = emptySet()) }
  }

  fun performBatchConversationAction(action: String) {
    val ids = uiStateFlow.value.chatState.selectedConversationIds.toList()
    if (ids.isEmpty()) return
    exitConversationMultiSelect()
    val label = when (action) {
      "delete" -> "Deleted ${ids.size} chat(s)"
      "archive" -> "Archived ${ids.size} chat(s)"
      "mute" -> "Muted ${ids.size} chat(s)"
      "unmute" -> "Unmuted ${ids.size} chat(s)"
      "block" -> "Blocked ${ids.size} contact(s)"
      "mark_read" -> "Marked ${ids.size} read"
      "mark_unread" -> "Marked ${ids.size} unread"
      else -> "Updated"
    }
    scope.launch {
      val snapshot = chatRepo.batchConversationAction(ids, action)
      undoTimeoutJob?.cancel()
      updateChat { it.copy(undoBatchState = UndoChatBatchState(action, label, snapshot)) }
      undoTimeoutJob = scope.launch {
        delay(5_500L)
        updateChat { it.copy(undoBatchState = null) }
      }
    }
  }

  fun toggleMuteActiveConversation() {
    val conv = uiStateFlow.value.chatState.activeConversation ?: return
    val action = if (conv.isMuted) "unmute" else "mute"
    scope.launch {
      chatRepo.batchConversationAction(listOf(conv.conversationId), action)
      updateChat { it.copy(toastMessage = if (conv.isMuted) "Conversation unmuted" else "Conversation muted") }
    }
  }

  fun blockPeerFromActiveChat() {
    val conv = uiStateFlow.value.chatState.activeConversation ?: return
    scope.launch {
      repository.blockUserProfile(conv.peerUserId)
      chatRepo.refreshConversations()
      updateChat { it.copy(toastMessage = "Blocked ${conv.peerFullName}") }
    }
  }

  fun reportPeerFromActiveChat(reason: String, details: String) {
    val conv = uiStateFlow.value.chatState.activeConversation ?: return
    scope.launch {
      val ok = repository.reportUserProfile(conv.peerUserId, reason, details)
      updateChat { it.copy(toastMessage = if (ok) "Report submitted" else "Unable to submit report right now") }
    }
  }

  fun undoLastBatchAction() {
    val undo = uiStateFlow.value.chatState.undoBatchState ?: return
    undoTimeoutJob?.cancel()
    updateChat { it.copy(undoBatchState = null) }
    scope.launch {
      chatRepo.restoreConversationsSnapshot(undo.snapshot, undo.action)
    }
  }

  fun dismissUndoBatch() {
    undoTimeoutJob?.cancel()
    updateChat { it.copy(undoBatchState = null) }
  }

  // Global Home Search (Chats, Groups, Channels, Messages, Users)
  fun openHomeChatSearch() {
    updateChat { s ->
      s.copy(
        isHomeSearchOpen = true,
        homeSearchQuery = "",
        homeSearchActiveTab = "chats",
        recentSearches = s.recentSearches.ifEmpty { s.conversations.take(10) },
      )
    }
    onHomeChatSearchQueryChanged("")
  }

  fun closeHomeChatSearch() {
    updateChat { it.copy(isHomeSearchOpen = false, homeSearchQuery = "") }
  }

  fun selectHomeSearchTab(tab: String) {
    updateChat { it.copy(homeSearchActiveTab = tab) }
    onHomeChatSearchQueryChanged(uiStateFlow.value.chatState.homeSearchQuery)
  }

  fun clearRecentSearches() {
    updateChat { it.copy(recentSearches = emptyList()) }
  }

  fun recordRecentSearchConversation(conv: ChatConversationEntity) {
    updateChat { s ->
      val updated = (listOf(conv) + s.recentSearches.filterNot { it.conversationId == conv.conversationId }).take(12)
      s.copy(recentSearches = updated)
    }
  }

  fun onHomeChatSearchQueryChanged(query: String) {
    val tab = uiStateFlow.value.chatState.homeSearchActiveTab
    updateChat { it.copy(homeSearchQuery = query, isSearchingHomeChats = true) }
    homeSearchJob?.cancel()
    homeSearchJob = scope.launch {
      delay(220L)
      val res = chatRepo.searchChatsAndPeople(query, tab)
      updateChat { it.copy(homeSearchResults = res, isSearchingHomeChats = false) }
    }
  }

  fun openArchivedChatsScreen() {
    updateChat { it.copy(showArchivedChatsScreen = true, showMessageRequestsScreen = false) }
    scope.launch { chatRepo.refreshConversations() }
  }

  fun closeArchivedChatsScreen() {
    updateChat { it.copy(showArchivedChatsScreen = false) }
  }

  fun unarchiveConversation(conversationId: String) {
    scope.launch {
      chatRepo.unarchiveConversation(conversationId)
      updateChat { it.copy(toastMessage = "Unarchived") }
    }
  }

  fun openMessageRequestsScreen() {
    updateChat { it.copy(showMessageRequestsScreen = true, showArchivedChatsScreen = false) }
    scope.launch { chatRepo.refreshMessageRequests() }
  }

  fun closeMessageRequestsScreen() {
    updateChat { it.copy(showMessageRequestsScreen = false) }
  }

  fun respondToMessageRequest(conversationId: String, action: String) {
    if (uiStateFlow.value.chatState.activeRequestActionIds.contains(conversationId)) return
    updateChat { it.copy(activeRequestActionIds = it.activeRequestActionIds + conversationId) }
    scope.launch {
      val ok = chatRepo.respondToMessageRequest(conversationId, action)
      updateChat { s ->
        val label = when {
          !ok -> "Action failed"
          action == "accept" -> "Accepted"
          action == "decline" -> "Declined"
          else -> "Blocked"
        }
        s.copy(
          activeRequestActionIds = s.activeRequestActionIds - conversationId,
          toastMessage = label,
        )
      }
    }
  }

  // 1-on-1 Live Audio & Video Call Controls
  fun startAudioOrVideoCall(isVideo: Boolean) {
    val conv = uiStateFlow.value.chatState.activeConversation ?: return
    if (conv.isBlocked) {
      updateChat { it.copy(toastMessage = "You cannot call this user") }
      return
    }
    if (!conv.canCall) {
      updateChat { it.copy(toastMessage = "Calls are disabled by this user's privacy settings") }
      return
    }
    callManager.startCall(
      peerUserId = conv.peerUserId,
      peerName = conv.peerFullName.ifBlank { conv.peerUsername },
      peerAvatarUrl = conv.peerAvatarUrl,
      conversationId = conv.conversationId,
      callType = if (isVideo) "video" else "audio",
      onError = { errMsg ->
        updateChat { it.copy(toastMessage = errMsg) }
      },
    )
  }

  fun acceptIncomingCall() {
    callManager.acceptIncomingCall()
  }

  fun rejectIncomingCall() {
    callManager.rejectIncomingCall()
  }

  fun endActiveCall() {
    callManager.endActiveCall()
  }

  fun toggleCallMute() {
    callManager.toggleMute()
  }

  fun toggleCallSpeaker() {
    callManager.toggleSpeaker()
  }

  fun toggleCallVideo() {
    callManager.toggleVideo()
  }

  fun flipCallCamera() {
    callManager.flipCamera()
  }

  fun openSharedMediaTab(tab: String?) {
    updateChat { it.copy(sharedMediaTab = tab) }
  }

  fun dismissChatToast() {
    updateChat { it.copy(toastMessage = null) }
  }

  fun showChatToast(msg: String) {
    updateChat { it.copy(toastMessage = msg) }
  }

  fun resetForSignOut() {
    typingDebounceJob?.cancel()
    typingDebounceJob = null
    giflySearchJob?.cancel()
    giflySearchJob = null
    homeSearchJob?.cancel()
    homeSearchJob = null
    viewOnceTimerJob?.cancel()
    viewOnceTimerJob = null
    undoTimeoutJob?.cancel()
    undoTimeoutJob = null
    typingExpiryJobs.values.forEach { it.cancel() }
    typingExpiryJobs.clear()
    seenIncomingMessageIds.clear()
    lastSentTypingMs = 0L
    lastIncomingTypingSoundMs = 0L
    chatRepo.setActiveOpenConversation(null)
    chatRepo.disconnectWebSocket()
    voiceAudio.stopPlayback()
    voiceAudio.discardRecording()
    callManager.cleanup()
    updateChat { TelefamChatUiState() }
  }

  fun cleanup() {
    resetForSignOut()
  }
}
