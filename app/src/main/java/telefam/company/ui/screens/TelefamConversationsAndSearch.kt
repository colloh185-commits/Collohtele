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
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import telefam.company.data.local.ChatConversationEntity
import telefam.company.data.network.ChatSearchPersonDto
import telefam.company.ui.components.LucideChatBubbleDotsIcon
import telefam.company.ui.components.LucideDoubleCheckIcon
import telefam.company.ui.components.LucideMegaphoneIcon
import telefam.company.ui.components.LucideMicPreviewIcon
import telefam.company.ui.components.LucideNewChatIcon
import telefam.company.ui.components.LucidePhotoPreviewIcon
import telefam.company.ui.components.LucideSearchIcon
import telefam.company.ui.components.LucideSettingsGearIcon
import telefam.company.ui.components.LucideSingleCheckIcon
import telefam.company.ui.components.LucideUsersGroupIcon
import telefam.company.ui.components.LucideVideoPreviewIcon
import telefam.company.ui.components.TelefamBrandWordmark
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.theme.TelefamCrimsonBright
import telefam.company.ui.theme.TelefamPureWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ChatsFilterTab { ALL, GROUPS, CHANNELS }

private val ChatReadBlue = Color(0xFF2DA9FF)
private val ChatOnlineGreen = Color(0xFF1AD63E)

