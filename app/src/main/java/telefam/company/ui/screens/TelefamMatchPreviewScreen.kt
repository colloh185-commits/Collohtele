package telefam.company.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.telefam.company.app.R
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.viewmodel.MatchPreviewUiState

@Composable
fun TelefamMatchPreviewScreen(
  state: MatchPreviewUiState,
  onBack: () -> Unit,
  onWatchMatched: (postId: String) -> Unit,
  onSubmitAppeal: (claimId: String, explanation: String) -> Unit,
) {
  BackHandler(enabled = true) { onBack() }

  val isDark = LocalTelefamDarkTheme.current
  val canvasColor = if (isDark) Color(0xFF000000) else MaterialTheme.colorScheme.background
  val cardColor = if (isDark) Color(0xFF141416) else MaterialTheme.colorScheme.surfaceVariant
  val primaryText = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
  val secondaryText = if (isDark) Color(0xFF8E8E93) else MaterialTheme.colorScheme.onSurfaceVariant

  var showAppealForm by remember { mutableStateOf(false) }
  var appealText by remember { mutableStateOf("") }

  Surface(
    modifier = Modifier
      .fillMaxSize()
      .testTag("match_preview_screen"),
    color = canvasColor,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 640.dp)
          .statusBarsPadding()
          .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("match_preview_back"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = stringResource(R.string.cd_back),
            tint = primaryText,
          )
        }
        Text(
          text = stringResource(R.string.notifications_match_title),
          color = primaryText,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
        )
      }

      if (state.isLoading) {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(color = TelefamCrimson)
        }
        return@Column
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .widthIn(max = 640.dp)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Match badge & reason card
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = cardColor,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(TelefamCrimson.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Outlined.Shield,
                  contentDescription = null,
                  tint = TelefamCrimson,
                  modifier = Modifier.size(18.dp),
                )
              }
              val badgeText = if (state.matchKind == "exact") {
                stringResource(R.string.notifications_match_exact)
              } else {
                stringResource(R.string.notifications_match_near)
              }
              Text(
                text = if (state.similarityPct > 0.0) "$badgeText • ${state.similarityPct.toInt()}%" else badgeText,
                color = TelefamCrimson,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
              )
            }
            if (state.reason.isNotBlank()) {
              Text(
                text = state.reason,
                color = primaryText,
                fontSize = 14.5.sp,
                lineHeight = 20.sp,
              )
            }
          }
        }

        // Matched video preview card with Watch button overlay
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .clip(RoundedCornerShape(18.dp))
            .background(if (isDark) Color(0xFF1A1A1D) else MaterialTheme.colorScheme.surfaceVariant),
          contentAlignment = Alignment.Center,
        ) {
          if (state.matchedPreviewUrl.isNotBlank()) {
            AsyncImage(
              model = state.matchedPreviewUrl,
              contentDescription = stringResource(R.string.notifications_match_title),
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }
          Box(
            modifier = Modifier
              .size(60.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.62f)),
            contentAlignment = Alignment.Center,
          ) {
            IconButton(
              onClick = { onWatchMatched(state.originalPostId) },
              modifier = Modifier
                .fillMaxSize()
                .testTag("match_preview_play_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = stringResource(R.string.notifications_match_watch),
                tint = Color.White,
                modifier = Modifier.size(34.dp),
              )
            }
          }
        }

        // Matched owner & original thumbnail reference row
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = cardColor,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(TelefamCrimson.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center,
            ) {
              val initial = state.matchedOwnerName.firstOrNull()?.uppercase() ?: "T"
              Text(text = initial, color = primaryText, fontWeight = FontWeight.Bold)
              if (state.matchedOwnerAvatar.isNotBlank()) {
                AsyncImage(
                  model = state.matchedOwnerAvatar,
                  contentDescription = state.matchedOwnerName,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = state.matchedOwnerName.ifBlank { stringResource(R.string.app_name) },
                color = primaryText,
                fontWeight = FontWeight.Bold,
                fontSize = 14.5.sp,
              )
              Text(
                text = stringResource(R.string.notifications_match_original),
                color = secondaryText,
                fontSize = 12.sp,
              )
            }
            if (state.originalThumbnailUrl.isNotBlank()) {
              AsyncImage(
                model = state.originalThumbnailUrl,
                contentDescription = stringResource(R.string.notifications_match_original),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(48.dp)
                  .clip(RoundedCornerShape(10.dp)),
              )
            }
          }
        }

        if (state.appealSubmitted) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = TelefamCrimson.copy(alpha = 0.12f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = stringResource(R.string.notifications_match_appealed),
              color = TelefamCrimson,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(14.dp),
              fontSize = 14.sp,
            )
          }
        }

        if (showAppealForm && !state.appealSubmitted) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = appealText,
              onValueChange = { appealText = it.take(1500) },
              placeholder = { Text(stringResource(R.string.notifications_match_appeal_hint)) },
              minLines = 3,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("match_appeal_input"),
              shape = RoundedCornerShape(12.dp),
            )
            Button(
              onClick = { onSubmitAppeal(state.claimId, appealText.trim()) },
              enabled = appealText.trim().length >= 5 && !state.isSubmittingAppeal,
              colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson),
              shape = RoundedCornerShape(50),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("match_appeal_submit"),
            ) {
              if (state.isSubmittingAppeal) {
                CircularProgressIndicator(
                  color = Color.White,
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(18.dp),
                )
              } else {
                Text(
                  text = stringResource(R.string.notifications_match_appeal_submit),
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                )
              }
            }
          }
        }
      }

      // Action bar: Watch + Appeal
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 640.dp)
          .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Button(
          onClick = { onWatchMatched(state.originalPostId) },
          enabled = state.originalPostId.isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = TelefamCrimson),
          shape = RoundedCornerShape(50),
          modifier = Modifier
            .weight(1f)
            .height(50.dp)
            .testTag("match_watch_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.notifications_match_watch),
            color = Color.White,
            fontWeight = FontWeight.Bold,
          )
        }
        OutlinedButton(
          onClick = { showAppealForm = true },
          enabled = !state.appealSubmitted,
          border = BorderStroke(1.dp, TelefamCrimson),
          shape = RoundedCornerShape(50),
          modifier = Modifier
            .weight(1f)
            .height(50.dp)
            .testTag("match_appeal_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Gavel,
            contentDescription = null,
            tint = TelefamCrimson,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.notifications_match_appeal),
            color = TelefamCrimson,
            fontWeight = FontWeight.Bold,
          )
        }
      }
    }
  }
}
