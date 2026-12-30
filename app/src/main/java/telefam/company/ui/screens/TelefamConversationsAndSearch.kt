package telefam.company.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Markunread
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.telefam.company.app.R
import telefam.company.chat.TelefamChatUiState
import telefam.company.core.ChatPrivacySettingsState
import telefam.company.core.TelefamChatPrivacyCatalog
import telefam.company.core.TelefamContactsRules
import telefam.company.core.VerificationTier
import telefam.company.data.local.ChatConversationEntity
import telefam.company.data.network.ChatSearchPersonDto
import telefam.company.ui.components.LucideDoubleCheckIcon
import telefam.company.ui.components.LucideMicPreviewIcon
import telefam.company.ui.components.LucideNewChatIcon
import telefam.company.ui.components.LucidePhotoPreviewIcon
import telefam.company.ui.components.LucideSearchIcon
import telefam.company.ui.components.LucideSingleCheckIcon
import telefam.company.ui.components.LucideVideoPreviewIcon
import telefam.company.ui.components.TelefamVerificationBadge
import telefam.company.ui.components.UserVerificationBadgeById
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.theme.TelefamCrimsonBright
import telefam.company.ui.theme.TelefamPureWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ChatReadBlue = Color(0xFF2DA9FF)
private val ChatOnlineGreen = Color(0xFF1AD63E)

