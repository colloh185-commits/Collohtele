package telefam.company.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideocamOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.telefam.company.app.R
import kotlinx.coroutines.flow.distinctUntilChanged
import telefam.company.core.formatRelativeTime
import telefam.company.ui.components.TelefamNetworkErrorView
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.viewmodel.NotificationFilterTab
import telefam.company.ui.viewmodel.NotificationUiItem
import telefam.company.ui.viewmodel.NotificationsUiState

private val TelefamVerifiedBlue = Color(0xFF1D9BF0)
private val TelefamAlertAmber = Color(0xFFF59E0B)
private val TelefamDarkCanvas = Color(0xFF000000)
private val TelefamDarkPill = Color(0xFF1A1A1D)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelefamNotificationsSheet(
  state: NotificationsUiState,
  showBackButton: Boolean = true,
  isMuted: Boolean = false,
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onLoadMore: () -> Unit,
  onSelectFilter: (NotificationFilterTab) -> Unit = {},
  onMarkAllRead: () -> Unit,
  onClearAll: () -> Unit = {},
  onToggleMute: (Boolean) -> Unit = {},
  onOpenNotificationPreferences: () -> Unit = {},
  onToggleFollowBack: (NotificationUiItem) -> Unit = {},
  onClickNotification: (NotificationUiItem) -> Unit,
) {
  BackHandler(enabled = showBackButton) {
    onBack()
  }

  val isDark = LocalTelefamDarkTheme.current
  val canvasColor = if (isDark) TelefamDarkCanvas else MaterialTheme.colorScheme.background
  val pillInactiveBg = if (isDark) TelefamDarkPill else MaterialTheme.colorScheme.surfaceVariant
  val primaryText = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
  val secondaryText = if (isDark) Color(0xFF8E8E93) else MaterialTheme.colorScheme.onSurfaceVariant

  var showSettingsSheet by remember { mutableStateOf(false) }
  var showClearConfirm by remember { mutableStateOf(false) }

  val listState = rememberLazyListState()
  LaunchedEffect(listState, state.items.size, state.hasMore, state.isLoadingMore) {
    snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
      .distinctUntilChanged()
      .collect { lastVisible ->
        if (state.hasMore &&
          !state.isLoadingMore &&
          state.items.isNotEmpty() &&
          lastVisible >= state.items.size - 4
        ) {
          onLoadMore()
        }
      }
  }

  Surface(
    modifier = Modifier
      .fillMaxSize()
      .testTag("notifications_screen"),
    color = canvasColor,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top header matching screenshot: bold Notifications title + optional back arrow + gear icon
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 640.dp)
          .statusBarsPadding()
          .padding(start = if (showBackButton) 4.dp else 16.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (showBackButton) {
          IconButton(
            onClick = onBack,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("notifications_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
              tint = primaryText,
            )
          }
        }

        Text(
          text = stringResource(R.string.notifications_title),
          style = MaterialTheme.typography.headlineSmall.copy(
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.4).sp,
          ),
          color = primaryText,
          modifier = Modifier.weight(1f),
        )

        IconButton(
          onClick = { showSettingsSheet = true },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("notifications_settings_button"),
        ) {
          Icon(
            imageVector = if (isMuted) Icons.Outlined.NotificationsOff else Icons.Outlined.Settings,
            contentDescription = stringResource(R.string.cd_notifications_settings),
            tint = if (isMuted) TelefamCrimson else primaryText,
            modifier = Modifier.size(24.dp),
          )
        }
      }

      // Horizontal filter pill bar matching screenshot (All active crimson pill + underline bar)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 640.dp)
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        NotificationFilterTab.entries.forEach { tab ->
          val selected = state.selectedFilter == tab
          NotificationFilterPill(
            tab = tab,
            selected = selected,
            inactiveBg = pillInactiveBg,
            inactiveContent = primaryText,
            onClick = { onSelectFilter(tab) },
          )
        }
      }

      HorizontalDivider(
        color = if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
      )

      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .widthIn(max = 640.dp),
        contentAlignment = Alignment.TopCenter,
      ) {
        when {
          state.isLoading && state.items.isEmpty() -> {
            NotificationsSkeletonList(isDark = isDark)
          }

          state.networkError && state.items.isEmpty() -> {
            Box(
              modifier = Modifier.fillMaxSize(),
              contentAlignment = Alignment.Center,
            ) {
              TelefamNetworkErrorView(
                isRetrying = state.isLoading,
                onRetry = onRefresh,
              )
            }
          }

          state.items.isEmpty() -> {
            Box(
              modifier = Modifier.fillMaxSize(),
              contentAlignment = Alignment.Center,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(TelefamCrimson.copy(alpha = 0.14f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.NotificationsNone,
                    contentDescription = null,
                    tint = TelefamCrimson,
                    modifier = Modifier.size(26.dp),
                  )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                  text = stringResource(R.string.notifications_empty),
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = primaryText,
                )
              }
            }
          }

          else -> {
            LazyColumn(
              state = listState,
              modifier = Modifier
                .fillMaxSize()
                .testTag("notifications_list"),
              contentPadding = PaddingValues(top = 6.dp, bottom = 18.dp),
            ) {
              items(state.items, key = { it.notificationId }) { item ->
                NotificationRowItem(
                  item = item,
                  isDark = isDark,
                  primaryText = primaryText,
                  secondaryText = secondaryText,
                  onToggleFollow = { onToggleFollowBack(item) },
                  onClick = { onClickNotification(item) },
                )
              }

              if (state.isLoadingMore) {
                item(key = "notifications_loader") {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    CircularProgressIndicator(
                      color = TelefamCrimson,
                      strokeWidth = 2.dp,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
              }

              if (state.paginationError) {
                item(key = "notifications_page_error") {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    TextButton(
                      onClick = onLoadMore,
                      modifier = Modifier.testTag("notifications_pagination_retry"),
                    ) {
                      Text(
                        text = stringResource(R.string.notifications_retry),
                        color = TelefamCrimson,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showSettingsSheet) {
    ModalBottomSheet(
      onDismissRequest = { showSettingsSheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = if (isDark) Color(0xFF141416) else MaterialTheme.colorScheme.surface,
      contentColor = primaryText,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 8.dp)
          .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        NotificationSheetActionRow(
          icon = Icons.Outlined.DoneAll,
          label = stringResource(R.string.notifications_mark_all_read),
          tint = primaryText,
          testTag = "notifications_mark_all_read",
          onClick = {
            showSettingsSheet = false
            onMarkAllRead()
          },
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onToggleMute(!isMuted) }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("notifications_mute_toggle"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.NotificationsOff,
            contentDescription = null,
            tint = if (isMuted) TelefamCrimson else primaryText,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(14.dp))
          Text(
            text = stringResource(R.string.notifications_settings_mute),
            color = primaryText,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
          )
          Switch(
            checked = isMuted,
            onCheckedChange = onToggleMute,
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color.White,
              checkedTrackColor = TelefamCrimson,
            ),
          )
        }
        NotificationSheetActionRow(
          icon = Icons.Outlined.DeleteOutline,
          label = stringResource(R.string.notifications_settings_clear),
          tint = TelefamCrimson,
          testTag = "notifications_clear_all",
          onClick = {
            showSettingsSheet = false
            showClearConfirm = true
          },
        )
        NotificationSheetActionRow(
          icon = Icons.Outlined.Tune,
          label = stringResource(R.string.notifications_settings_preferences),
          tint = primaryText,
          testTag = "notifications_open_preferences",
          onClick = {
            showSettingsSheet = false
            onOpenNotificationPreferences()
          },
        )
        Spacer(modifier = Modifier.height(8.dp))
      }
    }
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      containerColor = if (isDark) Color(0xFF1A1A1D) else MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = stringResource(R.string.notifications_settings_clear_title),
          color = primaryText,
          fontWeight = FontWeight.Bold,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            showClearConfirm = false
            onClearAll()
          },
          modifier = Modifier.testTag("notifications_clear_confirm"),
        ) {
          Text(
            text = stringResource(R.string.notifications_settings_clear_confirm),
            color = TelefamCrimson,
            fontWeight = FontWeight.Bold,
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) {
          Text(
            text = stringResource(R.string.notifications_cancel),
            color = secondaryText,
          )
        }
      },
    )
  }
}

@Composable
private fun NotificationSheetActionRow(
  icon: ImageVector,
  label: String,
  tint: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 14.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = tint,
      modifier = Modifier.size(22.dp),
    )
    Spacer(modifier = Modifier.width(14.dp))
    Text(
      text = label,
      color = tint,
      fontSize = 15.5.sp,
      fontWeight = FontWeight.Medium,
    )
  }
}

