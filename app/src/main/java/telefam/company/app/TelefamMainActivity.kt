package telefam.company.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import telefam.company.core.ChatPrivacyRoute
import telefam.company.core.FeedModeGroup
import telefam.company.core.VerificationScreenStep
import telefam.company.moderation.IdentityDocumentChoice
import telefam.company.moderation.LivenessPoseTarget
import telefam.company.moderation.LivenessStepSpec
import telefam.company.moderation.ModerationUiState
import telefam.company.ui.components.EditBackgroundsBottomSheet
import telefam.company.ui.components.EditProfileModalSheet
import telefam.company.ui.components.LocalTelefamVerificationBadges
import telefam.company.ui.components.TelefamAnimatedSplashOverlay
import telefam.company.ui.screens.DeviceApprovalWaitScreen
import telefam.company.ui.screens.HomeGlobalSearchOverlay
import telefam.company.ui.screens.IncomingLoginRequestFullScreenOverlay
import telefam.company.ui.screens.LoginApprovedFullScreenOverlay
import telefam.company.ui.screens.ReusableVideoFeedScreen
import telefam.company.ui.screens.TelefamAuthScreen
import telefam.company.ui.screens.TelefamCallOverlayScreen
import telefam.company.ui.screens.TelefamArchivedChatsScreen
import telefam.company.ui.screens.TelefamChatPrivacyHostScreen
import telefam.company.ui.screens.TelefamMessageRequestsScreen
import telefam.company.ui.screens.TelefamCommentsOverlaySheet
import telefam.company.ui.screens.TelefamHomeScreen
import telefam.company.ui.screens.TelefamMatchPreviewScreen
import telefam.company.ui.screens.TelefamNotificationsSheet
import telefam.company.ui.screens.TelefamCampaignAnalyticsScreen
import telefam.company.ui.screens.TelefamCampaignCheckoutScreen
import telefam.company.ui.screens.TelefamCampaignGoalSubscreen
import telefam.company.ui.screens.TelefamCampaignMainScreen
import telefam.company.ui.screens.TelefamGetVerifiedScreen
import telefam.company.ui.screens.TelefamLinkDevicesScreen
import telefam.company.ui.screens.TelefamMyCampaignsScreen
import telefam.company.ui.screens.TelefamOwnerSubscriptionScreen
import telefam.company.ui.screens.TelefamQrScannerScreen
import telefam.company.ui.screens.TelefamVisitorSubscribeScreen
import telefam.company.ui.screens.AppealDocScannerScreen
import telefam.company.ui.screens.AppealDocTypeSelectScreen
import telefam.company.ui.screens.AppealLivenessCameraScreen
import telefam.company.ui.screens.AppealLivenessCompleteScreen
import telefam.company.ui.screens.AppealLivenessIntroScreen
import telefam.company.ui.screens.AppealSubmittingScreen
import telefam.company.notifications.TelefamDeepLinkRouter
import telefam.company.notifications.TelefamPushNotificationHelper
import telefam.company.ui.screens.TelefamOneOnOneChatScreen
import telefam.company.ui.screens.TelefamPhotoGalleryViewer
import telefam.company.ui.screens.TelefamDashboardScreen
import telefam.company.ui.screens.TelefamPostScreen
import telefam.company.ui.screens.TelefamProfileMenuScreen
import telefam.company.ui.screens.TelefamProfileSetupScreen
import telefam.company.ui.screens.TelefamSearchScreen
import telefam.company.ui.screens.TelefamSettingsScreen
import telefam.company.ui.screens.TelefamStarGiftCelebrationOverlay
import telefam.company.ui.screens.TelefamStarsModalHost
import telefam.company.ui.screens.TelefamUserProfileScreen
import telefam.company.moderation.AppealFlowStep
import telefam.company.stars.StarScreenRoute
import telefam.company.ui.screens.TelefamModerationHostScreen
import telefam.company.ui.theme.TelefamTheme
import telefam.company.ui.theme.ThemeMode
import telefam.company.ui.viewmodel.AuthStep
import telefam.company.ui.viewmodel.HomeTab
import telefam.company.ui.viewmodel.TelefamViewModel

private enum class AppRootRoute {
  AUTH,
  PROFILE_SETUP,
  MODERATION,
  HOME,
}

class TelefamMainActivity : ComponentActivity() {
  private val viewModel: TelefamViewModel by viewModels {
    TelefamViewModel.Factory((application as TelefamApplication).repository)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.light(
        android.graphics.Color.TRANSPARENT,
        android.graphics.Color.TRANSPARENT,
      ),
      navigationBarStyle = SystemBarStyle.light(
        android.graphics.Color.TRANSPARENT,
        android.graphics.Color.TRANSPARENT,
      ),
    )

    handleVerificationIntent(intent)

