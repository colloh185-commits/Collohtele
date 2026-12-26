package telefam.company.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.telefam.company.app.R
import telefam.company.core.DuplicateContentClaim
import telefam.company.core.PostUploadStage
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson

/**
 * Full-screen publishing progress screen matching Reference Image 2 in Dark mode
 * and adapting cleanly to Light mode via Telefam theme tokens.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelefamPostProgressScreen(
  stage: PostUploadStage,
  uploadProgressPct: Int,
  mediaReadyLabel: String,
  statusDetail: String,
  duplicateClaim: DuplicateContentClaim?,
  onBackToFeed: () -> Unit,
  onDuplicateRemove: (DuplicateContentClaim) -> Unit,
  onDuplicateAppeal: (DuplicateContentClaim) -> Unit,
  onDuplicatePostAnyway: (DuplicateContentClaim) -> Unit,
  onBlockedAppeal: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(enabled = true) { onBackToFeed() }

  val isDark = LocalTelefamDarkTheme.current
  val bg = if (isDark) Color(0xFF0A0A0C) else MaterialTheme.colorScheme.background
  val cardBg = if (isDark) Color(0xFF141417) else MaterialTheme.colorScheme.surface
  val cardBorder = if (isDark) Color(0xFF232329) else MaterialTheme.colorScheme.outlineVariant
  val dividerColor = if (isDark) Color(0xFF222228) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
  val primaryText = if (isDark) Color.White else MaterialTheme.colorScheme.onBackground
  val secondaryText = if (isDark) Color(0xFF9A9AA6) else MaterialTheme.colorScheme.onSurfaceVariant
  val accentRed = TelefamCrimson

  val infinite = rememberInfiniteTransition(label = "post_progress_spin")
  val spinAngle by infinite.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "spinner_rotation",
  )

  val heroSweep by animateFloatAsState(
    targetValue = when (stage) {
      PostUploadStage.UPLOADING_MEDIA -> (uploadProgressPct.coerceIn(10, 95) / 100f) * 280f
      PostUploadStage.PROCESSING_CONTENT -> 215f
      PostUploadStage.PUBLISHING_POST -> 310f
      PostUploadStage.COMPLETED -> 360f
      else -> 165f
    },
    animationSpec = tween(durationMillis = 420),
    label = "hero_sweep",
  )

  val step1Done = stage == PostUploadStage.PROCESSING_CONTENT ||
    stage == PostUploadStage.PUBLISHING_POST ||
    stage == PostUploadStage.COMPLETED ||
    stage == PostUploadStage.DUPLICATE_FOUND
  val step2Active = stage == PostUploadStage.PROCESSING_CONTENT
  val step2Done = stage == PostUploadStage.PUBLISHING_POST || stage == PostUploadStage.COMPLETED
  val step3Active = stage == PostUploadStage.PUBLISHING_POST
  val step3Done = stage == PostUploadStage.COMPLETED

  Surface(
    modifier = modifier.fillMaxSize().testTag("post_progress_screen"),
    color = bg,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Header matching Reference Image 2: back arrow + two-tone Telefam wordmark
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 8.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBackToFeed,
          modifier = Modifier.testTag("post_progress_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = stringResource(R.string.cd_back),
            tint = primaryText,
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = buildAnnotatedString {
            withStyle(SpanStyle(color = primaryText, fontWeight = FontWeight.Bold)) { append("Tele") }
            withStyle(SpanStyle(color = accentRed, fontWeight = FontWeight.Bold)) { append("fam") }
          },
          fontSize = 22.sp,
          letterSpacing = (-0.3).sp,
        )
      }

      Spacer(modifier = Modifier.weight(0.7f))

      // Glowing circular hero ring + crimson paper-plane circle
      Box(
        modifier = Modifier.size(184.dp),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val strokeW = 9.dp.toPx()
          val inset = strokeW / 2f + 10.dp.toPx()
          val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
          val topLeft = Offset(inset, inset)

          // Soft ambient crimson halo
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(
                accentRed.copy(alpha = if (isDark) 0.34f else 0.18f),
                accentRed.copy(alpha = 0f),
              ),
              center = center,
              radius = size.minDimension * 0.50f,
            ),
          )
          // Base track ring
          drawArc(
            color = if (isDark) Color(0xFF26262C) else Color(0xFFE4E4EA),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Round),
          )
          // Active crimson progress arc
          rotate(degrees = if (stage == PostUploadStage.PROCESSING_CONTENT) spinAngle else -90f) {
            drawArc(
              color = accentRed,
              startAngle = 0f,
              sweepAngle = heroSweep,
              useCenter = false,
              topLeft = topLeft,
              size = arcSize,
              style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
          }
        }

        // Translucent inner rim
        Box(
          modifier = Modifier
            .size(104.dp)
            .clip(CircleShape)
            .background(accentRed.copy(alpha = if (isDark) 0.22f else 0.12f)),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier = Modifier
              .size(78.dp)
              .clip(CircleShape)
              .background(accentRed),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (stage == PostUploadStage.COMPLETED) Icons.Filled.Check else Icons.AutoMirrored.Outlined.Send,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(34.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      Text(
        text = when (stage) {
          PostUploadStage.COMPLETED -> stringResource(R.string.post_progress_done_title)
          PostUploadStage.BLOCKED -> stringResource(R.string.post_blocked_title)
          PostUploadStage.FAILED -> stringResource(R.string.post_progress_failed_title)
          else -> stringResource(R.string.post_progress_title)
        },
        style = MaterialTheme.typography.headlineSmall.copy(
          fontSize = 24.sp,
          fontWeight = FontWeight.Bold,
        ),
        color = primaryText,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = statusDetail.ifBlank { stringResource(R.string.post_progress_subtitle) },
        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
        color = secondaryText,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(28.dp))

      // 3-step rounded status card matching Reference Image 2
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 520.dp),
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          UploadStepRow(
            title = stringResource(R.string.post_step_uploading_title),
            subtitle = if (step1Done) mediaReadyLabel else "$uploadProgressPct%",
            done = step1Done,
            active = stage == PostUploadStage.UPLOADING_MEDIA,
            spinAngle = spinAngle,
            primaryText = primaryText,
            secondaryText = secondaryText,
            accentRed = accentRed,
            isDark = isDark,
          )
          HorizontalDivider(
            modifier = Modifier.padding(start = 68.dp, end = 18.dp),
            color = dividerColor,
          )
          UploadStepRow(
            title = stringResource(R.string.post_step_processing_title),
            subtitle = stringResource(R.string.post_step_processing_sub),
            done = step2Done,
            active = step2Active,
            spinAngle = spinAngle,
            primaryText = primaryText,
            secondaryText = secondaryText,
            accentRed = accentRed,
            isDark = isDark,
          )
          HorizontalDivider(
            modifier = Modifier.padding(start = 68.dp, end = 18.dp),
            color = dividerColor,
          )
          UploadStepRow(
            title = stringResource(R.string.post_step_publishing_title),
            subtitle = stringResource(R.string.post_step_publishing_sub),
            done = step3Done,
            active = step3Active,
            spinAngle = spinAngle,
            primaryText = primaryText,
            secondaryText = secondaryText,
            accentRed = accentRed,
            isDark = isDark,
          )
        }
      }

      Spacer(modifier = Modifier.height(28.dp))

      if (stage == PostUploadStage.BLOCKED) {
        Button(
          onClick = onBlockedAppeal,
          colors = ButtonDefaults.buttonColors(containerColor = accentRed, contentColor = Color.White),
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("post_blocked_appeal_button"),
        ) {
          Text(stringResource(R.string.post_duplicate_appeal), fontWeight = FontWeight.SemiBold)
        }
      } else {
        // Bottom pill chip matching Reference Image 2
        Surface(
          shape = RoundedCornerShape(26.dp),
          color = cardBg,
          border = BorderStroke(1.dp, cardBorder),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            SmallProgressSpinner(
              size = 18.dp,
              strokeWidth = 2.dp,
              angle = spinAngle,
              accentRed = accentRed,
              trackColor = if (isDark) Color(0xFF33333B) else Color(0xFFDCDCE4),
            )
            Text(
              text = stringResource(R.string.post_progress_wait_chip),
              fontSize = 13.5.sp,
              color = secondaryText,
              fontWeight = FontWeight.Medium,
            )
          }
        }
      }

      Spacer(modifier = Modifier.weight(1f))
    }
  }

  if (duplicateClaim != null) {
    ModalBottomSheet(
      onDismissRequest = {},
      containerColor = cardBg,
      contentColor = primaryText,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 8.dp)
          .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.WarningAmber,
            contentDescription = null,
            tint = accentRed,
            modifier = Modifier.size(24.dp),
          )
          Text(
            text = stringResource(R.string.post_duplicate_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = primaryText,
          )
        }

        // Original content preview + owner avatar and name
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = if (isDark) Color(0xFF1D1D22) else MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(1.dp, cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (isDark) Color(0xFF2B2B33) else Color(0xFFE0E0E8)),
            ) {
              if (duplicateClaim.originalPreviewUrl.isNotBlank()) {
                AsyncImage(
                  model = duplicateClaim.originalPreviewUrl,
                  contentDescription = stringResource(R.string.post_duplicate_preview_cd),
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }
            }
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accentRed.copy(alpha = 0.25f)),
                ) {
                  if (duplicateClaim.originalOwnerAvatarUrl.isNotBlank()) {
                    AsyncImage(
                      model = duplicateClaim.originalOwnerAvatarUrl,
                      contentDescription = duplicateClaim.originalOwnerName,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                }
                Text(
                  text = duplicateClaim.originalOwnerName.ifBlank { stringResource(R.string.post_duplicate_unknown_owner) },
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 15.sp,
                  color = primaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                text = "${duplicateClaim.similarityPct.toInt()}% match",
                fontSize = 12.5.sp,
                color = secondaryText,
              )
            }
          }
        }

        // Actions: Remove, Appeal, Post anyway
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = { onDuplicateRemove(duplicateClaim) },
            border = BorderStroke(1.dp, cardBorder),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("duplicate_remove_button"),
          ) {
            Text(stringResource(R.string.post_duplicate_remove), color = primaryText, fontWeight = FontWeight.SemiBold)
          }
          OutlinedButton(
            onClick = { onDuplicateAppeal(duplicateClaim) },
            border = BorderStroke(1.dp, accentRed.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("duplicate_appeal_button"),
          ) {
            Text(stringResource(R.string.post_duplicate_appeal), color = accentRed, fontWeight = FontWeight.SemiBold)
          }
        }
        Button(
          onClick = { onDuplicatePostAnyway(duplicateClaim) },
          colors = ButtonDefaults.buttonColors(containerColor = accentRed, contentColor = Color.White),
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("duplicate_post_anyway_button"),
        ) {
          Text(stringResource(R.string.post_duplicate_post_anyway), fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(6.dp))
      }
    }
  }
}

@Composable
private fun UploadStepRow(
  title: String,
  subtitle: String,
  done: Boolean,
  active: Boolean,
  spinAngle: Float,
  primaryText: Color,
  secondaryText: Color,
  accentRed: Color,
  isDark: Boolean,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 18.dp, vertical = 18.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier.size(34.dp),
      contentAlignment = Alignment.Center,
    ) {
      when {
        done -> {
          Box(
            modifier = Modifier.size(30.dp).clip(CircleShape).background(accentRed),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Check,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        active -> {
          SmallProgressSpinner(
            size = 30.dp,
            strokeWidth = 2.8.dp,
            angle = spinAngle,
            accentRed = accentRed,
            trackColor = if (isDark) Color(0xFF2B2B33) else Color(0xFFE0E0E8),
          )
        }
        else -> {
          Box(
            modifier = Modifier
              .size(30.dp)
              .border(
                width = 2.dp,
                color = if (isDark) Color(0xFF3E3E48) else Color(0xFFD0D0DA),
                shape = CircleShape,
              ),
          )
        }
      }
    }
    Spacer(modifier = Modifier.width(16.dp))
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        fontSize = 15.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = primaryText,
      )
      Text(
        text = subtitle,
        fontSize = 13.sp,
        color = secondaryText,
      )
    }
  }
}

@Composable
private fun SmallProgressSpinner(
  size: Dp,
  strokeWidth: Dp,
  angle: Float,
  accentRed: Color,
  trackColor: Color,
) {
  Canvas(modifier = Modifier.size(size)) {
    val sw = strokeWidth.toPx()
    drawArc(
      color = trackColor,
      startAngle = 0f,
      sweepAngle = 360f,
      useCenter = false,
      style = Stroke(width = sw),
    )
    rotate(degrees = angle) {
      drawArc(
        color = accentRed,
        startAngle = 0f,
        sweepAngle = 140f,
        useCenter = false,
        style = Stroke(width = sw, cap = StrokeCap.Round),
      )
    }
  }
}
