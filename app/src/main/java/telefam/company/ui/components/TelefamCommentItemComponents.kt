package telefam.company.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.telefam.company.app.R
import telefam.company.data.local.FeedCommentEntity
import telefam.company.stars.TelefamStarsCatalog
import telefam.company.ui.screens.Telefam3DAnimatedStar
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.theme.TelefamPureWhite
import java.io.File
import kotlin.math.log10

fun formatCompactCount(count: Long): String {
  if (count < 1000L) return count.toString()
  if (count < 1_000_000L) {
    val v = count / 100.0
    val whole = v.toLong() / 10.0
    return if (whole % 1.0 == 0.0) "${whole.toLong()}K" else String.format("%.1fK", whole)
  }
  val m = count / 100_000.0
  val whole = m.toLong() / 10.0
  return if (whole % 1.0 == 0.0) "${whole.toLong()}M" else String.format("%.1fM", whole)
}

fun formatRelativeCommentTime(createdAtMs: Long): String {
  val diffSec = ((System.currentTimeMillis() - createdAtMs) / 1000L).coerceAtLeast(0L)
  return when {
    diffSec < 60L -> "Just now"
    diffSec < 3600L -> "${diffSec / 60L}m"
    diffSec < 86400L -> "${diffSec / 3600L}h"
    diffSec < 604800L -> "${diffSec / 86400L}d"
    else -> "${diffSec / 604800L}w"
  }
}

@Composable
fun CommentAuthorAvatar(
  avatarUrl: String,
  displayName: String,
  size: Dp,
  showFollowBadge: Boolean,
  onAvatarClick: () -> Unit,
  onFollowClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalTelefamDarkTheme.current
  val fallbackBg = if (isDark) Color(0xFF27242A) else Color(0xFFE5E7EB)
  val fallbackText = if (isDark) TelefamPureWhite else Color(0xFF1F2937)
  val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "T"
  val badgeSize = if (size >= 34.dp) 16.dp else 13.dp

  Box(
    modifier = modifier.size(size),
  ) {
    Box(
      modifier = Modifier
        .matchParentSize()
        .clip(CircleShape)
        .background(fallbackBg)
        .clickable(onClick = onAvatarClick),
      contentAlignment = Alignment.Center,
    ) {
      if (avatarUrl.isNotBlank()) {
        AsyncImage(
          model = avatarUrl,
          contentDescription = displayName,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Text(
          text = initial,
          fontSize = (size.value * 0.42f).sp,
          fontWeight = FontWeight.Bold,
          color = fallbackText,
        )
      }
    }

    if (showFollowBadge) {
      Box(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .size(badgeSize)
          .clip(CircleShape)
          .background(TelefamCrimson)
          .border(1.2.dp, if (isDark) Color(0xFF0A080A) else TelefamPureWhite, CircleShape)
          .clickable(onClick = onFollowClick),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.Add,
          contentDescription = stringResource(R.string.cd_comments_follow),
          tint = TelefamPureWhite,
          modifier = Modifier.size(badgeSize * 0.72f),
        )
      }
    }
  }
}

