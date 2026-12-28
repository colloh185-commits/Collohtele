package telefam.company.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import telefam.company.core.ActiveCreatorSubscription
import telefam.company.core.CreatorSubscriberRow
import telefam.company.core.OwnerSubscriptionUiState
import telefam.company.core.SubscriptionAnalyticsData
import telefam.company.core.SubscriptionAnalyticsRange
import telefam.company.core.SubscriptionDefaults
import telefam.company.core.SubscriptionOwnerTab
import telefam.company.core.SubscriptionPlanCycle
import telefam.company.ui.components.SubBackArrowIcon
import telefam.company.ui.components.SubBarChartIcon
import telefam.company.ui.components.SubCrownGlyphIcon
import telefam.company.ui.components.SubEmptySubscribersArt
import telefam.company.ui.components.SubMoreDotsIcon
import telefam.company.ui.components.SubStarGlyphIcon
import telefam.company.ui.components.SubTargetArrowIcon
import telefam.company.ui.components.SubscriptionCrownHeroArt
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimsonBright
import telefam.company.ui.theme.TelefamDarkBorder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GoldAccent = Color(0xFFFFC933)
private val OwnerDarkBg = Color(0xFF070709)
private val OwnerDarkCard = Color(0xFF121318)
private val OwnerDarkPillTrack = Color(0xFF16181F)
private val OwnerCrimson = Color(0xFFE50924)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelefamOwnerSubscriptionScreen(
  state: OwnerSubscriptionUiState,
  onBack: () -> Unit,
  onSelectTab: (SubscriptionOwnerTab) -> Unit,
  onSaveGoal: (monthlyKes: Long, annualKes: Long, subscriberGoal: Long) -> Unit,
  onLoadMoreSubscribers: () -> Unit,
  onSelectAnalyticsRange: (SubscriptionAnalyticsRange) -> Unit,
  onOpenMySubscriptions: () -> Unit,
  onDismissMySubscriptions: () -> Unit,
  onUnsubscribe: (String) -> Unit,
  onOpenCreatorProfile: (String) -> Unit,
  onRefresh: () -> Unit,
  reducedMotion: Boolean = false,
) {
  BackHandler(enabled = true) {
    if (state.showMySubscriptionsSheet) onDismissMySubscriptions() else onBack()
  }

  val isDark = LocalTelefamDarkTheme.current
  val screenBg = if (isDark) OwnerDarkBg else Color(0xFFF3F5F9)
  val cardBg = if (isDark) OwnerDarkCard else Color.White
  val cardBorder = if (isDark) TelefamDarkBorder else Color(0xFFE4E8F0)
  val pillTrack = if (isDark) OwnerDarkPillTrack else Color(0xFFE9EDF4)
  val accentRed = if (isDark) OwnerCrimson else TelefamCrimsonBright
  val onSurface = if (isDark) Color.White else Color(0xFF111318)
  val onMuted = if (isDark) Color(0xFF9AA1AE) else Color(0xFF5D6472)

  var showOverflowMenu by remember { mutableStateOf(false) }
  var pendingUnsubTarget by remember { mutableStateOf<ActiveCreatorSubscription?>(null) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(screenBg)
      .windowInsetsPadding(WindowInsets.statusBars)
      .navigationBarsPadding(),
  ) {
    // Top bar: Back | Subscription | ⋮
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .clickable(onClick = onBack)
          .testTag("subscription_back_button")
          .semantics { contentDescription = "Back" },
        contentAlignment = Alignment.Center,
      ) {
        SubBackArrowIcon(color = onSurface, modifier = Modifier.size(22.dp))
      }
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "Subscription",
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = onSurface,
        modifier = Modifier.weight(1f),
      )
      Box {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable { showOverflowMenu = true }
            .testTag("subscription_more_button")
            .semantics { contentDescription = "More options" },
          contentAlignment = Alignment.Center,
        ) {
          SubMoreDotsIcon(color = onSurface, modifier = Modifier.size(22.dp))
        }
        DropdownMenu(
          expanded = showOverflowMenu,
          onDismissRequest = { showOverflowMenu = false },
        ) {
          DropdownMenuItem(
            text = { Text("My Subscriptions") },
            onClick = {
              showOverflowMenu = false
              onOpenMySubscriptions()
            },
            modifier = Modifier.testTag("subscription_menu_my_subs"),
          )
        }
      }
    }

    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier
          .widthIn(max = 720.dp)
          .fillMaxSize()
          .testTag("subscription_owner_list"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Error / Status banners
        if (!state.errorMessage.isNullOrBlank()) {
          item(key = "error_banner") {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = accentRed.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, accentRed.copy(alpha = 0.35f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = state.errorMessage,
                  color = onSurface,
                  fontSize = 13.sp,
                  modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onRefresh) {
                  Text("Retry", color = accentRed, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }

        if (!state.statusMessage.isNullOrBlank()) {
          item(key = "status_banner") {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = Color(0xFF1F7A3E).copy(alpha = if (isDark) 0.24f else 0.12f),
              border = BorderStroke(1.dp, Color(0xFF28A745).copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = state.statusMessage,
                color = onSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              )
            }
          }
        }

        // Hero Card matching Reference 1
        item(key = "hero_card") {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              SubscriptionCrownHeroArt(
                contentDescription = "Subscription crown",
                cornerRadius = 16.dp,
                reducedMotion = reducedMotion,
                modifier = Modifier.size(96.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = "Subscription",
                  fontSize = 20.sp,
                  fontWeight = FontWeight.Bold,
                  color = onSurface,
                )
                Text(
                  text = "Let your audience support you with subscriptions",
                  fontSize = 12.5.sp,
                  lineHeight = 16.5.sp,
                  color = onMuted,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Surface(
                onClick = { onSelectTab(SubscriptionOwnerTab.GOALS) },
                shape = CircleShape,
                color = accentRed,
                modifier = Modifier
                  .height(48.dp)
                  .testTag("subscription_create_goal_button"),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                  Text(
                    text = if (state.hub.goal.isCustomGoal) "Edit Goal" else "Create Goal",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }

        // 3-Column Stats Card with vertical dividers
        item(key = "stats_card") {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("subscription_stats_card"),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
                .padding(vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OwnerStatColumn(
                icon = { SubCrownGlyphIcon(color = GoldAccent, modifier = Modifier.size(22.dp)) },
                value = state.hub.subscribersCount.toString(),
                label = "Subscribers",
                onSurface = onSurface,
                onMuted = onMuted,
                modifier = Modifier.weight(1f),
              )
              VerticalDivider(modifier = Modifier.fillMaxHeight(0.72f), color = cardBorder)
              OwnerStatColumn(
                icon = { SubStarGlyphIcon(color = GoldAccent, modifier = Modifier.size(22.dp)) },
                value = state.hub.starsEarned.toString(),
                label = "Stars Earned",
                onSurface = onSurface,
                onMuted = onMuted,
                modifier = Modifier.weight(1f),
              )
              VerticalDivider(modifier = Modifier.fillMaxHeight(0.72f), color = cardBorder)
              OwnerStatColumn(
                icon = { SubBarChartIcon(color = accentRed, modifier = Modifier.size(22.dp)) },
                value = state.hub.totalEarningsFormatted,
                label = "Total Earnings",
                onSurface = onSurface,
                onMuted = onMuted,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        // Segmented Pill Tabs: Subscribers | Goals | Analytics
        item(key = "tabs") {
          Surface(
            shape = CircleShape,
            color = pillTrack,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            ) {
              SubscriptionOwnerTab.entries.forEach { tab ->
                val selected = state.selectedTab == tab
                Surface(
                  onClick = { onSelectTab(tab) },
                  shape = CircleShape,
                  color = if (selected) accentRed else Color.Transparent,
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("subscription_tab_${tab.name.lowercase()}"),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Text(
                      text = tab.label,
                      fontSize = 14.sp,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                      color = if (selected) Color.White else onMuted,
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }
        }

        when (state.selectedTab) {
          SubscriptionOwnerTab.SUBSCRIBERS -> {
            item(key = "goal_callout") {
              Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
                modifier = Modifier.fillMaxWidth(),
              ) {
                if (!state.hub.goal.isCustomGoal) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    SubTargetArrowIcon(accent = accentRed, modifier = Modifier.size(48.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Set a subscription goal",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = onSurface,
                      )
                      Text(
                        text = "Default: ${state.hub.monthlyPlan.displayFormatted}/mo · ${state.hub.annualPlan.displayFormatted}/yr",
                        fontSize = 12.5.sp,
                        color = onMuted,
                      )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                      onClick = { onSelectTab(SubscriptionOwnerTab.GOALS) },
                      shape = CircleShape,
                      color = accentRed,
                      modifier = Modifier
                        .height(48.dp)
                        .testTag("subscription_set_goal_button"),
                    ) {
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 18.dp),
                      ) {
                        Text(
                          text = "Set Goal",
                          fontSize = 13.5.sp,
                          fontWeight = FontWeight.Bold,
                          color = Color.White,
                        )
                      }
                    }
                  }
                } else {
                  Column(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Text(
                        text = "Goal Progress",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = onSurface,
                      )
                      Text(
                        text = "${state.hub.subscribersCount} / ${state.hub.goal.subscriberGoal}",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentRed,
                      )
                    }
                    LinearProgressIndicator(
                      progress = { (state.hub.goalProgressPercent / 100f).coerceIn(0f, 1f) },
                      color = accentRed,
                      trackColor = pillTrack,
                      modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    )
                    Text(
                      text = "${state.hub.monthlyPlan.displayFormatted}/mo · ${state.hub.annualPlan.displayFormatted}/yr",
                      fontSize = 12.5.sp,
                      color = onMuted,
                    )
                  }
                }
              }
            }

            item(key = "subscribers_header") {
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "Your Subscribers",
                  fontSize = 20.sp,
                  fontWeight = FontWeight.Bold,
                  color = onSurface,
                )
                Text(
                  text = "A list of people who support you",
                  fontSize = 13.sp,
                  color = onMuted,
                )
              }
            }

            if (state.isLoading && state.subscribers.isEmpty()) {
              item(key = "subscribers_loading") {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 36.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  CircularProgressIndicator(color = accentRed)
                }
              }
            } else if (state.subscribers.isEmpty()) {
              item(key = "subscribers_empty") {
                Surface(
                  shape = RoundedCornerShape(20.dp),
                  color = cardBg,
                  border = BorderStroke(1.dp, cardBorder),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subscription_empty_state"),
                ) {
                  Column(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    SubEmptySubscribersArt(
                      accent = accentRed,
                      silhouetteColor = if (isDark) Color(0xFF9EA8BC) else Color(0xFF94A3B8),
                      modifier = Modifier.size(width = 160.dp, height = 104.dp),
                    )
                    Text(
                      text = "No Subscribers Yet",
                      fontSize = 18.sp,
                      fontWeight = FontWeight.Bold,
                      color = onSurface,
                    )
                    Text(
                      text = "Start receiving subscriptions from your fans and grow your community.",
                      fontSize = 13.5.sp,
                      lineHeight = 19.sp,
                      color = onMuted,
                      textAlign = TextAlign.Center,
                    )
                  }
                }
              }
            } else {
              items(state.subscribers, key = { it.subscriptionId }) { row ->
                SubscriberItemCard(
                  row = row,
                  cardBg = cardBg,
                  cardBorder = cardBorder,
                  accentRed = accentRed,
                  onSurface = onSurface,
                  onMuted = onMuted,
                  onClick = { onOpenCreatorProfile(row.subscriberId) },
                )
              }
              if (state.subscribersNextCursor.isNotBlank()) {
                item(key = "load_more_subs") {
                  OutlinedButton(
                    onClick = onLoadMoreSubscribers,
                    enabled = !state.isLoadingSubscribers,
                    shape = CircleShape,
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(48.dp),
                  ) {
                    Text(if (state.isLoadingSubscribers) "Loading…" else "Load More", color = onSurface)
                  }
                }
              }
            }
          }

          SubscriptionOwnerTab.GOALS -> {
            item(key = "goals_editor") {
              GoalEditorCard(
                state = state,
                cardBg = cardBg,
                cardBorder = cardBorder,
                pillTrack = pillTrack,
                accentRed = accentRed,
                onSurface = onSurface,
                onMuted = onMuted,
                onSaveGoal = onSaveGoal,
              )
            }
          }

          SubscriptionOwnerTab.ANALYTICS -> {
            item(key = "analytics_section") {
              SubscriptionAnalyticsSection(
                range = state.analyticsRange,
                data = state.analytics,
                isLoading = state.isLoadingAnalytics,
                cardBg = cardBg,
                cardBorder = cardBorder,
                pillTrack = pillTrack,
                accentRed = accentRed,
                onSurface = onSurface,
                onMuted = onMuted,
                onSelectRange = onSelectAnalyticsRange,
              )
            }
          }
        }

        item(key = "bottom_spacer") {
          Spacer(modifier = Modifier.height(24.dp))
        }
      }
    }
  }

  // 3-Dot Overflow -> My Subscriptions Modal Bottom Sheet
  if (state.showMySubscriptionsSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = onDismissMySubscriptions,
      sheetState = sheetState,
      containerColor = cardBg,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .navigationBarsPadding()
          .testTag("my_subscriptions_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "My Subscriptions",
          fontSize = 19.sp,
          fontWeight = FontWeight.Bold,
          color = onSurface,
        )
        if (state.isLoadingMySubscriptions) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 32.dp),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator(color = accentRed)
          }
        } else if (state.mySubscriptions.isEmpty()) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = pillTrack,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              SubCrownGlyphIcon(color = onMuted, modifier = Modifier.size(30.dp))
              Text(
                text = "No active subscriptions",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = onSurface,
              )
            }
          }
        } else {
          state.mySubscriptions.forEach { sub ->
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = pillTrack,
              border = BorderStroke(1.dp, cardBorder),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("my_subscription_row_${sub.subscriptionId}"),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { onOpenCreatorProfile(sub.creatorId) }
                  .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                AvatarCircle(url = sub.creatorAvatarUrl, name = sub.creatorName, modifier = Modifier.size(44.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = sub.creatorName.ifBlank { sub.creatorUsername },
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "@${sub.creatorUsername} · ${if (sub.planCycle == SubscriptionPlanCycle.ANNUAL) "Annual" else "Monthly"}",
                    fontSize = 12.sp,
                    color = onMuted,
                  )
                  Text(
                    text = "${if (sub.status == "cancelling") "Ends" else "Renews"} ${formatSubDate(sub.expiresAtMs)}",
                    fontSize = 11.5.sp,
                    color = if (sub.status == "cancelling") GoldAccent else onMuted,
                  )
                }
                if (sub.status == "active") {
                  OutlinedButton(
                    onClick = { pendingUnsubTarget = sub },
                    shape = CircleShape,
                    border = BorderStroke(1.dp, accentRed.copy(alpha = 0.6f)),
                    modifier = Modifier
                      .height(48.dp)
                      .testTag("my_sub_unsubscribe_${sub.subscriptionId}"),
                  ) {
                    Text("Unsubscribe", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentRed)
                  }
                } else {
                  Surface(shape = CircleShape, color = cardBorder) {
                    Text(
                      text = sub.status.replaceFirstChar { it.uppercase() },
                      fontSize = 11.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = onMuted,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                  }
                }
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }

  pendingUnsubTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingUnsubTarget = null },
      containerColor = cardBg,
      title = { Text("Unsubscribe?", color = onSurface, fontWeight = FontWeight.Bold) },
      text = {
        Text(
          "Your access to ${target.creatorName.ifBlank { target.creatorUsername }} stays active until ${formatSubDate(target.expiresAtMs)}.",
          color = onMuted,
        )
      },
      confirmButton = {
        Surface(
          onClick = {
            onUnsubscribe(target.subscriptionId)
            pendingUnsubTarget = null
          },
          shape = CircleShape,
          color = accentRed,
          modifier = Modifier.height(48.dp),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text("Unsubscribe", color = Color.White, fontWeight = FontWeight.Bold)
          }
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingUnsubTarget = null }) {
          Text("Keep", color = onSurface)
        }
      },
    )
  }
}

