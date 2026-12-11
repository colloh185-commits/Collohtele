package telefam.company.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.NotificationsNone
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.telefam.company.app.R
import kotlinx.coroutines.flow.distinctUntilChanged
import telefam.company.core.formatRelativeTime
import telefam.company.ui.components.TelefamNetworkErrorView
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.viewmodel.NotificationUiItem
import telefam.company.ui.viewmodel.NotificationsUiState

@Composable
fun TelefamNotificationsSheet(
  state: NotificationsUiState,
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onLoadMore: () -> Unit,
  onMarkAllRead: () -> Unit,
  onClickNotification: (NotificationUiItem) -> Unit,
) {
  BackHandler(enabled = true) {
    onBack()
  }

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
    color = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Header bar
      Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .statusBarsPadding()
              .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = onBack,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("notifications_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }

            Text(
              text = stringResource(R.string.notifications_title),
              style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
              ),
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )

            if (state.items.isNotEmpty() && (state.unreadCount > 0 || state.items.any { !it.isRead })) {
              TextButton(
                onClick = onMarkAllRead,
                modifier = Modifier.testTag("notifications_mark_all_read"),
              ) {
                Text(
                  text = stringResource(R.string.notifications_mark_all_read),
                  color = TelefamCrimson,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
      }

      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .widthIn(max = 640.dp),
        contentAlignment = Alignment.Center,
      ) {
        when {
          state.isLoading && state.items.isEmpty() -> {
            CircularProgressIndicator(color = TelefamCrimson, strokeWidth = 2.5.dp)
          }

          state.networkError && state.items.isEmpty() -> {
            TelefamNetworkErrorView(
              isRetrying = state.isLoading,
              onRetry = onRefresh,
            )
          }

          state.items.isEmpty() -> {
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
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          else -> {
            LazyColumn(
              state = listState,
              modifier = Modifier
                .fillMaxSize()
                .testTag("notifications_list"),
              contentPadding = PaddingValues(vertical = 6.dp),
            ) {
              items(state.items, key = { it.notificationId }) { item ->
                NotificationRowItem(
                  item = item,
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
            }
          }
        }
      }
    }
  }
}

@Composable
private fun NotificationRowItem(
  item: NotificationUiItem,
  onClick: () -> Unit,
) {
  val isDark = LocalTelefamDarkTheme.current
  val unreadBg = if (!item.isRead) {
    TelefamCrimson.copy(alpha = if (isDark) 0.10f else 0.05f)
  } else {
    MaterialTheme.colorScheme.background
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .background(unreadBg)
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 12.dp)
      .testTag("notification_row_${item.notificationId}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .size(44.dp)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.surfaceVariant),
      contentAlignment = Alignment.Center,
    ) {
      val initial = item.actorFullName.ifBlank { item.actorUsername }.trim().firstOrNull()?.uppercase() ?: "T"
      Text(
        text = initial,
        color = MaterialTheme.colorScheme.onSurface,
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

    Spacer(modifier = Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        val primaryLabel = item.title.ifBlank {
          item.actorFullName.ifBlank { "@${item.actorUsername}" }
        }
        Text(
          text = primaryLabel,
          style = MaterialTheme.typography.titleSmall.copy(
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
          ),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (item.actorVerified) {
          VerifiedCrimsonSealBadge(contentDescription = null, size = 14.dp)
        }
      }

      if (item.body.isNotBlank()) {
        Text(
          text = item.body,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      val rel = formatRelativeTime(item.createdAtMs)
      if (rel.isNotBlank()) {
        Text(
          text = rel,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        )
      }
    }

    if (!item.isRead) {
      Spacer(modifier = Modifier.width(8.dp))
      Box(
        modifier = Modifier
          .size(8.dp)
          .clip(CircleShape)
          .background(TelefamCrimson),
      )
    }
  }
}