@Composable
fun CommentThreadItemRow(
  comment: FeedCommentEntity,
  indentLevel: Int, // 0 = top-level, 1+ = nested reply
  hasContinuationLineBelow: Boolean,
  canComment: Boolean,
  isTranslating: Boolean,
  isShowingOriginal: Boolean,
  translationError: String?,
  onToggleLike: (String) -> Unit,
  onReplyClick: (FeedCommentEntity) -> Unit,
  onCopyText: (String) -> Unit,
  onTranslateClick: (FeedCommentEntity) -> Unit,
  onEditClick: (FeedCommentEntity) -> Unit,
  onDeleteClick: (String) -> Unit,
  onPinClick: (String) -> Unit,
  onReportClick: (FeedCommentEntity) -> Unit,
  onOpenAuthorProfile: (String) -> Unit,
  onQuickFollowAuthor: (String, Boolean) -> Unit,
  onOpenFullScreenMedia: (String, Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalTelefamDarkTheme.current
  val primaryText = if (isDark) TelefamPureWhite else Color(0xFF14161B)
  val secondaryText = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280)
  val threadLineColor = if (isDark) Color(0xFF6B1D24) else Color(0xFFE5A3A9)

  var menuExpanded by remember { mutableStateOf(false) }

  val avatarSize = if (indentLevel == 0) 38.dp else 28.dp
  val showFollowBadge = !comment.authorIsFollowing && !comment.isOwner && comment.authorUserId.isNotBlank()
  val hasTranslated = comment.translatedText.isNotBlank() && !isShowingOriginal
  val visibleText = if (hasTranslated) comment.translatedText else comment.text
  val mediaSource = remember(comment.localMediaPath, comment.mediaUrl) {
    val lp = comment.localMediaPath.trim()
    if (lp.isNotBlank() && File(lp).exists()) File(lp) else comment.mediaUrl.ifBlank { comment.previewUrl }
  }
  val fullScreenUrl = remember(comment.localMediaPath, comment.mediaUrl, comment.previewUrl) {
    val lp = comment.localMediaPath.trim()
    if (lp.isNotBlank() && File(lp).exists()) lp else comment.mediaUrl.ifBlank { comment.previewUrl }
  }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(IntrinsicSize.Min)
      .padding(horizontal = 14.dp)
      .testTag("comment_row_${comment.commentId}"),
  ) {
    // Thread connector curves matching Telefam reference screenshot
    if (indentLevel > 0) {
      val levels = indentLevel.coerceAtMost(2)
      for (lv in 0 until levels) {
        val isLeafConnector = lv == levels - 1
        Canvas(
          modifier = Modifier
            .width(22.dp)
            .fillMaxHeight(),
        ) {
          val strokeW = 1.4.dp.toPx()
          val midX = size.width * 0.48f
          if (!isLeafConnector) {
            drawLine(
              color = threadLineColor,
              start = Offset(midX, 0f),
              end = Offset(midX, size.height),
              strokeWidth = strokeW,
              cap = StrokeCap.Round,
            )
          } else {
            val topEndY = if (hasContinuationLineBelow) size.height else 18.dp.toPx()
            drawLine(
              color = threadLineColor,
              start = Offset(midX, 0f),
              end = Offset(midX, topEndY),
              strokeWidth = strokeW,
              cap = StrokeCap.Round,
            )
            val curve = Path().apply {
              moveTo(midX, 8.dp.toPx())
              quadraticTo(midX, 18.dp.toPx(), size.width, 18.dp.toPx())
            }
            drawPath(
              path = curve,
              color = threadLineColor,
              style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
          }
        }
      }
    }

    // Main avatar column + vertical trunk if top-level has replies below
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .width(avatarSize)
        .fillMaxHeight(),
    ) {
      CommentAuthorAvatar(
        avatarUrl = comment.authorAvatarUrl,
        displayName = comment.authorFullName.ifBlank { comment.authorUsername },
        size = avatarSize,
        showFollowBadge = showFollowBadge,
        onAvatarClick = { onOpenAuthorProfile(comment.authorUserId) },
        onFollowClick = { onQuickFollowAuthor(comment.authorUserId, comment.authorIsFollowing) },
      )
      if (hasContinuationLineBelow && indentLevel == 0) {
        Canvas(
          modifier = Modifier
            .width(12.dp)
            .weight(1f)
            .padding(top = 4.dp),
        ) {
          drawLine(
            color = threadLineColor,
            start = Offset(size.width * 0.5f, 0f),
            end = Offset(size.width * 0.5f, size.height),
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round,
          )
        }
      }
    }

    Spacer(modifier = Modifier.width(10.dp))

    // Comment Content Column
    Column(
      modifier = Modifier
        .weight(1f)
        .padding(bottom = 12.dp),
    ) {
      // Author + Verified + Relative time + Pinned badge
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = comment.authorUsername.ifBlank { comment.authorFullName },
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Bold,
          color = primaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.clickable { onOpenAuthorProfile(comment.authorUserId) },
        )
        if (comment.authorIsVerified) {
          Box(
            modifier = Modifier
              .size(14.dp)
              .clip(CircleShape)
              .background(TelefamCrimson),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Check,
              contentDescription = null,
              tint = TelefamPureWhite,
              modifier = Modifier.size(9.dp),
            )
          }
        }
        Text(
          text = formatRelativeCommentTime(comment.createdAtMs),
          fontSize = 12.sp,
          color = secondaryText,
        )
        if (comment.isPinned) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(TelefamCrimson.copy(alpha = 0.14f))
              .padding(horizontal = 7.dp, vertical = 2.dp),
          ) {
            LucidePinIcon(tint = TelefamCrimson, size = 11.dp)
            Text(
              text = stringResource(R.string.comments_pinned),
              fontSize = 10.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = TelefamCrimson,
            )
          }
        }
        if (comment.isEdited) {
          Text(
            text = stringResource(R.string.comments_edited),
            fontSize = 11.sp,
            color = secondaryText,
          )
        }
      }

      // Star gift comment visual card (3D animated star + red "Telefam" wording scaled by amount)
      if (comment.starAmount > 0L) {
        Spacer(modifier = Modifier.height(6.dp))
        StarGiftCommentCard(
          starAmount = comment.starAmount,
          starVerified = comment.starVerified,
          senderName = comment.authorFullName.ifBlank { comment.authorUsername },
          isDark = isDark,
        )
      }

      // Comment text body
      if (visibleText.isNotBlank()) {
        Spacer(modifier = Modifier.height(3.dp))
        Text(
          text = visibleText,
          fontSize = 14.sp,
          lineHeight = 19.sp,
          color = primaryText,
        )
      }

      // Translation status / toggle
      if (isTranslating) {
        Spacer(modifier = Modifier.height(4.dp))
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(12.dp),
            strokeWidth = 1.6.dp,
            color = TelefamCrimson,
          )
          Text(
            text = stringResource(R.string.comments_translating),
            fontSize = 11.5.sp,
            color = secondaryText,
          )
        }
      } else if (comment.translatedText.isNotBlank()) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = if (isShowingOriginal) {
            stringResource(R.string.comments_see_translation)
          } else {
            stringResource(R.string.comments_show_original)
          },
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Medium,
          color = TelefamCrimson,
          modifier = Modifier
            .clickable { onTranslateClick(comment) }
            .padding(vertical = 2.dp),
        )
      } else if (!translationError.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = stringResource(R.string.comments_translation_failed),
          fontSize = 11.5.sp,
          color = TelefamCrimson,
          modifier = Modifier
            .clickable { onTranslateClick(comment) }
            .padding(vertical = 2.dp),
        )
      }

      // Media attachment (Sticker/GIF/Photo) — transparent autoplaying stickers/GIFs & clickable fullscreen
      if (fullScreenUrl.isNotBlank()) {
        Spacer(modifier = Modifier.height(7.dp))
        val isSticker = comment.mediaType == "sticker" || comment.transparentBg
        val isMotionClip = comment.mediaType == "gif" || comment.mediaType == "clip"
        if (isSticker) {
          Box(
            modifier = Modifier
              .size(112.dp)
              .background(Color.Transparent)
              .clickable { onOpenFullScreenMedia(fullScreenUrl, true) }
              .testTag("comment_sticker_${comment.commentId}"),
          ) {
            AsyncImage(
              model = mediaSource,
              contentDescription = comment.text.ifBlank { "Sticker" },
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize(),
            )
          }
        } else {
          AsyncImage(
            model = mediaSource,
            contentDescription = comment.text.ifBlank { "Comment media" },
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .widthIn(max = 220.dp)
              .heightIn(min = 96.dp, max = 186.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(if (isMotionClip) Color.Transparent else Color.Black.copy(alpha = 0.08f))
              .clickable { onOpenFullScreenMedia(fullScreenUrl, isMotionClip) }
              .testTag("comment_photo_${comment.commentId}"),
          )
        }
      }

      // Footer action bar: Heart + count + Reply + ...
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onToggleLike(comment.commentId) }
            .padding(end = 10.dp, top = 4.dp, bottom = 4.dp)
            .testTag("comment_like_${comment.commentId}"),
        ) {
          LucideHeartIcon(
            filled = comment.isLiked,
            tint = if (comment.isLiked) FeedHeartActiveColor else secondaryText,
            size = 16.dp,
          )
          Text(
            text = formatCompactCount(comment.likesCount),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = secondaryText,
          )
        }

        if (canComment) {
          Text(
            text = stringResource(R.string.comments_reply),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = secondaryText,
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .clickable { onReplyClick(comment) }
              .padding(horizontal = 8.dp, vertical = 4.dp)
              .testTag("comment_reply_${comment.commentId}"),
          )
        }

        Spacer(modifier = Modifier.weight(1f))

        Box {
          Box(
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .clickable { menuExpanded = true }
              .testTag("comment_more_${comment.commentId}"),
            contentAlignment = Alignment.Center,
          ) {
            LucideMoreHorizontalIcon(tint = secondaryText, size = 18.dp)
          }

          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = if (isDark) Color(0xFF1A181C) else TelefamPureWhite,
          ) {
            if (comment.text.isNotBlank()) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.comments_action_copy), color = primaryText) },
                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = secondaryText, modifier = Modifier.size(18.dp)) },
                onClick = {
                  menuExpanded = false
                  onCopyText(visibleText)
                },
              )
              DropdownMenuItem(
                text = {
                  Text(
                    if (comment.translatedText.isNotBlank() && !isShowingOriginal) {
                      stringResource(R.string.comments_show_original)
                    } else {
                      stringResource(R.string.comments_action_translate)
                    },
                    color = primaryText,
                  )
                },
                leadingIcon = { Icon(Icons.Filled.Translate, contentDescription = null, tint = secondaryText, modifier = Modifier.size(18.dp)) },
                onClick = {
                  menuExpanded = false
                  onTranslateClick(comment)
                },
              )
            }
            if (comment.canPin && comment.parentCommentId.isBlank()) {
              DropdownMenuItem(
                text = {
                  Text(
                    if (comment.isPinned) stringResource(R.string.comments_action_unpin) else stringResource(R.string.comments_action_pin),
                    color = primaryText,
                  )
                },
                leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null, tint = TelefamCrimson, modifier = Modifier.size(18.dp)) },
                onClick = {
                  menuExpanded = false
                  onPinClick(comment.commentId)
                },
              )
            }
            if (comment.canEdit) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.comments_action_edit), color = primaryText) },
                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = secondaryText, modifier = Modifier.size(18.dp)) },
                onClick = {
                  menuExpanded = false
                  onEditClick(comment)
                },
              )
            }
            if (comment.canDelete) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.comments_action_delete), color = TelefamCrimson) },
                leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = TelefamCrimson, modifier = Modifier.size(18.dp)) },
                onClick = {
                  menuExpanded = false
                  onDeleteClick(comment.commentId)
                },
              )
            }
            if (!comment.isOwner) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.comments_action_report), color = TelefamCrimson) },
                leadingIcon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = TelefamCrimson, modifier = Modifier.size(18.dp)) },
                onClick = {
                  menuExpanded = false
                  onReportClick(comment)
                },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun StarGiftCommentCard(
  starAmount: Long,
  starVerified: Boolean,
  senderName: String,
  isDark: Boolean,
  modifier: Modifier = Modifier,
) {
  val intensity = remember(starAmount) {
    val clamped = starAmount.coerceIn(5L, 50_000L).toDouble()
    ((log10(clamped) - log10(5.0)) / 4.0).toFloat().coerceIn(0f, 1f)
  }
  val starSize = (46 + (intensity * 36f).toInt()).dp
  val formatted = remember(starAmount) { TelefamStarsCatalog.formatComma(starAmount) }
  val bg = if (isDark) Color(0xFF1A1215) else Color(0xFFFFF8F3)
  val border = TelefamCrimson.copy(alpha = 0.28f + intensity * 0.42f)

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = bg,
    border = BorderStroke(1.dp, border),
    modifier = modifier.fillMaxWidth(0.92f),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Telefam3DAnimatedStar(
        starAmount = starAmount,
        baseSize = starSize,
        showTelefamWording = true,
        animateSpin = true,
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "$formatted ${if (starAmount == 1L) "Star" else "Stars"}",
          fontSize = (15f + intensity * 3f).sp,
          fontWeight = FontWeight.ExtraBold,
          color = if (isDark) TelefamPureWhite else Color(0xFF14161B),
        )
        Text(
          text = senderName,
          fontSize = 12.sp,
          color = if (isDark) Color(0xFF9CA3AF) else Color(0xFF6B7280),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (starVerified) {
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = "Verified",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TelefamCrimson,
          )
        }
      }
    }
  }
}