@Composable
private fun OwnerStatColumn(
  icon: @Composable () -> Unit,
  value: String,
  label: String,
  onSurface: Color,
  onMuted: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(horizontal = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    icon()
    Text(
      text = value,
      fontSize = 19.sp,
      fontWeight = FontWeight.Bold,
      color = onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = label,
      fontSize = 12.sp,
      color = onMuted,
      maxLines = 1,
    )
  }
}

@Composable
private fun SubscriberItemCard(
  row: CreatorSubscriberRow,
  cardBg: Color,
  cardBorder: Color,
  accentRed: Color,
  onSurface: Color,
  onMuted: Color,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = cardBg,
    border = BorderStroke(1.dp, cardBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      AvatarCircle(url = row.avatarUrl, name = row.fullName, modifier = Modifier.size(46.dp))
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = row.fullName.ifBlank { row.username },
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "@${row.username} · ${if (row.planCycle == SubscriptionPlanCycle.ANNUAL) "Annual" else "Monthly"}",
          fontSize = 12.5.sp,
          color = onMuted,
        )
      }
      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = row.paidFormatted,
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Bold,
          color = onSurface,
        )
        Text(
          text = "Exp ${formatSubDate(row.expiresAtMs)}",
          fontSize = 11.5.sp,
          color = if (row.status == "active") accentRed else onMuted,
        )
      }
    }
  }
}