    setContent {
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val systemDark = isSystemInDarkTheme()
      val useDarkBars = when (uiState.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
      }

      val route = when {
        !uiState.isAuthenticated -> AppRootRoute.AUTH
        !uiState.profileCompleted -> AppRootRoute.PROFILE_SETUP
        uiState.isModerationGateActive -> AppRootRoute.MODERATION
        else -> AppRootRoute.HOME
      }

      LaunchedEffect(
        useDarkBars,
        route,
        uiState.authStep,
        uiState.moderationState.appealStep,
        uiState.activeHomeTab,
        uiState.homeFeedState.photoGallery != null,
        uiState.notificationsState.isOpen,
        uiState.feedsState.isSearchOpen,
        uiState.feedsState.searchViewerItems != null,
        uiState.activeUserProfile != null,
        uiState.profileViewerItems != null,
        uiState.postComposer.isOpen,
        uiState.activeSettingsDestination != null,
        uiState.showProfileMenuModal,
        uiState.showDashboardModal,
        uiState.showOwnerSubscriptionModal,
        uiState.showVisitorSubscribeModal,
        uiState.showCampaignModal,
        uiState.showGetVerifiedModal,
        uiState.verificationState.step,
        uiState.showLinkDevicesModal,
        uiState.deviceLinkState.step,
        uiState.starsState.currentRoute,
        uiState.activeChatPrivacyRoute,
        uiState.incomingLoginRequest != null,
        uiState.loginApprovedOverlay != null,
      ) {
        val isApprovalOverlayVisible =
          route == AppRootRoute.HOME && (uiState.incomingLoginRequest != null || uiState.loginApprovedOverlay != null)
        val isWaitScreenVisible =
          route == AppRootRoute.AUTH && (uiState.authStep == AuthStep.DEVICE_APPROVAL_WAIT || uiState.authStep == AuthStep.DEVICE_APPROVAL_DENIED)
        val isModerationDarkCamera = route == AppRootRoute.MODERATION &&
          (uiState.moderationState.appealStep == AppealFlowStep.LIVENESS_CAMERA ||
            uiState.moderationState.appealStep == AppealFlowStep.LIVENESS_COMPLETE)
        val isVerifyDarkCamera = route == AppRootRoute.HOME && uiState.showGetVerifiedModal &&
          (uiState.verificationState.step == VerificationScreenStep.SELFIE_CAMERA ||
            uiState.verificationState.step == VerificationScreenStep.SELFIE_COMPLETE ||
            uiState.verificationState.step == VerificationScreenStep.DOC_SCANNER)
        val isLinkQrScanner = route == AppRootRoute.HOME && uiState.showLinkDevicesModal &&
          uiState.deviceLinkState.step == telefam.company.core.DeviceLinkStep.SCANNER
        val statusBarIsDark = when {
          isApprovalOverlayVisible || isWaitScreenVisible || isModerationDarkCamera || isVerifyDarkCamera || isLinkQrScanner -> true
          route == AppRootRoute.MODERATION -> useDarkBars
          uiState.postComposer.isOpen -> true
          route == AppRootRoute.HOME && uiState.homeFeedState.photoGallery != null -> true
          route == AppRootRoute.HOME && uiState.starsState.currentRoute != null -> {
            if (uiState.starsState.currentRoute == StarScreenRoute.STARS_HUB) useDarkBars else true
          }
          route == AppRootRoute.HOME && uiState.activeSettingsDestination != null -> true
          route == AppRootRoute.HOME && uiState.showDashboardModal -> useDarkBars
          route == AppRootRoute.HOME && uiState.showProfileMenuModal -> useDarkBars
          route == AppRootRoute.HOME && uiState.showOwnerSubscriptionModal -> useDarkBars
          route == AppRootRoute.HOME && uiState.showVisitorSubscribeModal -> useDarkBars
          route == AppRootRoute.HOME && uiState.showCampaignModal -> useDarkBars
          route == AppRootRoute.HOME && uiState.showGetVerifiedModal -> useDarkBars
          route == AppRootRoute.HOME && uiState.showLinkDevicesModal -> useDarkBars
          route == AppRootRoute.HOME && uiState.activeChatPrivacyRoute != null -> {
            if (uiState.activeChatPrivacyRoute == ChatPrivacyRoute.CHATS_THEME) useDarkBars else true
          }
          route == AppRootRoute.HOME && uiState.profileViewerItems != null -> true
          route == AppRootRoute.HOME && uiState.activeUserProfile != null -> {
            val activeProf = uiState.activeUserProfile
            if (activeProf != null && !activeProf.isBlocked && (activeProf.isOwner || activeProf.backgrounds.isNotEmpty())) {
              true
            } else {
              useDarkBars
            }
          }
          route == AppRootRoute.HOME && uiState.feedsState.isSearchOpen -> {
            if (uiState.feedsState.searchViewerItems != null) true else useDarkBars
          }
          route == AppRootRoute.HOME && uiState.notificationsState.isOpen -> useDarkBars
          route == AppRootRoute.HOME && uiState.activeHomeTab == HomeTab.HOME -> useDarkBars
          route == AppRootRoute.HOME && uiState.activeHomeTab == HomeTab.FEEDS -> true
          route == AppRootRoute.HOME && uiState.activeHomeTab == HomeTab.PROFILE -> true
          route == AppRootRoute.AUTH -> useDarkBars
          else -> true
        }
        val navBarIsDark = useDarkBars || isApprovalOverlayVisible || isWaitScreenVisible || isModerationDarkCamera || (
          route == AppRootRoute.HOME && (
            uiState.homeFeedState.photoGallery != null ||
              uiState.profileViewerItems != null ||
              (uiState.activeHomeTab == HomeTab.FEEDS && !uiState.feedsState.isSearchOpen && uiState.activeUserProfile == null)
          )
        )
        enableEdgeToEdge(
          statusBarStyle = if (statusBarIsDark) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
          } else {
            SystemBarStyle.light(
              android.graphics.Color.TRANSPARENT,
              android.graphics.Color.TRANSPARENT,
            )
          },
          navigationBarStyle = if (navBarIsDark) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
          } else {
            SystemBarStyle.light(
              android.graphics.Color.TRANSPARENT,
              android.graphics.Color.TRANSPARENT,
            )
          },
        )
      }

      var showSplash by remember { mutableStateOf(true) }
      LaunchedEffect(uiState.isSessionInitialized) {
        if (uiState.isSessionInitialized) {
          delay(420L)
          showSplash = false
        }
      }

      LaunchedEffect(uiState.starsState.launchCheckoutUrl) {
        val url = uiState.starsState.launchCheckoutUrl
        if (!url.isNullOrBlank()) {
          viewModel.starsController.consumeLaunchCheckoutUrl()
          runCatching {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(viewIntent)
          }.onFailure {
            Toast.makeText(this@TelefamMainActivity, "Open browser to complete checkout", Toast.LENGTH_SHORT).show()
          }
        }
      }

      LaunchedEffect(uiState.starsState.statusMessage) {
        val msg = uiState.starsState.statusMessage
        if (!msg.isNullOrBlank()) {
          Toast.makeText(this@TelefamMainActivity, msg, Toast.LENGTH_SHORT).show()
          viewModel.starsController.clearStatusMessage()
        }
      }

      val activeChatConv = uiState.chatState.activeConversation
      val shouldBlockScreenshots = (route == AppRootRoute.MODERATION && (
        uiState.moderationState.appealStep == AppealFlowStep.LIVENESS_CAMERA ||
          uiState.moderationState.appealStep == AppealFlowStep.DOC_SELECT ||
          uiState.moderationState.appealStep == AppealFlowStep.DOC_CAMERA
        )) || (
        route == AppRootRoute.HOME && (
          uiState.chatState.activeViewOnceOverlay != null ||
            (activeChatConv != null && (uiState.chatPrivacy.blocksScreenshots || !activeChatConv.canScreenshot)) ||
            (uiState.chatPrivacy.blocksScreenshots && (uiState.activeHomeTab == HomeTab.CHATS || uiState.activeChatPrivacyRoute != null))
          )
        )
      DisposableEffect(shouldBlockScreenshots) {
        if (shouldBlockScreenshots) {
          window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
          window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
          window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
      }

      // Register screenshot capture detection (API 34+ ScreenCaptureCallback + fallback MediaStore observer)
      val watchCapture = route == AppRootRoute.HOME && activeChatConv != null
      DisposableEffect(watchCapture, activeChatConv?.conversationId) {
        if (!watchCapture) {
          onDispose { }
        } else {
          val captureCb: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val cb = ScreenCaptureCallback {
              viewModel.chatController.recordScreenshotOrSecurityCapture()
            }
            runCatching { registerScreenCaptureCallback(mainExecutor, cb) }
            cb
          } else {
            null
          }
          val mediaObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
              if (uri?.toString()?.contains("screenshot", ignoreCase = true) == true) {
                viewModel.chatController.recordScreenshotOrSecurityCapture()
              }
            }
          }
          runCatching {
            contentResolver.registerContentObserver(
              MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
              true,
              mediaObserver,
            )
          }
          onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && captureCb is ScreenCaptureCallback) {
              runCatching { unregisterScreenCaptureCallback(captureCb) }
            }
            runCatching { contentResolver.unregisterContentObserver(mediaObserver) }
          }
        }
      }

      TelefamTheme(themeMode = uiState.themeMode) {
        CompositionLocalProvider(LocalTelefamVerificationBadges provides uiState.verificationBadges) {
          BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
          val isWideSplitHost = maxWidth >= 680.dp
          AnimatedContent(
            targetState = route,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "root_route_transition",
          ) { activeRoute ->
            when (activeRoute) {
              AppRootRoute.AUTH -> {
                TelefamAuthScreen(
                  uiState = uiState,
                  onEmailChanged = viewModel::onEmailChanged,
                  onSendOtp = viewModel::sendOtp,
                  onOtpChanged = viewModel::onOtpChanged,
                  onVerifyOtp = viewModel::verifyOtp,
                  onResendOtp = viewModel::resendOtp,
                  onChangeEmail = viewModel::changeEmail,
                  onGoogleTokenSuccess = viewModel::onGoogleSignInSuccess,
                  onGoogleTokenError = viewModel::onGoogleSignInError,
                  onToggleTheme = viewModel::cycleThemeMode,
                  onPrepareTryAnotherWay = viewModel::prepareTryAnotherWayGoogleSignIn,
                )
              }

              AppRootRoute.PROFILE_SETUP -> {
                TelefamProfileSetupScreen(
                  formState = uiState.profileForm,
                  themeMode = uiState.themeMode,
                  onToggleTheme = viewModel::cycleThemeMode,
                  onBackSignOut = viewModel::signOut,
                  onPhotoPickedForCrop = viewModel::onPhotoPickedForCrop,
                  onDismissCrop = viewModel::dismissPhotoCropper,
                  onConfirmCrop = viewModel::confirmCroppedPhoto,
                  onFullNameChanged = viewModel::onProfileFullNameChanged,
                  onUsernameChanged = viewModel::onProfileUsernameChanged,
                  onCountrySelected = viewModel::onProfileCountrySelected,
                  onPhoneDigitsChanged = viewModel::onProfilePhoneDigitsChanged,
                  onGenderSelected = viewModel::onProfileGenderSelected,
                  onDobSelected = viewModel::onProfileDobSelected,
                  onLocationChanged = viewModel::onProfileLocationChanged,
                  onBioChanged = viewModel::onProfileBioChanged,
                  onContinue = viewModel::submitProfileSetup,
                )
              }

              AppRootRoute.MODERATION -> {
                val modCtrl = viewModel.moderationController
                val profName = uiState.ownProfileState?.fullName?.takeIf { it.isNotBlank() }
                  ?: uiState.profileForm.fullName
                val profUser = uiState.ownProfileState?.username?.takeIf { it.isNotBlank() }
                  ?: uiState.profileForm.username
                val profAvatar = uiState.ownProfileState?.avatarUrl?.takeIf { it.isNotBlank() }
                  ?: uiState.savedAvatarLocalPath
                TelefamModerationHostScreen(
                  state = uiState.moderationState,
                  fullName = profName,
                  username = profUser,
                  avatarLocalOrUrl = profAvatar,
                  networkTier = uiState.networkTier,
                  onToggleViolations = modCtrl::toggleViolationDetails,
                  onStartAppeal = modCtrl::startAppealFlow,
                  onAppealBack = modCtrl::navigateBackInAppeal,
                  onSelectCountry = modCtrl::selectCountry,
                  onCountrySearchChanged = modCtrl::onCountrySearchChanged,
                  onPhoneDigitsChanged = modCtrl::onPhoneDigitsChanged,
                  onPhoneOtpChanged = modCtrl::onPhoneOtpChanged,
                  onRequestPhoneOtp = modCtrl::requestPhoneOtp,
                  onVerifyPhoneOtp = modCtrl::verifyPhoneOtp,
                  onBeginLiveness = modCtrl::beginLivenessChallenge,
                  onSubmitLivenessStep = modCtrl::submitLivenessStepFrame,
                  onContinueFromLivenessComplete = modCtrl::continueFromLivenessComplete,
                  onSelectDocType = modCtrl::selectDocumentType,
                  onDocExplanationChanged = modCtrl::onDocExplanationChanged,
                  onOpenDocScanner = modCtrl::openDocumentScanner,
                  onToggleDocFlash = modCtrl::toggleDocFlash,
                  onFlipDocCamera = modCtrl::toggleDocCameraLens,
                  onCapturedDocSide = modCtrl::onDocumentSideCaptured,
                  onRetakeDocSide = modCtrl::retakeCurrentDocumentSide,
                  onConfirmDocSide = modCtrl::confirmCurrentDocumentSide,
                  onRefreshStatus = { modCtrl.syncStatusInBackground(uiState.userId) },
                  onAcknowledgeRestored = modCtrl::acknowledgeRestoredAndEnterAccount,
                  onOpenSupport = viewModel::openModerationHelpSupport,
                  onOpenTerms = viewModel::openModerationTermsPolicies,
                  onSignOut = viewModel::signOut,
                )
              }

              AppRootRoute.HOME -> {
                BackHandler(
                  enabled = uiState.activeHomeTab == HomeTab.CONTACTS &&
                    !uiState.feedsState.isSearchOpen &&
                    uiState.activeUserProfile == null &&
                    !uiState.postComposer.isOpen &&
                    uiState.activeSettingsDestination == null &&
                    !uiState.notificationsState.isOpen &&
                    uiState.homeFeedState.photoGallery == null,
                ) {
                  viewModel.selectHomeTab(HomeTab.HOME)
                }
                TelefamHomeScreen(
                  uiState = uiState,
                  onSelectTab = viewModel::selectHomeTab,
                  onTriggerComingSoon = viewModel::triggerComingSoon,
                  onDismissComingSoon = viewModel::dismissComingSoon,
                  onToggleTheme = viewModel::cycleThemeMode,
                  onContactsSearchChanged = viewModel::onContactsSearchChanged,
                  onContactsFilterSelected = viewModel::onContactsFilterSelected,
                  onToggleContactFollow = viewModel::onToggleContactFollow,
                  onLoadNextContactsPage = viewModel::loadNextContactsPage,
                  onContactsScrollVisibilityChanged = viewModel::onContactsScrollVisibilityChanged,
                  onDismissContactsToast = viewModel::dismissContactsToast,
                  onSelectFeedTab = viewModel::selectFeedTab,
                  onOpenFeedSearch = { viewModel.openFeedSearch("", FeedModeGroup.REELS) },
                  onLoadNextFeedPage = { viewModel.loadNextFeedPage() },
                  onRefreshFeeds = { viewModel.refreshFeeds() },
                  onToggleFeedAuthorFollow = viewModel::onToggleFeedAuthorFollow,
                  onToggleFeedLike = viewModel::onToggleFeedLike,
                  onDoubleTapFeedLike = viewModel::onDoubleTapFeedLike,
                  onCommentClick = viewModel.commentsController::openForPost,
                  onToggleFeedFavourite = viewModel::onToggleFeedFavourite,
                  onShareFeedPost = viewModel::onShareFeedPost,
                  onToggleFeedRepost = viewModel::onToggleFeedRepost,
                  onDownloadFeedVideo = { item -> viewModel.onDownloadFeedVideo(this@TelefamMainActivity, item) },
                  onNotInterestedFeedPost = viewModel::onNotInterestedFeedPost,
                  onReportFeedPost = { postId, reason -> viewModel.onReportFeedPost(postId, reason) },
                  onBlockFeedAuthor = viewModel::onBlockFeedAuthor,
                  onMuteFeedAuthor = viewModel::muteUserAccount,
                  onEditOwnerFeedPost = viewModel::openPostForEdit,
                  onChangeFeedPostPrivacy = viewModel::onChangeFeedPostPrivacy,
                  onDeleteOwnerFeedPost = viewModel::onDeleteOwnerFeedPost,
                  onTapFeedHashtag = viewModel::openPostWithHashtag,
                  onTapFeedAudio = viewModel::openPostWithSong,
                  onRecordFeedWatchProgress = viewModel::onRecordFeedWatchProgress,
                  onRecordPostView = viewModel::recordPostViewOnce,
                  onShowFeedToast = viewModel::showFeedToast,
                  onDismissFeedToast = viewModel::dismissFeedToast,
                  onOpenUserProfile = viewModel::openUserProfile,
                  onToggleProfileFollow = viewModel::toggleFollowOnProfile,
                  onOpenProfileConnections = viewModel::openProfileConnections,
                  onDismissProfileConnections = viewModel::dismissProfileConnections,
                  onLoadMoreProfileConnections = viewModel::loadMoreProfileConnections,
                  onToggleProfileConnectionFollow = viewModel::toggleFollowInConnections,
                  onSelectOwnerProfileTab = viewModel::selectOwnerProfileTab,
                  onOpenEditProfile = viewModel::openEditProfileModal,
                  onOpenProfileBackgrounds = viewModel::openOwnerBackgroundsModal,
                  onOpenProfileSettings = viewModel::openOwnerSettingsModal,
                  onMenuClick = viewModel::openProfileMenuModal,
                  onSelectProfileFilter = viewModel::selectProfilePostFilter,
                  onSelectProfileSort = viewModel::selectProfileSortOrder,
                  onOpenProfilePostViewer = viewModel::openProfilePostViewer,
                  onBlockProfileUser = viewModel::blockUserFromProfile,
                  onUnblockProfileUser = viewModel::unblockUserFromProfile,
                  onReportProfileUser = viewModel::reportUserFromProfile,
                  onShowProfileToast = viewModel::showProfileToast,
                  onDismissProfileToast = viewModel::dismissProfileToast,
                  onSignOut = viewModel::signOut,
                  onOpenChatPrivacy = viewModel::openChatPrivacy,
                  onOpenArchivedChats = viewModel.chatController::openArchivedChatsScreen,
                  onOpenMessageRequests = viewModel.chatController::openMessageRequestsScreen,
                  onOpenHomeChatSearch = viewModel.chatController::openHomeChatSearch,
                  onOpenChatConversation = { conv ->
                    viewModel.chatController.openConversation(conv.conversationId, conv.peerUserId)
                  },
                  onEnterChatMultiSelect = viewModel.chatController::enterConversationMultiSelect,
                  onToggleChatSelection = viewModel.chatController::toggleConversationSelection,
                  onSelectAllChats = viewModel.chatController::selectAllConversations,
                  onExitChatMultiSelect = viewModel.chatController::exitConversationMultiSelect,
                  onBatchChatAction = viewModel.chatController::performBatchConversationAction,
                  onUndoChatBatch = viewModel.chatController::undoLastBatchAction,
                  onDismissChatBatchUndo = viewModel.chatController::dismissUndoBatch,
                  onSelectHomeFeedTab = viewModel::selectHomeFeedTab,
                  onRefreshHomeFeed = { viewModel.refreshHomeFeed(isPullRefresh = true) },
                  onLoadNextHomeFeedPage = { viewModel.loadNextHomeFeedPage() },
                  onToggleHomeReadMore = viewModel::toggleHomeReadMore,
                  onTranslateHomePost = viewModel::translateHomePost,
                  onOpenPhotoGallery = viewModel::openPhotoGallery,
                  onDismissHomeFeedToast = viewModel::dismissHomeFeedToast,
                  onOpenNotifications = viewModel::openNotifications,
                  onOpenHomePostSearch = { viewModel.openFeedSearch("", FeedModeGroup.HOME) },
                  embeddedSplitChatContent = {
                    val splitConv = uiState.chatState.activeConversation
                    if (splitConv != null) {
                      TelefamOneOnOneChatScreen(
                        conversation = splitConv,
                        chatState = uiState.chatState,
                        chatPrivacy = uiState.chatPrivacy,
                        currentUserId = uiState.userId,
                        onBack = viewModel.chatController::closeActiveConversation,
                        onOpenPeerProfile = { peerUid -> viewModel.openUserProfile(peerUid) },
                        onComposerTextChanged = viewModel.chatController::onComposerTextChanged,
                        onSendTextOrEdit = viewModel.chatController::sendCurrentTextOrSaveEdit,
                        onSendGreetingSticker = viewModel.chatController::sendGreetingSticker,
                        onStartEditMessage = viewModel.chatController::startEditingMessage,
                        onCancelEditMessage = viewModel.chatController::cancelEditingMessage,
                        onUnsendMessage = viewModel.chatController::unsendMessageWithSparkles,
                        onDeleteMessageForSelf = viewModel.chatController::deleteMessageForSelf,
                        onStartForwardMessage = viewModel.chatController::startForwardMessage,
                        onDismissForwardMessage = viewModel.chatController::dismissForwardMessage,
                        onConfirmForwardMessage = viewModel.chatController::confirmForwardMessage,
                        onStartVoiceRecording = viewModel.chatController::startVoiceRecording,
                        onStopVoiceRecording = viewModel.chatController::stopVoiceRecordingForPreview,
                        onDiscardVoiceRecording = viewModel.chatController::discardRecordedVoiceNote,
                        onToggleVoicePlayback = viewModel.chatController::toggleVoicePlayback,
                        onToggleVoicePreviewViewOnce = viewModel.chatController::setVoicePreviewViewOnce,
                        onSelectVoicePreviewTtl = viewModel.chatController::setVoicePreviewTtlSec,
                        onSendVoiceNote = viewModel.chatController::sendRecordedVoiceNote,
                        onOpenViewOnceVoice = viewModel.chatController::openViewOnceVoiceMessage,
                        onBurnViewOnceVoice = viewModel.chatController::closeAndBurnActiveViewOnce,
                        onOpenGiflyPicker = { viewModel.chatController.openGiflyPicker("stickers") },
                        onCloseGiflyPicker = viewModel.chatController::closeGiflyPicker,
                        onSelectGiflyTab = viewModel.chatController::selectGiflyTab,
                        onGiflyQueryChanged = viewModel.chatController::onGiflyQueryChanged,
                        onLoadMoreGifly = viewModel.chatController::loadNextGiflyPage,
                        onPreviewGiflyItem = viewModel.chatController::previewGiflyItem,
                        onSendPreviewGifly = viewModel.chatController::sendPreviewedGiflyItem,
                        onToggleMuteConversation = viewModel.chatController::toggleMuteActiveConversation,
                        onBlockPeer = viewModel.chatController::blockPeerFromActiveChat,
                        onReportPeer = viewModel.chatController::reportPeerFromActiveChat,
                        onOpenSharedMediaTab = viewModel.chatController::openSharedMediaTab,
                        onOpenSendStars = { viewModel.starsController.openSendStarsForConversation(splitConv) },
                        onTriggerComingSoon = viewModel::triggerComingSoon,
                        onDismissToast = viewModel.chatController::dismissChatToast,
                        showEmbeddedSplitHeader = true,
                        onStartAudioCall = { viewModel.chatController.startAudioOrVideoCall(isVideo = false) },
                        onStartVideoCall = { viewModel.chatController.startAudioOrVideoCall(isVideo = true) },
                        onStartReply = viewModel.chatController::startReplyingToMessage,
                        onCancelReply = viewModel.chatController::cancelReplyingToMessage,
                        onLoadE2eeVerification = {
                          viewModel.chatController.loadE2eeVerification(splitConv.conversationId, splitConv.peerUserId)
                        },
                      )
                    }
                  },
                )
              }
            }
          }

          // Compact Handheld Full-Screen 1-on-1 E2EE Chat Overlay (Wide screens show it split-screen inside Home)
          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && !isWideSplitHost && uiState.chatState.activeConversation != null,
            enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut(),
          ) {
            val activeConv = uiState.chatState.activeConversation
            if (activeConv != null) {
              TelefamOneOnOneChatScreen(
                conversation = activeConv,
                chatState = uiState.chatState,
                chatPrivacy = uiState.chatPrivacy,
                currentUserId = uiState.userId,
                onBack = viewModel.chatController::closeActiveConversation,
                onOpenPeerProfile = { peerUid -> viewModel.openUserProfile(peerUid) },
                onComposerTextChanged = viewModel.chatController::onComposerTextChanged,
                onSendTextOrEdit = viewModel.chatController::sendCurrentTextOrSaveEdit,
                onSendGreetingSticker = viewModel.chatController::sendGreetingSticker,
                onStartEditMessage = viewModel.chatController::startEditingMessage,
                onCancelEditMessage = viewModel.chatController::cancelEditingMessage,
                onUnsendMessage = viewModel.chatController::unsendMessageWithSparkles,
                onDeleteMessageForSelf = viewModel.chatController::deleteMessageForSelf,
                onStartForwardMessage = viewModel.chatController::startForwardMessage,
                onDismissForwardMessage = viewModel.chatController::dismissForwardMessage,
                onConfirmForwardMessage = viewModel.chatController::confirmForwardMessage,
                onStartVoiceRecording = viewModel.chatController::startVoiceRecording,
                onStopVoiceRecording = viewModel.chatController::stopVoiceRecordingForPreview,
                onDiscardVoiceRecording = viewModel.chatController::discardRecordedVoiceNote,
                onToggleVoicePlayback = viewModel.chatController::toggleVoicePlayback,
                onToggleVoicePreviewViewOnce = viewModel.chatController::setVoicePreviewViewOnce,
                onSelectVoicePreviewTtl = viewModel.chatController::setVoicePreviewTtlSec,
                onSendVoiceNote = viewModel.chatController::sendRecordedVoiceNote,
                onOpenViewOnceVoice = viewModel.chatController::openViewOnceVoiceMessage,
                onBurnViewOnceVoice = viewModel.chatController::closeAndBurnActiveViewOnce,
                onOpenGiflyPicker = { viewModel.chatController.openGiflyPicker("stickers") },
                onCloseGiflyPicker = viewModel.chatController::closeGiflyPicker,
                onSelectGiflyTab = viewModel.chatController::selectGiflyTab,
                onGiflyQueryChanged = viewModel.chatController::onGiflyQueryChanged,
                onLoadMoreGifly = viewModel.chatController::loadNextGiflyPage,
                onPreviewGiflyItem = viewModel.chatController::previewGiflyItem,
                onSendPreviewGifly = viewModel.chatController::sendPreviewedGiflyItem,
                onToggleMuteConversation = viewModel.chatController::toggleMuteActiveConversation,
                onBlockPeer = viewModel.chatController::blockPeerFromActiveChat,
                onReportPeer = viewModel.chatController::reportPeerFromActiveChat,
                onOpenSharedMediaTab = viewModel.chatController::openSharedMediaTab,
                onOpenSendStars = { viewModel.starsController.openSendStarsForConversation(activeConv) },
                onTriggerComingSoon = viewModel::triggerComingSoon,
                onDismissToast = viewModel.chatController::dismissChatToast,
                showEmbeddedSplitHeader = false,
                onStartAudioCall = { viewModel.chatController.startAudioOrVideoCall(isVideo = false) },
                onStartVideoCall = { viewModel.chatController.startAudioOrVideoCall(isVideo = true) },
                onStartReply = viewModel.chatController::startReplyingToMessage,
                onCancelReply = viewModel.chatController::cancelReplyingToMessage,
                onLoadE2eeVerification = {
                  viewModel.chatController.loadE2eeVerification(activeConv.conversationId, activeConv.peerUserId)
                },
              )
            }
          }

          // Home Global Search Overlay (Conversations + Local Decrypted Messages + People)
          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.chatState.isHomeSearchOpen,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
          ) {
            HomeGlobalSearchOverlay(
              chatState = uiState.chatState,
              onQueryChanged = viewModel.chatController::onHomeChatSearchQueryChanged,
              onTabSelected = viewModel.chatController::selectHomeSearchTab,
              onClearRecent = viewModel.chatController::clearRecentSearches,
              onOpenConversation = { conv ->
                viewModel.chatController.recordRecentSearchConversation(conv)
                viewModel.chatController.closeHomeChatSearch()
                viewModel.selectHomeTab(HomeTab.CHATS)
                viewModel.chatController.openConversation(conv.conversationId, conv.peerUserId)
              },
              onOpenPersonChat = { person ->
                viewModel.chatController.closeHomeChatSearch()
                viewModel.selectHomeTab(HomeTab.CHATS)
                viewModel.chatController.openDirectChat(
                  peerUserId = person.userId,
                  peerFullName = person.fullName,
                  peerUsername = person.username,
                  peerAvatarUrl = person.avatarUrl,
                )
              },
              onClose = viewModel.chatController::closeHomeChatSearch,
            )
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.chatState.showArchivedChatsScreen,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
          ) {
            TelefamArchivedChatsScreen(
              archivedConversations = uiState.chatState.archivedConversations,
              onBack = viewModel.chatController::closeArchivedChatsScreen,
              onOpenConversation = { conv ->
                viewModel.chatController.closeArchivedChatsScreen()
                viewModel.selectHomeTab(HomeTab.CHATS)
                viewModel.chatController.openConversation(conv.conversationId, conv.peerUserId)
              },
              onUnarchive = viewModel.chatController::unarchiveConversation,
            )
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.chatState.showMessageRequestsScreen,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
          ) {
            TelefamMessageRequestsScreen(
              requests = uiState.chatState.messageRequests,
              busyIds = uiState.chatState.activeRequestActionIds,
              onBack = viewModel.chatController::closeMessageRequestsScreen,
              onOpenConversation = { conv ->
                viewModel.chatController.closeMessageRequestsScreen()
                viewModel.selectHomeTab(HomeTab.CHATS)
                viewModel.chatController.openConversation(conv.conversationId, conv.peerUserId)
              },
              onAccept = { id -> viewModel.chatController.respondToMessageRequest(id, "accept") },
              onDecline = { id -> viewModel.chatController.respondToMessageRequest(id, "decline") },
              onBlock = { id -> viewModel.chatController.respondToMessageRequest(id, "block") },
            )
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.feedsState.isSearchOpen,
            enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut(),
          ) {
            TelefamSearchScreen(
              feedsState = uiState.feedsState,
              networkTier = uiState.effectiveNetworkTierForFeeds,
              isHostActive = uiState.activeUserProfile == null && !uiState.postComposer.isOpen && uiState.activeSettingsDestination == null,
              onQueryChanged = viewModel::onFeedSearchQueryChanged,
              onShortcutSelected = viewModel::onFeedSearchShortcutSelected,
              onOpenCardAtIndex = viewModel::openSearchResultViewer,
              onCloseViewer = viewModel::closeSearchResultViewer,
              onBack = viewModel::closeFeedSearch,
              onToggleFollowAuthor = viewModel::onToggleFeedAuthorFollow,
              onToggleLike = viewModel::onToggleFeedLike,
              onDoubleTapLike = viewModel::onDoubleTapFeedLike,
              onCommentClick = viewModel.commentsController::openForPost,
              onToggleFavourite = viewModel::onToggleFeedFavourite,
              onShareRecorded = viewModel::onShareFeedPost,
              onToggleRepost = viewModel::onToggleFeedRepost,
              onDownloadVideo = { item -> viewModel.onDownloadFeedVideo(this@TelefamMainActivity, item) },
              onNotInterested = viewModel::onNotInterestedFeedPost,
              onReportPost = { postId, reason -> viewModel.onReportFeedPost(postId, reason) },
              onBlockAuthor = viewModel::onBlockFeedAuthor,
              onMuteAuthor = viewModel::muteUserAccount,
              onEditOwnerPost = viewModel::openPostForEdit,
              onChangePostPrivacy = viewModel::onChangeFeedPostPrivacy,
              onDeleteOwnerPost = viewModel::onDeleteOwnerFeedPost,
              onTapHashtag = viewModel::openPostWithHashtag,
              onTapAudio = viewModel::openPostWithSong,
              onRecordWatchProgress = viewModel::onRecordFeedWatchProgress,
              onRecordPostView = viewModel::recordPostViewOnce,
              translationsByPostId = uiState.homeFeedState.translationsByPostId,
              onTranslatePost = viewModel::translateHomePost,
              onOpenAuthorProfile = { uid ->
                viewModel.closeSearchResultViewer()
                viewModel.openUserProfile(uid)
              },
              autoplayVideos = uiState.settings.contentPreferences.autoplayVideos,
              captionsEnabled = uiState.settings.contentPreferences.captionsEnabled,
              reducedMotion = uiState.settings.contentPreferences.reducedMotion,
              onShowToast = viewModel::showFeedToast,
            )
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.notificationsState.isOpen,
            enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut(),
          ) {
            TelefamNotificationsSheet(
              state = uiState.notificationsState,
              showBackButton = true,
              isMuted = uiState.settings.notifications.masterPause,
              onBack = viewModel::dismissNotifications,
              onRefresh = viewModel::refreshNotifications,
              onLoadMore = viewModel::loadMoreNotifications,
              onSelectFilter = viewModel::selectNotificationFilter,
              onMarkAllRead = viewModel::markAllNotificationsRead,
              onClearAll = viewModel::clearAllNotifications,
              onToggleMute = viewModel::toggleMuteNotifications,
              onOpenNotificationPreferences = viewModel::openNotificationPreferencesFromSheet,
              onToggleFollowBack = viewModel::toggleFollowFromNotification,
              onClickNotification = viewModel::onNotificationClicked,
            )
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.notificationsState.matchPreview.isOpen,
            enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut(),
          ) {
            TelefamMatchPreviewScreen(
              state = uiState.notificationsState.matchPreview,
              onBack = viewModel::dismissMatchPreview,
              onWatchMatched = viewModel::watchMatchedVideo,
              onSubmitAppeal = viewModel::submitMatchAppeal,
            )
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.activeUserProfile != null,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
          ) {
            val activeProfile = uiState.activeUserProfile
            if (activeProfile != null) {
              LaunchedEffect(uiState.profileToastMessage) {
                val toastMsg = uiState.profileToastMessage
                if (!toastMsg.isNullOrBlank()) {
                  Toast.makeText(this@TelefamMainActivity, toastMsg, Toast.LENGTH_SHORT).show()
                  viewModel.dismissProfileToast()
                }
              }
              TelefamUserProfileScreen(
                profile = activeProfile,
                isEmbeddedOwnProfileTab = false,
                bottomChromePadding = 0.dp,
                onBack = viewModel::closeTopUserProfile,
                onToggleFollow = { viewModel.toggleFollowOnProfile(activeProfile.userId) },
                onMessageClick = {
                  viewModel.closeTopUserProfile()
                  viewModel.selectHomeTab(HomeTab.CHATS)
                  viewModel.chatController.openDirectChat(
                    peerUserId = activeProfile.userId,
                    peerFullName = activeProfile.fullName,
                    peerUsername = activeProfile.username,
                    peerAvatarUrl = activeProfile.avatarUrl.orEmpty(),
                  )
                },
                onSubscribeClick = { viewModel.openVisitorSubscribeScreen(activeProfile.userId) },
                onOpenConnections = { isFollowers -> viewModel.openProfileConnections(activeProfile.userId, isFollowers) },
                onDismissConnections = { viewModel.dismissProfileConnections(activeProfile.userId) },
                onLoadMoreConnections = { viewModel.loadMoreProfileConnections(activeProfile.userId) },
                onToggleConnectionFollow = { targetId -> viewModel.toggleFollowInConnections(activeProfile.userId, targetId) },
                onOpenUserProfile = viewModel::openUserProfile,
                onSelectOwnerTab = { tab -> viewModel.selectOwnerProfileTab(activeProfile.userId, tab) },
                onOpenEditProfile = viewModel::openEditProfileModal,
                onOpenBackgrounds = viewModel::openOwnerBackgroundsModal,
                onOpenSettings = viewModel::openOwnerSettingsModal,
                onOpenMenu = viewModel::openProfileMenuModal,
                onSelectFilter = { filter -> viewModel.selectProfilePostFilter(activeProfile.userId, filter) },
                onSelectSort = { sort -> viewModel.selectProfileSortOrder(activeProfile.userId, sort) },
                onOpenPostAtIndex = viewModel::openProfilePostViewer,
                onBlockUser = { viewModel.blockUserFromProfile(activeProfile.userId) },
                onUnblockUser = { viewModel.unblockUserFromProfile(activeProfile.userId) },
                onMuteToggle = {
                  if (activeProfile.isMuted) {
                    viewModel.unmuteAccountFromSettings(activeProfile.userId)
                  } else {
                    viewModel.muteUserAccount(activeProfile.userId)
                  }
                },
                onReportUser = { reason, details -> viewModel.reportUserFromProfile(activeProfile.userId, reason, details) },
                onShowToast = viewModel::showProfileToast,
                onToggleTheme = viewModel::cycleThemeMode,
                onSignOut = viewModel::signOut,
                reducedMotion = uiState.settings.contentPreferences.reducedMotion,
              )
            }
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.profileViewerItems != null,
            enter = fadeIn(),
            exit = fadeOut(),
          ) {
            val viewerList = uiState.profileViewerItems
            if (!viewerList.isNullOrEmpty()) {
              androidx.activity.compose.BackHandler(enabled = true) {
                viewModel.closeProfilePostViewer()
              }
              ReusableVideoFeedScreen(
                items = viewerList,
                initialIndex = uiState.profileViewerInitialIndex,
                isStandaloneViewer = true,
                isHostActive = !uiState.postComposer.isOpen && uiState.activeSettingsDestination == null,
                networkTier = uiState.effectiveNetworkTierForFeeds,
                streamAccessToken = uiState.feedsState.streamAccessToken,
                streamDeviceFp = uiState.feedsState.streamDeviceFp,
                bottomChromePadding = 0.dp,
                onSearchClick = {
                  viewModel.closeProfilePostViewer()
                  viewModel.openFeedSearch("")
                },
                onBackClick = viewModel::closeProfilePostViewer,
                onToggleFollowAuthor = viewModel::onToggleFeedAuthorFollow,
                onToggleLike = viewModel::onToggleFeedLike,
                onDoubleTapLike = viewModel::onDoubleTapFeedLike,
                onCommentClick = viewModel.commentsController::openForPost,
                onToggleFavourite = viewModel::onToggleFeedFavourite,
                onShareRecorded = viewModel::onShareFeedPost,
                onToggleRepost = viewModel::onToggleFeedRepost,
                onDownloadVideo = { item -> viewModel.onDownloadFeedVideo(this@TelefamMainActivity, item) },
                onNotInterested = viewModel::onNotInterestedFeedPost,
                onReportPost = { postId, reason -> viewModel.onReportFeedPost(postId, reason) },
                onBlockAuthor = viewModel::onBlockFeedAuthor,
                onMuteAuthor = viewModel::muteUserAccount,
                onEditOwnerPost = { item ->
                  viewModel.closeProfilePostViewer()
                  viewModel.openPostForEdit(item)
                },
                onChangePostPrivacy = viewModel::onChangeFeedPostPrivacy,
                onDeleteOwnerPost = { postId ->
                  viewModel.onDeleteOwnerFeedPost(postId)
                  viewModel.closeProfilePostViewer()
                },
                onTapHashtag = { tag, mode ->
                  viewModel.closeProfilePostViewer()
                  viewModel.openPostWithHashtag(tag, mode)
                },
                onTapAudio = { song, mode ->
                  viewModel.closeProfilePostViewer()
                  viewModel.openPostWithSong(song, mode)
                },
                onRecordWatchProgress = viewModel::onRecordFeedWatchProgress,
                onRecordPostView = viewModel::recordPostViewOnce,
                translationsByPostId = uiState.homeFeedState.translationsByPostId,
                onTranslatePost = viewModel::translateHomePost,
                onOpenAuthorProfile = { uid ->
                  viewModel.closeProfilePostViewer()
                  viewModel.openUserProfile(uid)
                },
                autoplayVideos = uiState.settings.contentPreferences.autoplayVideos,
                captionsEnabled = uiState.settings.contentPreferences.captionsEnabled,
                reducedMotion = uiState.settings.contentPreferences.reducedMotion,
                onShowToast = viewModel::showFeedToast,
              )
            }
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.postComposer.isOpen,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
          ) {
            val authorDisplay = uiState.ownProfileState?.fullName?.ifBlank { uiState.profileForm.fullName }
              ?: uiState.profileForm.fullName
            val authorAvatar = uiState.ownProfileState?.avatarUrl ?: uiState.savedAvatarLocalPath
            TelefamPostScreen(
              state = uiState.postComposer,
              authorName = authorDisplay,
              authorAvatarUrl = authorAvatar,
              authorIsVerified = uiState.ownProfileState?.isOwner == true && uiState.ownProfileState?.isBlocked == false,
              onClose = viewModel::closePostComposer,
              onSelectMode = viewModel::onPostModeSelected,
              onTextChanged = viewModel::onPostTextChanged,
              onCaptionChanged = viewModel::onPostCaptionChanged,
              onSelectTheme = viewModel::onPostThemeSelected,
              onSelectFont = viewModel::onPostFontSelected,
              onSelectPrivacy = viewModel::onPostPrivacySelected,
              onAllowCommentsChanged = viewModel::onPostAllowCommentsChanged,
              onWhoCanCommentSelected = viewModel::onPostWhoCanCommentSelected,
              onAllowDownloadsChanged = viewModel::onPostAllowDownloadsChanged,
              onAiGeneratedChanged = viewModel::onPostAiGeneratedChanged,
              onPhotosPicked = viewModel::onPostPhotosPicked,
              onRemovePhoto = viewModel::removePostPhoto,
              onVideoPicked = viewModel::onPostVideoPicked,
              onClearVideo = viewModel::clearPostVideo,
              onTrimChanged = viewModel::onVideoTrimChanged,
              onSelectThumbnailFrame = viewModel::onSelectVideoThumbnailFrame,
              onCustomThumbnailPicked = viewModel::onPostCustomThumbnailPicked,
              onToggleMuteOriginalAudio = viewModel::onToggleMuteOriginalAudio,
              onOpenSongSheet = viewModel::openSongSheet,
              onDismissSongSheet = viewModel::dismissSongSheet,
              onSongQueryChanged = viewModel::onSongSearchChanged,
              onSelectSong = viewModel::selectSongTrack,
              onToggleSongPreview = viewModel::toggleSongPreview,
              onClearSong = viewModel::clearSelectedSong,
              onOpenTagPeopleSheet = viewModel::openTagPeopleSheet,
              onDismissTagPeopleSheet = viewModel::dismissTagPeopleSheet,
              onTagPeopleQueryChanged = viewModel::onTagPeopleSearchChanged,
              onTogglePendingTagPerson = viewModel::togglePendingTaggedPerson,
              onConfirmTaggedPeople = viewModel::confirmTaggedPeople,
              onOpenHashtagsSheet = viewModel::openHashtagsSheet,
              onDismissHashtagsSheet = viewModel::dismissHashtagsSheet,
              onHashtagQueryChanged = viewModel::onHashtagSearchChanged,
              onToggleHashtag = viewModel::toggleHashtagSelection,
              onShare = viewModel::sharePost,
              onDuplicateRemove = viewModel::onDuplicateRemove,
              onDuplicateAppeal = viewModel::onDuplicateAppeal,
              onDuplicatePostAnyway = viewModel::onDuplicatePostAnyway,
              onBlockedAppeal = viewModel::onBlockedContentAppeal,
            )
          }

          val activeOwnerProfileForModals = uiState.activeUserProfile?.takeIf { it.isOwner } ?: uiState.ownProfileState

          AnimatedVisibility(
            visible = (route == AppRootRoute.HOME || route == AppRootRoute.MODERATION) && uiState.activeSettingsDestination != null,
            enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut(),
          ) {
            TelefamSettingsScreen(
              uiState = uiState,
              onNavigateBack = viewModel::navigateSettingsBack,
              onOpenDestination = viewModel::navigateToSettings,
              onSearchQueryChanged = viewModel::onSettingsSearchQueryChanged,
              onToggleTheme = viewModel::cycleThemeMode,
              onUpdatePrivacy = viewModel::updatePrivacySettings,
              onUpdateNotifications = viewModel::updateNotificationSettings,
              onUpdateContentPreferences = viewModel::updateContentPreferences,
              onUpdateSyncPreferences = viewModel::updateSyncPreferences,
              onTriggerManualSync = viewModel::triggerManualSyncNow,
              onRefreshSyncStatus = viewModel::refreshOfflineSyncStatus,
              onRestrictedTabSelected = viewModel::onRestrictedAccountsTabSelected,
              onRestrictedQueryChanged = viewModel::onRestrictedAccountsQueryChanged,
              onUnblockAccount = viewModel::unblockAccountFromSettings,
              onUnmuteAccount = viewModel::unmuteAccountFromSettings,
              onSubmitProblemReport = viewModel::submitProblemReport,
              onClearLastCreatedTicket = viewModel::clearLastCreatedTicket,
              onSearchFaq = viewModel::searchFaqs,
              onRefreshTickets = viewModel::refreshSupportTickets,
              onRefreshStatus = viewModel::refreshSystemStatus,
              onSelectLegalDoc = viewModel::selectLegalDocument,
              onCheckAppUpdates = viewModel::checkAppUpdates,
              onShowToast = viewModel::showProfileToast,
              onRequestLogout = viewModel::requestLogoutConfirmation,
              onDismissLogoutDialog = viewModel::dismissLogoutConfirmation,
              onToggleLogoutAllDevices = viewModel::setLogoutAllDevicesChoice,
              onConfirmLogout = viewModel::confirmSignOut,
            )
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.showProfileMenuModal,
            enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut(),
          ) {
            TelefamProfileMenuScreen(
              onBack = viewModel::dismissProfileMenuModal,
              onDashboardClick = viewModel::openDashboardFromMenu,
              onStarsClick = viewModel::openStarsFromMenu,
              onSubscriptionClick = viewModel::openOwnerSubscriptionFromMenu,
              onCreateCampaignClick = viewModel::openCreateCampaignFromMenu,
              onGetVerifiedClick = viewModel::openGetVerifiedFromMenu,
              onLinkedDevicesClick = viewModel::openLinkDevicesFromMenu,
              onComingSoonItemClick = { title, tag ->
                viewModel.triggerComingSoon(title, tag)
              },
            )
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.showOwnerSubscriptionModal,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
          ) {
            TelefamOwnerSubscriptionScreen(
              state = uiState.ownerSubscriptionState,
              reducedMotion = uiState.settings.contentPreferences.reducedMotion,
              onBack = viewModel::dismissOwnerSubscriptionModal,
              onSelectTab = viewModel::selectOwnerSubscriptionTab,
              onSaveGoal = viewModel::saveSubscriptionGoal,
              onLoadMoreSubscribers = { viewModel.loadMySubscribers(reset = false) },
              onSelectAnalyticsRange = viewModel::selectSubscriptionAnalyticsRange,
              onOpenMySubscriptions = viewModel::openMySubscriptionsSheet,
              onDismissMySubscriptions = viewModel::dismissMySubscriptionsSheet,
              onUnsubscribe = viewModel::unsubscribeFromOwnerSheet,
              onOpenCreatorProfile = { uid ->
                viewModel.dismissOwnerSubscriptionModal()
                viewModel.openUserProfile(uid)
              },
              onRefresh = viewModel::refreshOwnerSubscriptionHub,
            )
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.showCampaignModal,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
          ) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val launchSafeHttps: (String) -> Unit = { url ->
              if (url.startsWith("https://", ignoreCase = true)) {
                runCatching {
                  ctx.startActivity(
                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)),
                  )
                }
              }
            }
            val cs = uiState.campaignState
            when (cs.step) {
              telefam.company.core.CampaignScreenStep.MAIN -> TelefamCampaignMainScreen(
                state = cs,
                onBack = viewModel::navigateBackInCampaignFlow,
                onOpenMyCampaigns = { viewModel.openMyCampaignsScreen("all") },
                onSelectGoal = viewModel::selectCampaignGoal,
                onSelectContentSource = viewModel::selectCampaignContentSource,
                onTogglePost = viewModel::toggleCampaignPost,
                onToggleSeries = viewModel::toggleCampaignSeries,
                onPasteUrlChange = viewModel::updateCampaignPasteUrlDraft,
                onAddPastedUrl = viewModel::addCampaignPastedUrl,
                onRemovePastedUrl = viewModel::removeCampaignPastedUrl,
                onOpenContentViewer = { viewModel.setCampaignContentViewerVisible(true) },
                onDismissContentViewer = { viewModel.setCampaignContentViewerVisible(false) },
                onOpenCreateSeries = { viewModel.setCampaignCreateSeriesVisible(true) },
                onDismissCreateSeries = { viewModel.setCampaignCreateSeriesVisible(false) },
                onCreateSeriesSubmit = viewModel::createSeriesFromCampaign,
                onSelectTier = viewModel::selectCampaignTier,
                onContinue = viewModel::goToCampaignGoalSubscreen,
              )
              telefam.company.core.CampaignScreenStep.GOAL_CONFIG -> TelefamCampaignGoalSubscreen(
                state = cs,
                onBack = viewModel::navigateBackInCampaignFlow,
                onUpdateConfig = viewModel::updateCampaignGoalConfig,
                onUpdateDuration = viewModel::updateCampaignDuration,
                onOpenCreateSeries = { viewModel.setCampaignCreateSeriesVisible(true) },
                onSaveAndReview = viewModel::saveCampaignAndOpenCheckout,
              )
              telefam.company.core.CampaignScreenStep.CHECKOUT_REVIEW -> TelefamCampaignCheckoutScreen(
                state = cs,
                onBack = viewModel::navigateBackInCampaignFlow,
                onOpenProviderSheet = { viewModel.setCampaignProviderSheetVisible(true) },
                onDismissProviderSheet = { viewModel.setCampaignProviderSheetVisible(false) },
                onStartCheckout = { provider -> viewModel.startCampaignPayment(provider, launchSafeHttps) },
                onOpenCheckoutUrl = launchSafeHttps,
                onViewCampaignAnalytics = { cid -> viewModel.openCampaignAnalytics(cid) },
              )
              telefam.company.core.CampaignScreenStep.MY_CAMPAIGNS -> TelefamMyCampaignsScreen(
                state = cs,
                onBack = viewModel::navigateBackInCampaignFlow,
                onCreateNew = viewModel::resetCampaignBuilderToMain,
                onSelectFilter = { viewModel.openMyCampaignsScreen(it) },
                onOpenAnalytics = { cid -> viewModel.openCampaignAnalytics(cid) },
              )
              telefam.company.core.CampaignScreenStep.ANALYTICS -> TelefamCampaignAnalyticsScreen(
                state = cs,
                onBack = viewModel::navigateBackInCampaignFlow,
                onSelectRange = { rng ->
                  cs.activeAnalytics?.campaign?.campaignId?.let { cid ->
                    viewModel.openCampaignAnalytics(cid, rng)
                  }
                },
                onOpenSubmissions = viewModel::openCampaignSubmissions,
                onDismissSubmissions = viewModel::dismissCampaignSubmissions,
                onRenew = viewModel::startRenewCampaignFlow,
              )
            }
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.showGetVerifiedModal,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
          ) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val launchSafeHttps: (String) -> Unit = { url ->
              if (url.startsWith("https://", ignoreCase = true)) {
                runCatching {
                  ctx.startActivity(
                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)),
                  )
                }
              }
            }
            val vs = uiState.verificationState
            var verifyCamState by remember(vs.activeApplication?.applicationId, uiState.showGetVerifiedModal) {
              mutableStateOf(
                ModerationUiState(
                  livenessSteps = listOf(
                    LivenessStepSpec(0, LivenessPoseTarget.TURN_RIGHT, 600L, 14f, 0f, false),
                    LivenessStepSpec(1, LivenessPoseTarget.TURN_LEFT, 600L, 14f, 0f, false),
                    LivenessStepSpec(2, LivenessPoseTarget.LOOK_UP, 600L, 0f, 10f, false),
                  ),
                  selectedDocType = IdentityDocumentChoice.entries.firstOrNull { it.apiValue == vs.selectedDocType }
                    ?: IdentityDocumentChoice.NATIONAL_ID,
                ),
              )
            }
            val ownFullName = uiState.ownProfileState?.fullName?.takeIf { it.isNotBlank() }
              ?: uiState.profileForm.fullName.ifBlank { "Telefam Member" }
            val ownUsername = uiState.ownProfileState?.username?.takeIf { it.isNotBlank() }
              ?: uiState.profileForm.username.ifBlank { "member" }
            val ownAvatar = uiState.ownProfileState?.avatarUrl.orEmpty()

            when (vs.step) {
              VerificationScreenStep.OVERVIEW,
              VerificationScreenStep.PAYMENT_WAIT,
              VerificationScreenStep.STATUS_DETAIL -> TelefamGetVerifiedScreen(
                userFullName = ownFullName,
                userUsername = ownUsername,
                userAvatarUrl = ownAvatar,
                state = vs,
                onBack = viewModel::navigateBackInVerificationFlow,
                onSelectTier = viewModel::selectVerificationTier,
                onSelectCycle = viewModel::selectVerificationCycle,
                onPrimaryAction = viewModel::startOrApplyVerificationTier,
                onOpenProviderSheet = { viewModel.setVerificationProviderSheetVisible(true) },
                onDismissProviderSheet = { viewModel.setVerificationProviderSheetVisible(false) },
                onStartCheckout = { provider -> viewModel.startVerificationCheckout(provider, launchSafeHttps) },
                onOpenCheckoutUrl = launchSafeHttps,
                onStartSelfieVerification = { viewModel.setVerificationStep(VerificationScreenStep.SELFIE_INTRO) },
                onRetryVerification = viewModel::retryRejectedVerification,
                onStartRenew = viewModel::startVerificationRenew,
                onOpenCancelDialog = { viewModel.setVerificationCancelDialogVisible(true) },
                onDismissCancelDialog = { viewModel.setVerificationCancelDialogVisible(false) },
                onConfirmCancel = viewModel::confirmCancelVerification,
                onRefresh = viewModel::refreshVerificationOverview,
                onOpenUpgradeOverview = viewModel::openVerificationUpgradeOverview,
              )
              VerificationScreenStep.SELFIE_INTRO -> AppealLivenessIntroScreen(
                isLoading = vs.isSubmitting,
                errorMessage = vs.errorMessage,
                onBack = viewModel::navigateBackInVerificationFlow,
                onReady = {
                  verifyCamState = verifyCamState.copy(
                    currentLivenessStepIndex = 0,
                    livenessSteps = verifyCamState.livenessSteps.map { it.copy(completed = false) },
                    errorMessage = null,
                  )
                  viewModel.setVerificationStep(VerificationScreenStep.SELFIE_CAMERA)
                },
              )
              VerificationScreenStep.SELFIE_CAMERA -> AppealLivenessCameraScreen(
                state = verifyCamState,
                onBack = viewModel::navigateBackInVerificationFlow,
                onStepCaptured = { _, _, _, _, _, _, _, _, _, jpegBytes ->
                  viewModel.storeVerificationSelfie(jpegBytes)
                  val idx = verifyCamState.currentLivenessStepIndex
                  val updatedSteps = verifyCamState.livenessSteps.mapIndexed { i, step ->
                    if (i == idx) step.copy(completed = true) else step
                  }
                  if (idx + 1 >= updatedSteps.size) {
                    verifyCamState = verifyCamState.copy(livenessSteps = updatedSteps, errorMessage = null)
                    viewModel.setVerificationStep(VerificationScreenStep.SELFIE_COMPLETE)
                  } else {
                    verifyCamState = verifyCamState.copy(
                      livenessSteps = updatedSteps,
                      currentLivenessStepIndex = idx + 1,
                      errorMessage = null,
                    )
                  }
                },
              )
              VerificationScreenStep.SELFIE_COMPLETE -> AppealLivenessCompleteScreen(
                onContinue = { viewModel.setVerificationStep(VerificationScreenStep.DOC_SELECT) },
              )
              VerificationScreenStep.DOC_SELECT -> AppealDocTypeSelectScreen(
                selectedType = verifyCamState.selectedDocType,
                explanation = verifyCamState.docExplanation,
                onBack = viewModel::navigateBackInVerificationFlow,
                onSelectType = { choice ->
                  verifyCamState = verifyCamState.copy(
                    selectedDocType = choice,
                    scanningBackSide = false,
                    docFrontBytes = null,
                    docBackBytes = null,
                    errorMessage = null,
                  )
                  viewModel.setVerificationDocType(choice.apiValue)
                  viewModel.clearVerificationIdCapture()
                },
                onExplanationChanged = { text ->
                  verifyCamState = verifyCamState.copy(docExplanation = text)
                },
                onOpenScanner = {
                  verifyCamState = verifyCamState.copy(scanningBackSide = false, errorMessage = null)
                  viewModel.setVerificationStep(VerificationScreenStep.DOC_SCANNER)
                },
              )
              VerificationScreenStep.DOC_SCANNER -> AppealDocScannerScreen(
                state = verifyCamState.copy(errorMessage = vs.errorMessage ?: verifyCamState.errorMessage),
                onBack = {
                  if (verifyCamState.scanningBackSide) {
                    verifyCamState = verifyCamState.copy(scanningBackSide = false, errorMessage = null)
                  } else {
                    viewModel.navigateBackInVerificationFlow()
                  }
                },
                onClose = viewModel::openVerificationUpgradeOverview,
                onToggleFlash = {
                  verifyCamState = verifyCamState.copy(isFlashEnabled = !verifyCamState.isFlashEnabled)
                },
                onFlipCamera = {
                  verifyCamState = verifyCamState.copy(useFrontDocCamera = !verifyCamState.useFrontDocCamera)
                },
                onCapturedBytes = { bytes ->
                  if (verifyCamState.scanningBackSide) {
                    verifyCamState = verifyCamState.copy(docBackBytes = bytes, errorMessage = null)
                    viewModel.storeVerificationIdBack(bytes)
                  } else {
                    verifyCamState = verifyCamState.copy(docFrontBytes = bytes, errorMessage = null)
                    viewModel.storeVerificationIdFront(bytes)
                  }
                },
                onRetake = {
                  if (verifyCamState.scanningBackSide) {
                    verifyCamState = verifyCamState.copy(docBackBytes = null, errorMessage = null)
                  } else {
                    verifyCamState = verifyCamState.copy(docFrontBytes = null, errorMessage = null)
                    viewModel.clearVerificationIdCapture()
                  }
                },
                onConfirmSend = {
                  if (!verifyCamState.scanningBackSide && verifyCamState.selectedDocType.requiresBackSide) {
                    verifyCamState = verifyCamState.copy(scanningBackSide = true, errorMessage = null)
                  } else {
                    viewModel.submitVerificationDocuments()
                  }
                },
              )
              VerificationScreenStep.SUBMITTING -> AppealSubmittingScreen()
            }
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.showLinkDevicesModal,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
          ) {
            val linkState = uiState.deviceLinkState
            if (linkState.step == telefam.company.core.DeviceLinkStep.SCANNER) {
              TelefamQrScannerScreen(
                isSubmitting = linkState.isSubmitting,
                errorMessage = linkState.bannerError,
                onBack = viewModel::dismissDeviceLinkSubStep,
                onEnterCodeInstead = viewModel::openDeviceLinkEnterCode,
                onQrScanned = viewModel::onDeviceLinkQrScanned,
              )
            } else {
              TelefamLinkDevicesScreen(
                state = linkState,
                onBack = viewModel::dismissLinkDevicesModal,
                onOpenScanner = viewModel::openDeviceLinkScanner,
                onOpenEnterCode = viewModel::openDeviceLinkEnterCode,
                onDismissSubStep = viewModel::dismissDeviceLinkSubStep,
                onCodeCopied = viewModel::onDeviceLinkCodeCopied,
                onRefreshChallenge = viewModel::refreshDeviceLinkChallenge,
                onCodeInputChange = viewModel::onDeviceLinkCodeInputChange,
                onSubmitEnteredCode = viewModel::submitEnteredDeviceLinkCode,
                onConfirmDeviceApprove = { viewModel.respondToDeviceLinkConfirm(approve = true) },
                onConfirmDeviceDeny = { viewModel.respondToDeviceLinkConfirm(approve = false) },
                onSelectDeviceDetail = viewModel::selectDeviceForDetail,
                onRevokeDevice = viewModel::revokeSingleLinkedDevice,
                onShowLogoutAllDialog = viewModel::setLogoutAllDevicesConfirmVisible,
                onConfirmLogoutAllOthers = viewModel::confirmLogoutOtherLinkedDevices,
                onRefreshActiveDevices = viewModel::refreshActiveLinkedDevices,
                onFinishSuccess = viewModel::finishDeviceLinkSuccess,
              )
            }
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.showVisitorSubscribeModal,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
          ) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val launchSafeHttps: (String) -> Unit = { url ->
              if (url.startsWith("https://", ignoreCase = true)) {
                runCatching {
                  ctx.startActivity(
                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)),
                  )
                }
              }
            }
            TelefamVisitorSubscribeScreen(
              state = uiState.visitorSubscribeState,
              reducedMotion = uiState.settings.contentPreferences.reducedMotion,
              onBack = viewModel::dismissVisitorSubscribeModal,
              onSelectCycle = viewModel::selectVisitorSubscriptionCycle,
              onToggleFollow = viewModel::toggleFollowOnSubscribeScreen,
              onOpenProviderSheet = viewModel::openVisitorProviderSheet,
              onDismissProviderSheet = viewModel::dismissVisitorProviderSheet,
              onStartCheckout = { provider -> viewModel.startSubscriptionCheckout(provider, launchSafeHttps) },
              onOpenCheckoutUrl = launchSafeHttps,
              onUnsubscribe = viewModel::unsubscribeOnVisitorScreen,
              onRetry = {
                viewModel.loadVisitorSubscriptionPlans(uiState.visitorSubscribeState.creatorId)
              },
            )
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.showDashboardModal,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
          ) {
            TelefamDashboardScreen(
              state = uiState.dashboardState,
              reducedMotion = uiState.settings.contentPreferences.reducedMotion,
              onBack = viewModel::dismissDashboardModal,
              onRefresh = viewModel::refreshDashboard,
              onSelectRange = viewModel::selectDashboardRange,
              onSelectMetric = viewModel::selectDashboardMetric,
              onSelectSort = viewModel::selectDashboardSort,
              onLoadMorePosts = viewModel::loadMoreDashboardPosts,
              onOpenPostInsights = viewModel::openDashboardPostInsights,
              onDismissPostInsights = viewModel::dismissDashboardPostInsights,
              onExportCsv = viewModel::exportDashboardCsv,
              onConsumeExportCsv = viewModel::consumeDashboardExport,
              onOpenPost = viewModel::openDashboardPost,
            )
          }

          if (route == AppRootRoute.HOME) {
            TelefamCommentsOverlaySheet(
              state = uiState.commentsState,
              controller = viewModel.commentsController,
              onOpenAuthorProfile = { uid -> viewModel.openUserProfile(uid) },
            )
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.homeFeedState.photoGallery != null,
            enter = fadeIn(),
            exit = fadeOut(),
          ) {
            val gallery = uiState.homeFeedState.photoGallery
            if (gallery != null) {
              TelefamPhotoGalleryViewer(
                gallery = gallery,
                onClose = viewModel::closePhotoGallery,
              )
            }
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.starsState.currentRoute != null,
            enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut(),
          ) {
            TelefamStarsModalHost(
              state = uiState.starsState,
              onBack = viewModel.starsController::navigateBack,
              onRefreshSummary = viewModel.starsController::refreshSummary,
              onSendStarsTier = viewModel.starsController::sendStarsTier,
              onOpenBuyStars = viewModel.starsController::openBuyStars,
              onSelectPackageForCheckout = viewModel.starsController::selectPackageForCheckout,
              onSelectProvider = viewModel.starsController::selectProvider,
              onProceedToPay = viewModel.starsController::proceedToPay,
              onVerifyPayment = { viewModel.starsController.verifyPendingPayment() },
              onVerifyPendingReference = { ref, idemp ->
                viewModel.starsController.verifyPendingPayment(
                  referenceOverride = ref,
                  idempotencyKeyOverride = idemp,
                )
              },
              onOpenCheckoutUrlAgain = { url ->
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
              },
              onOpenRecipientProfile = { uid ->
                viewModel.starsController.navigateBack()
                viewModel.openUserProfile(uid)
              },
              onClearError = viewModel.starsController::clearError,
            )
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.activeChatPrivacyRoute != null,
            enter = slideInVertically(initialOffsetY = { it / 6 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 6 }) + fadeOut(),
          ) {
            val chatRoute = uiState.activeChatPrivacyRoute
            if (chatRoute != null) {
              val ownerName = uiState.ownProfileState?.fullName?.trim()?.takeIf { it.isNotBlank() }
                ?: uiState.profileForm.fullName.trim().takeIf { it.isNotBlank() }
                ?: uiState.ownProfileState?.username?.trim()?.takeIf { it.isNotBlank() }?.let { "@$it" }
                ?: uiState.profileForm.username.trim().takeIf { it.isNotBlank() }?.let { "@$it" }
                ?: "Telefam"
              val userTier = uiState.verificationState.userState.tier
              val isCreatorOrPro = userTier == telefam.company.core.VerificationTier.CREATOR ||
                userTier == telefam.company.core.VerificationTier.PRO
              TelefamChatPrivacyHostScreen(
                route = chatRoute,
                state = uiState.chatPrivacy,
                previewSenderName = ownerName,
                isCreatorOrPro = isCreatorOrPro,
                onOpenGetVerified = {
                  viewModel.closeAllChatPrivacy()
                  viewModel.openGetVerifiedFromMenu()
                },
                onNavigateBack = viewModel::navigateChatPrivacyBack,
                onUpdatePrivacy = viewModel::updateChatPrivacy,
                onOpenChatsTheme = viewModel::openChatsThemePicker,
                onOpenBubbleColors = viewModel::openBubbleColorPicker,
                onSelectTheme = viewModel::selectChatTheme,
                onSelectBubbleColor = viewModel::selectBubbleColor,
              )
            }
          }

          if (route == AppRootRoute.HOME && uiState.showBackgroundsModal) {
            EditBackgroundsBottomSheet(
              backgrounds = activeOwnerProfileForModals?.backgrounds ?: emptyList(),
              isUploading = uiState.isUploadingBackground,
              errorMessage = uiState.backgroundError,
              onAddUris = viewModel::uploadOwnerBackgrounds,
              onDeleteBackground = viewModel::deleteOwnerBackground,
              onReorderBackgrounds = viewModel::reorderOwnerBackgrounds,
              onDismiss = viewModel::dismissOwnerBackgroundsModal,
            )
          }

          if (route == AppRootRoute.HOME && uiState.showEditProfileModal && activeOwnerProfileForModals != null) {
            EditProfileModalSheet(
              profile = activeOwnerProfileForModals,
              formState = uiState.profileForm,
              cropBitmap = uiState.editProfileCropBitmap,
              isSaving = uiState.isSavingEditedProfile,
              errorMessage = uiState.editProfileError,
              onPhotoPicked = viewModel::onEditProfilePhotoPicked,
              onDismissCrop = viewModel::dismissEditProfileCropper,
              onConfirmCrop = viewModel::confirmEditProfileCroppedPhoto,
              onSaveProfile = viewModel::saveEditedProfile,
              onDismiss = viewModel::dismissEditProfileModal,
            )
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.incomingLoginRequest != null && uiState.loginApprovedOverlay == null,
            enter = fadeIn(),
            exit = fadeOut(),
          ) {
            val incoming = uiState.incomingLoginRequest
            if (incoming != null) {
              IncomingLoginRequestFullScreenOverlay(
                request = incoming,
                isResponding = uiState.isRespondingToLoginRequest,
                actionError = uiState.loginRequestActionError,
                onDeny = { viewModel.respondToIncomingLoginRequest(accept = false) },
                onAccept = { viewModel.respondToIncomingLoginRequest(accept = true) },
              )
            }
          }

          AnimatedVisibility(
            visible = route == AppRootRoute.HOME && uiState.loginApprovedOverlay != null,
            enter = fadeIn(),
            exit = fadeOut(),
          ) {
            val approved = uiState.loginApprovedOverlay
            if (approved != null) {
              LoginApprovedFullScreenOverlay(
                approved = approved,
                onDone = viewModel::dismissLoginApprovedOverlay,
              )
            }
          }

          TelefamStarGiftCelebrationOverlay(
            celebration = uiState.starsState.activeCelebration,
            onDismiss = viewModel.starsController::dismissCelebration,
          )

          TelefamCallOverlayScreen(
            callState = uiState.chatState.activeCall,
            onAccept = viewModel.chatController::acceptIncomingCall,
            onReject = viewModel.chatController::rejectIncomingCall,
            onEnd = viewModel.chatController::endActiveCall,
            onToggleMute = viewModel.chatController::toggleCallMute,
            onToggleSpeaker = viewModel.chatController::toggleCallSpeaker,
            onToggleVideo = viewModel.chatController::toggleCallVideo,
            onFlipCamera = viewModel.chatController::flipCallCamera,
          )

          TelefamAnimatedSplashOverlay(visible = showSplash)
        }
        }
      }
    }
  }

  override fun onResume() {
    super.onResume()
    val pending = viewModel.uiState.value.starsState.pendingCheckoutIntent
    if (pending != null && !pending.credited) {
      viewModel.starsController.verifyPendingPayment()
    }
    if (viewModel.uiState.value.showGetVerifiedModal && viewModel.uiState.value.verificationState.isAwaitingWebhook) {
      viewModel.refreshVerificationOverview()
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleVerificationIntent(intent)
  }

  private fun handleVerificationIntent(intent: Intent?) {
    val extraLink = intent?.getStringExtra(TelefamPushNotificationHelper.EXTRA_DEEP_LINK)
    val data: Uri? = intent?.data ?: extraLink?.let { runCatching { Uri.parse(it) }.getOrNull() }
    if (data == null) return
    if (data.scheme == "telefam" && data.host == "stars") {
      val ref = data.getQueryParameter("reference")
        ?: data.getQueryParameter("trxref")
        ?: data.getQueryParameter("token")
      viewModel.starsController.handleCheckoutCallback(
        status = data.getQueryParameter("status"),
        reference = ref,
      )
      return
    }
    TelefamDeepLinkRouter.parse(data.toString())?.let { parsed ->
      viewModel.handleNotificationDeepLink(parsed)
      return
    }
    val token = data.getQueryParameter("token")
    if (!token.isNullOrBlank()) {
      viewModel.handleVerificationDeepLink(token)
    }
  }
}
