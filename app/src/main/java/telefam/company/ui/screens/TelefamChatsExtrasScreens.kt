package telefam.company.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import telefam.company.chat.TelefamChatUiState
import telefam.company.core.TelefamContactsRules
import telefam.company.core.VerificationTier
import telefam.company.data.local.ChatConversationEntity
import telefam.company.data.network.ChatSearchPersonDto
import telefam.company.ui.components.TelefamVerificationBadge
import telefam.company.ui.components.UserVerificationBadgeById
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimsonBright
import telefam.company.ui.theme.TelefamPureWhite

private val DeletedGhostOrange = Color(0xFFFF9636)
private val SearchOpenBlue = Color(0xFF4C7BFF)

private val ChatAvatarPalette = listOf(
  Color(0xFFEC9B3B),
  Color(0xFFE65C9C),
  Color(0xFF53A8E2),
  Color(0xFF66B348),
  Color(0xFF9C6ADE),
  Color(0xFFEF6C57),
)

internal fun chatAvatarColorFor(seed: String): Color {
  val idx = (seed.hashCode().let { if (it < 0) -it else it }) % ChatAvatarPalette.size
  return ChatAvatarPalette[idx]
}

@Composable
fun TelefamDeletedAccountAvatar(
  size: Dp = 52.dp,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .size(size)
      .clip(CircleShape)
      .background(DeletedGhostOrange)
      .testTag("deleted_account_avatar"),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(size * 0.56f)) {
      val w = this.size.width
      val h = this.size.height
      val ghost = Path().apply {
        moveTo(w * 0.18f, h * 0.88f)
        lineTo(w * 0.18f, h * 0.44f)
        cubicTo(w * 0.18f, h * 0.12f, w * 0.82f, h * 0.12f, w * 0.82f, h * 0.44f)
        lineTo(w * 0.82f, h * 0.88f)
        lineTo(w * 0.68f, h * 0.78f)
        lineTo(w * 0.56f, h * 0.88f)
        lineTo(w * 0.44f, h * 0.78f)
        lineTo(w * 0.32f, h * 0.88f)
        close()
      }
      drawPath(ghost, color = Color.White)
      drawCircle(color = DeletedGhostOrange, radius = w * 0.068f, center = androidx.compose.ui.geometry.Offset(w * 0.39f, h * 0.45f))
      drawCircle(color = DeletedGhostOrange, radius = w * 0.068f, center = androidx.compose.ui.geometry.Offset(w * 0.61f, h * 0.45f))
    }
  }
}

@Composable
fun TelefamArchivedChatsScreen(
  archivedConversations: List<ChatConversationEntity>,
  onBack: () -> Unit,
  onOpenConversation: (ChatConversationEntity) -> Unit,
  onUnarchive: (String) -> Unit,
) {
  BackHandler(enabled = true) { onBack() }
  val isDark = LocalTelefamDarkTheme.current
  val pageBg = if (isDark) Color(0xFF0E0E10) else TelefamPureWhite
  val primaryText = if (isDark) TelefamPureWhite else Color(0xFF111318)
  val secondaryText = if (isDark) Color(0xFF8E9299) else Color(0xFF667085)
  val dividerColor = if (isDark) Color(0xFF1F2127) else Color(0xFFECEEF2)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(pageBg)
      .statusBarsPadding()
      .navigationBarsPadding()
      .testTag("archived_chats_screen"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("archived_chats_back"),
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = primaryText)
      }
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "Archived Chats",
        color = primaryText,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
      )
    }
    HorizontalDivider(thickness = 0.6.dp, color = dividerColor)

    if (archivedConversations.isEmpty()) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(
            Icons.Outlined.Archive,
            contentDescription = null,
            tint = secondaryText,
            modifier = Modifier.size(44.dp),
          )
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = "No archived chats",
            color = secondaryText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    } else {
      LazyColumn(modifier = Modifier.weight(1f)) {
        items(archivedConversations, key = { it.conversationId }) { conv ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onOpenConversation(conv) }
              .padding(horizontal = 16.dp, vertical = 11.dp)
              .testTag("archived_row_${conv.conversationId}"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (conv.peerDeleted) {
              TelefamDeletedAccountAvatar(size = 50.dp)
            } else {
              Box(
                modifier = Modifier
                  .size(50.dp)
                  .clip(CircleShape)
                  .background(chatAvatarColorFor(conv.peerUserId)),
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
                    fontSize = 16.sp,
                  )
                }
              }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (conv.peerDeleted) "Deleted Account" else conv.peerFullName.ifBlank { conv.peerUsername },
                color = primaryText,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (conv.lastMessagePreviewPlain.isNotBlank()) {
                Text(
                  text = conv.lastMessagePreviewPlain,
                  color = secondaryText,
                  fontSize = 14.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            IconButton(
              onClick = { onUnarchive(conv.conversationId) },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("unarchive_${conv.conversationId}"),
            ) {
              Icon(Icons.Outlined.Unarchive, contentDescription = "Unarchive", tint = primaryText)
            }
          }
          HorizontalDivider(
            thickness = 0.6.dp,
            color = dividerColor,
            modifier = Modifier.padding(start = 78.dp),
          )
        }
      }
    }
  }
}