@Composable
private fun GoalEditorCard(
  state: OwnerSubscriptionUiState,
  cardBg: Color,
  cardBorder: Color,
  pillTrack: Color,
  accentRed: Color,
  onSurface: Color,
  onMuted: Color,
  onSaveGoal: (monthlyKes: Long, annualKes: Long, subscriberGoal: Long) -> Unit,
) {
  val initialMonthly = (state.hub.goal.monthlyAmountKesMinor / 100L).coerceIn(50L, 50_000L)
  val initialAnnual = (state.hub.goal.annualAmountKesMinor / 100L).coerceIn(50L, 50_000L)
  val initialTarget = state.hub.goal.subscriberGoal.coerceAtLeast(0L)

  var monthlyText by remember(state.hub.goal.updatedAtMs) { mutableStateOf(initialMonthly.toString()) }
  var annualText by remember(state.hub.goal.updatedAtMs) { mutableStateOf(initialAnnual.toString()) }
  var goalTargetText by remember(state.hub.goal.updatedAtMs) {
    mutableStateOf(if (initialTarget > 0L) initialTarget.toString() else "100")
  }
  var customSelected by remember(state.hub.goal.updatedAtMs) {
    mutableStateOf(initialMonthly.toInt() !in SubscriptionDefaults.PRESET_MONTHLY_KES_AMOUNTS)
  }
  var validationError by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(monthlyText, annualText) {
    validationError = null
  }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = cardBg,
    border = BorderStroke(1.dp, cardBorder),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("subscription_goals_editor"),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = "Subscription Goal & Pricing",
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = onSurface,
      )

      Text(text = "Monthly Price (KES)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = onMuted)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        SubscriptionDefaults.PRESET_MONTHLY_KES_AMOUNTS.forEach { preset ->
          val active = !customSelected && monthlyText == preset.toString()
          Surface(
            onClick = {
              customSelected = false
              monthlyText = preset.toString()
            },
            shape = CircleShape,
            color = if (active) accentRed else pillTrack,
            border = BorderStroke(1.dp, if (active) accentRed else cardBorder),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("goal_preset_$preset"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = "KES $preset",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (active) Color.White else onSurface,
                maxLines = 1,
              )
            }
          }
        }
        Surface(
          onClick = { customSelected = true },
          shape = CircleShape,
          color = if (customSelected) accentRed else pillTrack,
          border = BorderStroke(1.dp, if (customSelected) accentRed else cardBorder),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("goal_preset_custom"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = "Custom",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold,
              color = if (customSelected) Color.White else onSurface,
              maxLines = 1,
            )
          }
        }
      }

      if (customSelected) {
        OutlinedTextField(
          value = monthlyText,
          onValueChange = { monthlyText = it.filter(Char::isDigit).take(5) },
          label = { Text("Custom monthly (KES 50 – 50,000)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("goal_custom_monthly_input"),
        )
      }

      OutlinedTextField(
        value = annualText,
        onValueChange = { annualText = it.filter(Char::isDigit).take(5) },
        label = { Text("Annual price (KES 50 – 50,000)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("goal_annual_input"),
      )

      OutlinedTextField(
        value = goalTargetText,
        onValueChange = { goalTargetText = it.filter(Char::isDigit).take(7) },
        label = { Text("Subscriber goal") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("goal_subscriber_target_input"),
      )

      validationError?.let {
        Text(text = it, color = accentRed, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
      }

      Surface(
        onClick = {
          val m = monthlyText.toLongOrNull()
          val a = annualText.toLongOrNull()
          val target = goalTargetText.toLongOrNull() ?: 0L
          when {
            m == null || m < 50L || m > 50_000L -> validationError = "Monthly price must be between KES 50 and KES 50,000."
            a == null || a < 50L || a > 50_000L -> validationError = "Annual price must be between KES 50 and KES 50,000."
            target < 0L -> validationError = "Subscriber goal must be zero or higher."
            else -> onSaveGoal(m, a, target)
          }
        },
        enabled = !state.isSavingGoal,
        shape = CircleShape,
        color = accentRed,
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("goal_save_button"),
      ) {
        Box(contentAlignment = Alignment.Center) {
          if (state.isSavingGoal) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
          } else {
            Text(text = "Save Goal", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
          }
        }
      }
    }
  }
}

@Composable
private fun SubscriptionAnalyticsSection(
  range: SubscriptionAnalyticsRange,
  data: SubscriptionAnalyticsData?,
  isLoading: Boolean,
  cardBg: Color,
  cardBorder: Color,
  pillTrack: Color,
  accentRed: Color,
  onSurface: Color,
  onMuted: Color,
  onSelectRange: (SubscriptionAnalyticsRange) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      SubscriptionAnalyticsRange.entries.forEach { item ->
        val selected = item == range
        Surface(
          onClick = { onSelectRange(item) },
          shape = CircleShape,
          color = if (selected) accentRed else pillTrack,
          border = BorderStroke(1.dp, if (selected) accentRed else cardBorder),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("analytics_range_${item.apiKey}"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = item.label,
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold,
              color = if (selected) Color.White else onMuted,
            )
          }
        }
      }
    }

    if (isLoading && data == null) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 36.dp),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator(color = accentRed)
      }
    } else if (data != null) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "Earnings Trend",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = onSurface,
          )
          Text(
            text = data.totalEarningsFormatted,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = onSurface,
          )
          Canvas(
            modifier = Modifier
              .fillMaxWidth()
              .height(140.dp),
          ) {
            val pts = data.series
            if (pts.isEmpty()) return@Canvas
            val maxVal = (pts.maxOfOrNull { it.earningsKesMinor } ?: 0L).coerceAtLeast(100L)
            val stepX = if (pts.size > 1) size.width / (pts.size - 1) else size.width
            val line = Path()
            val fill = Path()
            pts.forEachIndexed { idx, pt ->
              val x = idx * stepX
              val frac = pt.earningsKesMinor.toFloat() / maxVal.toFloat()
              val y = size.height - (frac * (size.height * 0.85f)) - 8f
              if (idx == 0) {
                line.moveTo(x, y)
                fill.moveTo(x, size.height)
                fill.lineTo(x, y)
              } else {
                line.lineTo(x, y)
                fill.lineTo(x, y)
              }
            }
            fill.lineTo(size.width, size.height)
            fill.close()
            drawPath(
              fill,
              brush = Brush.verticalGradient(listOf(accentRed.copy(alpha = 0.35f), Color.Transparent)),
              style = Fill,
            )
            drawPath(
              line,
              color = accentRed,
              style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawLine(
              color = cardBorder,
              start = Offset(0f, size.height - 1f),
              end = Offset(size.width, size.height - 1f),
              strokeWidth = 2f,
            )
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MiniStat("Monthly", data.monthlyEarningsFormatted, onSurface, onMuted)
            MiniStat("Annual", data.annualEarningsFormatted, onSurface, onMuted)
            MiniStat("Renewals", data.renewalsCount.toString(), onSurface, onMuted)
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MiniStat("Active", data.activeCount.toString(), onSurface, onMuted)
            MiniStat("Cancelling", data.cancellingCount.toString(), onSurface, onMuted)
            MiniStat("Expired", data.expiredCount.toString(), onSurface, onMuted)
          }
        }
      }
    }
  }
}

@Composable
private fun MiniStat(label: String, value: String, onSurface: Color, onMuted: Color) {
  Column(horizontalAlignment = Alignment.Start) {
    Text(text = label, fontSize = 11.5.sp, color = onMuted)
    Text(text = value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = onSurface)
  }
}

@Composable
internal fun AvatarCircle(url: String, name: String, modifier: Modifier = Modifier) {
  Box(
    modifier = modifier
      .clip(CircleShape)
      .background(Color(0xFF2B2F3B)),
    contentAlignment = Alignment.Center,
  ) {
    if (url.isNotBlank()) {
      AsyncImage(
        model = url,
        contentDescription = name.ifBlank { "Avatar" },
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Text(
        text = name.trim().firstOrNull()?.uppercase() ?: "?",
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
      )
    }
  }
}

internal fun formatSubDate(epochMs: Long): String {
  if (epochMs <= 0L) return "—"
  return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(epochMs))
}
