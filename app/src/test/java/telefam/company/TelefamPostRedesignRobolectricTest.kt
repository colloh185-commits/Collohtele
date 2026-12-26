package telefam.company

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import telefam.company.core.DuplicateContentClaim
import telefam.company.core.PostPrivacy
import telefam.company.core.PostUploadStage
import telefam.company.core.TelefamPostRules
import telefam.company.ui.screens.TelefamPostProgressScreen
import telefam.company.ui.screens.TelefamPostScreen
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.viewmodel.PostComposerUiState

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class TelefamPostRedesignRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun postRules_support20Photos_5000Chars_andSubscribersPrivacy() {
    assertEquals(20, TelefamPostRules.MAX_PHOTOS_COUNT)
    assertEquals(5000, TelefamPostRules.MAX_CAPTION_CHARS)
    assertEquals(5000, TelefamPostRules.maxCharsForTheme("plain"))
    assertEquals(280, TelefamPostRules.maxCharsForTheme("crimson_glow"))
    assertEquals(PostPrivacy.SUBSCRIBERS, PostPrivacy.fromApi("subscribers"))
  }

  @Test
  fun createPostScreen_rendersReferenceLayoutAndControls() {
    var selectedTheme = ""
    composeRule.mainClock.autoAdvance = false
    composeRule.setContent {
      TelefamTheme(themeMode = telefam.company.ui.theme.ThemeMode.DARK) {
        TelefamPostScreen(
          state = PostComposerUiState(isOpen = true),
          authorName = "Viarose",
          authorIsVerified = true,
          onClose = {},
          onSelectMode = {},
          onTextChanged = {},
          onCaptionChanged = {},
          onSelectTheme = { selectedTheme = it },
          onSelectFont = {},
          onPhotosPicked = {},
          onRemovePhoto = {},
          onVideoPicked = {},
          onClearVideo = {},
          onTrimChanged = { _, _ -> },
          onSelectThumbnailFrame = {},
          onToggleMuteOriginalAudio = {},
          onOpenSongSheet = {},
          onDismissSongSheet = {},
          onSongQueryChanged = {},
          onSelectSong = {},
          onToggleSongPreview = {},
          onClearSong = {},
          onOpenTagPeopleSheet = {},
          onDismissTagPeopleSheet = {},
          onTagPeopleQueryChanged = {},
          onTogglePendingTagPerson = {},
          onConfirmTaggedPeople = {},
          onOpenHashtagsSheet = {},
          onDismissHashtagsSheet = {},
          onHashtagQueryChanged = {},
          onToggleHashtag = {},
          onShare = {},
        )
      }
    }

    composeRule.mainClock.advanceTimeBy(120)
    composeRule.onNodeWithText("Create Post").assertIsDisplayed()
    composeRule.onNodeWithText("Viarose").assertIsDisplayed()
    composeRule.onNodeWithTag("add_photos_button").assertIsDisplayed()
    composeRule.onNodeWithTag("add_video_button").assertIsDisplayed()
    composeRule.onNodeWithTag("bg_swatch_crimson_glow").performClick()
    composeRule.mainClock.advanceTimeBy(100)
    assertEquals("crimson_glow", selectedTheme)
    composeRule.onNodeWithTag("post_share_button").assertIsDisplayed()
  }

  @Test
  fun uploadProgressScreen_rendersStepsAndDuplicateActions() {
    var postAnywayClicked = false
    val claim = DuplicateContentClaim(
      claimId = "dup_1",
      uploadId = "upl_1",
      originalPostId = "post_orig",
      originalOwnerId = "owner_1",
      originalOwnerName = "Grace Chebet",
      similarityPct = 96f,
    )
    composeRule.mainClock.autoAdvance = false
    composeRule.setContent {
      TelefamTheme(themeMode = telefam.company.ui.theme.ThemeMode.DARK) {
        TelefamPostProgressScreen(
          stage = PostUploadStage.PROCESSING_CONTENT,
          uploadProgressPct = 78,
          mediaReadyLabel = "Photo ready",
          statusDetail = "Please wait while we publish your post",
          duplicateClaim = claim,
          onBackToFeed = {},
          onDuplicateRemove = {},
          onDuplicateAppeal = {},
          onDuplicatePostAnyway = { postAnywayClicked = true },
          onBlockedAppeal = {},
        )
      }
    }

    composeRule.mainClock.advanceTimeBy(250)
    composeRule.onNodeWithText("Posting your content...").assertExists()
    composeRule.onNodeWithText("Uploading media").assertExists()
    composeRule.onNodeWithText("Processing content").assertExists()
    composeRule.onNodeWithText("Publishing post").assertExists()
    composeRule.onNodeWithText("Grace Chebet").assertExists()
    composeRule.onNodeWithTag("duplicate_post_anyway_button").performClick()
    composeRule.mainClock.advanceTimeBy(100)
    assertTrue(postAnywayClicked)
  }
}