@Composable
fun ChatsBrandTopHeader(
  onSearchClick: () -> Unit,
  onSettingsClick: () -> Unit,
) {
  val isDark = LocalTelefamDarkTheme.current
  val headerBg = if (isDark) Color.Black else TelefamPureWhite
  val iconCircleBg = if (isDark) Color(0xFF1C1D22) else Color(0xFFF2F3F5)
  val iconTint = if (isDark) TelefamPureWhite else Color(0xFF111318)

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .background(headerBg)
      .statusBarsPadding()
      .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    TelefamBrandWordmark(
      emblemSize = 38.dp,
      fontSizeSp = 23f,
    )

    Spacer(modifier = Modifier.weight(1f))

    IconButton(
      onClick = onSearchClick,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .testTag("home_search_bar"),
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(iconCircleBg),
        contentAlignment = Alignment.Center,
      ) {
        LucideSearchIcon(tint = iconTint, size = 20.dp)
      }
    }

    IconButton(
      onClick = onSettingsClick,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .testTag("chats_settings_button"),
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(iconCircleBg),
        contentAlignment = Alignment.Center,
      ) {
        LucideSettingsGearIcon(tint = iconTint, size = 20.dp)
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
  val pageBg = if (isDark) Color.Black else TelefamPureWhite
  val primaryText = if (isDark) TelefamPureWhite else Color(0xFF111318)
  val secondaryText = if (isDark) Color(0xFFB5B9C2) else Color(0xFF667085)
  val dividerColor = if (isDark) Color(0xFF1F2127) else Color(0xFFECEEF2)
  val inactivePillBg = if (isDark) Color(0xFF1C1D22) else Color(0xFFF2F3F5)
  val activeBubble = TelefamChatPrivacyCatalog.bubbleColorById(chatPrivacy.bubbleColorId)
  val accentColor = Color(if (isDark) activeBubble.darkEndHex else activeBubble.lightEndHex)
  val conversations = chatState.conversations
  var selectedFilter by remember { mutableStateOf(ChatsFilterTab.ALL) }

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
      } else {
        Text(
          text = stringResource(R.string.chats_title),
          color = primaryText,
          fontSize = 31.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-0.5).sp,
          modifier = Modifier
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp, bottom = 12.dp)
            .testTag("chats_screen_title"),
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ChatsFilterPill(
            label = stringResource(R.string.chats_filter_all),
            selected = selectedFilter == ChatsFilterTab.ALL,
            inactiveBg = inactivePillBg,
            inactiveFg = primaryText,
            onClick = { selectedFilter = ChatsFilterTab.ALL },
            modifier = Modifier
              .weight(1f)
              .testTag("chats_filter_all"),
            icon = { fg ->
              LucideChatBubbleDotsIcon(
                tint = fg,
                dotTint = if (selectedFilter == ChatsFilterTab.ALL) TelefamCrimsonBright else inactivePillBg,
                filled = true,
                size = 18.dp,
              )
            },
          )
          ChatsFilterPill(
            label = stringResource(R.string.chats_filter_groups),
            selected = selectedFilter == ChatsFilterTab.GROUPS,
            inactiveBg = inactivePillBg,
            inactiveFg = primaryText,
            onClick = { selectedFilter = ChatsFilterTab.GROUPS },
            modifier = Modifier
              .weight(1f)
              .testTag("chats_filter_groups"),
            icon = { fg ->
              LucideUsersGroupIcon(tint = fg, size = 19.dp)
            },
          )
          ChatsFilterPill(
            label = stringResource(R.string.chats_filter_channels),
            selected = selectedFilter == ChatsFilterTab.CHANNELS,
            inactiveBg = inactivePillBg,
            inactiveFg = primaryText,
            onClick = { selectedFilter = ChatsFilterTab.CHANNELS },
            modifier = Modifier
              .weight(1.08f)
              .testTag("chats_filter_channels"),
            icon = { fg ->
              LucideMegaphoneIcon(tint = fg, size = 18.dp)
            },
          )
        }
        HorizontalDivider(thickness = 0.7.dp, color = dividerColor)
      }

      when (selectedFilter) {
        ChatsFilterTab.GROUPS, ChatsFilterTab.CHANNELS -> {
          val isGroups = selectedFilter == ChatsFilterTab.GROUPS
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .padding(bottom = bottomPadding)
              .testTag(if (isGroups) "chats_groups_coming_soon" else "chats_channels_coming_soon"),
            contentAlignment = Alignment.Center,
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Box(
                modifier = Modifier
                  .size(64.dp)
                  .clip(CircleShape)
                  .background(if (isDark) Color(0xFF1C1D22) else blushBg),
                contentAlignment = Alignment.Center,
              ) {
                if (isGroups) {
                  LucideUsersGroupIcon(tint = TelefamCrimsonBright, size = 30.dp)
                } else {
                  LucideMegaphoneIcon(tint = TelefamCrimsonBright, size = 28.dp)
                }
              }
              Spacer(modifier = Modifier.height(14.dp))
              Text(
                text = stringResource(R.string.coming_soon_title),
                color = primaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }

        ChatsFilterTab.ALL -> {
          if (conversations.isEmpty()) {
            Box(
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = bottomPadding),
              contentAlignment = Alignment.Center,
            ) {
              Surface(
                modifier = Modifier
                  .padding(horizontal = 24.dp)
                  .widthIn(max = 380.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Box(
                    modifier = Modifier
                      .size(62.dp)
                      .clip(CircleShape)
                      .background(if (isDark) Color(0xFF1C1D22) else blushBg),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      Icons.Outlined.Forum,
                      contentDescription = null,
                      tint = TelefamCrimsonBright,
                      modifier = Modifier.size(28.dp),
                    )
                  }
                  Spacer(modifier = Modifier.height(16.dp))
                  Text(
                    text = stringResource(R.string.home_start_conversation),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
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
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                    modifier = Modifier
                      .height(48.dp)
                      .testTag("start_chat_button"),
                  ) {
                    Icon(Icons.Outlined.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      stringResource(R.string.home_start_chat),
                      style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                    )
                  }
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
                val timeStr = remember(conv.lastMessageAtMs) {
                  if (conv.lastMessageAtMs <= 0L) ""
                  else SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(conv.lastMessageAtMs))
                }
                val onlineDesc = stringResource(R.string.cd_online)

                Column(modifier = Modifier.fillMaxWidth()) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .background(
                        when {
                          selected -> TelefamCrimsonBright.copy(alpha = if (isDark) 0.18f else 0.10f)
                          isActiveSplit -> if (isDark) Color(0xFF141519) else Color(0xFFF5F6F8)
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
                      .padding(horizontal = 16.dp, vertical = 12.dp)
                      .testTag("conv_row_${conv.conversationId}"),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Box(modifier = Modifier.size(54.dp)) {
                      Box(
                        modifier = Modifier
                          .fillMaxSize()
                          .clip(CircleShape)
                          .background(if (conv.peerAvatarUrl.isBlank()) TelefamCrimsonBright else accentColor),
                        contentAlignment = Alignment.Center,
                      ) {
                        if (conv.peerAvatarUrl.isNotBlank()) {
                          AsyncImage(
                            model = conv.peerAvatarUrl,
                            contentDescription = conv.peerFullName,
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
                      } else if (conv.showOnlineIndicator && conv.isOnline) {
                        Box(
                          modifier = Modifier
                            .size(14.dp)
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
                            text = conv.peerFullName.ifBlank { conv.peerUsername.ifBlank { "Telefam" } },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                          )
                          telefam.company.ui.components.UserVerificationBadgeById(
                            userId = conv.peerUserId,
                            size = 15.dp,
                          )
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
                        Text(
                          text = timeStr,
                          fontSize = 12.5.sp,
                          color = if (conv.unreadCount > 0) primaryText else secondaryText,
                        )
                      }

                      Spacer(modifier = Modifier.height(4.dp))

                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        val isTyping = conv.showTypingIndicator && typingMode.isNotBlank()
                        val isOutgoing = conv.lastSenderId == currentUserId && conv.lastMessageId.isNotBlank() && !isTyping
                        if (isOutgoing) {
                          ChatListDeliveryCheck(
                            status = conv.lastDeliveryStatus,
                            showReadReceipts = conv.showReadReceipts,
                            peerName = conv.peerFullName,
                            peerAvatarUrl = conv.peerAvatarUrl,
                            mutedTint = secondaryText,
                          )
                          Spacer(modifier = Modifier.width(6.dp))
                        }

                        if (!isTyping) {
                          ChatMediaTypeIcon(
                            messageType = conv.lastMessageType,
                            tint = secondaryText,
                          )
                        }

                        val preview = resolveChatPreviewText(
                          conv = conv,
                          typingMode = typingMode,
                          photoLabel = stringResource(R.string.chats_preview_photo),
                          videoLabel = stringResource(R.string.chats_preview_video),
                          voiceLabel = stringResource(R.string.chats_preview_voice),
                          gifLabel = stringResource(R.string.chats_preview_gif),
                          stickerLabel = stringResource(R.string.chats_preview_sticker),
                          typingText = stringResource(R.string.chat_status_typing),
                          recordingText = stringResource(R.string.chat_status_recording),
                          fallbackE2ee = stringResource(R.string.chat_e2ee_badge),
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
                              .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                              .clip(CircleShape)
                              .background(TelefamCrimsonBright)
                              .padding(horizontal = 7.dp, vertical = 2.dp)
                              .testTag("conv_unread_${conv.conversationId}"),
                            contentAlignment = Alignment.Center,
                          ) {
                            Text(
                              text = if (conv.unreadCount > 99) "99+" else conv.unreadCount.toString(),
                              color = TelefamPureWhite,
                              fontSize = 12.sp,
                              fontWeight = FontWeight.Bold,
                            )
                          }
                        }
                      }
                    }
                  }
                  HorizontalDivider(thickness = 0.6.dp, color = dividerColor)
                }
              }
            }
          }
        }
      }
    }

    // Compact New Chat FAB above bottom navigation bar when conversations exist
    val undo = chatState.undoBatchState
    if (selectedFilter == ChatsFilterTab.ALL && conversations.isNotEmpty() && !chatState.isMultiSelectMode && undo == null) {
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
private fun ChatsFilterPill(
  label: String,
  selected: Boolean,
  inactiveBg: Color,
  inactiveFg: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: @Composable (Color) -> Unit,
) {
  val bg by animateColorAsState(
    targetValue = if (selected) TelefamCrimsonBright else inactiveBg,
    animationSpec = tween(durationMillis = 180),
    label = "chats_pill_bg",
  )
  val fg by animateColorAsState(
    targetValue = if (selected) TelefamPureWhite else inactiveFg,
    animationSpec = tween(durationMillis = 180),
    label = "chats_pill_fg",
  )

  Box(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .height(42.dp)
      .clip(RoundedCornerShape(22.dp))
      .background(bg)
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      icon(fg)
      Text(
        text = label,
        color = fg,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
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
  onOpenConversation: (ChatConversationEntity) -> Unit,
  onOpenPersonChat: (ChatSearchPersonDto) -> Unit,
  onClose: () -> Unit,
) {
  BackHandler(enabled = true) { onClose() }
  val isDark = LocalTelefamDarkTheme.current
  val bg = if (isDark) Color(0xFF0E1015) else Color(0xFFF6F7FA)
  val cardBg = if (isDark) Color(0xFF171A21) else TelefamPureWhite
  val textPrimary = MaterialTheme.colorScheme.onBackground
  val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(bg)
      .statusBarsPadding()
      .navigationBarsPadding()
      .testTag("home_global_search_overlay"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .background(TelefamCrimson)
        .padding(horizontal = 10.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onClose, modifier = Modifier.testTag("home_search_close")) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = TelefamPureWhite)
      }
      Row(
        modifier = Modifier
          .weight(1f)
          .height(42.dp)
          .clip(RoundedCornerShape(21.dp))
          .background(cardBg)
          .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = textSecondary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
          if (chatState.homeSearchQuery.isEmpty()) {
            Text(stringResource(R.string.chat_search_hint), fontSize = 14.sp, color = textSecondary, maxLines = 1)
          }
          BasicTextField(
            value = chatState.homeSearchQuery,
            onValueChange = onQueryChanged,
            singleLine = true,
            textStyle = TextStyle(fontSize = 14.5.sp, color = textPrimary),
            cursorBrush = SolidColor(TelefamCrimson),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("home_search_input"),
          )
        }
        if (chatState.homeSearchQuery.isNotEmpty()) {
          IconButton(onClick = { onQueryChanged("") }, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_clear_search), tint = textSecondary, modifier = Modifier.size(16.dp))
          }
        }
      }
    }

    if (chatState.isSearchingHomeChats) {
      Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = TelefamCrimson, modifier = Modifier.size(26.dp))
      }
    }

    val results = chatState.homeSearchResults
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (results.conversations.isNotEmpty()) {
        item {
          Text("Conversations", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = textSecondary)
        }
        items(results.conversations, key = { "sc_${it.conversationId}" }) { conv ->
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = cardBg,
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onOpenConversation(conv) },
          ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(TelefamCrimson),
                contentAlignment = Alignment.Center,
              ) {
                if (conv.peerAvatarUrl.isNotBlank()) {
                  AsyncImage(model = conv.peerAvatarUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                  Text(TelefamContactsRules.initialsFor(conv.peerFullName, conv.peerUsername), color = TelefamPureWhite, fontWeight = FontWeight.Bold)
                }
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(conv.peerFullName.ifBlank { conv.peerUsername }, fontWeight = FontWeight.SemiBold, color = textPrimary)
                Text(conv.lastMessagePreviewPlain, fontSize = 12.5.sp, color = textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
              }
            }
          }
        }
      }

      if (results.matchingMessages.isNotEmpty()) {
        item {
          Spacer(modifier = Modifier.height(6.dp))
          Text("Messages", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = textSecondary)
        }
        items(results.matchingMessages, key = { "sm_${it.messageId}" }) { msg ->
          val conv = chatState.conversations.firstOrNull { it.conversationId == msg.conversationId }
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = cardBg,
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                if (conv != null) onOpenConversation(conv)
              },
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Text(conv?.peerFullName ?: "Conversation", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TelefamCrimson)
              Text(msg.plainText, fontSize = 13.5.sp, color = textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }

      if (results.people.isNotEmpty()) {
        item {
          Spacer(modifier = Modifier.height(6.dp))
          Text("People", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = textSecondary)
        }
        items(results.people, key = { "sp_${it.userId}" }) { person ->
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = cardBg,
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onOpenPersonChat(person) }
              .testTag("search_person_${person.userId}"),
          ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF0EA5E9)),
                contentAlignment = Alignment.Center,
              ) {
                if (person.avatarUrl.isNotBlank()) {
                  AsyncImage(model = person.avatarUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                  Text(TelefamContactsRules.initialsFor(person.fullName, person.username), color = TelefamPureWhite, fontWeight = FontWeight.Bold)
                }
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(person.fullName.ifBlank { person.username }, fontWeight = FontWeight.SemiBold, color = textPrimary)
                Text("@${person.username}", fontSize = 12.5.sp, color = textSecondary)
              }
              Text("Chat", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = TelefamCrimson)
            }
          }
        }
      }
    }
  }
}
