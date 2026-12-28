package telefam.company.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import telefam.company.core.SubscriptionPlanCycle
import telefam.company.core.SubscriptionPlanPrice
import telefam.company.core.VisitorSubscribeUiState
import telefam.company.ui.components.PayPalBrandMark
import telefam.company.ui.components.PaystackBrandMark
import telefam.company.ui.components.SubBackArrowIcon
import telefam.company.ui.components.SubCalendarPlanIcon
import telefam.company.ui.components.SubGiftIcon
import telefam.company.ui.components.SubLockIcon
import telefam.company.ui.components.SubStarGlyphIcon
import telefam.company.ui.components.SubVerifiedSealIcon
import telefam.company.ui.components.SubscriptionCrownHeroArt
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimsonBright
import telefam.company.ui.theme.TelefamDarkBorder

private val GoldAccentSub = Color(0xFFFFC933)
private val SubDarkBg = Color(0xFF070709)
private val SubDarkCard = Color(0xFF121318)
private val SubCrimson = Color(0xFFE50924)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelefamVisitorSubscribeScreen(
  state: VisitorSubscribeUiState,
  onBack: () -> Unit,
  onSelectCycle: (SubscriptionPlanCycle) -> Unit,
  onToggleFollow: () -> Unit,
  onOpenProviderSheet: () -> Unit,
  onDismissProviderSheet: () -> Unit,
  onStartCheckout: (provider: String) -> Unit,
  onOpenCheckoutUrl: (String) -> Unit,
  onUnsubscribe: (String) -> Unit,
  onRetry: () -> Unit,
  reducedMotion: Boolean = false,
) {
  BackHandler(enabled = true) {
    if (state.showProviderSheet) onDismissProviderSheet() else onBack()
  }

  val isDark = LocalTelefamDarkTheme.current
  val screenBg = if (isDark) SubDarkBg else Color(0xFFF3F5F9)
  val cardBg = if (isDark) SubDarkCard else Color.White
  val cardBorder = if (isDark) TelefamDarkBorder else Color(0xFFE4E8F0)
  val accentRed = if (isDark) SubCrimson else TelefamCrimsonBright
  val onSurface = if (isDark) Color.White else Color(0xFF111318)
  val onMuted = if (isDark) Color(0xFF9AA1AE) else Color(0xFF5D6472)

  var showUnsubConfirm by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(screenBg)
      .windowInsetsPadding(WindowInsets.statusBars)
      .navigationBarsPadding(),
  ) {
    // Top bar: Back | Subscribe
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
          .testTag("subscribe_back_button")
          .semantics { contentDescription = "Back" },
        contentAlignment = Alignment.Center,
      ) {
        SubBackArrowIcon(color = onSurface, modifier = Modifier.size(22.dp))
      }
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = "Subscribe",
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = onSurface,
      )
    }

    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      contentAlignment = Alignment.TopCenter,
    ) {
      if (state.isLoading && state.plans == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = accentRed)
        }
      } else if (state.plans == null) {
        Column(
          modifier = Modifier
            .widthIn(max = 420.dp)
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = state.errorMessage ?: "Unable to load subscription plans.",
            color = onSurface,
            fontSize = 15.sp,
          )
          Surface(
            onClick = onRetry,
            shape = CircleShape,
            color = accentRed,
            modifier = Modifier.height(48.dp),
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 24.dp)) {
              Text("Retry", color = Color.White, fontWeight = FontWeight.Bold)
            }
          }
        }
      } else {
        val plans = state.plans
        val activeSub = plans.activeSubscription

        LazyColumn(
          modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxSize()
            .testTag("subscribe_screen_list"),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          if (!state.errorMessage.isNullOrBlank()) {
            item(key = "error_banner") {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = accentRed.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accentRed.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = state.errorMessage,
                  color = onSurface,
                  fontSize = 13.sp,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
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
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
              }
            }
          }

          // Creator Profile Card matching Reference 2
          item(key = "creator_card") {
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
                Box(modifier = Modifier.size(64.dp)) {
                  AvatarCircle(
                    url = plans.creator.avatarUrl,
                    name = plans.creator.fullName,
                    modifier = Modifier.fillMaxSize(),
                  )
                  if (!plans.isFollowing) {
                    Box(
                      modifier = Modifier
                        .size(22.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(accentRed),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text("+", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                  }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = plans.creator.fullName.ifBlank { plans.creator.username },
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "@${plans.creator.username}",
                    fontSize = 13.sp,
                    color = onMuted,
                    maxLines = 1,
                  )
                  if (plans.creator.bio.isNotBlank()) {
                    Text(
                      text = plans.creator.bio,
                      fontSize = 12.5.sp,
                      color = onMuted,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                  onClick = onToggleFollow,
                  shape = CircleShape,
                  color = if (plans.isFollowing) Color.Transparent else accentRed,
                  border = BorderStroke(1.dp, if (plans.isFollowing) cardBorder else accentRed),
                  modifier = Modifier
                    .height(48.dp)
                    .testTag("subscribe_follow_button"),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 16.dp),
                  ) {
                    Text(
                      text = if (plans.isFollowing) "Followed" else "Follow",
                      fontSize = 13.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (plans.isFollowing) onSurface else Color.White,
                    )
                  }
                }
              }
            }
          }

          // Crimson Gradient Hero Banner with 3D Golden Crown & Sparkles
          item(key = "hero_banner") {
            Surface(
              shape = RoundedCornerShape(20.dp),
              border = BorderStroke(1.dp, accentRed.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .background(
                    Brush.horizontalGradient(
                      colors = listOf(Color(0xFF42040B), Color(0xFF7B0714), Color(0xFFB50819)),
                    ),
                  )
                  .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = "Subscribe to",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                  )
                  Text(
                    text = plans.creator.fullName.ifBlank { plans.creator.username },
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF4055),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "Get exclusive content, support my work and be part of the journey.",
                    fontSize = 12.5.sp,
                    lineHeight = 16.5.sp,
                    color = Color.White.copy(alpha = 0.88f),
                  )
                }
                Spacer(modifier = Modifier.width(8.dp))
                SubscriptionCrownHeroArt(
                  contentDescription = "Creator subscription crown",
                  cornerRadius = 16.dp,
                  reducedMotion = reducedMotion,
                  modifier = Modifier.size(112.dp),
                )
              }
            }
          }

          // Perks Card (4 clean rows matching Reference 2)
          item(key = "perks_card") {
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = cardBg,
              border = BorderStroke(1.dp, cardBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                PerkRow(
                  icon = { SubLockIcon(color = if (isDark) Color.White else onSurface, modifier = Modifier.size(22.dp)) },
                  label = "Access exclusive content",
                  textColor = onSurface,
                )
                PerkRow(
                  icon = { SubStarGlyphIcon(color = GoldAccentSub, modifier = Modifier.size(22.dp)) },
                  label = "Support the creator",
                  textColor = onSurface,
                )
                PerkRow(
                  icon = { SubVerifiedSealIcon(accent = accentRed, modifier = Modifier.size(22.dp)) },
                  label = "Get a special subscriber badge",
                  textColor = onSurface,
                )
                PerkRow(
                  icon = { SubGiftIcon(accent = accentRed, modifier = Modifier.size(22.dp)) },
                  label = "Enjoy more perks",
                  textColor = onSurface,
                )
              }
            }
          }

          // Webhook Confirmation Pending Card
          if (state.isAwaitingWebhook && state.activeCheckoutIntent != null) {
            val intent = state.activeCheckoutIntent
            item(key = "webhook_pending") {
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
                border = BorderStroke(1.dp, accentRed.copy(alpha = 0.55f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("subscribe_webhook_pending_card"),
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    CircularProgressIndicator(
                      color = accentRed,
                      strokeWidth = 2.5.dp,
                      modifier = Modifier.size(22.dp),
                    )
                    Text(
                      text = "Awaiting provider confirmation",
                      fontSize = 15.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = onSurface,
                    )
                  }
                  Text(
                    text = "${intent.provider.replaceFirstChar { it.uppercase() }} · ${intent.settlementFormatted}",
                    fontSize = 13.sp,
                    color = onMuted,
                  )
                  if (intent.checkoutUrl.startsWith("https://")) {
                    OutlinedButton(
                      onClick = { onOpenCheckoutUrl(intent.checkoutUrl) },
                      shape = CircleShape,
                      modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    ) {
                      Text("Open checkout again", color = onSurface, fontWeight = FontWeight.SemiBold)
                    }
                  }
                }
              }
            }
          }

          // Already Subscribed State Card
          if (activeSub != null) {
            item(key = "active_subscription_card") {
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
                border = BorderStroke(1.5.dp, accentRed),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("subscribe_active_state_card"),
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = if (activeSub.planCycle == SubscriptionPlanCycle.ANNUAL) "Annual Plan" else "Monthly Plan",
                      fontSize = 18.sp,
                      fontWeight = FontWeight.Bold,
                      color = onSurface,
                    )
                    Surface(
                      shape = CircleShape,
                      color = if (activeSub.status == "cancelling") GoldAccentSub.copy(alpha = 0.2f) else accentRed.copy(alpha = 0.18f),
                    ) {
                      Text(
                        text = if (activeSub.status == "cancelling") "Cancelling" else "Active",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (activeSub.status == "cancelling") GoldAccentSub else accentRed,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                      )
                    }
                  }
                  Text(
                    text = activeSub.displayFormatted,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = onSurface,
                  )
                  Text(
                    text = "Expires ${formatSubDate(activeSub.expiresAtMs)}",
                    fontSize = 13.5.sp,
                    color = onMuted,
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    if (activeSub.status == "active") {
                      OutlinedButton(
                        onClick = { showUnsubConfirm = true },
                        enabled = !state.isUnsubscribing,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier
                          .weight(1f)
                          .height(50.dp)
                          .testTag("subscribe_unsubscribe_button"),
                      ) {
                        Text(
                          text = if (state.isUnsubscribing) "Cancelling…" else "Unsubscribe",
                          color = onSurface,
                          fontWeight = FontWeight.Bold,
                        )
                      }
                    }
                    Surface(
                      onClick = onOpenProviderSheet,
                      enabled = !state.isCheckingOut,
                      shape = CircleShape,
                      color = accentRed,
                      modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("subscribe_renew_button"),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Text("Renew", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                      }
                    }
                  }
                }
              }
            }
          }

          // Choose a Subscription Plan section (always visible when not subscribed, or below active state to switch/renew cycle)
          item(key = "plans_header") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Choose a Subscription Plan",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = onSurface,
              )
              Text(
                text = "Select a plan that works for you",
                fontSize = 13.sp,
                color = onMuted,
              )
            }
          }

          item(key = "plan_monthly") {
            PlanOptionCard(
              plan = plans.monthlyPlan,
              selected = state.selectedCycle == SubscriptionPlanCycle.MONTHLY,
              cardBg = cardBg,
              cardBorder = cardBorder,
              accentRed = accentRed,
              onSurface = onSurface,
              onMuted = onMuted,
              testTag = "subscribe_plan_monthly",
              onClick = { onSelectCycle(SubscriptionPlanCycle.MONTHLY) },
            )
          }

          item(key = "plan_annual") {
            PlanOptionCard(
              plan = plans.annualPlan,
              selected = state.selectedCycle == SubscriptionPlanCycle.ANNUAL,
              cardBg = cardBg,
              cardBorder = cardBorder,
              accentRed = accentRed,
              onSurface = onSurface,
              onMuted = onMuted,
              testTag = "subscribe_plan_annual",
              onClick = { onSelectCycle(SubscriptionPlanCycle.ANNUAL) },
            )
          }

          if (activeSub == null) {
            item(key = "subscribe_cta") {
              Surface(
                onClick = onOpenProviderSheet,
                enabled = !state.isCheckingOut,
                shape = CircleShape,
                color = accentRed,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(54.dp)
                  .testTag("subscribe_now_button"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  if (state.isCheckingOut) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                  } else {
                    Text(
                      text = "Subscribe Now",
                      fontSize = 16.sp,
                      fontWeight = FontWeight.Bold,
                      color = Color.White,
                    )
                  }
                }
              }
            }
          }

          // Footer with shared Paystack & PayPal brand marks
          item(key = "security_footer") {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                SubLockIcon(color = onMuted, modifier = Modifier.size(16.dp))
                Text(
                  text = "Your payment is secure and encrypted",
                  fontSize = 12.5.sp,
                  color = onMuted,
                )
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(text = "Powered by", fontSize = 12.sp, color = onMuted)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  PaystackBrandMark(modifier = Modifier.size(16.dp))
                  Text(text = "Paystack", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
                }
                Text(text = "&", fontSize = 12.sp, color = onMuted)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  PayPalBrandMark(modifier = Modifier.size(16.dp))
                  Text(text = "PayPal", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = onSurface)
                }
              }
            }
          }

          item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(20.dp))
          }
        }
      }
    }
  }

  // Paystack / PayPal Checkout Sheet reusing exact Stars brand marks
  if (state.showProviderSheet && state.plans != null) {
    val selectedPlan = if (state.selectedCycle == SubscriptionPlanCycle.ANNUAL) state.plans.annualPlan else state.plans.monthlyPlan
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = onDismissProviderSheet,
      sheetState = sheetState,
      containerColor = cardBg,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .navigationBarsPadding()
          .testTag("subscribe_provider_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Select payment method",
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = onSurface,
        )
        Text(
          text = "${selectedPlan.cycle.label} · ${selectedPlan.displayFormatted}",
          fontSize = 13.5.sp,
          color = onMuted,
        )

        ProviderChoiceRow(
          title = "Paystack",
          amountLabel = selectedPlan.paystackFormatted,
          cardBg = if (isDark) Color(0xFF191B22) else Color(0xFFF6F8FB),
          cardBorder = cardBorder,
          onSurface = onSurface,
          onMuted = onMuted,
          testTag = "subscribe_method_paystack",
          icon = { PaystackBrandMark(modifier = Modifier.size(34.dp)) },
          onClick = { onStartCheckout("paystack") },
        )

        ProviderChoiceRow(
          title = "PayPal",
          amountLabel = if (selectedPlan.payPalCurrency != selectedPlan.displayCurrency) {
            "${selectedPlan.payPalFormatted} (${selectedPlan.displayFormatted})"
          } else {
            selectedPlan.payPalFormatted
          },
          cardBg = if (isDark) Color(0xFF191B22) else Color(0xFFF6F8FB),
          cardBorder = cardBorder,
          onSurface = onSurface,
          onMuted = onMuted,
          testTag = "subscribe_method_paypal",
          icon = { PayPalBrandMark(modifier = Modifier.size(34.dp)) },
          onClick = { onStartCheckout("paypal") },
        )

        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }

  val activeSub = state.plans?.activeSubscription
  if (showUnsubConfirm && activeSub != null) {
    AlertDialog(
      onDismissRequest = { showUnsubConfirm = false },
      containerColor = cardBg,
      title = { Text("Unsubscribe?", color = onSurface, fontWeight = FontWeight.Bold) },
      text = {
        Text(
          "Your membership stays active until ${formatSubDate(activeSub.expiresAtMs)}.",
          color = onMuted,
        )
      },
      confirmButton = {
        Surface(
          onClick = {
            onUnsubscribe(activeSub.subscriptionId)
            showUnsubConfirm = false
          },
          shape = CircleShape,
          color = accentRed,
          modifier = Modifier
            .height(48.dp)
            .testTag("subscribe_confirm_unsubscribe_button"),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text("Unsubscribe", color = Color.White, fontWeight = FontWeight.Bold)
          }
        }
      },
      dismissButton = {
        TextButton(onClick = { showUnsubConfirm = false }) {
          Text("Keep", color = onSurface)
        }
      },
    )
  }
}