@Composable
fun TelefamMessageRequestsScreen(
  requests: List<ChatConversationEntity>,
  busyIds: Set<String>,
  onBack: () -> Unit,
  onOpenConversation: (ChatConversationEntity) -> Unit,
  onAccept: (String) -> Unit,
  onDecline: (String) -> Unit,
  onBlock: (String) -> Unit,
) {
  BackHandler(enabled = true) { onBack() }
  val isDark = LocalTelefamDarkTheme.current
  val pageBg = if (isDark) Color(0xFF0E0E10) else TelefamPureWhite
  val cardBg = if (isDark) Color(0xFF18191D) else Color(0xFFF5F6F8)
  val primaryText = if (isDark) TelefamPureWhite else Color(0xFF111318)
  val secondaryText = if (isDark) Color(0xFF8E9299) else Color(0xFF667085)
  val dividerColor = if (isDark) Color(0xFF1F2127) else Color(0xFFECEEF2)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(pageBg)
      .statusBarsPadding()
      .navigationBarsPadding()
      .testTag("message_requests_screen"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("message_requests_back"),
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = primaryText)
      }
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "Message Requests",
        color = primaryText,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
      )
    }
    HorizontalDivider(thickness = 0.6.dp, color = dividerColor)

    if (requests.isEmpty()) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(
            Icons.Outlined.MarkEmailUnread,
            contentDescription = null,
            tint = secondaryText,
            modifier = Modifier.size(44.dp),
          )
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = "No message requests",
            color = secondaryText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        items(requests, key = { it.conversationId }) { req ->
          val busy = busyIds.contains(req.conversationId)
          Surface(
            color = cardBg,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("request_card_${req.conversationId}"),
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { onOpenConversation(req) },
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (req.peerDeleted) {
                  TelefamDeletedAccountAvatar(size = 48.dp)
                } else {
                  Box(
                    modifier = Modifier
                      .size(48.dp)
                      .clip(CircleShape)
                      .background(chatAvatarColorFor(req.peerUserId)),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (req.peerAvatarUrl.isNotBlank()) {
                      AsyncImage(
                        model = req.peerAvatarUrl,
                        contentDescription = req.peerFullName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                      )
                    } else {
                      Text(
                        text = TelefamContactsRules.initialsFor(req.peerFullName, req.peerUsername),
                        color = TelefamPureWhite,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                      )
                    }
                  }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Text(
                      text = if (req.peerDeleted) "Deleted Account" else req.peerFullName.ifBlank { req.peerUsername },
                      color = primaryText,
                      fontSize = 16.sp,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (!req.peerDeleted) {
                      val tier = VerificationTier.fromApi(req.peerVerificationTier)
                      if (tier.isVerified) {
                        TelefamVerificationBadge(tier = tier, size = 15.dp)
                      }
                    }
                  }
                  if (req.lastMessagePreviewPlain.isNotBlank()) {
                    Text(
                      text = req.lastMessagePreviewPlain,
                      color = secondaryText,
                      fontSize = 13.5.sp,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
              Spacer(modifier = Modifier.height(12.dp))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Button(
                  onClick = { onAccept(req.conversationId) },
                  enabled = !busy,
                  shape = RoundedCornerShape(22.dp),
                  colors = ButtonDefaults.buttonColors(
                    containerColor = SearchOpenBlue,
                    contentColor = TelefamPureWhite,
                  ),
                  contentPadding = PaddingValues(horizontal = 10.dp),
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("request_accept_${req.conversationId}"),
                ) {
                  if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = TelefamPureWhite, strokeWidth = 2.dp)
                  } else {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Accept", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                  }
                }
                OutlinedButton(
                  onClick = { onDecline(req.conversationId) },
                  enabled = !busy,
                  shape = RoundedCornerShape(22.dp),
                  contentPadding = PaddingValues(horizontal = 10.dp),
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("request_decline_${req.conversationId}"),
                ) {
                  Icon(Icons.Outlined.Close, contentDescription = null, tint = primaryText, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Decline", color = primaryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                OutlinedButton(
                  onClick = { onBlock(req.conversationId) },
                  enabled = !busy,
                  shape = RoundedCornerShape(22.dp),
                  contentPadding = PaddingValues(horizontal = 10.dp),
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("request_block_${req.conversationId}"),
                ) {
                  Icon(Icons.Outlined.Block, contentDescription = null, tint = TelefamCrimsonBright, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Block", color = TelefamCrimsonBright, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
              }
            }
          }
        }
      }
    }
  }
}