@Composable
fun CommentRepliesToggleRow(
  indentLevel: Int,
  label: String,
  isExpanded: Boolean,
  isLoading: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalTelefamDarkTheme.current
  val threadLineColor = if (isDark) Color(0xFF6B1D24) else Color(0xFFE5A3A9)
  val pillBg = if (isDark) Color(0xFF1E1316) else Color(0xFFFDF2F3)
  val pillText = if (isDark) Color(0xFFE5C4C7) else Color(0xFF8B1D26)

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier
      .fillMaxWidth()
      .height(38.dp)
      .padding(horizontal = 14.dp),
  ) {
    val lineCols = indentLevel.coerceIn(1, 2)
    for (col in 0 until lineCols) {
      val isLeaf = col == lineCols - 1
      Canvas(
        modifier = Modifier
          .width(if (col == 0) 38.dp else 22.dp)
          .fillMaxHeight(),
      ) {
        val midX = size.width * 0.5f
        val st = 1.4.dp.toPx()
        if (!isLeaf) {
          drawLine(threadLineColor, Offset(midX, 0f), Offset(midX, size.height), st, cap = StrokeCap.Round)
        } else {
          val curve = Path().apply {
            moveTo(midX, 0f)
            lineTo(midX, size.height * 0.25f)
            quadraticTo(midX, size.height * 0.52f, size.width, size.height * 0.52f)
          }
          drawPath(curve, threadLineColor, style = Stroke(width = st, cap = StrokeCap.Round))
        }
      }
    }

    Surface(
      shape = RoundedCornerShape(16.dp),
      color = pillBg,
      border = BorderStroke(1.dp, threadLineColor),
      modifier = Modifier
        .clip(RoundedCornerShape(16.dp))
        .clickable(enabled = !isLoading, onClick = onClick),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
      ) {
        Text(
          text = label,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = pillText,
        )
        if (isLoading) {
          CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.6.dp, color = TelefamCrimson)
        } else {
          Icon(
            imageVector = if (isExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            contentDescription = null,
            tint = pillText,
            modifier = Modifier.size(15.dp),
          )
        }
      }
    }
  }
}

