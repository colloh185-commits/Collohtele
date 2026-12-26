package telefam.company.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonAddAlt1
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import coil.compose.AsyncImage
import com.telefam.company.app.R
import java.io.File
import kotlinx.coroutines.delay
import telefam.company.core.DuplicateContentClaim
import telefam.company.core.PostBackgroundTheme
import telefam.company.core.PostFontOption
import telefam.company.core.PostMode
import telefam.company.core.PostPrivacy
import telefam.company.core.PostSongTrack
import telefam.company.core.PostUploadStage
import telefam.company.core.PostUploadStatus
import telefam.company.core.TelefamPostRules
import telefam.company.core.WhoCanComment
import telefam.company.media.PreparedPostVideo
import telefam.company.ui.components.PostThemeCanvasBox
import telefam.company.ui.components.postCardTextStyle
import telefam.company.ui.components.postFontFamily
import telefam.company.ui.theme.LocalTelefamDarkTheme
import telefam.company.ui.theme.TelefamCrimson
import telefam.company.ui.viewmodel.ContactUiItem
import telefam.company.ui.viewmodel.PostComposerUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelefamPostScreen(
  state: PostComposerUiState,
  authorName: String = "",
  authorAvatarUrl: String? = null,
  authorIsVerified: Boolean = false,
  onClose: () -> Unit,
  onSelectMode: (PostMode) -> Unit,
  onTextChanged: (String) -> Unit,
  onCaptionChanged: (String) -> Unit,
  onSelectTheme: (String) -> Unit,
  onSelectFont: (PostFontOption) -> Unit,
  onSelectPrivacy: (PostPrivacy) -> Unit = {},
  onAllowCommentsChanged: (Boolean) -> Unit = {},
  onWhoCanCommentSelected: (WhoCanComment) -> Unit = {},
  onAllowDownloadsChanged: (Boolean) -> Unit = {},
  onAiGeneratedChanged: (Boolean) -> Unit = {},
  onPhotosPicked: (List<Uri>) -> Unit,
  onRemovePhoto: (String) -> Unit,
  onVideoPicked: (Uri?) -> Unit,
  onClearVideo: () -> Unit,
  onTrimChanged: (Long, Long) -> Unit,
  onSelectThumbnailFrame: (Int) -> Unit,
  onCustomThumbnailPicked: (Uri?) -> Unit = {},
  onToggleMuteOriginalAudio: () -> Unit,
  onOpenSongSheet: () -> Unit,
  onDismissSongSheet: () -> Unit,
  onSongQueryChanged: (String) -> Unit,
  onSelectSong: (PostSongTrack) -> Unit,
  onToggleSongPreview: (PostSongTrack) -> Unit,
  onClearSong: () -> Unit,
  onOpenTagPeopleSheet: () -> Unit,
  onDismissTagPeopleSheet: () -> Unit,
  onTagPeopleQueryChanged: (String) -> Unit,
  onTogglePendingTagPerson: (String) -> Unit,
  onConfirmTaggedPeople: () -> Unit,
  onOpenHashtagsSheet: () -> Unit,
  onDismissHashtagsSheet: () -> Unit,
  onHashtagQueryChanged: (String) -> Unit,
  onToggleHashtag: (String) -> Unit,
  onShare: () -> Unit,
  onDuplicateRemove: (DuplicateContentClaim) -> Unit = {},
  onDuplicateAppeal: (DuplicateContentClaim) -> Unit = {},
  onDuplicatePostAnyway: (DuplicateContentClaim) -> Unit = {},
  onBlockedAppeal: () -> Unit = {},
) {
  // Switch cleanly to Reference Image 2 Upload Progress Screen once publishing begins.
  if (state.uploadStage != PostUploadStage.IDLE) {
    val readyLabel = when {
      state.video != null -> stringResource(R.string.post_ready_video)
      state.photos.size == 1 -> stringResource(R.string.post_ready_photo)
      state.photos.size > 1 -> stringResource(R.string.post_ready_photos, state.photos.size)
      else -> stringResource(R.string.post_ready_text)
    }
    TelefamPostProgressScreen(
      stage = state.uploadStage,
      uploadProgressPct = state.uploadProgressPct,
      mediaReadyLabel = readyLabel,
      statusDetail = state.uploadStatusDetail,
      duplicateClaim = state.duplicateClaim,
      onBackToFeed = onClose,
      onDuplicateRemove = onDuplicateRemove,
      onDuplicateAppeal = onDuplicateAppeal,
      onDuplicatePostAnyway = onDuplicatePostAnyway,
      onBlockedAppeal = onBlockedAppeal,
    )
    return
  }

  var showPrivacyMenu by remember { mutableStateOf(false) }
  var showFullBackgrounds by remember { mutableStateOf(false) }
  var showFullFonts by remember { mutableStateOf(false) }
  var showSettingsSheet by remember { mutableStateOf(false) }
  var showEmojiBar by remember { mutableStateOf(false) }
  var isComposerFocused by remember { mutableStateOf(false) }

  BackHandler(enabled = true) {
    when {
      showSettingsSheet -> showSettingsSheet = false
      state.showTagPeopleSheet -> onDismissTagPeopleSheet()
      state.showSongSheet -> onDismissSongSheet()
      state.showHashtagsSheet -> onDismissHashtagsSheet()
      else -> onClose()
    }
  }

  val isDark = LocalTelefamDarkTheme.current
  val bg = if (isDark) Color(0xFF0A0A0C) else MaterialTheme.colorScheme.background
  val cardBg = if (isDark) Color(0xFF141417) else MaterialTheme.colorScheme.surface
  val cardBorder = if (isDark) Color(0xFF232329) else MaterialTheme.colorScheme.outlineVariant
  val primaryText = if (isDark) Color.White else MaterialTheme.colorScheme.onBackground
  val secondaryText = if (isDark) Color(0xFF9A9AA6) else MaterialTheme.colorScheme.onSurfaceVariant
  val accentRed = TelefamCrimson

  // Zero-permission Photo Picker launchers (Play Policy compliant)
  val photosPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(TelefamPostRules.MAX_PHOTOS_COUNT),
    onResult = onPhotosPicked,
  )
  val videoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = onVideoPicked,
  )
  val customThumbPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
    onResult = onCustomThumbnailPicked,
  )

  // Auto-typing & deleting placeholder animation that pauses once user types or focuses
  val placeholders = listOf(
    stringResource(R.string.create_post_ph_1),
    stringResource(R.string.create_post_ph_2),
    stringResource(R.string.create_post_ph_3),
    stringResource(R.string.create_post_ph_4),
  )
  var animatedPlaceholder by remember { mutableStateOf(placeholders.first()) }
  LaunchedEffect(isComposerFocused, state.textContent.isEmpty(), state.hasMedia) {
    if (isComposerFocused || state.textContent.isNotEmpty()) return@LaunchedEffect
    var phraseIndex = 0
    while (true) {
      val phrase = placeholders[phraseIndex % placeholders.size]
      for (len in 1..phrase.length) {
        animatedPlaceholder = phrase.substring(0, len)
        delay(55L)
      }
      delay(1400L)
      for (len in phrase.length downTo 1) {
        animatedPlaceholder = phrase.substring(0, len)
        delay(28L)
      }
      delay(220L)
      phraseIndex++
    }
  }

  val hasMedia = state.hasMedia
  val isPlainBg = hasMedia || TelefamPostRules.isPlainTheme(state.selectedThemeId)
  val activeTheme = TelefamPostRules.findTheme(state.selectedThemeId)
  val charLimit = if (isPlainBg) TelefamPostRules.MAX_CAPTION_CHARS else TelefamPostRules.MAX_TEXT_POST_CHARS

  // Inline @mention detection for live friends picker
  val mentionMatch = remember(state.textContent) {
    Regex("(?:^|\\s)@([A-Za-z0-9_]{0,24})$").find(state.textContent)?.groupValues?.getOrNull(1)
  }

  val hashtagHighlightTransformation = remember(accentRed) {
    VisualTransformation { text ->
      val str = text.text
      val builder = AnnotatedString.Builder(str)
      Regex("([#@][A-Za-z0-9_]+)").findAll(str).forEach { m ->
        builder.addStyle(
          SpanStyle(color = accentRed, fontWeight = FontWeight.SemiBold),
          m.range.first,
          m.range.last + 1,
        )
      }
      TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }
  }

  val primarySwatches = remember {
    listOf("crimson_glow", "scene_aurora", "scene_sunset", "dark_diagonal", "silver_light")
      .map { TelefamPostRules.findTheme(it) }
  }
  val primaryFonts = remember {
    listOf(
      PostFontOption.BOLD,
      PostFontOption.CLASSIC,
      PostFontOption.SERIF,
      PostFontOption.DISPLAY,
      PostFontOption.ROUNDED,
    )
  }

  Surface(
    modifier = Modifier.fillMaxSize().testTag("create_post_screen"),
    color = bg,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top header matching Reference Image 1
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 600.dp)
          .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onClose,
          modifier = Modifier.testTag("post_close_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = stringResource(R.string.cd_close_post),
            tint = primaryText,
          )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = if (state.editingPostId != null) {
            stringResource(R.string.post_edit_title)
          } else {
            stringResource(R.string.create_post_title)
          },
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          color = primaryText,
        )
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .widthIn(max = 600.dp)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Author row + verified badge + Public visibility dropdown
        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(if (isDark) Color(0xFF23232A) else Color(0xFFE5E5EC)),
            contentAlignment = Alignment.Center,
          ) {
            if (!authorAvatarUrl.isNullOrBlank()) {
              AsyncImage(
                model = authorAvatarUrl,
                contentDescription = authorName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Text(
                text = authorName.firstOrNull()?.uppercase() ?: "T",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = primaryText,
              )
            }
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = authorName.ifBlank { "Telefam" },
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (authorIsVerified) {
                Spacer(modifier = Modifier.width(5.dp))
                Icon(
                  imageVector = Icons.Filled.Verified,
                  contentDescription = stringResource(R.string.cd_post_verified),
                  tint = accentRed,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
            Box {
              Row(
                modifier = Modifier
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { showPrivacyMenu = true }
                  .padding(vertical = 2.dp, horizontal = 2.dp)
                  .testTag("post_visibility_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = state.privacy.label,
                  fontSize = 13.sp,
                  color = secondaryText,
                  fontWeight = FontWeight.Medium,
                )
                Icon(
                  imageVector = Icons.Outlined.Public,
                  contentDescription = stringResource(R.string.cd_post_visibility),
                  tint = secondaryText,
                  modifier = Modifier.size(14.dp),
                )
                Icon(
                  imageVector = Icons.Filled.KeyboardArrowDown,
                  contentDescription = null,
                  tint = secondaryText,
                  modifier = Modifier.size(15.dp),
                )
              }
              DropdownMenu(
                expanded = showPrivacyMenu,
                onDismissRequest = { showPrivacyMenu = false },
                containerColor = cardBg,
              ) {
                PostPrivacy.entries.forEach { option ->
                  DropdownMenuItem(
                    text = { Text(option.label, color = primaryText) },
                    onClick = {
                      onSelectPrivacy(option)
                      showPrivacyMenu = false
                    },
                  )
                }
              }
            }
          }
        }

        // Composer Box (Plain rounded card OR clean centered themed background canvas)
        if (!isPlainBg) {
          PostThemeCanvasBox(
            theme = activeTheme,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 180.dp)
              .clip(RoundedCornerShape(18.dp))
              .border(1.dp, cardBorder, RoundedCornerShape(18.dp)),
          ) {
            val ink = if (activeTheme.isLightInk) Color.White else Color(0xFF141418)
            Box(
              modifier = Modifier.fillMaxSize().padding(20.dp),
              contentAlignment = Alignment.Center,
            ) {
              BasicTextField(
                value = state.textContent,
                onValueChange = onTextChanged,
                textStyle = postCardTextStyle(state.selectedFont, ink).copy(
                  textAlign = TextAlign.Center,
                ),
                cursorBrush = SolidColor(ink),
                modifier = Modifier
                  .fillMaxWidth()
                  .onFocusChanged { isComposerFocused = it.isFocused }
                  .testTag("post_text_input"),
                decorationBox = { inner ->
                  Box(contentAlignment = Alignment.Center) {
                    if (state.textContent.isEmpty()) {
                      Text(
                        text = animatedPlaceholder,
                        style = postCardTextStyle(state.selectedFont, ink.copy(alpha = 0.65f)),
                        textAlign = TextAlign.Center,
                      )
                    }
                    inner()
                  }
                },
              )
            }
            Text(
              text = "${state.textContent.length}/$charLimit",
              fontSize = 12.sp,
              color = ink.copy(alpha = 0.8f),
              modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
            )
          }
        } else {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 148.dp),
            shape = RoundedCornerShape(18.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              BasicTextField(
                value = state.textContent,
                onValueChange = onTextChanged,
                textStyle = TextStyle(
                  fontFamily = postFontFamily(state.selectedFont),
                  fontSize = 16.5.sp,
                  lineHeight = 23.sp,
                  color = primaryText,
                ),
                visualTransformation = hashtagHighlightTransformation,
                cursorBrush = SolidColor(accentRed),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 90.dp)
                  .onFocusChanged { isComposerFocused = it.isFocused }
                  .testTag("post_text_input"),
                decorationBox = { inner ->
                  if (state.textContent.isEmpty()) {
                    Text(
                      text = animatedPlaceholder,
                      color = secondaryText.copy(alpha = 0.72f),
                      fontSize = 16.5.sp,
                    )
                  }
                  inner()
                },
              )
              Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                IconButton(
                  onClick = { showEmojiBar = !showEmojiBar },
                  modifier = Modifier.testTag("post_emoji_button"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.SentimentSatisfied,
                    contentDescription = stringResource(R.string.cd_post_emoji),
                    tint = secondaryText,
                    modifier = Modifier.size(22.dp),
                  )
                }
                Text(
                  text = "${state.textContent.length}/$charLimit",
                  fontSize = 12.5.sp,
                  color = secondaryText,
                )
              }
            }
          }
        }

        // Quick emoji bar when toggled
        AnimatedVisibility(visible = showEmojiBar) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf("🔥", "❤️", "😂", "👏", "😍", "✨", "🎉", "🙏", "😎", "💯").forEach { em ->
              Surface(
                onClick = { onTextChanged(state.textContent + em) },
                shape = CircleShape,
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
              ) {
                Text(em, fontSize = 20.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
              }
            }
          }
        }

        // Live inline @friend suggestion bar
        if (mentionMatch != null && state.allDirectoryPeople.isNotEmpty()) {
          val matches = state.allDirectoryPeople.filter {
            mentionMatch.isBlank() ||
              it.username.contains(mentionMatch, ignoreCase = true) ||
              it.fullName.contains(mentionMatch, ignoreCase = true)
          }.take(5)
          if (matches.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(matches, key = { it.userId }) { person ->
                Surface(
                  onClick = {
                    val replaced = state.textContent.replace(
                      Regex("@([A-Za-z0-9_]{0,24})$"),
                      "@${person.username} ",
                    )
                    onTextChanged(replaced)
                  },
                  shape = RoundedCornerShape(16.dp),
                  color = cardBg,
                  border = BorderStroke(1.dp, cardBorder),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text("@${person.username}", fontSize = 13.sp, color = primaryText, fontWeight = FontWeight.Medium)
                  }
                }
              }
            }
          }
        }

        // Attached photos strip (up to 20 photos)
        if (state.photos.isNotEmpty()) {
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
          ) {
            items(state.photos, key = { it.localId }) { photo ->
              val bmp = remember(photo.localFilePath) {
                BitmapFactory.decodeFile(photo.localFilePath)?.asImageBitmap()
              }
              Box(
                modifier = Modifier
                  .size(86.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .border(1.dp, cardBorder, RoundedCornerShape(12.dp)),
              ) {
                if (bmp != null) {
                  Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                Box(
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable { onRemovePhoto(photo.localId) },
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(Icons.Filled.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                }
              }
            }
          }
        }

        // Attached video trim + per-frame thumbnail + manual cover picker
        state.video?.let { video ->
          VideoTrimAndCoverCard(
            video = video,
            trimStartMs = state.videoTrimStartMs,
            trimEndMs = state.videoTrimEndMs,
            customThumbnailPath = state.customThumbnailPath,
            autoTrimmed = state.videoAutoTrimmed,
            cardBg = cardBg,
            cardBorder = cardBorder,
            primaryText = primaryText,
            secondaryText = secondaryText,
            accentRed = accentRed,
            onTrimChanged = onTrimChanged,
            onSelectThumbnailFrame = onSelectThumbnailFrame,
            onPickCustomCover = {
              customThumbPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onClearVideo = onClearVideo,
          )
        }

        // Side-by-side Add Photos / Add Video buttons matching Reference Image 1
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            onClick = {
              onSelectMode(PostMode.PHOTOS)
              photosPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            shape = RoundedCornerShape(14.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.weight(1f).height(50.dp).testTag("add_photos_button"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
              modifier = Modifier.padding(horizontal = 12.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Image,
                contentDescription = null,
                tint = primaryText,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.create_post_add_photos),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = primaryText,
                maxLines = 1,
              )
            }
          }
          Surface(
            onClick = {
              onSelectMode(PostMode.VIDEO)
              videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            },
            shape = RoundedCornerShape(14.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.weight(1f).height(50.dp).testTag("add_video_button"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
              modifier = Modifier.padding(horizontal = 12.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = primaryText,
                modifier = Modifier.size(22.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.create_post_add_video),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = primaryText,
                maxLines = 1,
              )
            }
          }
        }

        // Selected song pill if attached
        state.selectedSong?.let { song ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = cardBg,
            border = BorderStroke(1.dp, accentRed.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = accentRed, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "${song.title} • ${song.artist}",
                fontSize = 13.sp,
                color = primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              IconButton(onClick = onClearSong) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = secondaryText, modifier = Modifier.size(18.dp))
              }
            }
          }
        }

        // Background section card (hidden when photos/video attached so composer becomes caption mode)
        AnimatedVisibility(
          visible = !hasMedia,
          enter = expandVertically() + fadeIn(),
          exit = shrinkVertically() + fadeOut(),
        ) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { showFullBackgrounds = !showFullBackgrounds },
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Outlined.Palette, contentDescription = null, tint = primaryText, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = stringResource(R.string.create_post_background),
                  fontSize = 15.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = primaryText,
                  modifier = Modifier.weight(1f),
                )
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = secondaryText)
              }
              val swatches = if (showFullBackgrounds) TelefamPostRules.backgroundThemes else primarySwatches
              LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item(key = "none") {
                  val selected = TelefamPostRules.isPlainTheme(state.selectedThemeId)
                  Box(
                    modifier = Modifier
                      .size(56.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(if (isDark) Color(0xFF1A1A20) else Color(0xFFF0F0F5))
                      .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) accentRed else cardBorder,
                        shape = RoundedCornerShape(12.dp),
                      )
                      .clickable { onSelectTheme(TelefamPostRules.PLAIN_THEME_ID) }
                      .testTag("bg_swatch_none"),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (selected) {
                      Icon(Icons.Filled.Check, contentDescription = null, tint = primaryText, modifier = Modifier.size(22.dp))
                    }
                  }
                }
                items(swatches, key = { it.id }) { theme ->
                  val selected = state.selectedThemeId == theme.id
                  Box(
                    modifier = Modifier
                      .size(56.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) accentRed else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                      )
                      .clickable { onSelectTheme(theme.id) }
                      .testTag("bg_swatch_${theme.id}"),
                  ) {
                    PostThemeCanvasBox(theme = theme, modifier = Modifier.fillMaxSize())
                  }
                }
              }
            }
          }
        }

        // Fonts section card matching Reference Image 1
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = cardBg,
          border = BorderStroke(1.dp, cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { showFullFonts = !showFullFonts },
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("T", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = primaryText)
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = stringResource(R.string.create_post_fonts),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = primaryText,
                modifier = Modifier.weight(1f),
              )
              Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = secondaryText)
            }
            val fontsList = if (showFullFonts) PostFontOption.entries else primaryFonts
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              items(fontsList, key = { it.id }) { option ->
                val selected = state.selectedFont == option
                Box(
                  modifier = Modifier
                    .width(60.dp)
                    .height(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isDark) Color(0xFF1A1A20) else Color(0xFFF3F3F8))
                    .border(
                      width = if (selected) 2.dp else 1.dp,
                      color = if (selected) accentRed else cardBorder,
                      shape = RoundedCornerShape(12.dp),
                    )
                    .clickable { onSelectFont(option) }
                    .testTag("font_tile_${option.id}"),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "Aa",
                    fontFamily = postFontFamily(option),
                    fontSize = 19.sp,
                    fontWeight = if (option == PostFontOption.BOLD) FontWeight.ExtraBold else FontWeight.Medium,
                    color = primaryText,
                  )
                }
              }
            }
          }
        }

        // Settings section card matching Reference Image 1
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = cardBg,
          border = BorderStroke(1.dp, cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { showSettingsSheet = true }
                .padding(vertical = 4.dp)
                .testTag("post_settings_header"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Outlined.Settings, contentDescription = null, tint = primaryText, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = stringResource(R.string.create_post_settings),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = primaryText,
                modifier = Modifier.weight(1f),
              )
              Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = secondaryText)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { showPrivacyMenu = true }
                .heightIn(min = 48.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Outlined.Lock, contentDescription = null, tint = secondaryText, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = stringResource(R.string.create_post_who_can_see),
                fontSize = 14.5.sp,
                color = primaryText,
                modifier = Modifier.weight(1f),
              )
              Text(text = state.privacy.label, fontSize = 13.5.sp, color = secondaryText)
              Spacer(modifier = Modifier.width(4.dp))
              Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = secondaryText, modifier = Modifier.size(18.dp))
            }
            Row(
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = secondaryText, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = stringResource(R.string.create_post_allow_comments),
                fontSize = 14.5.sp,
                color = primaryText,
                modifier = Modifier.weight(1f),
              )
              Switch(
                checked = state.allowComments,
                onCheckedChange = onAllowCommentsChanged,
                colors = SwitchDefaults.colors(
                  checkedThumbColor = Color.White,
                  checkedTrackColor = accentRed,
                ),
                modifier = Modifier.testTag("allow_comments_switch"),
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Outlined.Download, contentDescription = null, tint = secondaryText, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = stringResource(R.string.create_post_allow_downloads),
                fontSize = 14.5.sp,
                color = primaryText,
                modifier = Modifier.weight(1f),
              )
              Switch(
                checked = state.allowDownloads,
                onCheckedChange = onAllowDownloadsChanged,
                colors = SwitchDefaults.colors(
                  checkedThumbColor = Color.White,
                  checkedTrackColor = accentRed,
                ),
                modifier = Modifier.testTag("allow_downloads_switch"),
              )
            }
          }
        }

        state.errorMessage?.let { err ->
          Text(
            text = err,
            color = accentRed,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
        }
        Spacer(modifier = Modifier.height(8.dp))
      }

      // Bottom full-width crimson Post button matching Reference Image 1
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 600.dp)
          .padding(horizontal = 16.dp, vertical = 12.dp),
      ) {
        Button(
          onClick = { if (state.canShare) onShare() },
          enabled = state.canShare,
          shape = RoundedCornerShape(28.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = accentRed,
            contentColor = Color.White,
            disabledContainerColor = accentRed.copy(alpha = 0.45f),
            disabledContentColor = Color.White.copy(alpha = 0.72f),
          ),
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("post_share_button"),
        ) {
          if (state.uploadStatus == PostUploadStatus.PREPARING) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
          } else {
            Text(
              text = stringResource(R.string.create_post_cta),
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }

  // Extended Settings sheet (Who can comment, AI content, Song picker, Tag friends)
  if (showSettingsSheet) {
    ModalBottomSheet(
      onDismissRequest = { showSettingsSheet = false },
      containerColor = cardBg,
      contentColor = primaryText,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 8.dp)
          .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = stringResource(R.string.create_post_settings),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = primaryText,
        )
        Text(stringResource(R.string.create_post_who_can_comment), fontSize = 13.5.sp, color = secondaryText)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(WhoCanComment.entries, key = { it.apiValue }) { who ->
            val active = state.whoCanComment == who
            Surface(
              onClick = { onWhoCanCommentSelected(who) },
              shape = RoundedCornerShape(18.dp),
              color = if (active) accentRed else if (isDark) Color(0xFF1F1F26) else Color(0xFFF0F0F6),
            ) {
              Text(
                text = who.label,
                color = if (active) Color.White else primaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              )
            }
          }
        }
        HorizontalDivider(color = cardBorder)
        Row(
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Outlined.SmartToy, contentDescription = null, tint = secondaryText, modifier = Modifier.size(20.dp))
          Spacer(modifier = Modifier.width(12.dp))
          Text(
            text = stringResource(R.string.create_post_ai_content),
            fontSize = 14.5.sp,
            color = primaryText,
            modifier = Modifier.weight(1f),
          )
          Switch(
            checked = state.aiGenerated,
            onCheckedChange = onAiGeneratedChanged,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentRed),
            modifier = Modifier.testTag("ai_content_switch"),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Surface(
            onClick = {
              showSettingsSheet = false
              onOpenSongSheet()
            },
            shape = RoundedCornerShape(12.dp),
            color = if (isDark) Color(0xFF1F1F26) else Color(0xFFF0F0F6),
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
              Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = primaryText, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.create_post_add_song), color = primaryText, fontWeight = FontWeight.Medium)
            }
          }
          Surface(
            onClick = {
              showSettingsSheet = false
              onOpenTagPeopleSheet()
            },
            shape = RoundedCornerShape(12.dp),
            color = if (isDark) Color(0xFF1F1F26) else Color(0xFFF0F0F6),
            modifier = Modifier.weight(1f).height(48.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
              Icon(Icons.Outlined.PersonAddAlt1, contentDescription = null, tint = primaryText, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.create_post_tag_friends), color = primaryText, fontWeight = FontWeight.Medium)
            }
          }
        }
        Spacer(modifier = Modifier.height(6.dp))
      }
    }
  }

  // Song search modal sheet
  if (state.showSongSheet) {
    ModalBottomSheet(onDismissRequest = onDismissSongSheet, containerColor = cardBg, contentColor = primaryText) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(max = 460.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = state.songQuery,
          onValueChange = onSongQueryChanged,
          singleLine = true,
          placeholder = { Text(stringResource(R.string.create_post_add_song)) },
          modifier = Modifier.fillMaxWidth(),
        )
        if (state.isSearchingSongs) {
          CircularProgressIndicator(color = accentRed, modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
          LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.songResults, key = { it.trackId }) { track ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable {
                    onSelectSong(track)
                    onDismissSongSheet()
                  }
                  .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = accentRed)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(track.title, color = primaryText, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(track.artist, color = secondaryText, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
            }
          }
        }
      }
    }
  }

  // Tag people modal sheet
  if (state.showTagPeopleSheet) {
    ModalBottomSheet(onDismissRequest = onDismissTagPeopleSheet, containerColor = cardBg, contentColor = primaryText) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(max = 460.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = state.tagPeopleQuery,
          onValueChange = onTagPeopleQueryChanged,
          singleLine = true,
          placeholder = { Text(stringResource(R.string.create_post_tag_friends)) },
          modifier = Modifier.fillMaxWidth(),
        )
        val filtered = state.allDirectoryPeople.filter {
          state.tagPeopleQuery.isBlank() ||
            it.fullName.contains(state.tagPeopleQuery, ignoreCase = true) ||
            it.username.contains(state.tagPeopleQuery, ignoreCase = true)
        }
        LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          items(filtered, key = { it.userId }) { person ->
            val checked = state.pendingTaggedIds.contains(person.userId)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { onTogglePendingTagPerson(person.userId) }
                .padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("@${person.username}", color = primaryText, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
              if (checked) Icon(Icons.Filled.Check, contentDescription = null, tint = accentRed)
            }
          }
        }
        Button(
          onClick = onConfirmTaggedPeople,
          colors = ButtonDefaults.buttonColors(containerColor = accentRed, contentColor = Color.White),
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Text(stringResource(R.string.create_post_tag_friends))
        }
      }
    }
  }
}