@Composable
private fun PerkRow(
  icon: @Composable () -> Unit,
  label: String,
  textColor: Color,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(modifier = Modifier.size(26.dp), contentAlignment = Alignment.Center) {
      icon()
    }
    Text(
      text = label,
      fontSize = 15.sp,
      fontWeight = FontWeight.Medium,
      color = textColor,
    )
  }
}

@Composable
private fun PlanOptionCard(
  plan: SubscriptionPlanPrice,
  selected: Boolean,
  cardBg: Color,
  cardBorder: Color,
  accentRed: Color,
  onSurface: Color,
  onMuted: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  val isMonthly = plan.cycle == SubscriptionPlanCycle.MONTHLY
  val borderColor by animateColorAsState(if (selected) accentRed else cardBorder, label = "plan_border")

  Box(modifier = Modifier.fillMaxWidth()) {
    Surface(
      onClick = onClick,
      shape = RoundedCornerShape(18.dp),
      color = cardBg,
      border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = if (isMonthly) 10.dp else 0.dp)
        .testTag(testTag),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        SubCalendarPlanIcon(
          isAnnual = !isMonthly,
          accent = accentRed,
          modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = plan.cycle.label,
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
              color = onSurface,
            )
            if (!isMonthly && plan.savingsPercent > 0) {
              Surface(
                shape = CircleShape,
                color = accentRed.copy(alpha = 0.16f),
              ) {
                Text(
                  text = "Save ${plan.savingsPercent}%",
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = accentRed,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
              }
            }
          }
          Text(
            text = if (isMonthly) "Support for 1 month" else "Support for 1 year",
            fontSize = 12.5.sp,
            color = onMuted,
          )
          Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
              text = plan.displayFormatted,
              fontSize = 20.sp,
              fontWeight = FontWeight.Bold,
              color = onSurface,
            )
            Text(
              text = if (isMonthly) "/ month" else "/ year",
              fontSize = 13.5.sp,
              color = onMuted,
              modifier = Modifier.padding(bottom = 2.dp),
            )
          }
        }
        Spacer(modifier = Modifier.width(10.dp))
        // Radio / Checkmark circle
        Box(
          modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (selected) accentRed else Color.Transparent),
          contentAlignment = Alignment.Center,
        ) {
          if (selected) {
            Canvas(modifier = Modifier.size(15.dp)) {
              val p = Path().apply {
                moveTo(size.width * 0.12f, size.height * 0.52f)
                lineTo(size.width * 0.40f, size.height * 0.80f)
                lineTo(size.width * 0.88f, size.height * 0.24f)
              }
              drawPath(p, color = Color.White, style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
          } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
              drawCircle(color = onMuted.copy(alpha = 0.65f), style = Stroke(width = 2.5f))
            }
          }
        }
      }
    }

    if (isMonthly) {
      Surface(
        shape = CircleShape,
        color = accentRed,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .offset(x = (-10).dp, y = 0.dp),
      ) {
        Text(
          text = "Most Popular",
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
      }
    }
  }
}

@Composable
private fun ProviderChoiceRow(
  title: String,
  amountLabel: String,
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
    modifier = Modifier
      .fillMaxWidth()
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      icon()
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = onSurface)
        Text(text = amountLabel, fontSize = 13.sp, color = onMuted)
      }
    }
  }
}