private val ChatSearchTabs = listOf(
  "chats" to "Chats",
  "groups" to "Groups",
  "channels" to "Channels",
  "messages" to "Messages",
  "users" to "Users",
)

@Composable
fun TelefamChatSearchScreen(
  chatState: TelefamChatUiState,
  onQueryChanged: (String) -> Unit,
  onTabSelected: (String) -> Unit,
  onClearRecent: () -> Unit,
  onOpenConversation: (ChatConversationEntity) -> Unit,
  onOpenPersonChat: (ChatSearchPersonDto) -> Unit,
  onClose: () -> Unit,
) {
  BackHandler(enabled = true) { onClose() }
  val isDark = LocalTelefamDarkTheme.current
  val pageBg = if (isDark) Color(0xFF0E0E10) else TelefamPureWhite
  val pillBg = if (isDark) Color(0xFF232428) else Color(0xFFF1F2F6)
  val sectionBarBg = if (isDark) Color(0xFF17181B) else Color(0xFFF4F5F8)
  val tabSelectedBg = if (isDark) Color(0xFF2B2D33) else Color(0xFFE6E8EF)
  val primaryText = if (isDark) TelefamPureWhite else Color(0xFF111318)
  val secondaryText = if (isDark) Color(0xFF8E9299) else Color(0xFF667085)
  val dividerColor = if (isDark) Color(0xFF1F2127) else Color(0xFFECEEF2)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(pageBg)
      .statusBarsPadding()
      .navigationBarsPadding()
      .testTag("home_global_search_overlay"),
  ) {
    // Top pill search bar matching Image 2
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .clip(RoundedCornerShape(24.dp))
          .background(pillBg)
          .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          Icons.Filled.Search,
          contentDescription = null,
          tint = secondaryText,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
          if (chatState.homeSearchQuery.isEmpty()) {
            Text(
              text = "Search Chats",
              color = secondaryText,
              fontSize = 15.sp,
              maxLines = 1,
            )
          }
          BasicTextField(
            value = chatState.homeSearchQuery,
            onValueChange = onQueryChanged,
            singleLine = true,
            textStyle = TextStyle(fontSize = 15.sp, color = primaryText),
            cursorBrush = SolidColor(SearchOpenBlue),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("home_search_input"),
          )
        }
        IconButton(
          onClick = {
            if (chatState.homeSearchQuery.isNotEmpty()) onQueryChanged("") else onClose()
          },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("home_search_close"),
        ) {
          Icon(
            Icons.Filled.Close,
            contentDescription = if (chatState.homeSearchQuery.isNotEmpty()) "Clear" else "Close",
            tint = secondaryText,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }

    // Filter Tabs strip: Chats | Groups | Channels | Messages | Users
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 12.dp, vertical = 4.dp)
        .testTag("search_tabs_row"),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ChatSearchTabs.forEach { (key, label) ->
        val selected = chatState.homeSearchActiveTab == key
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) tabSelectedBg else Color.Transparent)
            .clickable { onTabSelected(key) }
            .padding(horizontal = 14.dp)
            .testTag("search_tab_$key"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            color = if (selected) SearchOpenBlue else secondaryText,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
          )
        }
      }
    }

    // Horizontal quick-access avatar shortcuts row (recent texted users)
    val shortcuts = chatState.conversations.filterNot { it.peerDeleted }.take(12)
    if (shortcuts.isNotEmpty() && chatState.homeSearchQuery.isBlank()) {
      LazyRow(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 10.dp)
          .testTag("search_shortcuts_row"),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        items(shortcuts, key = { "sc_av_${it.conversationId}" }) { conv ->
          Column(
            modifier = Modifier
              .width(60.dp)
              .clickable { onOpenConversation(conv) },
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Box(
              modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(chatAvatarColorFor(conv.peerUserId)),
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
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = conv.peerFullName.substringBefore(" ").ifBlank { conv.peerUsername },
              color = primaryText,
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    }

    if (chatState.isSearchingHomeChats) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator(color = SearchOpenBlue, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
      }
    }

    val results = chatState.homeSearchResults
    val showRecentHeader = chatState.homeSearchQuery.isBlank() && chatState.recentSearches.isNotEmpty()
    LazyColumn(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
    ) {
      if (showRecentHeader) {
        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(sectionBarBg)
              .padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Recent",
              color = secondaryText,
              fontSize = 13.5.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.weight(1f),
            )
            TextButton(
              onClick = onClearRecent,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("search_clear_recent"),
            ) {
              Text(
                text = "Clear All",
                color = secondaryText,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
              )
            }
          }
        }
      }

      when (chatState.homeSearchActiveTab) {
        "chats" -> {
          val list = if (chatState.homeSearchQuery.isBlank()) chatState.recentSearches else results.conversations
          if (list.isEmpty()) {
            item { SearchEmptyLabel("No chats found", secondaryText) }
          } else {
            items(list, key = { "tab_c_${it.conversationId}" }) { conv ->
              SearchConversationRow(
                conv = conv,
                primaryText = primaryText,
                secondaryText = secondaryText,
                dividerColor = dividerColor,
                onClick = { onOpenConversation(conv) },
              )
            }
          }
        }
        "groups" -> {
          if (results.groups.isEmpty()) {
            item { SearchEmptyLabel("No groups found", secondaryText) }
          } else {
            items(results.groups, key = { "tab_g_${it.conversationId}" }) { conv ->
              SearchConversationRow(
                conv = conv,
                primaryText = primaryText,
                secondaryText = secondaryText,
                dividerColor = dividerColor,
                onClick = { onOpenConversation(conv) },
              )
            }
          }
        }
        "channels" -> {
          if (results.channels.isEmpty()) {
            item { SearchEmptyLabel("No channels found", secondaryText) }
          } else {
            items(results.channels, key = { "tab_ch_${it.conversationId}" }) { conv ->
              SearchConversationRow(
                conv = conv,
                primaryText = primaryText,
                secondaryText = secondaryText,
                dividerColor = dividerColor,
                onClick = { onOpenConversation(conv) },
              )
            }
          }
        }
        "messages" -> {
          if (results.matchingMessages.isEmpty()) {
            item { SearchEmptyLabel("No messages found", secondaryText) }
          } else {
            items(results.matchingMessages, key = { "tab_m_${it.messageId}" }) { msg ->
              val conv = chatState.conversations.firstOrNull { it.conversationId == msg.conversationId }
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { if (conv != null) onOpenConversation(conv) }
                  .padding(horizontal = 16.dp, vertical = 12.dp),
              ) {
                Text(
                  text = if (conv?.peerDeleted == true) "Deleted Account" else (conv?.peerFullName ?: "Conversation"),
                  color = primaryText,
                  fontSize = 15.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                  text = msg.plainText,
                  color = secondaryText,
                  fontSize = 14.sp,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              HorizontalDivider(thickness = 0.6.dp, color = dividerColor, modifier = Modifier.padding(start = 16.dp))
            }
          }
        }
        "users" -> {
          if (results.people.isEmpty()) {
            item { SearchEmptyLabel("No users found", secondaryText) }
          } else {
            items(results.people, key = { "tab_u_${it.userId}" }) { person ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { onOpenPersonChat(person) }
                  .padding(horizontal = 16.dp, vertical = 10.dp)
                  .testTag("search_person_${person.userId}"),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(chatAvatarColorFor(person.userId)),
                  contentAlignment = Alignment.Center,
                ) {
                  if (person.avatarUrl.isNotBlank()) {
                    AsyncImage(
                      model = person.avatarUrl,
                      contentDescription = person.fullName,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                  } else {
                    Text(
                      text = TelefamContactsRules.initialsFor(person.fullName, person.username),
                      color = TelefamPureWhite,
                      fontWeight = FontWeight.Bold,
                      fontSize = 16.sp,
                    )
                  }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Text(
                      text = person.fullName.ifBlank { person.username },
                      color = primaryText,
                      fontSize = 15.5.sp,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    val tier = VerificationTier.fromApi(person.verificationTier)
                    if (tier.isVerified) {
                      TelefamVerificationBadge(tier = tier, size = 15.dp)
                    } else {
                      UserVerificationBadgeById(userId = person.userId, size = 15.dp)
                    }
                  }
                  if (person.username.isNotBlank()) {
                    Text(
                      text = "@${person.username}",
                      color = secondaryText,
                      fontSize = 13.5.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                Surface(
                  shape = RoundedCornerShape(18.dp),
                  color = SearchOpenBlue,
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onOpenPersonChat(person) },
                ) {
                  Text(
                    text = "Open",
                    color = TelefamPureWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                  )
                }
              }
              HorizontalDivider(thickness = 0.6.dp, color = dividerColor, modifier = Modifier.padding(start = 76.dp))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SearchConversationRow(
  conv: ChatConversationEntity,
  primaryText: Color,
  secondaryText: Color,
  dividerColor: Color,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (conv.peerDeleted) {
      TelefamDeletedAccountAvatar(size = 48.dp)
    } else {
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .background(chatAvatarColorFor(conv.peerUserId)),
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
            fontSize = 16.sp,
          )
        }
      }
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Text(
          text = if (conv.peerDeleted) "Deleted Account" else conv.peerFullName.ifBlank { conv.peerUsername },
          color = primaryText,
          fontSize = 15.5.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!conv.peerDeleted) {
          val tier = VerificationTier.fromApi(conv.peerVerificationTier)
          if (tier.isVerified) {
            TelefamVerificationBadge(tier = tier, size = 15.dp)
          } else {
            UserVerificationBadgeById(userId = conv.peerUserId, size = 15.dp)
          }
        }
      }
      val subtitle = when {
        conv.isChannel -> "public channel"
        conv.isGroup -> "public group"
        conv.lastMessagePreviewPlain.isNotBlank() -> conv.lastMessagePreviewPlain
        conv.peerUsername.isNotBlank() -> "@${conv.peerUsername}"
        else -> ""
      }
      if (subtitle.isNotBlank()) {
        Text(
          text = subtitle,
          color = secondaryText,
          fontSize = 13.5.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (!conv.peerDeleted && (conv.isChannel || conv.isGroup || conv.peerVerificationTier.isNotBlank())) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SearchOpenBlue,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clickable(onClick = onClick),
      ) {
        Text(
          text = "Open",
          color = TelefamPureWhite,
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
        )
      }
    }
  }
  HorizontalDivider(thickness = 0.6.dp, color = dividerColor, modifier = Modifier.padding(start = 76.dp))
}

@Composable
private fun SearchEmptyLabel(text: String, color: Color) {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 48.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(text = text, color = color, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
  }
}