@Composable
private fun NotificationFilterPill(
  tab: NotificationFilterTab,
  selected: Boolean,
  inactiveBg: Color,
  inactiveContent: Color,
  onClick: () -> Unit,
) {
  val bg by animateColorAsState(
    targetValue = if (selected) TelefamCrimson else inactiveBg,
    animationSpec = tween(180),
    label = "notif_filter_bg",
  )
  val fg by animateColorAsState(
    targetValue = if (selected) Color.White else inactiveContent,
    animationSpec = tween(180),
    label = "notif_filter_fg",
  )
  val (icon, labelRes) = when (tab) {
    NotificationFilterTab.ALL -> Icons.Filled.Notifications to R.string.notifications_filter_all
    NotificationFilterTab.LIKES -> Icons.Outlined.FavoriteBorder to R.string.notifications_filter_likes
    NotificationFilterTab.COMMENTS -> Icons.Outlined.ChatBubbleOutline to R.string.notifications_filter_comments
    NotificationFilterTab.FOLLOWS -> Icons.Outlined.PersonOutline to R.string.notifications_filter_follows
    NotificationFilterTab.ALERTS -> Icons.Outlined.Shield to R.string.notifications_filter_alerts
  }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .clickable(onClick = onClick)
      .testTag("notifications_filter_${tab.apiValue}"),
  ) {
    Row(
      modifier = Modifier
        .clip(RoundedCornerShape(50))
        .background(bg)
        .padding(horizontal = 14.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = stringResource(labelRes),
        color = fg,
        fontSize = 13.5.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        maxLines = 1,
      )
    }
    Spacer(modifier = Modifier.height(4.dp))
    Box(
      modifier = Modifier
        .width(42.dp)
        .height(2.dp)
        .background(if (selected) TelefamCrimson else Color.Transparent, RoundedCornerShape(2.dp)),
    )
  }
}

