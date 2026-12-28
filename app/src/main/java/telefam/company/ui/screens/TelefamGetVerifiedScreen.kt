package telefam.company.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import telefam.company.R
import telefam.company.core.VerificationBillingCycle
import telefam.company.core.VerificationFlowUiState
import telefam.company.core.VerificationStatus
import telefam.company.core.VerificationTier
import telefam.company.core.VerificationTierQuote
import telefam.company.ui.components.PayPalBrandMark
import telefam.company.ui.components.PaystackBrandMark
import telefam.company.ui.components.TelefamVerificationBadge
import telefam.company.ui.components.VerificationLockOutlineIcon
import telefam.company.ui.components.VerificationShieldOutlineIcon
import telefam.company.ui.theme.LocalTelefamDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelefamGetVerifiedScreen(
  userFullName: String,
  userUsername: String,
  userAvatarUrl: String,
  state: VerificationFlowUiState,
  onBack: () -> Unit,
  onSelectTier: (VerificationTier) -> Unit,
  onSelectCycle: (VerificationBillingCycle) -> Unit,
  onPrimaryAction: (VerificationTier) -> Unit,
  onOpenProviderSheet: () -> Unit,
  onDismissProviderSheet: () -> Unit,
  onStartCheckout: (provider: String) -> Unit,
  onOpenCheckoutUrl: (String) -> Unit,
  onStartSelfieVerification: () -> Unit,
  onRetryVerification: () -> Unit,
  onStartRenew: () -> Unit,
  onOpenCancelDialog: () -> Unit,
  onDismissCancelDialog: () -> Unit,
  onConfirmCancel: () -> Unit,
  onRefresh: () -> Unit,
  onOpenUpgradeOverview: () -> Unit,
) {
  BackHandler(enabled = true) { onBack() }

  val isDark = LocalTelefamDarkTheme.current
  val screenBg = if (isDark) Color(0xFF060709) else Color(0xFFF3F5F9)
  val cardBg = if (isDark) Color(0xFF111319) else Color.White
  val cardBorder = if (isDark) Color(0xFF232732) else Color(0xFFE0E5EE)
  val onSurface = if (isDark) Color(0xFFF5F6FA) else Color(0xFF111318)
  val onMuted = if (isDark) Color(0xFF9EA5B5) else Color(0xFF5F6778)
  val accentRed = Color(0xFFE60023)

  val activeTier = state.userState.tier
  val app = state.activeApplication
  val showPaidPeriodSelector = state.selectedTier != VerificationTier.BASIC
  val savePct = state.selectedTierQuote.annualSavePercent.takeIf { it > 0 } ?: state.maxAnnualSavePercent

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(screenBg)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    // Top Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.testTag("verify_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowBack,
          contentDescription = "Back",
          tint = onSurface,
        )
      }
      Text(
        text = "Get Verified",
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = onSurface,
        modifier = Modifier.weight(1f),
      )
      IconButton(
        onClick = onRefresh,
        modifier = Modifier
          .testTag("verify_refresh_button")
          .semantics { contentDescription = "Refresh verification status" },
      ) {
        if (state.isLoading) {
          CircularProgressIndicator(color = accentRed, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        } else {
          Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = "Refresh",
            tint = onMuted,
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
          .widthIn(max = 620.dp)
          .fillMaxSize()
          .testTag("get_verified_list"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Hero Profile Card matching reference
        item(key = "hero") {
          VerificationHeroCard(
            fullName = userFullName.ifBlank { "Telefam Member" },
            username = userUsername.ifBlank { "telefam" },
            avatarUrl = userAvatarUrl,
            activeTier = activeTier,
            isDark = isDark,
            cardBg = cardBg,
            cardBorder = cardBorder,
            onSurface = onSurface,
            onMuted = onMuted,
            accentRed = accentRed,
          )
        }

        // Lifecycle Status Banner (Under Review, Manual Review, Approved, Rejected, Expired, Payment Pending)
        if (app != null && app.status != VerificationStatus.NONE && app.status != VerificationStatus.DRAFT) {
          item(key = "status_banner") {
            VerificationStatusCard(
              appStatus = app.status,
              tier = if (activeTier != VerificationTier.NONE) activeTier else app.tier,
              neverExpires = state.userState.neverExpires || app.tier == VerificationTier.BASIC,
              expiresAtMs = if (state.userState.expiresAtMs > 0L) state.userState.expiresAtMs else app.expiresAtMs,
              aiSummary = app.aiSummary,
              rejectionReason = app.rejectionReason,
              isAwaitingWebhook = state.isAwaitingWebhook,
              isCancelling = state.isCancelling,
              autoRenew = state.userState.autoRenew || app.autoRenew,
              isDark = isDark,
              cardBg = cardBg,
              cardBorder = cardBorder,
              onSurface = onSurface,
              onMuted = onMuted,
              accentRed = accentRed,
              onContinueVerification = onStartSelfieVerification,
              onRetry = onRetryVerification,
              onRenew = onStartRenew,
              onCancel = onOpenCancelDialog,
              onReopenCheckout = {
                state.activeIntent?.checkoutUrl?.takeIf { it.startsWith("https://") }?.let(onOpenCheckoutUrl)
              },
              onUpgrade = onOpenUpgradeOverview,
            )
          }
        }

        if (!state.errorMessage.isNullOrBlank()) {
          item(key = "err") {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = accentRed.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, accentRed.copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth().testTag("verify_error_banner"),
            ) {
              Text(
                text = state.errorMessage,
                color = if (isDark) Color(0xFFFF8A98) else Color(0xFFB00018),
                fontSize = 13.sp,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }

        if (!state.statusMessage.isNullOrBlank()) {
          item(key = "status_msg") {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = Color(0xFF16A34A).copy(alpha = 0.14f),
              border = BorderStroke(1.dp, Color(0xFF16A34A).copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = state.statusMessage,
                color = if (isDark) Color(0xFF86EFAC) else Color(0xFF166534),
                fontSize = 13.sp,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }

        // Verification Tiers heading + 3-column tier cards
        item(key = "tiers_section") {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Verification Tiers",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = onSurface,
              )
              Text(
                text = "Choose the tier that fits your goals on Telefam.",
                fontSize = 13.5.sp,
                color = onMuted,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.Top,
            ) {
              state.tiers.forEach { tier ->
                VerificationTierCard(
                  tier = tier,
                  selected = tier.code == state.selectedTier,
                  selectedCycle = state.selectedCycle,
                  isDark = isDark,
                  cardBg = cardBg,
                  cardBorder = cardBorder,
                  onSurface = onSurface,
                  onMuted = onMuted,
                  accentRed = accentRed,
                  onSelect = { onSelectTier(tier.code) },
                  onButtonClick = {
                    onSelectTier(tier.code)
                    onPrimaryAction(tier.code)
                  },
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }

        // Subscription Period Toggle — hidden when Basic (free) tier is selected
        item(key = "period_section") {
          AnimatedVisibility(
            visible = showPaidPeriodSelector,
            enter = fadeIn(),
            exit = fadeOut(),
          ) {
            Column(
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.testTag("verify_period_section"),
            ) {
              Text(
                text = "Subscription Period",
                fontSize = 17.5.sp,
                fontWeight = FontWeight.Bold,
                color = onSurface,
              )
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  val isMonthly = state.selectedCycle == VerificationBillingCycle.MONTHLY
                  val isAnnual = state.selectedCycle == VerificationBillingCycle.ANNUAL

                  Surface(
                    onClick = { onSelectCycle(VerificationBillingCycle.MONTHLY) },
                    shape = RoundedCornerShape(13.dp),
                    color = if (isMonthly) accentRed else Color.Transparent,
                    modifier = Modifier
                      .weight(1f)
                      .height(48.dp)
                      .testTag("verify_period_monthly"),
                  ) {
                    Row(
                      horizontalArrangement = Arrangement.Center,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = if (isMonthly) Color.White else onMuted,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(Modifier.width(6.dp))
                      Text(
                        text = "Monthly",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isMonthly) Color.White else onSurface,
                      )
                    }
                  }

                  Surface(
                    onClick = { onSelectCycle(VerificationBillingCycle.ANNUAL) },
                    shape = RoundedCornerShape(13.dp),
                    color = if (isAnnual) accentRed else Color.Transparent,
                    modifier = Modifier
                      .weight(1f)
                      .height(48.dp)
                      .testTag("verify_period_annual"),
                  ) {
                    Row(
                      horizontalArrangement = Arrangement.Center,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = if (isAnnual) Color.White else onMuted,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(Modifier.width(5.dp))
                      Text(
                        text = "Annual",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isAnnual) Color.White else onSurface,
                      )
                      if (savePct > 0) {
                        Spacer(Modifier.width(5.dp))
                        Surface(
                          shape = RoundedCornerShape(999.dp),
                          color = if (isAnnual) Color.White.copy(alpha = 0.22f) else accentRed,
                        ) {
                          Text(
                            text = "Save $savePct%",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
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

        // Primary CTA Button ("Apply & Verify" for Basic, "Subscribe & Verify" for Creator/Pro)
        item(key = "primary_cta") {
          val isBasic = state.selectedTier == VerificationTier.BASIC
          val ctaLabel = if (isBasic) "Apply & Verify" else "Subscribe & Verify"
          Button(
            onClick = {
              if (isBasic) onPrimaryAction(VerificationTier.BASIC) else onOpenProviderSheet()
            },
            enabled = !state.isSubmitting && !state.isCheckingOut,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = accentRed,
              contentColor = Color.White,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(54.dp)
              .testTag("verify_primary_cta"),
          ) {
            if (state.isSubmitting || state.isCheckingOut) {
              CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            } else {
              VerificationShieldOutlineIcon(color = Color.White, size = 20.dp)
              Spacer(Modifier.width(8.dp))
              Text(ctaLabel, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
          }
        }

        // Why Verify on Telefam?
        item(key = "why_verify") {
          WhyVerifyCard(
            activeTier = state.selectedTier,
            isDark = isDark,
            cardBg = cardBg,
            cardBorder = cardBorder,
            onSurface = onSurface,
            accentRed = accentRed,
          )
        }

        // Bottom Security Note Pill
        item(key = "security_note") {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              VerificationLockOutlineIcon(color = onMuted, size = 16.dp)
              Spacer(Modifier.width(8.dp))
              Text(
                text = "Your payment is secure and protected by industry-standard encryption.",
                fontSize = 11.5.sp,
                color = onMuted,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }
    }
  }

  // Paystack & PayPal Checkout Sheet (reuses shared TelefamPaymentMarks)
  if (state.showProviderSheet) {
    val tier = state.selectedTierQuote
    val cycleLabel = if (state.selectedCycle == VerificationBillingCycle.ANNUAL) "year" else "month"
    val priceDisplay = if (state.selectedCycle == VerificationBillingCycle.ANNUAL) tier.annualFormatted else tier.monthlyFormatted
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
      onDismissRequest = onDismissProviderSheet,
      sheetState = sheetState,
      containerColor = cardBg,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp)
          .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = "Complete ${tier.label} Payment",
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = onSurface,
        )
        Text(
          text = "$priceDisplay / $cycleLabel · webhook-verified before badge unlock",
          fontSize = 13.sp,
          color = onMuted,
        )

        Surface(
          onClick = { onStartCheckout("paystack") },
          shape = RoundedCornerShape(16.dp),
          color = if (isDark) Color(0xFF1A1E28) else Color(0xFFF6F8FC),
          border = BorderStroke(1.dp, cardBorder),
          modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .testTag("verify_pay_paystack"),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            PaystackBrandMark(modifier = Modifier.height(22.dp))
            Text(
              text = if (state.selectedCycle == VerificationBillingCycle.ANNUAL) {
                tier.paystackAnnualFormatted.ifBlank { priceDisplay }
              } else {
                tier.paystackMonthlyFormatted.ifBlank { priceDisplay }
              },
              fontWeight = FontWeight.Bold,
              color = onSurface,
            )
          }
        }

        Surface(
          onClick = { onStartCheckout("paypal") },
          shape = RoundedCornerShape(16.dp),
          color = if (isDark) Color(0xFF1A1E28) else Color(0xFFF6F8FC),
          border = BorderStroke(1.dp, cardBorder),
          modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .testTag("verify_pay_paypal"),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            PayPalBrandMark(modifier = Modifier.height(22.dp))
            Text(
              text = if (state.selectedCycle == VerificationBillingCycle.ANNUAL) {
                tier.payPalAnnualFormatted.ifBlank { priceDisplay }
              } else {
                tier.payPalMonthlyFormatted.ifBlank { priceDisplay }
              },
              fontWeight = FontWeight.Bold,
              color = onSurface,
            )
          }
        }
      }
    }
  }

  // Cancel confirmation dialog
  if (state.showCancelDialog) {
    AlertDialog(
      onDismissRequest = onDismissCancelDialog,
      containerColor = cardBg,
      title = {
        Text(
          text = "Cancel Verification?",
          color = onSurface,
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        val msg = if (state.userState.neverExpires) {
          "This will remove your Basic Grey verification badge from your profile, feeds, contacts, and chats."
        } else {
          "Auto-renewal will stop. Your badge remains active until the end of your current paid period."
        }
        Text(msg, color = onMuted, fontSize = 14.sp)
      },
      confirmButton = {
        TextButton(
          onClick = onConfirmCancel,
          modifier = Modifier.testTag("verify_confirm_cancel_button"),
        ) {
          Text("Confirm Cancel", color = accentRed, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = onDismissCancelDialog) {
          Text("Keep Badge", color = onSurface)
        }
      },
    )
  }
}

@Composable
private fun VerificationHeroCard(
  fullName: String,
  username: String,
  avatarUrl: String,
  activeTier: VerificationTier,
  isDark: Boolean,
  cardBg: Color,
  cardBorder: Color,
  onSurface: Color,
  onMuted: Color,
  accentRed: Color,
) {
  val isPreview = LocalInspectionMode.current
  val heroPainter = if (isPreview) painterResource(R.drawable.img_verify_hero_shield) else null
  val bgBrush = if (isDark) {
    Brush.horizontalGradient(listOf(cardBg, Color(0xFF1F090E)))
  } else {
    Brush.horizontalGradient(listOf(Color.White, Color(0xFFFFEFF2)))
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(20.dp))
      .background(bgBrush)
      .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
      .padding(horizontal = 16.dp, vertical = 14.dp)
      .testTag("verify_hero_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Avatar + bottom-right mini badge
      Box(modifier = Modifier.size(72.dp)) {
        if (avatarUrl.startsWith("http")) {
          AsyncImage(
            model = avatarUrl,
            contentDescription = fullName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(70.dp)
              .clip(CircleShape)
              .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
          )
        } else {
          Box(
            modifier = Modifier
              .size(70.dp)
              .clip(CircleShape)
              .background(if (isDark) Color(0xFF232836) else Color(0xFFE5EAF2))
              .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = fullName.take(1).uppercase(Locale.getDefault()),
              fontSize = 26.sp,
              fontWeight = FontWeight.Bold,
              color = onSurface,
            )
          }
        }
        Box(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .offset(x = 2.dp, y = 2.dp),
        ) {
          TelefamVerificationBadge(
            tier = if (activeTier != VerificationTier.NONE) activeTier else VerificationTier.BASIC,
            size = 24.dp,
          )
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = fullName,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "@$username",
          fontSize = 13.5.sp,
          color = onMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = if (isDark) Color(0xFF222631) else Color(0xFFECEFF5),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = if (activeTier != VerificationTier.NONE) Icons.Default.Shield else Icons.Default.PersonOutline,
              contentDescription = null,
              tint = when (activeTier) {
                VerificationTier.CREATOR -> accentRed
                VerificationTier.PRO -> Color(0xFFD6930B)
                VerificationTier.BASIC -> Color(0xFF8B95A5)
                VerificationTier.NONE -> onMuted
              },
              modifier = Modifier.size(13.dp),
            )
            Text(
              text = activeTier.statusPillLabel,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              color = onSurface,
            )
          }
        }
      }

      // Glowing 3D Hero Shield Artwork
      AsyncImage(
        model = R.drawable.img_verify_hero_shield,
        contentDescription = "Verified shield",
        placeholder = heroPainter,
        error = heroPainter,
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .size(86.dp)
          .clip(RoundedCornerShape(16.dp)),
      )
    }
  }
}

@Composable
private fun VerificationTierCard(
  tier: VerificationTierQuote,
  selected: Boolean,
  selectedCycle: VerificationBillingCycle,
  isDark: Boolean,
  cardBg: Color,
  cardBorder: Color,
  onSurface: Color,
  onMuted: Color,
  accentRed: Color,
  onSelect: () -> Unit,
  onButtonClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isPreview = LocalInspectionMode.current
  val drawableRes = when (tier.code) {
    VerificationTier.BASIC -> R.drawable.img_verify_shield_basic
    VerificationTier.CREATOR -> R.drawable.img_verify_shield_creator
    VerificationTier.PRO -> R.drawable.img_verify_shield_pro
    VerificationTier.NONE -> R.drawable.img_verify_shield_basic
  }
  val shieldPainter = if (isPreview) painterResource(drawableRes) else null
  val borderColor = when {
    selected && tier.code == VerificationTier.CREATOR -> accentRed
    selected && tier.code == VerificationTier.PRO -> Color(0xFFD6930B)
    selected -> Color(0xFF9EA5B5)
    tier.isPopular -> accentRed.copy(alpha = 0.7f)
    else -> cardBorder
  }
  val checkColor = when (tier.code) {
    VerificationTier.BASIC -> Color(0xFF8B95A5)
    VerificationTier.CREATOR -> accentRed
    VerificationTier.PRO -> Color(0xFFD6930B)
    VerificationTier.NONE -> accentRed
  }
  val priceText = when {
    tier.isFree -> "Free"
    selectedCycle == VerificationBillingCycle.ANNUAL -> tier.annualFormatted
    else -> tier.monthlyFormatted
  }
  val periodText = when {
    tier.isFree -> ""
    selectedCycle == VerificationBillingCycle.ANNUAL -> "/ Year"
    else -> "/ Month"
  }
  val btnLabel = if (tier.isFree) "Apply" else "Subscribe"

  Box(modifier = modifier.padding(top = 10.dp)) {
    Surface(
      onClick = onSelect,
      shape = RoundedCornerShape(16.dp),
      color = if (selected && tier.code == VerificationTier.CREATOR && isDark) Color(0xFF1A0D12) else cardBg,
      border = BorderStroke(if (selected || tier.isPopular) 1.5.dp else 1.dp, borderColor),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("verify_tier_card_${tier.code.apiValue}"),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AsyncImage(
          model = drawableRes,
          contentDescription = "${tier.label} shield",
          placeholder = shieldPainter,
          error = shieldPainter,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(12.dp)),
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = tier.label,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            color = onSurface,
          )
          Text(
            text = when (tier.code) {
              VerificationTier.BASIC -> "Grey badge"
              VerificationTier.CREATOR -> "Red badge"
              VerificationTier.PRO -> "Gold badge"
              VerificationTier.NONE -> ""
            },
            fontSize = 10.5.sp,
            color = onMuted,
            textAlign = TextAlign.Center,
          )
        }

        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          tier.perks.forEach { perk ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(13.dp)
                  .clip(CircleShape)
                  .background(checkColor),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(9.dp))
              }
              Text(
                text = perk,
                fontSize = 9.5.sp,
                color = onSurface,
                maxLines = 2,
                lineHeight = 11.5.sp,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        Spacer(Modifier.height(2.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = priceText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = onSurface,
            maxLines = 1,
          )
          if (periodText.isNotEmpty()) {
            Text(
              text = periodText,
              fontSize = 10.sp,
              color = onMuted,
            )
          }
        }

        if (tier.code == VerificationTier.CREATOR) {
          Button(
            onClick = onButtonClick,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accentRed, contentColor = Color.White),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("verify_tier_btn_${tier.code.apiValue}"),
          ) {
            Text(btnLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
          }
        } else {
          OutlinedButton(
            onClick = onButtonClick,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, if (selected) onSurface else cardBorder),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("verify_tier_btn_${tier.code.apiValue}"),
          ) {
            Text(btnLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = onSurface, maxLines = 1)
          }
        }
      }
    }

    if (tier.isPopular) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = accentRed,
        modifier = Modifier
          .align(Alignment.TopCenter)
          .offset(y = (-8).dp),
      ) {
        Text(
          text = "Most Popular",
          fontSize = 9.5.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }
    }
  }
}

@Composable
private fun VerificationStatusCard(
  appStatus: VerificationStatus,
  tier: VerificationTier,
  neverExpires: Boolean,
  expiresAtMs: Long,
  aiSummary: String,
  rejectionReason: String,
  isAwaitingWebhook: Boolean,
  isCancelling: Boolean,
  autoRenew: Boolean,
  isDark: Boolean,
  cardBg: Color,
  cardBorder: Color,
  onSurface: Color,
  onMuted: Color,
  accentRed: Color,
  onContinueVerification: () -> Unit,
  onRetry: () -> Unit,
  onRenew: () -> Unit,
  onCancel: () -> Unit,
  onReopenCheckout: () -> Unit,
  onUpgrade: () -> Unit,
) {
  val tint = when (appStatus) {
    VerificationStatus.APPROVED -> Color(0xFF16A34A)
    VerificationStatus.UNDER_REVIEW, VerificationStatus.MANUAL_REVIEW, VerificationStatus.AWAITING_PAYMENT -> Color(0xFFF59E0B)
    VerificationStatus.REJECTED, VerificationStatus.EXPIRED -> accentRed
    VerificationStatus.AWAITING_DOCUMENTS -> Color(0xFF3B82F6)
    else -> onMuted
  }
  val title = when (appStatus) {
    VerificationStatus.AWAITING_PAYMENT -> "Awaiting Payment Confirmation"
    VerificationStatus.AWAITING_DOCUMENTS -> "Ready for Live Selfie & ID Check"
    VerificationStatus.UNDER_REVIEW -> "Under Review"
    VerificationStatus.MANUAL_REVIEW -> "Manual Admin Review"
    VerificationStatus.APPROVED -> "${tier.label} Verified Active"
    VerificationStatus.REJECTED -> "Verification Rejected"
    VerificationStatus.EXPIRED -> "Verification Expired"
    VerificationStatus.CANCELLED -> "Verification Cancelled"
    else -> appStatus.label
  }
  val body = when (appStatus) {
    VerificationStatus.AWAITING_PAYMENT -> "Confirming your payment strictly through provider webhook."
    VerificationStatus.AWAITING_DOCUMENTS -> "Complete live selfie and ID scan to unlock your ${tier.badgeColorKey} badge."
    VerificationStatus.UNDER_REVIEW -> "Gemini AI is reviewing your selfie and ID match."
    VerificationStatus.MANUAL_REVIEW -> aiSummary.ifBlank { "Our team is manually reviewing your verification submission." }
    VerificationStatus.APPROVED -> if (neverExpires) {
      "Your Grey Basic badge never expires."
    } else if (expiresAtMs > 0L) {
      val dateStr = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(expiresAtMs))
      if (autoRenew) "Active until $dateStr" else "Cancelled · active until $dateStr"
    } else {
      "Active verification badge."
    }
    VerificationStatus.REJECTED -> rejectionReason.ifBlank { "Photos could not be verified. Please retry clearly." }
    VerificationStatus.EXPIRED -> "Renew to restore your ${tier.badgeColorKey} verification badge."
    VerificationStatus.CANCELLED -> "Re-apply or choose a tier anytime."
    else -> ""
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = tint.copy(alpha = if (isDark) 0.14f else 0.10f),
    border = BorderStroke(1.dp, tint.copy(alpha = 0.7f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("verify_status_card_${appStatus.apiValue}"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        TelefamVerificationBadge(tier = tier, size = 24.dp)
        Column(modifier = Modifier.weight(1f)) {
          Text(title, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = tint)
          if (body.isNotBlank()) {
            Text(body, fontSize = 12.5.sp, color = onSurface)
          }
        }
        if (isAwaitingWebhook || appStatus == VerificationStatus.UNDER_REVIEW) {
          CircularProgressIndicator(color = tint, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        when (appStatus) {
          VerificationStatus.AWAITING_PAYMENT -> {
            Button(
              onClick = onReopenCheckout,
              colors = ButtonDefaults.buttonColors(containerColor = accentRed, contentColor = Color.White),
              shape = RoundedCornerShape(999.dp),
              modifier = Modifier.weight(1f).height(48.dp),
            ) {
              Text("Open Checkout", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
          }
          VerificationStatus.AWAITING_DOCUMENTS -> {
            Button(
              onClick = onContinueVerification,
              colors = ButtonDefaults.buttonColors(containerColor = accentRed, contentColor = Color.White),
              shape = RoundedCornerShape(999.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("verify_start_docs_button"),
            ) {
              Text("Verify Identity", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
          }
          VerificationStatus.REJECTED -> {
            Button(
              onClick = onRetry,
              colors = ButtonDefaults.buttonColors(containerColor = accentRed, contentColor = Color.White),
              shape = RoundedCornerShape(999.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("verify_retry_button"),
            ) {
              Text("Retry", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
          }
          VerificationStatus.EXPIRED -> {
            Button(
              onClick = onRenew,
              colors = ButtonDefaults.buttonColors(containerColor = accentRed, contentColor = Color.White),
              shape = RoundedCornerShape(999.dp),
              modifier = Modifier.weight(1f).height(48.dp).testTag("verify_renew_button"),
            ) {
              Text("Renew", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
          }
          VerificationStatus.APPROVED -> {
            if (!neverExpires) {
              Button(
                onClick = onRenew,
                colors = ButtonDefaults.buttonColors(containerColor = accentRed, contentColor = Color.White),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("verify_renew_button"),
              ) {
                Text("Renew", fontWeight = FontWeight.Bold, fontSize = 13.sp)
              }
            } else {
              Button(
                onClick = onUpgrade,
                colors = ButtonDefaults.buttonColors(containerColor = accentRed, contentColor = Color.White),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.weight(1f).height(48.dp),
              ) {
                Text("Upgrade", fontWeight = FontWeight.Bold, fontSize = 13.sp)
              }
            }
            OutlinedButton(
              onClick = onCancel,
              enabled = !isCancelling,
              shape = RoundedCornerShape(999.dp),
              border = BorderStroke(1.dp, cardBorder),
              modifier = Modifier.weight(1f).height(48.dp).testTag("verify_cancel_button"),
            ) {
              Text("Cancel", color = onSurface, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
          }
          else -> Unit
        }
      }
    }
  }
}

@Composable
private fun WhyVerifyCard(
  activeTier: VerificationTier,
  isDark: Boolean,
  cardBg: Color,
  cardBorder: Color,
  onSurface: Color,
  accentRed: Color,
) {
  val items = listOf(
    "Grey, Red, and Gold badges across profiles, feeds, contacts, and chats",
    "Unlock monetization and earn more",
    "Get priority support",
    "Build more trust and grow your community",
  )
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = cardBg,
    border = BorderStroke(1.dp, cardBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "Why Verify on Telefam?",
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = onSurface,
        )
        items.forEach { line ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(
              modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(accentRed),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
            Text(text = line, fontSize = 12.5.sp, color = onSurface, lineHeight = 16.sp)
          }
        }
      }
      Box(contentAlignment = Alignment.Center, modifier = Modifier.size(72.dp)) {
        Canvas(modifier = Modifier.size(72.dp)) {
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(
                when (activeTier) {
                  VerificationTier.PRO -> Color(0xFFFFC107).copy(alpha = 0.25f)
                  VerificationTier.BASIC -> Color(0xFF9EA5B5).copy(alpha = 0.20f)
                  else -> accentRed.copy(alpha = 0.25f)
                },
                Color.Transparent,
              ),
            ),
          )
        }
        TelefamVerificationBadge(
          tier = if (activeTier == VerificationTier.NONE) VerificationTier.CREATOR else activeTier,
          size = 56.dp,
        )
      }
    }
  }
}
