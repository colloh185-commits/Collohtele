package telefam.company

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.telefam.company.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import telefam.company.core.ChatPrivacyRoute
import telefam.company.core.ChatPrivacySettingsState
import telefam.company.core.TelefamChatPrivacyCatalog
import telefam.company.ui.screens.ChatWallpaperCanvas
import telefam.company.ui.screens.TelefamChatPrivacyHostScreen
import telefam.company.ui.screens.resolveChatWallpaperDrawable
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class TelefamChatWallpapersRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun `adaptive doodle wallpapers appear right after default alongside existing themes`() {
    val ids = TelefamChatPrivacyCatalog.themes.map { it.themeId }
    assertEquals("none", ids[0])
    assertEquals("doodle_crimson", ids[1])
    assertEquals("doodle_amber", ids[2])
    assertEquals("doodle_rose", ids[3])
    assertEquals("doodle_violet", ids[4])
    assertEquals("classic_home", ids[5])
    assertEquals(17, ids.size)
  }

  @Test
  fun `wallpaper drawable resolver returns dark only in dark mode and light only in light mode`() {
    val defaultTheme = TelefamChatPrivacyCatalog.themeById("none")
    assertNull(resolveChatWallpaperDrawable(defaultTheme, isDark = true))
    assertNull(resolveChatWallpaperDrawable(defaultTheme, isDark = false))

    val expectedPairs = listOf(
      Triple("doodle_crimson", R.drawable.bg_chat_doodle_crimson_dark, R.drawable.bg_chat_doodle_crimson_light),
      Triple("doodle_amber", R.drawable.bg_chat_doodle_amber_dark, R.drawable.bg_chat_doodle_amber_light),
      Triple("doodle_rose", R.drawable.bg_chat_doodle_rose_dark, R.drawable.bg_chat_doodle_rose_light),
      Triple("doodle_violet", R.drawable.bg_chat_doodle_violet_dark, R.drawable.bg_chat_doodle_violet_light),
    )

    for ((id, darkRes, lightRes) in expectedPairs) {
      val spec = TelefamChatPrivacyCatalog.themeById(id)
      assertNotEquals(darkRes, lightRes)
      assertEquals(darkRes, resolveChatWallpaperDrawable(spec, isDark = true))
      assertEquals(lightRes, resolveChatWallpaperDrawable(spec, isDark = false))
    }
  }

  @Test
  fun `chat wallpaper canvas adapts image between dark and light themes`() {
    val violet = TelefamChatPrivacyCatalog.themeById("doodle_violet")
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        ChatWallpaperCanvas(theme = violet, isDark = true, modifier = Modifier.size(200.dp))
      }
    }
    composeRule.onNodeWithTag("chat_wallpaper_image_doodle_violet_dark").assertIsDisplayed()
  }

  @Test
  fun `chats theme picker shows new doodle tiles and forwards selection`() {
    var selectedThemeId = ""
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamChatPrivacyHostScreen(
          route = ChatPrivacyRoute.CHATS_THEME,
          state = ChatPrivacySettingsState(chatThemeId = "none"),
          onNavigateBack = {},
          onUpdatePrivacy = {},
          onOpenChatsTheme = {},
          onOpenBubbleColors = {},
          onSelectTheme = { selectedThemeId = it },
          onSelectBubbleColor = {},
        )
      }
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("chat_wallpaper_image_doodle_crimson_light", useUnmergedTree = true).assertIsDisplayed()
    composeRule.onNodeWithTag("theme_tile_doodle_violet").performScrollTo().assertIsDisplayed().performClick()
    assertEquals("doodle_violet", selectedThemeId)
  }
}