@Composable
private fun NotificationRowItem(
  item: NotificationUiItem,
  isDark: Boolean,
  primaryText: Color,
  secondaryText: Color,
  onToggleFollow: () -> Unit,
  onClick: () -> Unit,
) {
  val kind = item.kind.lowercase()
  val isWelcome = kind == "welcome"
  val isFollow = kind == "follow"
  val isSafetyAlert = kind == "video_removed" || kind == "likes_removed" ||
    kind == "violation" || kind == "matched_video" || kind == "appeal_update"

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(start = 16.dp, end = 12.dp, top = 11.dp, bottom = 11.dp)
      .testTag("notification_row_${item.notificationId}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Avatar + mini overlay badge matching reference screenshot
    Box(modifier = Modifier.size(48.dp)) {
      when {
        isWelcome -> {
          Box(
            modifier = Modifier
              .size(46.dp)
              .clip(CircleShape)
              .background(TelefamCrimson),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.Send,
              contentDescription = stringResource(R.string.app_name),
              tint = Color.White,
              modifier = Modifier
                .size(22.dp)
                .offset(x = 1.dp),
            )
          }
        }

        isSafetyAlert -> {
          val (alertIcon, alertBg, alertTint) = when (kind) {
            "video_removed" -> Triple(Icons.Outlined.VideocamOff, TelefamCrimson.copy(alpha = 0.16f), TelefamCrimson)
            "likes_removed" -> Triple(Icons.Outlined.ThumbDown, TelefamAlertAmber.copy(alpha = 0.18f), TelefamAlertAmber)
            "matched_video" -> Triple(Icons.Outlined.Shield, TelefamCrimson.copy(alpha = 0.18f), TelefamCrimson)
            else -> Triple(Icons.Outlined.WarningAmber, TelefamAlertAmber.copy(alpha = 0.18f), TelefamAlertAmber)
          }
          Box(
            modifier = Modifier
              .size(46.dp)
              .clip(CircleShape)
              .background(alertBg),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = alertIcon,
              contentDescription = null,
              tint = alertTint,
              modifier = Modifier.size(22.dp),
            )
          }
        }

        else -> {
          Box(
            modifier = Modifier
              .size(46.dp)
              .clip(CircleShape)
              .background(if (isDark) Color(0xFF232326) else MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
          ) {
            val initial = item.actorFullName.ifBlank { item.actorUsername }.trim().firstOrNull()?.uppercase() ?: "T"
            Text(
              text = initial,
              color = primaryText,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
            )
            if (!item.actorAvatarUrl.isNullOrBlank()) {
              AsyncImage(
                model = item.actorAvatarUrl,
                contentDescription = item.actorFullName.ifBlank { item.actorUsername },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            }
          }
        }
      }

      // Corner mini-badge (heart for likes, + for follows, repeat for reposts)
      val badgeSpec: Pair<Color, ImageVector>? = when (kind) {
        "like" -> TelefamCrimson to Icons.Filled.Favorite
        "follow" -> TelefamVerifiedBlue to Icons.Filled.Add
        "repost" -> Color(0xFF10B981) to Icons.Outlined.Repeat
        else -> null
      }
      if (badgeSpec != null) {
        Box(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .size(18.dp)
            .clip(CircleShape)
            .background(badgeSpec.first)
            .border(1.5.dp, if (isDark) TelefamDarkCanvas else MaterialTheme.colorScheme.background, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = badgeSpec.second,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(10.dp),
          )
        }
      }
    }

    Spacer(modifier = Modifier.width(12.dp))

    // Main message body with bold actor / grouped count & concise relative timestamp
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      val actorDisplay = item.actorUsername.ifBlank { item.actorFullName.ifBlank { item.title } }
      val targetNoun = if (item.targetMode.equals("video", ignoreCase = true)) "video" else "post"

      if (isWelcome) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = stringResource(R.string.notifications_welcome_title),
            color = primaryText,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
          )
          Box(
            modifier = Modifier
              .size(14.dp)
              .clip(CircleShape)
              .background(TelefamVerifiedBlue),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Check,
              contentDescription = stringResource(R.string.cd_verified_badge),
              tint = Color.White,
              modifier = Modifier.size(9.dp),
            )
          }
        }
        Text(
          text = item.body.ifBlank { stringResource(R.string.notifications_welcome_body) },
          color = primaryText.copy(alpha = 0.9f),
          fontSize = 13.5.sp,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      } else {
        val annotated = buildAnnotatedString {
          when {
            kind == "like" && item.groupCount > 1 -> {
              val others = if (item.groupCount > 25) "25+" else "${item.groupCount - 1}"
              withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primaryText)) {
                append(if (item.groupCount > 25) "25+" else "$actorDisplay and $others others")
              }
              append(" liked your $targetNoun")
            }

            kind == "like" -> {
              withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primaryText)) {
                append(actorDisplay)
              }
              append(" liked your $targetNoun")
            }

            (kind == "comment" || kind == "reply") && item.groupCount > 1 -> {
              val others = if (item.groupCount > 25) "25+" else "${item.groupCount - 1}"
              withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primaryText)) {
                append(if (item.groupCount > 25) "25+" else "$actorDisplay and $others others")
              }
              append(" commented on your $targetNoun")
            }

            kind == "comment" || kind == "reply" -> {
              withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primaryText)) {
                append(actorDisplay)
              }
              append(" commented:")
              if (item.body.isNotBlank()) {
                append("\n\"${item.body.trim()}\"")
              }
            }

            kind == "follow" -> {
              withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primaryText)) {
                append(actorDisplay)
              }
              append(" started following you")
            }

            kind == "repost" -> {
              withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primaryText)) {
                append(actorDisplay)
              }
              append(" reposted your $targetNoun")
            }

            kind == "matched_video" -> {
              withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primaryText)) {
                append(actorDisplay)
              }
              append(" ")
              append(item.body.ifBlank { "posted a video matching yours" })
            }

            else -> {
              withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primaryText)) {
                append(item.title.ifBlank { actorDisplay })
              }
              if (item.body.isNotBlank()) {
                append("\n${item.body}")
              }
            }
          }
        }
        Text(
          text = annotated,
          color = primaryText.copy(alpha = 0.88f),
          fontSize = 14.sp,
          lineHeight = 19.sp,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      val rel = formatRelativeTime(item.createdAtMs)
      if (rel.isNotBlank()) {
        Text(
          text = rel,
          color = secondaryText,
          fontSize = 12.sp,
        )
      }
    }

    Spacer(modifier = Modifier.width(8.dp))

    // Right side: Follow/Follow back pill for follow rows, or rounded square thumbnail for media rows
    if (isFollow) {
      val following = item.actorIsFollowing
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(10.dp))
          .background(if (following) Color.Transparent else TelefamCrimson)
          .border(
            border = BorderStroke(
              width = 1.dp,
              color = if (following) secondaryText.copy(alpha = 0.5f) else Color.Transparent,
            ),
            shape = RoundedCornerShape(10.dp),
          )
          .clickable(onClick = onToggleFollow)
          .padding(horizontal = 16.dp, vertical = 9.dp)
          .testTag("notification_follow_button_${item.notificationId}"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = stringResource(
            if (following) R.string.notifications_following else R.string.notifications_follow_back,
          ),
          color = if (following) primaryText else Color.White,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
        )
      }
    } else if (!item.mediaThumbnailUrl.isNullOrBlank()) {
      AsyncImage(
        model = item.mediaThumbnailUrl,
        contentDescription = stringResource(R.string.cd_notifications_thumb),
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .size(48.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(if (isDark) Color(0xFF1F1F23) else MaterialTheme.colorScheme.surfaceVariant),
      )
    }

    // Unread crimson dot indicator at far right edge
    Box(
      modifier = Modifier.width(16.dp),
      contentAlignment = Alignment.CenterEnd,
    ) {
      if (!item.isRead) {
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(TelefamCrimson)
            .testTag("notification_unread_dot_${item.notificationId}"),
        )
      }
    }
  }
}

@Composable
private fun NotificationsSkeletonList(isDark: Boolean) {
  val transition = rememberInfiniteTransition(label = "notif_skeleton")
  val shift by transition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1000, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "notif_skeleton_alpha",
  )
  val base = if (isDark) Color(0xFF1A1A1D) else Color(0xFFE5E7EB)
  val highlight = if (isDark) Color(0xFF2B2B30) else Color(0xFFF3F4F6)
  val shimmer = Brush.horizontalGradient(
    colors = listOf(base, highlight, base),
    startX = shift * 200f,
    endX = shift * 200f + 420f,
  )

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp, vertical = 12.dp)
      .testTag("notifications_skeleton"),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    repeat(8) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(shimmer),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth(0.72f)
              .height(13.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(shimmer),
          )
          Box(
            modifier = Modifier
              .fillMaxWidth(0.32f)
              .height(10.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(shimmer),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(shimmer),
        )
      }
    }
  }
}