@Composable
fun FullScreenCommentMediaDialog(
  mediaUrl: String,
  isTransparent: Boolean,
  onDismiss: () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.94f))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss,
        ),
    ) {
      AsyncImage(
        model = if (File(mediaUrl).exists()) File(mediaUrl) else mediaUrl,
        contentDescription = "Full screen media",
        contentScale = ContentScale.Fit,
        modifier = Modifier
          .align(Alignment.Center)
          .fillMaxWidth()
          .padding(16.dp)
          .background(if (isTransparent) Color.Transparent else Color.Black),
      )
      IconButton(
        onClick = onDismiss,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(top = 40.dp, end = 16.dp)
          .size(42.dp)
          .clip(CircleShape)
          .background(Color.Black.copy(alpha = 0.55f))
          .testTag("comment_fullscreen_close"),
      ) {
        LucideCloseIcon(tint = TelefamPureWhite, size = 18.dp)
      }
    }
  }
}

@Composable
fun ReportCommentReasonDialog(
  onSubmit: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val isDark = LocalTelefamDarkTheme.current
  val reasons = listOf(
    stringResource(R.string.feed_report_reason_spam),
    stringResource(R.string.feed_report_reason_harmful),
    stringResource(R.string.feed_report_reason_other),
  )
  var selected by remember { mutableStateOf(reasons.first()) }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = if (isDark) Color(0xFF18161A) else TelefamPureWhite,
    title = {
      Text(
        text = stringResource(R.string.comments_report_title),
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        reasons.forEach { reason ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable { selected = reason }
              .padding(vertical = 4.dp),
          ) {
            RadioButton(
              selected = selected == reason,
              onClick = { selected = reason },
              colors = RadioButtonDefaults.colors(selectedColor = TelefamCrimson),
            )
            Text(text = reason, fontSize = 14.sp)
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = { onSubmit(selected) }) {
        Text(text = stringResource(R.string.profile_report_submit), color = TelefamCrimson, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(text = stringResource(R.string.settings_cancel))
      }
    },
  )
}
