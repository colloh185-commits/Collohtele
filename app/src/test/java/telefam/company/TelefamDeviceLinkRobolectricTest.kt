package telefam.company

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import telefam.company.core.ActiveLinkedDevice
import telefam.company.core.DeviceLinkChallengeModel
import telefam.company.core.DeviceLinkDeviceInfo
import telefam.company.core.DeviceLinkStep
import telefam.company.core.DeviceLinkUiState
import telefam.company.core.TelefamDeviceLinkRules
import telefam.company.ui.screens.TelefamLinkDevicesScreen
import telefam.company.ui.screens.TelefamProfileMenuScreen
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class TelefamDeviceLinkRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun profileMenuUnlocksLinkedDeviceAndRoutesTap() {
    var tapped = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamProfileMenuScreen(
          onBack = {},
          onDashboardClick = {},
          onLinkedDevicesClick = { tapped = true },
          onComingSoonItemClick = { _, _ -> },
        )
      }
    }
    composeRule.onNodeWithTag("profile_menu_item_linked_device").assertIsDisplayed().performClick()
    assertTrue(tapped)
  }

  @Test
  fun codeRulesValidateFormatAndNormalize() {
    assertEquals("7K9Q2F4B", TelefamDeviceLinkRules.normalizeCode(" 7k9q-2f4b "))
    assertTrue(TelefamDeviceLinkRules.isValidCode("7K9Q2F4B"))
    assertFalse(TelefamDeviceLinkRules.isValidCode("7K9Q0O1I")) // ambiguous chars rejected
    assertFalse(TelefamDeviceLinkRules.isValidCode("7K9Q"))
    assertTrue(TelefamDeviceLinkRules.isValidQrPayload("telefam://link?t=abcDEF1234567890"))
    assertFalse(TelefamDeviceLinkRules.isValidQrPayload("https://evil.example/phish"))
  }

  @Test
  fun hubShowsQrCodeCountdownActiveDevicesAndLogoutAll() {
    var scanClicked = false
    var enterCodeClicked = false
    var logoutAllClicked = false
    val state = DeviceLinkUiState(
      step = DeviceLinkStep.HUB,
      challenge = DeviceLinkChallengeModel(
        challengeId = "dl_1",
        qrPayload = "telefam://link?t=validtoken1234567890",
        linkCode = "7K9Q2F4B",
        ttlSeconds = 600L,
      ),
      remainingSeconds = 600L,
      activeDevices = listOf(
        ActiveLinkedDevice(
          deviceId = "dev_1",
          deviceName = "TECNO KN3",
          platform = "android",
          location = "Bomet, Kenya",
          online = true,
          isCurrent = true,
        ),
        ActiveLinkedDevice(
          deviceId = "dev_2",
          deviceName = "MacBook Pro",
          platform = "macos",
          location = "Nairobi, Kenya",
          online = false,
          isCurrent = false,
        ),
      ),
    )

    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamLinkDevicesScreen(
          state = state,
          onBack = {},
          onOpenScanner = { scanClicked = true },
          onOpenEnterCode = { enterCodeClicked = true },
          onDismissSubStep = {},
          onCodeCopied = {},
          onRefreshChallenge = {},
          onCodeInputChange = {},
          onSubmitEnteredCode = {},
          onConfirmDeviceApprove = {},
          onConfirmDeviceDeny = {},
          onSelectDeviceDetail = {},
          onRevokeDevice = {},
          onShowLogoutAllDialog = { if (it) logoutAllClicked = true },
          onConfirmLogoutAllOthers = {},
          onRefreshActiveDevices = {},
          onFinishSuccess = {},
        )
      }
    }

    composeRule.onNodeWithText("Link Devices").assertIsDisplayed()
    composeRule.onNodeWithTag("link_devices_qr_container").assertIsDisplayed()
    composeRule.onNodeWithText("7 K 9 Q 2 F 4 B").assertIsDisplayed()
    composeRule.onNodeWithText("Expires in 10 minutes").assertIsDisplayed()
    composeRule.onNodeWithTag("link_devices_scan_qr_button").performClick()
    composeRule.onNodeWithTag("link_devices_enter_code_button").performClick()
    assertTrue(scanClicked)
    assertTrue(enterCodeClicked)
    assertFalse(logoutAllClicked)
  }

  @Test
  fun confirmationCardAndSuccessOverlayRenderAndRespond() {
    var approved = false
    var denied = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.DARK) {
        TelefamLinkDevicesScreen(
          state = DeviceLinkUiState(
            step = DeviceLinkStep.CONFIRM_DEVICE,
            confirmChallengeId = "dl_confirm",
            confirmDevice = DeviceLinkDeviceInfo(
              deviceName = "MacBook Pro",
              platform = "macos",
              location = "Nairobi, Kenya",
              ipMasked = "102.215.XXX.XX",
            ),
          ),
          onBack = {},
          onOpenScanner = {},
          onOpenEnterCode = {},
          onDismissSubStep = {},
          onCodeCopied = {},
          onRefreshChallenge = {},
          onCodeInputChange = {},
          onSubmitEnteredCode = {},
          onConfirmDeviceApprove = { approved = true },
          onConfirmDeviceDeny = { denied = true },
          onSelectDeviceDetail = {},
          onRevokeDevice = {},
          onShowLogoutAllDialog = {},
          onConfirmLogoutAllOthers = {},
          onRefreshActiveDevices = {},
          onFinishSuccess = {},
        )
      }
    }

    composeRule.onNodeWithTag("confirm_link_device_card").assertIsDisplayed()
    composeRule.onNodeWithText("MacBook Pro").assertIsDisplayed()
    composeRule.onNodeWithText("Macos • Nairobi, Kenya").assertIsDisplayed()
    composeRule.onNodeWithTag("confirm_link_approve_button").performClick()
    assertTrue(approved)
    assertFalse(denied)
  }

  @Test
  fun successOverlayShowsLinkedDeviceAndDoneButton() {
    var doneClicked = false
    composeRule.setContent {
      TelefamTheme(themeMode = ThemeMode.LIGHT) {
        TelefamLinkDevicesScreen(
          state = DeviceLinkUiState(
            step = DeviceLinkStep.SUCCESS,
            syncProgress = 1f,
            linkedDeviceSummary = DeviceLinkDeviceInfo(
              deviceName = "iPhone 15 Pro",
              platform = "ios",
              location = "Mombasa, Kenya",
            ),
          ),
          onBack = {},
          onOpenScanner = {},
          onOpenEnterCode = {},
          onDismissSubStep = {},
          onCodeCopied = {},
          onRefreshChallenge = {},
          onCodeInputChange = {},
          onSubmitEnteredCode = {},
          onConfirmDeviceApprove = {},
          onConfirmDeviceDeny = {},
          onSelectDeviceDetail = {},
          onRevokeDevice = {},
          onShowLogoutAllDialog = {},
          onConfirmLogoutAllOthers = {},
          onRefreshActiveDevices = {},
          onFinishSuccess = { doneClicked = true },
        )
      }
    }

    composeRule.onNodeWithTag("link_devices_status_overlay").assertIsDisplayed()
    composeRule.onNodeWithText("Device Linked").assertIsDisplayed()
    composeRule.onNodeWithTag("link_devices_success_done_button").performClick()
    assertTrue(doneClicked)
  }
}
