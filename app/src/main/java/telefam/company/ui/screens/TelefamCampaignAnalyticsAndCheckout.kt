package telefam.company.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import telefam.company.core.CampaignAnalyticsRange
import telefam.company.core.CampaignFlowUiState
import telefam.company.core.CampaignGoalType
import telefam.company.core.CampaignModel
import telefam.company.core.CampaignStatus
import telefam.company.ui.components.CampaignGoalLucideIcon
import telefam.company.ui.components.PayPalBrandMark
import telefam.company.ui.components.PaystackBrandMark
import telefam.company.ui.theme.LocalTelefamDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelefamCampaignCheckoutScreen(
  state: CampaignFlowUiState,
  onBack: () -> Unit,
  onOpenProviderSheet: () -> Unit,
  onDismissProviderSheet: () -> Unit,
  onStartCheckout: (String) -> Unit,
  onOpenCheckoutUrl: (String) -> Unit,
  onViewCampaignAnalytics: (String) -> Unit,
) {
  BackHandler(enabled = true) { onBack() }

  val isDark = LocalTelefamDarkTheme.current
  val screenBg = if (isDark) Color(0xFF0A0B0E) else Color(0xFFF3F5F9)
  val cardBg = if (isDark) Color(0xFF14161D) else Color.White
  val cardBorder = if (isDark) Color(0xFF252833) else Color(0xFFE2E6EF)
  val accentRed = Color(0xFFE60023)
  val onSurface = if (isDark) Color(0xFFF5F6FA) else Color(0xFF111318)
  val onMuted = if (isDark) Color(0xFF9EA4B3) else Color(0xFF636A79)

  val draft = state.activeDraft
  val quote = state.quote
  val unitLabel = quote?.unitDisplayFormatted ?: state.selectedTier.displayFormatted
  val totalLabel = draft?.displayFormatted ?: quote?.totalDisplayFormatted ?: state.selectedTier.displayFormatted
  val count = draft?.itemCount ?: state.selectedItemCount.coerceAtLeast(1)
  val psAmount = quote?.paystackFormatted ?: totalLabel
  val ppAmount = quote?.payPalFormatted ?: totalLabel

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
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = onSurface)
      }
      Text(
        text = if (state.isRenewCheckoutMode) "Renew campaign" else "Review & Pay",
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = onSurface,
      )
    }

    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item(key = "order_summary") {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = cardBg,
          border = BorderStroke(1.dp, cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              CampaignGoalLucideIcon(goal = draft?.goalType ?: state.selectedGoal, tint = accentRed, size = 24.dp)
              Text(
                text = (draft?.goalType ?: state.selectedGoal).displaySingleLine,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = onSurface,
              )
            }
            SummaryLine("Tier", "${draft?.tierCode ?: state.selectedTierCode} · $unitLabel / item", onSurface, onMuted)
            SummaryLine("Items", "$count", onSurface, onMuted)
            SummaryLine("Duration", "${draft?.durationDays ?: state.durationDays} days", onSurface, onMuted)
            SummaryLine(
              "Target Views",
              "${formatCompactNum(draft?.targetViewsMin ?: quote?.targetViewsMin ?: 0)}–${formatCompactNum(draft?.targetViewsMax ?: quote?.targetViewsMax ?: 0)}",
              onSurface,
              onMuted,
            )
            SummaryLine(
              "Target Impressions",
              "${formatCompactNum(draft?.targetImpressionsMin ?: quote?.targetImpressionsMin ?: 0)}–${formatCompactNum(draft?.targetImpressionsMax ?: quote?.targetImpressionsMax ?: 0)}",
              onSurface,
              onMuted,
            )
            Box(Modifier.fillMaxWidth().height(1.dp).background(cardBorder))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Total", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = onSurface)
              Text(totalLabel, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = accentRed)
            }
          }
        }
      }

      if (state.isAwaitingWebhook && state.activeIntent != null) {
        val intent = state.activeIntent
        item(key = "webhook_pending") {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            border = BorderStroke(1.2.dp, Color(0xFFF59E0B)),
            modifier = Modifier.fillMaxWidth().testTag("campaign_webhook_pending_card"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(color = Color(0xFFF59E0B), strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                Text("Awaiting provider verification", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = onSurface)
              }
              Text("${intent.provider.replaceFirstChar { it.uppercase() }} · ${intent.settlementFormatted}", fontSize = 13.sp, color = onMuted)
              if (intent.checkoutUrl.startsWith("https://")) {
                OutlinedButton(
                  onClick = { onOpenCheckoutUrl(intent.checkoutUrl) },
                  shape = CircleShape,
                  modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                  Text("Open checkout again", color = onSurface, fontWeight = FontWeight.SemiBold)
                }
              }
            }
          }
        }
      }

      if (draft?.status == CampaignStatus.UNDER_REVIEW) {
        item(key = "under_review_done") {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFFF59E0B).copy(alpha = 0.14f),
            border = BorderStroke(1.dp, Color(0xFFF59E0B)),
            modifier = Modifier.fillMaxWidth().testTag("campaign_under_review_banner"),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("Under Review", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFFF59E0B))
              Text("Payment verified. Expiry starts once approved.", fontSize = 13.sp, color = onSurface)
              Surface(
                onClick = { onViewCampaignAnalytics(draft.campaignId) },
                shape = CircleShape,
                color = accentRed,
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text("Open Analytics", color = Color.White, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }

      if (!state.errorMessage.isNullOrBlank()) {
        item(key = "checkout_err") {
          Text(state.errorMessage, color = accentRed, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
      }
    }

    if (draft?.status != CampaignStatus.UNDER_REVIEW) {
      Surface(
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            onClick = onOpenProviderSheet,
            enabled = !state.isCheckingOut,
            shape = CircleShape,
            color = accentRed,
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp)
              .testTag("campaign_pay_now_button"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              if (state.isCheckingOut) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
              } else {
                Text("Pay $totalLabel", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
              }
            }
          }
          Text(
            text = "Secured by Paystack & PayPal · Verified via webhook",
            fontSize = 11.5.sp,
            color = onMuted,
            modifier = Modifier.align(Alignment.CenterHorizontally),
          )
        }
      }
    }
  }

  if (state.showProviderSheet) {
    ModalBottomSheet(
      onDismissRequest = onDismissProviderSheet,
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = cardBg,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text("Choose payment method", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = onSurface)
        CampaignProviderRow(
          title = "Paystack",
          amount = psAmount,
          cardBg = if (isDark) Color(0xFF191B22) else Color(0xFFF6F8FB),
          cardBorder = cardBorder,
          onSurface = onSurface,
          onMuted = onMuted,
          testTag = "campaign_method_paystack",
          icon = { PaystackBrandMark(modifier = Modifier.size(34.dp)) },
          onClick = { onStartCheckout("paystack") },
        )
        CampaignProviderRow(
          title = "PayPal",
          amount = ppAmount,
          cardBg = if (isDark) Color(0xFF191B22) else Color(0xFFF6F8FB),
          cardBorder = cardBorder,
          onSurface = onSurface,
          onMuted = onMuted,
          testTag = "campaign_method_paypal",
          icon = { PayPalBrandMark(modifier = Modifier.size(34.dp)) },
          onClick = { onStartCheckout("paypal") },
        )
        Spacer(Modifier.height(16.dp))
      }
    }
  }
}

