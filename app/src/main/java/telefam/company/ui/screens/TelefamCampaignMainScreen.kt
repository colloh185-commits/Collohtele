package telefam.company.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.text.NumberFormat
import java.util.Locale
import telefam.company.core.CampaignContentSelectionItem
import telefam.company.core.CampaignContentSource
import telefam.company.core.CampaignFlowUiState
import telefam.company.core.CampaignGoalType
import telefam.company.core.CampaignTierModel
import telefam.company.ui.components.CampaignGoalLucideIcon
import telefam.company.ui.components.CampaignHeroSendBadge
import telefam.company.ui.components.CampaignHistoryLucideIcon
import telefam.company.ui.theme.LocalTelefamDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelefamCampaignMainScreen(
  state: CampaignFlowUiState,
  onBack: () -> Unit,
  onOpenMyCampaigns: () -> Unit,
  onSelectGoal: (CampaignGoalType) -> Unit,
  onSelectContentSource: (CampaignContentSource) -> Unit,
  onTogglePost: (String) -> Unit,
  onToggleSeries: (String) -> Unit,
  onPasteUrlChange: (String) -> Unit,
  onAddPastedUrl: () -> Unit,
  onRemovePastedUrl: (String) -> Unit,
  onOpenContentViewer: () -> Unit,
  onDismissContentViewer: () -> Unit,
  onOpenCreateSeries: () -> Unit,
  onDismissCreateSeries: () -> Unit,
  onCreateSeriesSubmit: (String, String) -> Unit,
  onSelectTier: (String) -> Unit,
  onContinue: () -> Unit,
) {
  BackHandler(enabled = true) { onBack() }

  val isDark = LocalTelefamDarkTheme.current
  val screenBg = if (isDark) Color(0xFF0A0B0E) else Color(0xFFF3F5F9)
  val cardBg = if (isDark) Color(0xFF14161D) else Color.White
  val cardBorder = if (isDark) Color(0xFF252833) else Color(0xFFE2E6EF)
  val tileBg = if (isDark) Color(0xFF181B22) else Color(0xFFF6F8FC)
  val accentRed = Color(0xFFE60023)
  val onSurface = if (isDark) Color(0xFFF5F6FA) else Color(0xFF111318)
  val onMuted = if (isDark) Color(0xFF9EA4B3) else Color(0xFF636A79)

  val count = state.selectedItemCount
  val activeTier = state.selectedTier
  val displayUnit = state.quote?.unitDisplayFormatted ?: activeTier.displayFormatted
  val displayTotal = state.quote?.totalDisplayFormatted
    ?: if (count > 0) "${count} × ${activeTier.displayFormatted}" else activeTier.displayFormatted
  val viewsMin = state.quote?.targetViewsMin ?: (activeTier.targetViewsMin * count.coerceAtLeast(1))
  val viewsMax = state.quote?.targetViewsMax ?: (activeTier.targetViewsMax * count.coerceAtLeast(1))

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(screenBg)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    // Top bar matching screenshot + My Campaigns shortcut
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("campaign_back_button")) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = onSurface)
      }
      Text(
        text = "Create campaign",
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = onSurface,
        modifier = Modifier.weight(1f),
      )
      IconButton(
        onClick = onOpenMyCampaigns,
        modifier = Modifier.testTag("campaign_my_list_button"),
      ) {
        CampaignHistoryLucideIcon(tint = onSurface, size = 22.dp)
      }
    }

    LazyColumn(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .testTag("campaign_main_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Hero Banner
      item(key = "hero") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          CampaignHeroSendBadge(badgeColor = accentRed)
          Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
              text = "Promote on Telefam",
              fontSize = 19.sp,
              fontWeight = FontWeight.Bold,
              color = onSurface,
            )
            Text(
              text = "Grow your content, reach more people",
              fontSize = 13.5.sp,
              color = onMuted,
            )
          }
        }
      }

      // Campaign Goal 3-column grid (10 goals matching screenshot)
      item(key = "goals_card") {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = cardBg,
          border = BorderStroke(1.dp, cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Campaign Goal",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = onSurface,
              )
              Text(
                text = "What do you want to achieve?",
                fontSize = 12.5.sp,
                color = onMuted,
              )
            }

            val rows = remember { CampaignGoalType.entries.chunked(3) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              rows.forEach { rowGoals ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  rowGoals.forEach { goal ->
                    GoalGridTile(
                      goal = goal,
                      selected = state.selectedGoal == goal,
                      tileBg = tileBg,
                      cardBorder = cardBorder,
                      accentRed = accentRed,
                      onSurface = onSurface,
                      modifier = Modifier.weight(1f),
                      onClick = { onSelectGoal(goal) },
                    )
                  }
                  repeat(3 - rowGoals.size) {
                    Spacer(modifier = Modifier.weight(1f))
                  }
                }
              }
            }
          }
        }
      }

      // Select Content section
      item(key = "content_section") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Select Content",
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
              color = onSurface,
            )
            Text(
              text = "Choose what to promote",
              fontSize = 12.5.sp,
              color = onMuted,
            )
          }

          // Segmented pill tabs: Your Posts | Series | Paste Link
          Surface(
            shape = CircleShape,
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            ) {
              CampaignContentSource.entries.forEach { src ->
                val active = state.contentSource == src
                val bg by animateColorAsState(if (active) accentRed else Color.Transparent, label = "src_bg")
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable { onSelectContentSource(src) }
                    .testTag("campaign_source_${src.apiValue}"),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = src.label,
                    fontSize = 13.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) Color.White else onMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }

          // Selected Preview Strip (matching screenshot thumbnail row + overflow + count + View)
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              val previewItems = state.selectedPreviewItems
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                if (previewItems.isEmpty()) {
                  Text(
                    text = when (state.contentSource) {
                      CampaignContentSource.POSTS -> "Tap posts below to add"
                      CampaignContentSource.SERIES -> "Select or create a Series"
                      CampaignContentSource.PASTE_LINK -> "Paste an HTTPS link below"
                    },
                    fontSize = 13.sp,
                    color = onMuted,
                    modifier = Modifier.weight(1f),
                  )
                } else {
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                  ) {
                    previewItems.take(3).forEach { item ->
                      SelectedThumbTile(item = item, tileBg = tileBg, cardBorder = cardBorder, accentRed = accentRed)
                    }
                    if (previewItems.size > 3) {
                      Box(
                        modifier = Modifier
                          .size(52.dp)
                          .clip(RoundedCornerShape(12.dp))
                          .background(if (isDark) Color(0xFF0E1015) else Color(0xFFE9EDF4))
                          .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                          .clickable(onClick = onOpenContentViewer),
                        contentAlignment = Alignment.Center,
                      ) {
                        Text(
                          text = "+${previewItems.size - 3}",
                          fontSize = 13.sp,
                          fontWeight = FontWeight.Bold,
                          color = onSurface,
                        )
                      }
                    }
                  }
                }
                Box(
                  modifier = Modifier
                    .width(1.dp)
                    .height(42.dp)
                    .background(cardBorder),
                )
                Column(
                  modifier = Modifier
                    .clickable(onClick = onOpenContentViewer)
                    .padding(horizontal = 6.dp)
                    .testTag("campaign_view_selected_button"),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = "$count ${if (count == 1) "item" else "items"} selected",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = onSurface,
                  )
                  Text(
                    text = "View",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentRed,
                  )
                }
              }

              // Inline quick picker per active source tab
              when (state.contentSource) {
                CampaignContentSource.POSTS -> {
                  if (state.availablePosts.isEmpty()) {
                    Text(
                      text = "No posts yet. Switch to Paste Link to promote a URL.",
                      fontSize = 12.sp,
                      color = onMuted,
                    )
                  } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      items(state.availablePosts, key = { it.postId }) { post ->
                        val picked = post.postId in state.selectedPostIds
                        Box(
                          modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                              width = if (picked) 2.dp else 1.dp,
                              color = if (picked) accentRed else cardBorder,
                              shape = RoundedCornerShape(12.dp),
                            )
                            .background(tileBg)
                            .clickable { onTogglePost(post.postId) }
                            .testTag("campaign_post_pick_${post.postId}"),
                        ) {
                          if (post.thumbnailUrl.isNotBlank()) {
                            AsyncImage(
                              model = post.thumbnailUrl,
                              contentDescription = post.title,
                              contentScale = ContentScale.Crop,
                              modifier = Modifier.fillMaxSize(),
                            )
                          } else {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                              Text(
                                text = post.title.take(2).uppercase(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = onMuted,
                              )
                            }
                          }
                          if (picked) {
                            Box(
                              modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(accentRed),
                              contentAlignment = Alignment.Center,
                            ) {
                              Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            }
                          }
                        }
                      }
                    }
                  }
                }

                CampaignContentSource.SERIES -> {
                  if (state.mySeries.isEmpty()) {
                    OutlinedButton(
                      onClick = onOpenCreateSeries,
                      shape = CircleShape,
                      border = BorderStroke(1.dp, accentRed),
                      modifier = Modifier
                        .height(48.dp)
                        .testTag("campaign_create_series_button"),
                    ) {
                      Icon(Icons.Default.Add, contentDescription = null, tint = accentRed, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(6.dp))
                      Text("Create Series", color = accentRed, fontWeight = FontWeight.Bold)
                    }
                  } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      items(state.mySeries, key = { it.seriesId }) { ser ->
                        val picked = ser.seriesId in state.selectedSeriesIds
                        Surface(
                          onClick = { onToggleSeries(ser.seriesId) },
                          shape = RoundedCornerShape(12.dp),
                          color = if (picked) accentRed.copy(alpha = 0.14f) else tileBg,
                          border = BorderStroke(if (picked) 1.5.dp else 1.dp, if (picked) accentRed else cardBorder),
                          modifier = Modifier.height(48.dp),
                        ) {
                          Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                          ) {
                            Text(ser.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
                            Text("(${ser.episodeCount})", fontSize = 12.sp, color = onMuted)
                          }
                        }
                      }
                      item {
                        Surface(
                          onClick = onOpenCreateSeries,
                          shape = RoundedCornerShape(12.dp),
                          color = tileBg,
                          border = BorderStroke(1.dp, cardBorder),
                          modifier = Modifier.height(48.dp),
                        ) {
                          Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                          ) {
                            Icon(Icons.Default.Add, contentDescription = "New Series", tint = accentRed, modifier = Modifier.size(18.dp))
                          }
                        }
                      }
                    }
                  }
                }

                CampaignContentSource.PASTE_LINK -> {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    OutlinedTextField(
                      value = state.pasteUrlDraft,
                      onValueChange = onPasteUrlChange,
                      placeholder = { Text("https://...", fontSize = 13.sp) },
                      singleLine = true,
                      modifier = Modifier
                        .weight(1f)
                        .testTag("campaign_paste_link_input"),
                    )
                    Surface(
                      onClick = onAddPastedUrl,
                      shape = RoundedCornerShape(12.dp),
                      color = accentRed,
                      modifier = Modifier
                        .height(50.dp)
                        .testTag("campaign_add_link_button"),
                    ) {
                      Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text("Add", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      // Choose Tier — 5 admin-editable target & pricing tiers (A–E)
      item(key = "tiers_section") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Choose Tier",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = onSurface,
              )
              Text(
                text = "Per item · multiplies when selecting more",
                fontSize = 12.sp,
                color = onMuted,
              )
            }
            if (state.isLoadingTiers || state.isLoadingQuote) {
              CircularProgressIndicator(color = accentRed, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            }
          }

          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.testTag("campaign_tier_row"),
          ) {
            items(state.tiers, key = { it.code }) { tier ->
              CampaignTierCard(
                tier = tier,
                selected = tier.code == state.selectedTierCode,
                cardBg = cardBg,
                cardBorder = cardBorder,
                accentRed = accentRed,
                onSurface = onSurface,
                onMuted = onMuted,
                onClick = { onSelectTier(tier.code) },
              )
            }
          }
        }
      }

      if (!state.errorMessage.isNullOrBlank()) {
        item(key = "err") {
          Text(
            text = state.errorMessage,
            color = accentRed,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
          )
        }
      }

      item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    // Sticky total + Continue CTA bar
    Surface(
      color = cardBg,
      border = BorderStroke(1.dp, cardBorder),
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding(),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = if (count > 1) "$count × $displayUnit" else "Tier ${activeTier.code} · ${activeTier.label}",
              fontSize = 12.sp,
              color = onMuted,
            )
            Text(
              text = "${formatCompactNum(viewsMin)}–${formatCompactNum(viewsMax)} target views",
              fontSize = 12.sp,
              color = onSurface,
              fontWeight = FontWeight.Medium,
            )
          }
          Text(
            text = displayTotal,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = onSurface,
            modifier = Modifier.testTag("campaign_live_total"),
          )
        }

        Surface(
          onClick = onContinue,
          enabled = count > 0,
          shape = CircleShape,
          color = if (count > 0) accentRed else accentRed.copy(alpha = 0.42f),
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("campaign_continue_button"),
        ) {
          Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Continue", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White)
          }
        }
      }
    }
  }

  // Content Viewer Bottom Sheet
  if (state.showContentViewerSheet) {
    ModalBottomSheet(
      onDismissRequest = onDismissContentViewer,
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = cardBg,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Selected Content (${state.selectedItemCount})",
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = onSurface,
        )
        if (state.selectedPreviewItems.isEmpty()) {
          Text("No items selected yet.", fontSize = 13.5.sp, color = onMuted)
        } else {
          state.selectedPreviewItems.forEach { item ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(tileBg)
                .padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              SelectedThumbTile(item = item, tileBg = cardBg, cardBorder = cardBorder, accentRed = accentRed)
              Text(
                text = item.title.ifBlank { item.externalUrl },
                fontSize = 13.sp,
                color = onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              IconButton(
                onClick = {
                  when (item.itemKind) {
                    "post" -> onTogglePost(item.postId)
                    "series" -> onToggleSeries(item.seriesId)
                    "external_url" -> onRemovePastedUrl(item.externalUrl)
                  }
                },
              ) {
                Icon(Icons.Default.Delete, contentDescription = "Remove", tint = accentRed)
              }
            }
          }
        }
        Spacer(Modifier.height(20.dp))
      }
    }
  }

  // Quick Create Series Bottom Sheet
  if (state.showCreateSeriesSheet) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    ModalBottomSheet(
      onDismissRequest = onDismissCreateSeries,
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = cardBg,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text("New Series", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = onSurface)
        OutlinedTextField(
          value = title,
          onValueChange = { title = it.take(80) },
          label = { Text("Series title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("series_title_input"),
        )
        OutlinedTextField(
          value = desc,
          onValueChange = { desc = it.take(240) },
          label = { Text("Description (optional)") },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onDismissCreateSeries) {
            Text("Cancel", color = onMuted)
          }
          Spacer(Modifier.width(8.dp))
          Surface(
            onClick = { if (title.isNotBlank()) onCreateSeriesSubmit(title.trim(), desc.trim()) },
            enabled = title.isNotBlank() && !state.isCreatingSeries,
            shape = CircleShape,
            color = accentRed,
            modifier = Modifier.height(48.dp).testTag("series_save_button"),
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 20.dp)) {
              if (state.isCreatingSeries) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
              } else {
                Text("Create", color = Color.White, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
        Spacer(Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun GoalGridTile(
  goal: CampaignGoalType,
  selected: Boolean,
  tileBg: Color,
  cardBorder: Color,
  accentRed: Color,
  onSurface: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val borderCol by animateColorAsState(if (selected) accentRed else cardBorder, label = "goal_border")
  Box(modifier = modifier) {
    Surface(
      onClick = onClick,
      shape = RoundedCornerShape(16.dp),
      color = if (selected) accentRed.copy(alpha = 0.08f) else tileBg,
      border = BorderStroke(if (selected) 2.dp else 1.dp, borderCol),
      modifier = Modifier
        .fillMaxWidth()
        .height(86.dp)
        .testTag("campaign_goal_${goal.apiValue}"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        CampaignGoalLucideIcon(goal = goal, tint = onSurface, size = 24.dp)
        Spacer(Modifier.height(8.dp))
        Text(
          text = goal.label,
          fontSize = 11.5.sp,
          lineHeight = 14.sp,
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          color = onSurface,
          textAlign = TextAlign.Center,
          maxLines = 2,
        )
      }
    }
    if (selected) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .offset(x = (-4).dp, y = 4.dp)
          .size(20.dp)
          .clip(CircleShape)
          .background(accentRed),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
      }
    }
  }
}

@Composable
private fun CampaignTierCard(
  tier: CampaignTierModel,
  selected: Boolean,
  cardBg: Color,
  cardBorder: Color,
  accentRed: Color,
  onSurface: Color,
  onMuted: Color,
  onClick: () -> Unit,
) {
  val borderCol by animateColorAsState(if (selected) accentRed else cardBorder, label = "tier_border")
  Box {
    Surface(
      onClick = onClick,
      shape = RoundedCornerShape(16.dp),
      color = if (selected) accentRed.copy(alpha = 0.10f) else cardBg,
      border = BorderStroke(if (selected) 2.dp else 1.dp, borderCol),
      modifier = Modifier
        .width(150.dp)
        .testTag("campaign_tier_${tier.code}"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = "${tier.code} · ${tier.label}",
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = onSurface,
        )
        Text(
          text = tier.displayFormatted,
          fontSize = 15.5.sp,
          fontWeight = FontWeight.Bold,
          color = if (selected) accentRed else onSurface,
        )
        Spacer(Modifier.height(2.dp))
        Text(
          text = "Views: ${formatCompactNum(tier.targetViewsMin)}–${formatCompactNum(tier.targetViewsMax)}",
          fontSize = 11.sp,
          color = onMuted,
        )
        Text(
          text = "Impr: ${formatCompactNum(tier.targetImpressionsMin)}–${formatCompactNum(tier.targetImpressionsMax)}",
          fontSize = 11.sp,
          color = onMuted,
        )
        Text(
          text = "Likes/Cmt: ${formatCompactNum(tier.targetEngagementMin)}–${formatCompactNum(tier.targetEngagementMax)}",
          fontSize = 11.sp,
          color = onMuted,
        )
      }
    }
    if (selected) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .offset(x = (-6).dp, y = 6.dp)
          .size(18.dp)
          .clip(CircleShape)
          .background(accentRed),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
      }
    }
  }
}

@Composable
private fun SelectedThumbTile(
  item: CampaignContentSelectionItem,
  tileBg: Color,
  cardBorder: Color,
  accentRed: Color,
) {
  Box(
    modifier = Modifier
      .size(52.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(tileBg)
      .border(1.dp, cardBorder, RoundedCornerShape(12.dp)),
    contentAlignment = Alignment.Center,
  ) {
    if (item.thumbnailUrl.isNotBlank()) {
      AsyncImage(
        model = item.thumbnailUrl,
        contentDescription = item.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Text(
        text = if (item.itemKind == "external_url") "URL" else item.title.take(2).uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = accentRed,
      )
    }
  }
}

internal fun formatCompactNum(v: Long): String =
  NumberFormat.getIntegerInstance(Locale.US).format(v)
