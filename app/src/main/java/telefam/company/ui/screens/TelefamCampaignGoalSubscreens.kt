package telefam.company.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import telefam.company.core.CampaignFlowUiState
import telefam.company.core.CampaignFormField
import telefam.company.core.CampaignGoalConfig
import telefam.company.core.CampaignGoalType
import telefam.company.ui.components.CampaignGoalLucideIcon
import telefam.company.ui.theme.LocalTelefamDarkTheme

@Composable
fun TelefamCampaignGoalSubscreen(
  state: CampaignFlowUiState,
  onBack: () -> Unit,
  onUpdateConfig: (CampaignGoalConfig) -> Unit,
  onUpdateDuration: (Int) -> Unit,
  onOpenCreateSeries: () -> Unit,
  onSaveAndReview: () -> Unit,
) {
  BackHandler(enabled = true) { onBack() }

  val isDark = LocalTelefamDarkTheme.current
  val screenBg = if (isDark) Color(0xFF0A0B0E) else Color(0xFFF3F5F9)
  val cardBg = if (isDark) Color(0xFF14161D) else Color.White
  val cardBorder = if (isDark) Color(0xFF252833) else Color(0xFFE2E6EF)
  val accentRed = Color(0xFFE60023)
  val onSurface = if (isDark) Color(0xFFF5F6FA) else Color(0xFF111318)
  val onMuted = if (isDark) Color(0xFF9EA4B3) else Color(0xFF636A79)

  val goal = state.selectedGoal
  val cfg = state.goalConfig
  val count = state.selectedItemCount.coerceAtLeast(1)
  val tier = state.selectedTier
  val vMin = state.quote?.targetViewsMin ?: (tier.targetViewsMin * count)
  val vMax = state.quote?.targetViewsMax ?: (tier.targetViewsMax * count)
  val iMin = state.quote?.targetImpressionsMin ?: (tier.targetImpressionsMin * count)
  val iMax = state.quote?.targetImpressionsMax ?: (tier.targetImpressionsMax * count)
  val eMin = state.quote?.targetEngagementMin ?: (tier.targetEngagementMin * count)
  val eMax = state.quote?.targetEngagementMax ?: (tier.targetEngagementMax * count)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(screenBg)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack, modifier = Modifier.testTag("campaign_subscreen_back")) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = onSurface)
      }
      CampaignGoalLucideIcon(goal = goal, tint = accentRed, size = 22.dp)
      Spacer(Modifier.width(10.dp))
      Text(
        text = goal.displaySingleLine,
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        color = onSurface,
      )
    }

    LazyColumn(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .testTag("campaign_goal_subscreen_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Estimated Target Summary Card (scaled by selected items)
      item(key = "target_summary") {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = cardBg,
          border = BorderStroke(1.dp, cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            TargetStatCol("Views", "${formatCompactNum(vMin)}–${formatCompactNum(vMax)}", onSurface, onMuted)
            TargetStatCol("Impressions", "${formatCompactNum(iMin)}–${formatCompactNum(iMax)}", onSurface, onMuted)
            TargetStatCol("Likes & Cmt", "${formatCompactNum(eMin)}–${formatCompactNum(eMax)}", onSurface, onMuted)
          }
        }
      }

      // Dedicated Goal Fields
      item(key = "goal_fields") {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = cardBg,
          border = BorderStroke(1.dp, cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            when (goal) {
              CampaignGoalType.VIDEO_VIEWS -> {
                Text("Delivery Pacing", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = onSurface)
                ChoiceChipRow(
                  options = listOf("standard" to "Standard", "boost" to "Boost"),
                  selected = cfg.deliveryPacing,
                  accentRed = accentRed,
                  cardBorder = cardBorder,
                  onSurface = onSurface,
                  onSelect = { onUpdateConfig(cfg.copy(deliveryPacing = it)) },
                )
                ToggleOptionRow(
                  label = "Skip viewers who already watched",
                  checked = cfg.skipIfWatched,
                  onSurface = onSurface,
                  onCheckedChange = { onUpdateConfig(cfg.copy(skipIfWatched = it)) },
                )
              }

              CampaignGoalType.LIKES_COMMENTS -> {
                Text("Engagement Focus", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = onSurface)
                ChoiceChipRow(
                  options = listOf("balanced" to "Balanced", "likes" to "Likes", "comments" to "Comments"),
                  selected = cfg.engagementFocus,
                  accentRed = accentRed,
                  cardBorder = cardBorder,
                  onSurface = onSurface,
                  onSelect = { onUpdateConfig(cfg.copy(engagementFocus = it)) },
                )
                OutlinedTextField(
                  value = cfg.pinnedPrompt,
                  onValueChange = { onUpdateConfig(cfg.copy(pinnedPrompt = it.take(120))) },
                  label = { Text("Pinned question (optional)") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                ToggleOptionRow(
                  label = "Comment safety filter",
                  checked = cfg.commentFilter,
                  onSurface = onSurface,
                  onCheckedChange = { onUpdateConfig(cfg.copy(commentFilter = it)) },
                )
              }

              CampaignGoalType.FOLLOWERS -> {
                Text("Profile Highlight", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = onSurface)
                OutlinedTextField(
                  value = cfg.highlightLine,
                  onValueChange = { onUpdateConfig(cfg.copy(highlightLine = it.take(80))) },
                  label = { Text("Highlight line (optional)") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                Text("CTA: Follow", fontSize = 13.sp, color = onMuted)
              }

              CampaignGoalType.SERIES_FOLLOWERS -> {
                Text("Target Series", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = onSurface)
                if (state.mySeries.isEmpty()) {
                  OutlinedButton(
                    onClick = onOpenCreateSeries,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, accentRed),
                    modifier = Modifier.height(48.dp),
                  ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = accentRed, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Create Series", color = accentRed, fontWeight = FontWeight.Bold)
                  }
                } else {
                  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.mySeries, key = { it.seriesId }) { ser ->
                      val picked = cfg.targetSeriesId == ser.seriesId
                      Surface(
                        onClick = { onUpdateConfig(cfg.copy(targetSeriesId = ser.seriesId)) },
                        shape = CircleShape,
                        color = if (picked) accentRed else Color.Transparent,
                        border = BorderStroke(1.dp, if (picked) accentRed else cardBorder),
                        modifier = Modifier.height(44.dp),
                      ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                          Text(ser.title, color = if (picked) Color.White else onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                      }
                    }
                  }
                }
                ToggleOptionRow(
                  label = "Start viewers at Episode 1",
                  checked = cfg.startFromEpisode1,
                  onSurface = onSurface,
                  onCheckedChange = { onUpdateConfig(cfg.copy(startFromEpisode1 = it)) },
                )
              }

              CampaignGoalType.GET_SALES -> {
                Text("Product Destination", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = onSurface)
                OutlinedTextField(
                  value = cfg.destinationUrl,
                  onValueChange = { onUpdateConfig(cfg.copy(destinationUrl = it)) },
                  label = { Text("HTTPS product link") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("goal_sales_url_input"),
                )
                OutlinedTextField(
                  value = cfg.productName,
                  onValueChange = { onUpdateConfig(cfg.copy(productName = it.take(80))) },
                  label = { Text("Product name") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                  OutlinedTextField(
                    value = cfg.productPrice,
                    onValueChange = { onUpdateConfig(cfg.copy(productPrice = it.take(32))) },
                    label = { Text("Price (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                  )
                  OutlinedTextField(
                    value = cfg.promoCode,
                    onValueChange = { onUpdateConfig(cfg.copy(promoCode = it.take(32))) },
                    label = { Text("Promo code") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                  )
                }
                ChoiceChipRow(
                  options = listOf("Shop Now" to "Shop Now", "Buy Now" to "Buy Now", "Order Now" to "Order Now"),
                  selected = cfg.ctaLabel.ifBlank { "Shop Now" },
                  accentRed = accentRed,
                  cardBorder = cardBorder,
                  onSurface = onSurface,
                  onSelect = { onUpdateConfig(cfg.copy(ctaLabel = it)) },
                )
              }

              CampaignGoalType.APP_INSTALLS -> {
                Text("App Store Links", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = onSurface)
                OutlinedTextField(
                  value = cfg.appName,
                  onValueChange = { onUpdateConfig(cfg.copy(appName = it.take(60))) },
                  label = { Text("App name") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("goal_app_name_input"),
                )
                OutlinedTextField(
                  value = cfg.playStoreUrl,
                  onValueChange = { onUpdateConfig(cfg.copy(playStoreUrl = it)) },
                  label = { Text("Google Play URL (play.google.com)") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                  value = cfg.appStoreUrl,
                  onValueChange = { onUpdateConfig(cfg.copy(appStoreUrl = it)) },
                  label = { Text("App Store URL (apps.apple.com)") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                ChoiceChipRow(
                  options = listOf("Install" to "Install", "Download" to "Download", "Get App" to "Get App"),
                  selected = cfg.ctaLabel.ifBlank { "Install" },
                  accentRed = accentRed,
                  cardBorder = cardBorder,
                  onSurface = onSurface,
                  onSelect = { onUpdateConfig(cfg.copy(ctaLabel = it)) },
                )
              }

              CampaignGoalType.WEBSITE_TRAFFIC -> {
                Text("Website Destination", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = onSurface)
                OutlinedTextField(
                  value = cfg.destinationUrl,
                  onValueChange = { onUpdateConfig(cfg.copy(destinationUrl = it)) },
                  label = { Text("HTTPS website URL") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("goal_website_url_input"),
                )
                ChoiceChipRow(
                  options = listOf("Learn More" to "Learn More", "Visit Site" to "Visit Site", "Read More" to "Read More"),
                  selected = cfg.ctaLabel.ifBlank { "Learn More" },
                  accentRed = accentRed,
                  cardBorder = cardBorder,
                  onSurface = onSurface,
                  onSelect = { onUpdateConfig(cfg.copy(ctaLabel = it)) },
                )
                ToggleOptionRow(
                  label = "Append UTM campaign tracking",
                  checked = cfg.enableUtm,
                  onSurface = onSurface,
                  onCheckedChange = { onUpdateConfig(cfg.copy(enableUtm = it)) },
                )
              }

              CampaignGoalType.BOOKINGS -> {
                Text("Booking Mode", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = onSurface)
                ChoiceChipRow(
                  options = listOf("external_link" to "External Link", "in_app_form" to "In-App Form"),
                  selected = cfg.responseMode,
                  accentRed = accentRed,
                  cardBorder = cardBorder,
                  onSurface = onSurface,
                  onSelect = { onUpdateConfig(cfg.copy(responseMode = it)) },
                )
                OutlinedTextField(
                  value = cfg.serviceTitle,
                  onValueChange = { onUpdateConfig(cfg.copy(serviceTitle = it.take(80))) },
                  label = { Text("Service title") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                if (cfg.responseMode == "external_link") {
                  OutlinedTextField(
                    value = cfg.destinationUrl,
                    onValueChange = { onUpdateConfig(cfg.copy(destinationUrl = it)) },
                    label = { Text("HTTPS booking URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                  )
                } else {
                  OutlinedTextField(
                    value = cfg.availableSlots,
                    onValueChange = { onUpdateConfig(cfg.copy(availableSlots = it.take(160))) },
                    label = { Text("Available days / hours") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                  )
                  InlineFormFieldsEditor(
                    fields = cfg.formFields,
                    accentRed = accentRed,
                    onSurface = onSurface,
                    onMuted = onMuted,
                    onChange = { onUpdateConfig(cfg.copy(formFields = it)) },
                  )
                }
              }

              CampaignGoalType.APPLICATIONS_FORMS -> {
                Text("Form Mode", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = onSurface)
                ChoiceChipRow(
                  options = listOf("external_link" to "External Link", "in_app_form" to "In-App Form"),
                  selected = cfg.responseMode,
                  accentRed = accentRed,
                  cardBorder = cardBorder,
                  onSurface = onSurface,
                  onSelect = { onUpdateConfig(cfg.copy(responseMode = it)) },
                )
                OutlinedTextField(
                  value = cfg.formHeadline,
                  onValueChange = { onUpdateConfig(cfg.copy(formHeadline = it.take(80))) },
                  label = { Text("Form headline") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                if (cfg.responseMode == "external_link") {
                  OutlinedTextField(
                    value = cfg.destinationUrl,
                    onValueChange = { onUpdateConfig(cfg.copy(destinationUrl = it)) },
                    label = { Text("HTTPS form URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                  )
                } else {
                  InlineFormFieldsEditor(
                    fields = cfg.formFields,
                    accentRed = accentRed,
                    onSurface = onSurface,
                    onMuted = onMuted,
                    onChange = { onUpdateConfig(cfg.copy(formFields = it)) },
                  )
                  ToggleOptionRow(
                    label = "Require privacy consent",
                    checked = cfg.requireConsent,
                    onSurface = onSurface,
                    onCheckedChange = { onUpdateConfig(cfg.copy(requireConsent = it)) },
                  )
                }
              }

              CampaignGoalType.WHATSAPP_CALL -> {
                Text("Contact Channel", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = onSurface)
                ChoiceChipRow(
                  options = listOf("whatsapp" to "WhatsApp", "call" to "Call", "both" to "Both"),
                  selected = cfg.contactMode,
                  accentRed = accentRed,
                  cardBorder = cardBorder,
                  onSurface = onSurface,
                  onSelect = { onUpdateConfig(cfg.copy(contactMode = it)) },
                )
                OutlinedTextField(
                  value = cfg.phoneE164,
                  onValueChange = { onUpdateConfig(cfg.copy(phoneE164 = it.take(18))) },
                  label = { Text("Phone number (+254...)") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth().testTag("goal_whatsapp_phone_input"),
                )
                if (cfg.contactMode != "call") {
                  OutlinedTextField(
                    value = cfg.whatsAppMessage,
                    onValueChange = { onUpdateConfig(cfg.copy(whatsAppMessage = it.take(160))) },
                    label = { Text("Pre-filled WhatsApp message") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
                OutlinedTextField(
                  value = cfg.businessHours,
                  onValueChange = { onUpdateConfig(cfg.copy(businessHours = it.take(80))) },
                  label = { Text("Business hours (optional)") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }
          }
        }
      }

      // Common Audience & Duration card
      item(key = "duration_region") {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = cardBg,
          border = BorderStroke(1.dp, cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text("Duration & Audience", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = onSurface)
            ChoiceChipRow(
              options = listOf("3" to "3d", "5" to "5d", "7" to "7d", "14" to "14d", "30" to "30d"),
              selected = state.durationDays.toString(),
              accentRed = accentRed,
              cardBorder = cardBorder,
              onSurface = onSurface,
              onSelect = { onUpdateDuration(it.toIntOrNull() ?: 3) },
            )
            OutlinedTextField(
              value = cfg.targetRegion,
              onValueChange = { onUpdateConfig(cfg.copy(targetRegion = it.take(48))) },
              label = { Text("Target region (optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      if (!state.errorMessage.isNullOrBlank()) {
        item(key = "goal_err") {
          Text(state.errorMessage, color = accentRed, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
      }
      item { Spacer(Modifier.height(12.dp)) }
    }

    // Footer Review & Pay CTA
    Surface(
      color = cardBg,
      border = BorderStroke(1.dp, cardBorder),
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Column {
          Text("Total", fontSize = 11.5.sp, color = onMuted)
          Text(
            text = state.quote?.totalDisplayFormatted ?: tier.displayFormatted,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = onSurface,
          )
        }
        Surface(
          onClick = onSaveAndReview,
          enabled = !state.isSavingDraft,
          shape = CircleShape,
          color = accentRed,
          modifier = Modifier
            .weight(1f)
            .height(50.dp)
            .testTag("campaign_review_pay_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            if (state.isSavingDraft) {
              CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            } else {
              Text("Review & Pay", fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TargetStatCol(label: String, value: String, onSurface: Color, onMuted: Color) {
  Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(value, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = onSurface)
    Text(label, fontSize = 11.5.sp, color = onMuted)
  }
}

@Composable
private fun ChoiceChipRow(
  options: List<Pair<String, String>>,
  selected: String,
  accentRed: Color,
  cardBorder: Color,
  onSurface: Color,
  onSelect: (String) -> Unit,
) {
  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    items(options, key = { it.first }) { (key, label) ->
      val active = key == selected
      Surface(
        onClick = { onSelect(key) },
        shape = CircleShape,
        color = if (active) accentRed else Color.Transparent,
        border = BorderStroke(1.dp, if (active) accentRed else cardBorder),
        modifier = Modifier.height(44.dp),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
          Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) Color.White else onSurface,
          )
        }
      }
    }
  }
}

@Composable
private fun ToggleOptionRow(
  label: String,
  checked: Boolean,
  onSurface: Color,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(label, fontSize = 13.5.sp, color = onSurface, modifier = Modifier.weight(1f))
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@Composable
private fun InlineFormFieldsEditor(
  fields: List<CampaignFormField>,
  accentRed: Color,
  onSurface: Color,
  onMuted: Color,
  onChange: (List<CampaignFormField>) -> Unit,
) {
  var draftLabel by remember { mutableStateOf("") }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text("Form Fields (${fields.size}/6)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = onMuted)
    fields.forEachIndexed { idx, field ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("${field.label} · ${field.type}", fontSize = 13.sp, color = onSurface, modifier = Modifier.weight(1f))
        IconButton(onClick = { onChange(fields.filterIndexed { i, _ -> i != idx }) }) {
          Icon(Icons.Default.Delete, contentDescription = "Remove field", tint = accentRed)
        }
      }
    }
    if (fields.size < 6) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
          value = draftLabel,
          onValueChange = { draftLabel = it.take(40) },
          label = { Text("Add field label") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        Surface(
          onClick = {
            if (draftLabel.isNotBlank()) {
              val key = draftLabel.trim().lowercase().replace(" ", "_")
              onChange(fields + CampaignFormField(key = key, label = draftLabel.trim(), type = "text", required = true))
              draftLabel = ""
            }
          },
          shape = RoundedCornerShape(12.dp),
          color = accentRed,
          modifier = Modifier.height(48.dp),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
            Text("Add", color = Color.White, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}