@Composable
fun TelefamMyCampaignsScreen(
  state: CampaignFlowUiState,
  onBack: () -> Unit,
  onCreateNew: () -> Unit,
  onSelectFilter: (String) -> Unit,
  onOpenAnalytics: (String) -> Unit,
) {
  BackHandler(enabled = true) { onBack() }

  val isDark = LocalTelefamDarkTheme.current
  val screenBg = if (isDark) Color(0xFF0A0B0E) else Color(0xFFF3F5F9)
  val cardBg = if (isDark) Color(0xFF14161D) else Color.White
  val cardBorder = if (isDark) Color(0xFF252833) else Color(0xFFE2E6EF)
  val accentRed = Color(0xFFE60023)
  val onSurface = if (isDark) Color(0xFFF5F6FA) else Color(0xFF111318)
  val onMuted = if (isDark) Color(0xFF9EA4B3) else Color(0xFF636A79)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(screenBg)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = onSurface)
      }
      Text("My Campaigns", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = onSurface, modifier = Modifier.weight(1f))
      IconButton(onClick = onCreateNew) {
        Icon(Icons.Default.Add, contentDescription = "New Campaign", tint = accentRed)
      }
    }

    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      val filters = listOf(
        "all" to "All",
        "under_review" to "Under Review",
        "approved" to "Approved",
        "expired" to "Expired",
        "rejected" to "Rejected",
      )
      items(filters, key = { it.first }) { (key, label) ->
        val active = state.myCampaignsFilter == key
        Surface(
          onClick = { onSelectFilter(key) },
          shape = CircleShape,
          color = if (active) accentRed else cardBg,
          border = BorderStroke(1.dp, if (active) accentRed else cardBorder),
          modifier = Modifier.height(42.dp),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
            Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = if (active) Color.White else onSurface)
          }
        }
      }
    }

    if (state.isLoadingCampaigns) {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = accentRed)
      }
    } else if (state.myCampaigns.isEmpty()) {
      Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("No campaigns yet", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = onSurface)
          Surface(
            onClick = onCreateNew,
            shape = CircleShape,
            color = accentRed,
            modifier = Modifier.height(48.dp),
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 24.dp)) {
              Text("Create campaign", color = Color.White, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        items(state.myCampaigns, key = { it.campaignId }) { cmp ->
          Surface(
            onClick = { onOpenAnalytics(cmp.campaignId) },
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.fillMaxWidth().testTag("my_campaign_row_${cmp.campaignId}"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              CampaignGoalLucideIcon(goal = cmp.goalType, tint = accentRed, size = 24.dp)
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(cmp.goalType.displaySingleLine, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = onSurface)
                  CampaignStatusPill(cmp.status)
                }
                Text(
                  text = "Tier ${cmp.tierCode} · ${cmp.itemCount} items · ${cmp.displayFormatted}",
                  fontSize = 12.5.sp,
                  color = onMuted,
                )
                if (cmp.expiresAtMs > 0L) {
                  Text("Expires ${formatCampaignDateTime(cmp.expiresAtMs)}", fontSize = 11.5.sp, color = onMuted)
                }
              }
              Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = onMuted)
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelefamCampaignAnalyticsScreen(
  state: CampaignFlowUiState,
  onBack: () -> Unit,
  onSelectRange: (CampaignAnalyticsRange) -> Unit,
  onOpenSubmissions: () -> Unit,
  onDismissSubmissions: () -> Unit,
  onRenew: (CampaignModel) -> Unit,
) {
  BackHandler(enabled = true) { onBack() }

  val isDark = LocalTelefamDarkTheme.current
  val screenBg = if (isDark) Color(0xFF0A0B0E) else Color(0xFFF3F5F9)
  val cardBg = if (isDark) Color(0xFF14161D) else Color.White
  val cardBorder = if (isDark) Color(0xFF252833) else Color(0xFFE2E6EF)
  val accentRed = Color(0xFFE60023)
  val onSurface = if (isDark) Color(0xFFF5F6FA) else Color(0xFF111318)
  val onMuted = if (isDark) Color(0xFF9EA4B3) else Color(0xFF636A79)

  val analytics = state.activeAnalytics
  val cmp = analytics?.campaign ?: state.activeDraft

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(screenBg)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = onSurface)
      }
      Text("Campaign Analytics", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = onSurface, modifier = Modifier.weight(1f))
      if (cmp != null) {
        CampaignStatusPill(cmp.status)
        Spacer(Modifier.width(8.dp))
      }
    }

    if (state.isLoadingAnalytics || cmp == null) {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = accentRed)
      }
    } else {
      LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth().testTag("campaign_analytics_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Status & Expiry Banner
        item(key = "status_banner") {
          val (tint, title, subtitle) = when (cmp.status) {
            CampaignStatus.UNDER_REVIEW -> Triple(
              Color(0xFFF59E0B),
              "Under Review",
              "Payment verified. Expiry starts once approved.",
            )
            CampaignStatus.APPROVED -> Triple(
              Color(0xFF10B981),
              "Approved & Active",
              if (cmp.expiresAtMs > 0L) "Expires ${formatCampaignDateTime(cmp.expiresAtMs)}" else "Active",
            )
            CampaignStatus.REJECTED -> Triple(
              Color(0xFFEF4444),
              "Rejected",
              cmp.rejectionReason.ifBlank { "Needs edits before approval." },
            )
            CampaignStatus.EXPIRED -> Triple(
              Color(0xFF6B7280),
              "Expired",
              if (cmp.expiresAtMs > 0L) "Ended ${formatCampaignDateTime(cmp.expiresAtMs)}" else "Renew to run again.",
            )
            else -> Triple(accentRed, cmp.status.label, "Tier ${cmp.tierCode} · ${cmp.displayFormatted}")
          }
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = tint.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, tint),
            modifier = Modifier.fillMaxWidth().testTag("campaign_analytics_status_banner"),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = tint)
                if (analytics != null && analytics.remainingSeconds > 0L) {
                  val hrs = analytics.remainingSeconds / 3600L
                  val days = hrs / 24L
                  Text(
                    text = if (days > 0) "${days}d ${hrs % 24}h left" else "${hrs}h left",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = onSurface,
                  )
                }
              }
              Text(subtitle, fontSize = 13.sp, color = onSurface)
            }
          }
        }

        // Range Picker + Trend Chart
        item(key = "chart") {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Delivery Trend", fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  CampaignAnalyticsRange.entries.forEach { rng ->
                    val active = state.analyticsRange == rng
                    Surface(
                      onClick = { onSelectRange(rng) },
                      shape = CircleShape,
                      color = if (active) accentRed else Color.Transparent,
                      border = BorderStroke(1.dp, if (active) accentRed else cardBorder),
                      modifier = Modifier.height(34.dp),
                    ) {
                      Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(rng.label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (active) Color.White else onMuted)
                      }
                    }
                  }
                }
              }
              val pts = analytics?.series?.map { it.views.toFloat() }.orEmpty()
              Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                val maxV = (pts.maxOrNull() ?: 1f).coerceAtLeast(1f)
                val path = Path()
                if (pts.size >= 2) {
                  val stepX = size.width / (pts.size - 1)
                  pts.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = size.height - ((v / maxV) * (size.height - 16f)) - 8f
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                  }
                  drawPath(path, color = accentRed, style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                } else {
                  drawLine(cardBorder, Offset(0f, size.height * 0.7f), Offset(size.width, size.height * 0.7f), strokeWidth = 3f)
                }
              }
            }
          }
        }

        // Progress vs Target Ranges
        item(key = "progress") {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text("Target Progress", fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = onSurface)
              TargetProgressRow(
                label = "Views",
                value = analytics?.totalViews ?: 0L,
                target = "${formatCompactNum(cmp.targetViewsMin)}–${formatCompactNum(cmp.targetViewsMax)}",
                pct = ((analytics?.viewsProgressPct ?: 0.0) / 100.0).toFloat(),
                accentRed = accentRed,
                onSurface = onSurface,
                onMuted = onMuted,
              )
              TargetProgressRow(
                label = "Impressions",
                value = analytics?.totalImpressions ?: 0L,
                target = "${formatCompactNum(cmp.targetImpressionsMin)}–${formatCompactNum(cmp.targetImpressionsMax)}",
                pct = ((analytics?.impressionsProgressPct ?: 0.0) / 100.0).toFloat(),
                accentRed = accentRed,
                onSurface = onSurface,
                onMuted = onMuted,
              )
              TargetProgressRow(
                label = "Likes & Comments",
                value = analytics?.totalEngagement ?: 0L,
                target = "${formatCompactNum(cmp.targetEngagementMin)}–${formatCompactNum(cmp.targetEngagementMax)}",
                pct = ((analytics?.engagementProgressPct ?: 0.0) / 100.0).toFloat(),
                accentRed = accentRed,
                onSurface = onSurface,
                onMuted = onMuted,
              )
            }
          }
        }

        if ((cmp.goalType == CampaignGoalType.BOOKINGS || cmp.goalType == CampaignGoalType.APPLICATIONS_FORMS) &&
          cmp.goalConfig.responseMode == "in_app_form"
        ) {
          item(key = "leads") {
            OutlinedButton(
              onClick = onOpenSubmissions,
              shape = CircleShape,
              border = BorderStroke(1.dp, cardBorder),
              modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
              Text("View Submissions (${analytics?.totalFormSubmissions ?: 0})", color = onSurface, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // Sticky Renew CTA
      Surface(
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
      ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
          Surface(
            onClick = { onRenew(cmp) },
            enabled = cmp.status == CampaignStatus.APPROVED || cmp.status == CampaignStatus.EXPIRED || cmp.status == CampaignStatus.PAUSED,
            shape = CircleShape,
            color = if (cmp.status == CampaignStatus.APPROVED || cmp.status == CampaignStatus.EXPIRED || cmp.status == CampaignStatus.PAUSED) {
              accentRed
            } else {
              accentRed.copy(alpha = 0.35f)
            },
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("campaign_renew_button"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text("Renew Campaign", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
            }
          }
        }
      }
    }
  }

  if (state.showSubmissionsSheet) {
    ModalBottomSheet(
      onDismissRequest = onDismissSubmissions,
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = cardBg,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("Submissions (${state.submissions.size})", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = onSurface)
        if (state.submissions.isEmpty()) {
          Text("No submissions yet.", fontSize = 13.5.sp, color = onMuted)
        } else {
          state.submissions.forEach { sub ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = if (isDark) Color(0xFF191B22) else Color(0xFFF6F8FB),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(formatCampaignDateTime(sub.createdAtMs), fontSize = 11.sp, color = onMuted)
                sub.answers.forEach { (k, v) ->
                  Text("$k: $v", fontSize = 13.sp, color = onSurface)
                }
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
private fun SummaryLine(label: String, value: String, onSurface: Color, onMuted: Color) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, fontSize = 13.5.sp, color = onMuted)
    Text(value, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
  }
}

@Composable
private fun TargetProgressRow(
  label: String,
  value: Long,
  target: String,
  pct: Float,
  accentRed: Color,
  onSurface: Color,
  onMuted: Color,
) {
  Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
      Text("${formatCompactNum(value)} / $target", fontSize = 12.sp, color = onMuted)
    }
    LinearProgressIndicator(
      progress = { pct.coerceIn(0f, 1f) },
      color = accentRed,
      trackColor = accentRed.copy(alpha = 0.16f),
      modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
    )
  }
}

@Composable
internal fun CampaignStatusPill(status: CampaignStatus) {
  val color = when (status) {
    CampaignStatus.UNDER_REVIEW -> Color(0xFFF59E0B)
    CampaignStatus.APPROVED -> Color(0xFF10B981)
    CampaignStatus.REJECTED -> Color(0xFFEF4444)
    CampaignStatus.EXPIRED -> Color(0xFF6B7280)
    CampaignStatus.PAUSED -> Color(0xFFF97316)
    CampaignStatus.AWAITING_PAYMENT -> Color(0xFF3B82F6)
    CampaignStatus.DRAFT -> Color(0xFF9CA3AF)
  }
  Surface(
    shape = CircleShape,
    color = color.copy(alpha = 0.18f),
  ) {
    Text(
      text = status.label,
      fontSize = 11.sp,
      fontWeight = FontWeight.Bold,
      color = color,
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
    )
  }
}

@Composable
private fun CampaignProviderRow(
  title: String,
  amount: String,
  cardBg: Color,
  cardBorder: Color,
  onSurface: Color,
  onMuted: Color,
  testTag: String,
  icon: @Composable () -> Unit,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = cardBg,
    border = BorderStroke(1.dp, cardBorder),
    modifier = Modifier.fillMaxWidth().testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      icon()
      Column(modifier = Modifier.weight(1f)) {
        Text(title, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = onSurface)
        Text(amount, fontSize = 12.5.sp, color = onMuted)
      }
      Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = onMuted)
    }
  }
}

internal fun formatCampaignDateTime(epochMs: Long): String {
  if (epochMs <= 0L) return "—"
  return SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.US).format(Date(epochMs))
}