@Composable
fun ChatsBrandTopHeader(
  pendingRequestCount: Int = 0,
  onSearchClick: () -> Unit,
  onOpenArchivedChats: () -> Unit = {},
  onOpenMessageRequests: () -> Unit = {},
  onOpenChatPrivacy: () -> Unit = {},
  onSettingsClick: () -> Unit = onOpenChatPrivacy,
) {
  val isDark = LocalTelefamDarkTheme.current
  val headerBg = if (isDark) Color(0xFF0E0E10) else TelefamPureWhite
  val menuBg = if (isDark) Color(0xFF1B1C20) else TelefamPureWhite
  val iconTint = if (isDark) TelefamPureWhite else Color(0xFF111318)
  val secondaryText = if (isDark) Color(0xFF9EA4B0) else Color(0xFF667085)
  var menuExpanded by remember { mutableStateOf(false) }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .background(headerBg)
      .statusBarsPadding()
      .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = stringResource(R.string.app_name),
      color = iconTint,
      fontSize = 23.sp,
      fontWeight = FontWeight.Bold,
      letterSpacing = (-0.3).sp,
      modifier = Modifier.testTag("chats_screen_title"),
    )

    Spacer(modifier = Modifier.weight(1f))

    IconButton(
      onClick = onSearchClick,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .testTag("home_search_bar"),
    ) {
      LucideSearchIcon(tint = iconTint, size = 22.dp)
    }

    Box {
      IconButton(
        onClick = { menuExpanded = true },
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("chats_more_menu_button"),
      ) {
        Icon(
          imageVector = Icons.Filled.MoreVert,
          contentDescription = stringResource(R.string.cd_more_options),
          tint = iconTint,
          modifier = Modifier.size(23.dp),
        )
      }

      if (pendingRequestCount > 0) {
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 6.dp, end = 6.dp)
            .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
            .clip(CircleShape)
            .background(TelefamCrimsonBright)
            .padding(horizontal = 4.dp)
            .testTag("chats_more_menu_badge"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = if (pendingRequestCount > 99) "99+" else pendingRequestCount.toString(),
            color = TelefamPureWhite,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
          )
        }
      }

      DropdownMenu(
        expanded = menuExpanded,
        onDismissRequest = { menuExpanded = false },
        modifier = Modifier
          .background(menuBg)
          .testTag("chats_more_dropdown"),
      ) {
        DropdownMenuItem(
          text = { Text("Archived Chats", color = iconTint, fontWeight = FontWeight.Medium) },
          leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp)) },
          onClick = {
            menuExpanded = false
            onOpenArchivedChats()
          },
          modifier = Modifier.testTag("chats_menu_archived"),
        )
        DropdownMenuItem(
          text = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("Message Requests", color = iconTint, fontWeight = FontWeight.Medium)
              if (pendingRequestCount > 0) {
                Box(
                  modifier = Modifier
                    .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                    .clip(CircleShape)
                    .background(TelefamCrimsonBright)
                    .padding(horizontal = 6.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = if (pendingRequestCount > 99) "99+" else pendingRequestCount.toString(),
                    color = TelefamPureWhite,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          },
          leadingIcon = { Icon(Icons.Outlined.MarkEmailUnread, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp)) },
          onClick = {
            menuExpanded = false
            onOpenMessageRequests()
          },
          modifier = Modifier.testTag("chats_menu_requests"),
        )
        DropdownMenuItem(
          text = { Text("Privacy Settings", color = iconTint, fontWeight = FontWeight.Medium) },
          leadingIcon = { Icon(Icons.Outlined.Shield, contentDescription = null, tint = secondaryText, modifier = Modifier.size(20.dp)) },
          onClick = {
            menuExpanded = false
            onOpenChatPrivacy()
          },
          modifier = Modifier.testTag("chats_menu_privacy"),
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TelefamConversationsListPane(
  chatState: TelefamChatUiState,
  chatPrivacy: ChatPrivacySettingsState,
  currentUserId: String,
  blushBg: Color,
  bottomPadding: androidx.compose.ui.unit.Dp,
  onStartChatClick: () -> Unit,
  onOpenConversation: (ChatConversationEntity) -> Unit,
  onEnterMultiSelect: (String) -> Unit,
  onToggleSelection: (String) -> Unit,
  onSelectAll: () -> Unit,
  onExitMultiSelect: () -> Unit,
  onBatchAction: (String) -> Unit,
  onUndoBatch: () -> Unit,
  onDismissUndo: () -> Unit,
) {
  val isDark = LocalTelefamDarkTheme.current
  val pageBg = if (isDark) Color(0xFF0E0E10) else TelefamPureWhite
  val primaryText = if (isDark) TelefamPureWhite else Color(0xFF111318)
  val secondaryText = if (isDark) Color(0xFF8E9299) else Color(0xFF667085)
  val dividerColor = if (isDark) Color(0xFF1E1F23) else Color(0xFFECEEF2)
  val conversations = remember(chatState.conversations) {
    chatState.conversations.sortedByDescending { if (it.lastMessageAtMs > 0L) it.lastMessageAtMs else it.updatedAtMs }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(pageBg),
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      if (chatState.isMultiSelectMode) {
        BackHandler(enabled = true) { onExitMultiSelect() }
        Surface(
          color = TelefamCrimsonBright,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_multiselect_bar"),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(onClick = onExitMultiSelect) {
              Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = TelefamPureWhite)
            }
            Text(
              text = "${chatState.selectedConversationIds.size}",
              color = TelefamPureWhite,
              fontWeight = FontWeight.Bold,
              fontSize = 16.sp,
              modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onSelectAll, modifier = Modifier.testTag("batch_select_all")) {
              Icon(Icons.Filled.SelectAll, contentDescription = stringResource(R.string.chat_action_select_all), tint = TelefamPureWhite)
            }
            IconButton(onClick = { onBatchAction("archive") }, modifier = Modifier.testTag("batch_archive")) {
              Icon(Icons.Filled.Archive, contentDescription = stringResource(R.string.chat_action_archive), tint = TelefamPureWhite)
            }
            IconButton(onClick = { onBatchAction("mute") }, modifier = Modifier.testTag("batch_mute")) {
              Icon(Icons.Filled.NotificationsOff, contentDescription = stringResource(R.string.chat_action_mute), tint = TelefamPureWhite)
            }
            IconButton(onClick = { onBatchAction("mark_read") }, modifier = Modifier.testTag("batch_mark_read")) {
              Icon(Icons.Filled.DoneAll, contentDescription = stringResource(R.string.chat_action_mark_read), tint = TelefamPureWhite)
            }
            IconButton(onClick = { onBatchAction("mark_unread") }, modifier = Modifier.testTag("batch_mark_unread")) {
              Icon(Icons.Filled.Markunread, contentDescription = stringResource(R.string.chat_action_mark_unread), tint = TelefamPureWhite)
            }
            IconButton(onClick = { onBatchAction("block") }, modifier = Modifier.testTag("batch_block")) {
              Icon(Icons.Filled.Block, contentDescription = stringResource(R.string.chat_action_block), tint = TelefamPureWhite)
            }
            IconButton(onClick = { onBatchAction("delete") }, modifier = Modifier.testTag("batch_delete")) {
              Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.chat_action_delete), tint = TelefamPureWhite)
            }
          }
        }
      }

      if (conversations.isEmpty()) {
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(bottom = bottomPadding)
            .testTag("chats_empty_state"),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            modifier = Modifier
              .padding(horizontal = 32.dp)
              .widthIn(max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Box(
              modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(if (isDark) Color(0xFF1A1B1F) else blushBg),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                Icons.Outlined.Forum,
                contentDescription = null,
                tint = TelefamCrimsonBright,
                modifier = Modifier.size(30.dp),
              )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
              text = stringResource(R.string.home_start_conversation),
              style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
              color = primaryText,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
              onClick = onStartChatClick,
              shape = RoundedCornerShape(24.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = TelefamCrimsonBright,
                contentColor = TelefamPureWhite,
              ),
              contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
              modifier = Modifier
                .height(48.dp)
                .testTag("start_chat_button"),
            ) {
              Icon(Icons.Outlined.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Friends",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
              )
            }
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .testTag("chats_conversation_list"),
          contentPadding = PaddingValues(bottom = bottomPadding + 84.dp),
        ) {
          items(conversations, key = { it.conversationId }) { conv ->
            val selected = chatState.selectedConversationIds.contains(conv.conversationId)
            val isActiveSplit = chatState.activeConversationId == conv.conversationId
            val typingMode = chatState.typingModesByConversation[conv.conversationId].orEmpty()
            val timeStr = remember(conv.lastMessageAtMs, conv.updatedAtMs) {
              val ts = if (conv.lastMessageAtMs > 0L) conv.lastMessageAtMs else conv.updatedAtMs
              if (ts <= 0L) ""
              else SimpleDateFormat("dd.MM.yy", Locale.getDefault()).format(Date(ts))
            }
            val onlineDesc = stringResource(R.string.cd_online)
            val displayName = if (conv.peerDeleted) {
              "Deleted Account"
            } else {
              conv.peerFullName.ifBlank { conv.peerUsername.ifBlank { "Telefam" } }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .background(
                    when {
                      selected -> TelefamCrimsonBright.copy(alpha = if (isDark) 0.18f else 0.10f)
                      isActiveSplit -> if (isDark) Color(0xFF17181C) else Color(0xFFF5F6F8)
                      else -> Color.Transparent
                    },
                  )
                  .combinedClickable(
                    onClick = {
                      if (chatState.isMultiSelectMode) onToggleSelection(conv.conversationId)
                      else onOpenConversation(conv)
                    },
                    onLongClick = {
                      if (!chatState.isMultiSelectMode) onEnterMultiSelect(conv.conversationId)
                      else onToggleSelection(conv.conversationId)
                    },
                  )
                  .padding(horizontal = 16.dp, vertical = 10.dp)
                  .testTag("conv_row_${conv.conversationId}"),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(modifier = Modifier.size(52.dp)) {
                  if (conv.peerDeleted) {
                    TelefamDeletedAccountAvatar(size = 52.dp)
                  } else {
                    Box(
                      modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(chatAvatarColorFor(conv.peerUserId)),
                      contentAlignment = Alignment.Center,
                    ) {
                      if (conv.peerAvatarUrl.isNotBlank()) {
                        AsyncImage(
                          model = conv.peerAvatarUrl,
                          contentDescription = displayName,
                          contentScale = ContentScale.Crop,
                          modifier = Modifier.fillMaxSize(),
                        )
                      } else {
                        Text(
                          text = TelefamContactsRules.initialsFor(conv.peerFullName, conv.peerUsername),
                          color = TelefamPureWhite,
                          fontWeight = FontWeight.Bold,
                          fontSize = 17.sp,
                        )
                      }
                    }
                  }
                  if (selected) {
                    Icon(
                      imageVector = Icons.Filled.CheckCircle,
                      contentDescription = "Selected",
                      tint = TelefamCrimsonBright,
                      modifier = Modifier
                        .size(20.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(TelefamPureWhite),
                    )
                  } else if (!conv.peerDeleted && conv.showOnlineIndicator && conv.isOnline) {
                    Box(
                      modifier = Modifier
                        .size(13.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(ChatOnlineGreen)
                        .border(2.dp, pageBg, CircleShape)
                        .semantics { contentDescription = onlineDesc }
                        .testTag("conv_online_${conv.conversationId}"),
                    )
                  }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Row(
                      modifier = Modifier.weight(1f),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                      Text(
                        text = displayName,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                      )
                      if (!conv.peerDeleted) {
                        val tier = VerificationTier.fromApi(conv.peerVerificationTier)
                        if (tier.isVerified) {
                          TelefamVerificationBadge(tier = tier, size = 15.dp)
                        } else {
                          UserVerificationBadgeById(
                            userId = conv.peerUserId,
                            size = 15.dp,
                          )
                        }
                      }
                    }
                    if (conv.isMuted) {
                      Icon(
                        imageVector = Icons.Filled.NotificationsOff,
                        contentDescription = "Muted",
                        tint = secondaryText,
                        modifier = Modifier
                          .padding(end = 6.dp)
                          .size(14.dp),
                      )
                    }
                    val isTypingForHeader = !conv.peerDeleted && conv.showTypingIndicator && typingMode.isNotBlank()
                    val isOutgoing = conv.lastSenderId == currentUserId && conv.lastMessageId.isNotBlank() && !isTypingForHeader
                    if (isOutgoing) {
                      ChatListDeliveryCheck(
                        status = conv.lastDeliveryStatus,
                        showReadReceipts = conv.showReadReceipts,
                        peerName = displayName,
                        peerAvatarUrl = if (conv.peerDeleted) "" else conv.peerAvatarUrl,
                        mutedTint = secondaryText,
                      )
                      Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                      text = timeStr,
                      fontSize = 12.5.sp,
                      color = if (conv.unreadCount > 0) primaryText else secondaryText,
                    )
                  }

                  Spacer(modifier = Modifier.height(3.dp))

                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    val isTyping = !conv.peerDeleted && conv.showTypingIndicator && typingMode.isNotBlank()
                    if (!isTyping) {
                      ChatMediaTypeIcon(
                        messageType = conv.lastMessageType,
                        tint = secondaryText,
                      )
                    }

                    val preview = resolveChatPreviewText(
                      conv = conv,
                      typingMode = if (conv.peerDeleted) "" else typingMode,
                      photoLabel = stringResource(R.string.chats_preview_photo),
                      videoLabel = stringResource(R.string.chats_preview_video),
                      voiceLabel = stringResource(R.string.chats_preview_voice),
                      gifLabel = stringResource(R.string.chats_preview_gif),
                      stickerLabel = stringResource(R.string.chats_preview_sticker),
                      typingText = stringResource(R.string.chat_status_typing),
                      recordingText = stringResource(R.string.chat_status_recording),
                      fallbackE2ee = "",
                    )

                    Text(
                      text = preview,
                      fontSize = 14.5.sp,
                      fontWeight = if (conv.unreadCount > 0) FontWeight.Medium else FontWeight.Normal,
                      color = when {
                        isTyping -> TelefamCrimsonBright
                        conv.unreadCount > 0 -> primaryText
                        else -> secondaryText
                      },
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    if (conv.unreadCount > 0) {
                      Spacer(modifier = Modifier.width(10.dp))
                      Box(
                        modifier = Modifier
                          .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                          .clip(CircleShape)
                          .background(TelefamCrimsonBright)
                          .padding(horizontal = 6.dp, vertical = 1.dp)
                          .testTag("conv_unread_${conv.conversationId}"),
                        contentAlignment = Alignment.Center,
                      ) {
                        Text(
                          text = if (conv.unreadCount > 99) "99+" else conv.unreadCount.toString(),
                          color = TelefamPureWhite,
                          fontSize = 11.5.sp,
                          fontWeight = FontWeight.Bold,
                        )
                      }
                    }
                  }
                }
              }
              HorizontalDivider(
                thickness = 0.6.dp,
                color = dividerColor,
                modifier = Modifier.padding(start = 82.dp),
              )
            }
          }
        }
      }
    }

    // Compact New Chat FAB above bottom navigation bar when conversations exist
    val undo = chatState.undoBatchState
    if (conversations.isNotEmpty() && !chatState.isMultiSelectMode && undo == null) {
      Box(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(end = 16.dp, bottom = bottomPadding + 14.dp)
          .size(52.dp)
          .shadow(elevation = 6.dp, shape = CircleShape)
          .clip(CircleShape)
          .background(TelefamCrimsonBright)
          .clickable(onClick = onStartChatClick)
          .testTag("new_chat_fab"),
        contentAlignment = Alignment.Center,
      ) {
        LucideNewChatIcon(tint = TelefamPureWhite, size = 23.dp)
      }
    }

    // Undo Snackbar after batch action
    if (undo != null) {
      Surface(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(horizontal = 16.dp, vertical = bottomPadding + 12.dp)
          .fillMaxWidth()
          .testTag("chat_undo_snackbar"),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF1F242D),
        shadowElevation = 8.dp,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = undo.label,
            color = TelefamPureWhite,
            fontSize = 13.5.sp,
            modifier = Modifier.weight(1f),
          )
          TextButton(onClick = onUndoBatch, modifier = Modifier.testTag("chat_undo_button")) {
            Text(stringResource(R.string.chat_action_undo), color = TelefamCrimsonBright, fontWeight = FontWeight.Bold)
          }
          IconButton(onClick = onDismissUndo) {
            Icon(Icons.Filled.Close, contentDescription = null, tint = Color(0xFF9EA5B2), modifier = Modifier.size(16.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun ChatListDeliveryCheck(
  status: String,
  showReadReceipts: Boolean,
  peerName: String,
  peerAvatarUrl: String,
  mutedTint: Color,
) {
  when (status.lowercase(Locale.ROOT)) {
    "sending" -> {
      OutgoingStatusIndicator(
        status = "sending",
        peerName = peerName,
        peerAvatarUrl = peerAvatarUrl,
        baseTint = mutedTint,
        seenBorderColor = mutedTint,
      )
    }
    "seen", "read" -> {
      Box(modifier = Modifier.testTag(if (showReadReceipts) "status_seen_blue_checks" else "status_delivered_checks")) {
        LucideDoubleCheckIcon(
          tint = if (showReadReceipts) ChatReadBlue else mutedTint,
          size = 16.dp,
        )
      }
    }
    "delivered" -> {
      Box(modifier = Modifier.testTag("status_delivered_checks")) {
        LucideDoubleCheckIcon(tint = mutedTint, size = 16.dp)
      }
    }
    else -> {
      Box(modifier = Modifier.testTag("status_sent_check")) {
        LucideSingleCheckIcon(tint = mutedTint, size = 15.dp)
      }
    }
  }
}

@Composable
private fun ChatMediaTypeIcon(
  messageType: String,
  tint: Color,
) {
  when (messageType.lowercase(Locale.ROOT)) {
    "photo", "image" -> {
      LucidePhotoPreviewIcon(tint = tint, size = 15.dp)
      Spacer(modifier = Modifier.width(6.dp))
    }
    "voice", "voice_once", "audio" -> {
      LucideMicPreviewIcon(tint = tint, size = 15.dp)
      Spacer(modifier = Modifier.width(6.dp))
    }
    "video", "clip" -> {
      LucideVideoPreviewIcon(tint = tint, size = 15.dp)
      Spacer(modifier = Modifier.width(6.dp))
    }
    else -> Unit
  }
}

private fun resolveChatPreviewText(
  conv: ChatConversationEntity,
  typingMode: String,
  photoLabel: String,
  videoLabel: String,
  voiceLabel: String,
  gifLabel: String,
  stickerLabel: String,
  typingText: String,
  recordingText: String,
  fallbackE2ee: String,
): String {
  if (conv.showTypingIndicator) {
    if (typingMode == "recording_voice") return recordingText
    if (typingMode == "typing") return typingText
  }
  val raw = conv.lastMessagePreviewPlain.trim()
  val normalizedType = conv.lastMessageType.lowercase(Locale.ROOT)
  val isGenericPlaceholder = raw.isBlank() ||
    raw.equals(normalizedType, ignoreCase = true) ||
    raw.equals("[$normalizedType]", ignoreCase = true) ||
    raw.equals("[photo]", ignoreCase = true) ||
    raw.equals("[image]", ignoreCase = true) ||
    raw.equals("[video]", ignoreCase = true) ||
    raw.equals("[voice]", ignoreCase = true)
  return if (isGenericPlaceholder) {
    when (normalizedType) {
      "photo", "image" -> photoLabel
      "video", "clip" -> videoLabel
      "voice", "voice_once", "audio" -> voiceLabel
      "gif" -> gifLabel
      "sticker" -> stickerLabel
      else -> raw.ifBlank { fallbackE2ee }
    }
  } else {
    raw
  }
}

@Composable
fun HomeGlobalSearchOverlay(
  chatState: TelefamChatUiState,
  onQueryChanged: (String) -> Unit,
  onTabSelected: (String) -> Unit = {},
  onClearRecent: () -> Unit = {},
  onOpenConversation: (ChatConversationEntity) -> Unit,
  onOpenPersonChat: (ChatSearchPersonDto) -> Unit,
  onClose: () -> Unit,
) {
  TelefamChatSearchScreen(
    chatState = chatState,
    onQueryChanged = onQueryChanged,
    onTabSelected = onTabSelected,
    onClearRecent = onClearRecent,
    onOpenConversation = onOpenConversation,
    onOpenPersonChat = onOpenPersonChat,
    onClose = onClose,
  )
}