@Composable
private fun VideoTrimAndCoverCard(
  video: PreparedPostVideo,
  trimStartMs: Long,
  trimEndMs: Long,
  customThumbnailPath: String?,
  autoTrimmed: Boolean,
  cardBg: Color,
  cardBorder: Color,
  primaryText: Color,
  secondaryText: Color,
  accentRed: Color,
  onTrimChanged: (Long, Long) -> Unit,
  onSelectThumbnailFrame: (Int) -> Unit,
  onPickCustomCover: () -> Unit,
  onClearVideo: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = cardBg,
    border = BorderStroke(1.dp, cardBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = "${TelefamPostRules.formatMediaDuration(trimStartMs)} – ${TelefamPostRules.formatMediaDuration(trimEndMs)}",
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
          color = primaryText,
          modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onPickCustomCover) {
          Text(stringResource(R.string.create_post_custom_cover), color = accentRed, fontSize = 12.5.sp)
        }
        IconButton(onClick = onClearVideo) {
          Icon(Icons.Filled.Close, contentDescription = null, tint = secondaryText, modifier = Modifier.size(18.dp))
        }
      }
      if (autoTrimmed) {
        Text(stringResource(R.string.create_post_auto_trimmed), fontSize = 12.sp, color = accentRed)
      }
      // Per-frame filmstrip selector for cover thumbnail
      if (video.frames.isNotEmpty()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          items(video.frames, key = { it.index }) { frame ->
            val selected = customThumbnailPath == null && frame.index == video.selectedThumbnailIndex
            val bmp = remember(frame.previewPath) {
              BitmapFactory.decodeFile(frame.previewPath)?.asImageBitmap()
            }
            Box(
              modifier = Modifier
                .size(width = 48.dp, height = 62.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(if (selected) 2.dp else 1.dp, if (selected) accentRed else cardBorder, RoundedCornerShape(8.dp))
                .clickable { onSelectThumbnailFrame(frame.index) },
            ) {
              if (bmp != null) {
                Image(bitmap = bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
              }
            }
          }
        }
      }
      val maxMs = video.durationMs.coerceAtLeast(1000L).toFloat()
      RangeSlider(
        value = trimStartMs.toFloat().coerceIn(0f, maxMs)..trimEndMs.toFloat().coerceIn(0f, maxMs),
        onValueChange = { range -> onTrimChanged(range.start.toLong(), range.endInclusive.toLong()) },
        valueRange = 0f..maxMs,
        colors = SliderDefaults.colors(thumbColor = accentRed, activeTrackColor = accentRed),
      )
    }
  }
}
