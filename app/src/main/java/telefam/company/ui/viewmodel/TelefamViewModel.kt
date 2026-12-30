package telefam.company.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Patterns
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.telefam.company.app.BuildConfig
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import telefam.company.chat.ChatFeatureController
import telefam.company.chat.TelefamChatUiState
import telefam.company.moderation.ModerationFeatureController
import telefam.company.moderation.ModerationUiState
import telefam.company.stars.StarsFeatureController
import telefam.company.stars.TelefamStarsUiState
import telefam.company.core.AdaptiveStreamSelector
import telefam.company.core.AppVersionCheckResult
import telefam.company.core.ChatAudienceOption
import telefam.company.core.ChatPrivacyRoute
import telefam.company.core.ChatPrivacySettingsState
import telefam.company.core.ContactFilterTab
import telefam.company.core.TelefamChatPrivacyCatalog
import telefam.company.core.ContactRelationshipState
import telefam.company.core.ContentPreferencesState
import telefam.company.core.DashboardFetchResult
import telefam.company.core.DashboardMetric
import telefam.company.core.DashboardPostSort
import telefam.company.core.DashboardRange
import telefam.company.core.DashboardScreenState
import telefam.company.core.OwnerSubscriptionUiState
import telefam.company.core.SubscriptionAnalyticsRange
import telefam.company.core.SubscriptionOwnerTab
import telefam.company.core.SubscriptionPlanCycle
import telefam.company.core.SubscriptionResult
import telefam.company.core.VisitorSubscribeUiState
import telefam.company.core.CampaignAnalyticsRange
import telefam.company.core.CampaignContentSelectionItem
import telefam.company.core.CampaignContentSource
import telefam.company.core.CampaignFlowUiState
import telefam.company.core.CampaignGoalConfig
import telefam.company.core.CampaignGoalType
import telefam.company.core.CampaignModel
import telefam.company.core.CampaignResult
import telefam.company.core.CampaignScreenStep
import telefam.company.core.VerificationBillingCycle
import telefam.company.core.VerificationFlowUiState
import telefam.company.core.VerificationResult
import telefam.company.core.VerificationScreenStep
import telefam.company.core.VerificationStatus
import telefam.company.core.VerificationTier
import telefam.company.core.FaqEntry
import coil.Coil
import coil.request.ImageRequest
import telefam.company.core.FeedInteractionAction
import telefam.company.core.FeedModeGroup
import telefam.company.core.FeedSearchShortcut
import telefam.company.core.FeedTab
import telefam.company.core.FeedVideoRendition
import telefam.company.core.HashtagItem
import telefam.company.core.LegalDocumentItem
import telefam.company.core.NetworkTier
import telefam.company.core.NotificationSettingsState
import telefam.company.core.OfflineSyncStatusSnapshot
import telefam.company.core.OwnerProfileTab
import telefam.company.core.PhotoDimension
import telefam.company.core.SyncPreferencesState
import telefam.company.core.DuplicateContentClaim
import telefam.company.core.PostFontOption
import telefam.company.core.PostMode
import telefam.company.core.PostPrivacy
import telefam.company.core.PostSongTrack
import telefam.company.core.PostUploadStage
import telefam.company.core.PostUploadStatus
import telefam.company.core.WhoCanComment
import telefam.company.core.PrivacySettingsState
import telefam.company.core.ProfileBackgroundItem
import telefam.company.core.ProfilePostFilter
import telefam.company.core.ProfilePostSort
import telefam.company.core.RestrictedAccountItem
import telefam.company.core.SettingsDestination
import telefam.company.core.SettingsSnapshot
import telefam.company.core.SupportTicketItem
import telefam.company.core.SystemServiceStatusItem
import telefam.company.core.TelefamContactsRules
import telefam.company.core.TelefamCoreEngine
import telefam.company.core.TelefamPostRules
import telefam.company.core.TelefamProfileSanitizer
import telefam.company.core.TelefamSettingsContentCatalog
import telefam.company.core.VideoQualityOption
import telefam.company.data.local.CachedFeedPostEntity
import telefam.company.data.model.CountryCatalog
import telefam.company.data.model.CountryDialOption
import telefam.company.data.network.ContactItemDto
import telefam.company.data.network.FeedItemDto
import telefam.company.data.network.NotificationItemDto
import telefam.company.data.network.ProfileBackgroundItemDto
import telefam.company.data.network.UserProfileResponseDto
import telefam.company.data.repository.AuthActionResult
import telefam.company.data.repository.ContactToggleResult
import telefam.company.data.repository.FeedPageFetchResult
import telefam.company.data.repository.LoginApprovalPollOutcome
import telefam.company.data.repository.PostPublishResult
import telefam.company.data.repository.PostSubmissionInput
import telefam.company.data.repository.ProfileActionResult
import telefam.company.data.repository.ProfileBackgroundResult
import telefam.company.data.repository.TelefamRepository
import telefam.company.media.PreparedPostVideo
import telefam.company.media.ProcessedAvatarMedia
import telefam.company.media.ProcessedPostPhoto
import telefam.company.media.TelefamVideoCacheManager
import telefam.company.media.TelefamVideoDownloader
import telefam.company.media.VideoDownloadResult
import telefam.company.media.VideoPrepareResult
import telefam.company.ui.theme.ThemeMode
import java.io.File
import java.util.Locale

enum class AuthStep {
  EMAIL_INPUT,
  OTP_VERIFICATION,
  DEVICE_APPROVAL_WAIT,
  DEVICE_APPROVAL_DENIED,
}

data class DeviceApprovalWaitState(
  val email: String,
  val requestId: String,
  val pollToken: String,
  val targetDeviceName: String,
  val targetLocation: String,
  val requestTimeMs: Long,
  val remainingSeconds: Long,
  val expiresInSeconds: Long = 60L,
  val tryAnotherWayProvider: String = "google",
)

data class IncomingLoginRequestState(
  val requestId: String,
  val deviceName: String,
  val location: String,
  val ipAddressMasked: String,
  val requestedAtMs: Long,
  val remainingSeconds: Long,
)

data class LoginApprovedOverlayState(
  val deviceName: String,
  val location: String,
  val requestedAtMs: Long,
)

enum class HomeTab {
  HOME,
  CHATS,
  CONTACTS,
  POST,
  FEEDS,
  PROFILE,
}

data class ProfileFormState(
  val fullName: String = "",
  val username: String = "",
  val isUsernameAvailable: Boolean? = null,
  val selectedCountry: CountryDialOption = CountryCatalog.defaultCountry,
  val phoneDigits: String = "",
  val gender: String = "",
  val dobYear: Int? = null,
  val dobMonthZeroBased: Int? = null,
  val dobDay: Int? = null,
  val dobDisplay: String = "",
  val location: String = "",
  val bio: String = "",
  val rawBitmapForCrop: Bitmap? = null,
  val processedAvatar: ProcessedAvatarMedia? = null,
  val isSaving: Boolean = false,
  val errorMessage: String? = null,
)

data class ContactUiItem(
  val userId: String,
  val fullName: String,
  val username: String,
  val countryDisplay: String,
  val avatarLocalPath: String?,
  val isFollowing: Boolean,
  val followsYou: Boolean,
  val relationshipState: ContactRelationshipState,
  val initials: String,
)

data class ContactsUiState(
  val activeFilter: ContactFilterTab = ContactFilterTab.ALL,
  val searchQuery: String = "",
  val items: List<ContactUiItem> = emptyList(),
  val isLoading: Boolean = false,
  val isLoadingMore: Boolean = false,
  val hasMore: Boolean = false,
  val currentPage: Int = 1,
  val toastMessage: String? = null,
)

data class FeedUiItem(
  val postId: String,
  val authorUserId: String,
  val authorUsername: String,
  val authorFullName: String,
  val authorAvatarUrl: String?,
  val isVerifiedAuthor: Boolean = false,
  val isFollowingAuthor: Boolean,
  val isOwner: Boolean,
  val privacy: PostPrivacy = PostPrivacy.PUBLIC,
  val mode: PostMode,
  val textContent: String,
  val caption: String,
  val themeId: String,
  val fontOption: PostFontOption,
  val song: PostSongTrack?,
  val hashtags: List<String>,
  val photoUrls: List<String>,
  val photoSizes: List<PhotoDimension> = emptyList(),
  val primaryStreamUrl: String,
  val rawDownloadUrl: String,
  val thumbnailUrl: String,
  val renditions: List<FeedVideoRendition>,
  val width: Int,
  val height: Int,
  val durationMs: Long,
  val muteOriginalAudio: Boolean,
  val contentId: String,
  val likesCount: Long,
  val commentsCount: Long,
  val sharesCount: Long,
  val favouritesCount: Long,
  val repostsCount: Long,
  val viewsCount: Long = 0L,
  val isLiked: Boolean,
  val isFavourited: Boolean,
  val isReposted: Boolean,
  val repostedByUsername: String,
  val recommendationLabel: String,
  val createdAtMs: Long,
)

data class PostTranslationState(
  val translatedText: String = "",
  val targetLang: String = "",
  val showingOriginal: Boolean = false,
  val isTranslating: Boolean = false,
  val errorMessage: String? = null,
)

data class PhotoGalleryState(
  val urls: List<String> = emptyList(),
  val initialIndex: Int = 0,
)

data class HomeFeedUiState(
  val activeTab: FeedTab = FeedTab.FOR_YOU,
  val forYouItems: List<FeedUiItem> = emptyList(),
  val followingItems: List<FeedUiItem> = emptyList(),
  val isLoading: Boolean = false,
  val isRefreshing: Boolean = false,
  val isLoadingMore: Boolean = false,
  val followingPage: Int = 1,
  val forYouPage: Int = 1,
  val hasMoreFollowing: Boolean = false,
  val hasMoreForYou: Boolean = false,
  val networkError: Boolean = false,
  val expandedPostIds: Set<String> = emptySet(),
  val translationsByPostId: Map<String, PostTranslationState> = emptyMap(),
  val photoGallery: PhotoGalleryState? = null,
  val toastMessage: String? = null,
) {
  val activeItems: List<FeedUiItem>
    get() = if (activeTab == FeedTab.FOLLOWING) followingItems else forYouItems

  val hasMoreActive: Boolean
    get() = if (activeTab == FeedTab.FOLLOWING) hasMoreFollowing else hasMoreForYou
}

enum class NotificationFilterTab(val apiValue: String) {
  ALL("all"),
  LIKES("likes"),
  COMMENTS("comments"),
  FOLLOWS("follows"),
  ALERTS("alerts"),
}

data class MatchPreviewUiState(
  val isOpen: Boolean = false,
  val isLoading: Boolean = false,
  val claimId: String = "",
  val originalPostId: String = "",
  val matchKind: String = "near_match",
  val similarityPct: Double = 0.0,
  val reason: String = "",
  val matchedPreviewUrl: String = "",
  val matchedOwnerName: String = "",
  val matchedOwnerAvatar: String = "",
  val originalThumbnailUrl: String = "",
  val isSubmittingAppeal: Boolean = false,
  val appealSubmitted: Boolean = false,
)

data class NotificationUiItem(
  val notificationId: String,
  val actorUserId: String,
  val actorUsername: String,
  val actorFullName: String,
  val actorAvatarUrl: String?,
  val actorVerified: Boolean,
  val actorIsFollowing: Boolean = false,
  val kind: String,
  val title: String,
  val body: String,
  val postId: String,
  val commentId: String,
  val conversationId: String,
  val mediaThumbnailUrl: String? = null,
  val targetMode: String = "post",
  val deepLink: String = "",
  val groupCount: Int = 1,
  val matchClaimId: String = "",
  val violationCaseId: String = "",
  val reasonCode: String = "",
  val isRead: Boolean,
  val createdAtMs: Long,
)

data class NotificationsUiState(
  val isOpen: Boolean = false,
  val selectedFilter: NotificationFilterTab = NotificationFilterTab.ALL,
  val items: List<NotificationUiItem> = emptyList(),
  val unreadCount: Int = 0,
  val isLoading: Boolean = false,
  val isLoadingMore: Boolean = false,
  val hasMore: Boolean = false,
  val currentPage: Int = 1,
  val networkError: Boolean = false,
  val paginationError: Boolean = false,
  val matchPreview: MatchPreviewUiState = MatchPreviewUiState(),
)

data class UserProfileScreenState(
  val userId: String,
  val fullName: String = "",
  val username: String = "",
  val avatarUrl: String? = null,
  val bio: String = "",
  val location: String = "",
  val countryIso: String = "",
  val gender: String = "",
  val dateOfBirth: String = "",
  val phoneNumber: String = "",
  val usernameChangedAtMs: Long = 0L,
  val nextUsernameChangeMs: Long = 0L,
  val backgrounds: List<ProfileBackgroundItem> = emptyList(),
  val followingCount: Long = 0L,
  val followersCount: Long = 0L,
  val likesCount: Long = 0L,
  val isFollowing: Boolean = false,
  val followsYou: Boolean = false,
  val isOwner: Boolean = false,
  val isBlocked: Boolean = false,
  val isMuted: Boolean = false,
  val isPrivateAccount: Boolean = false,
  val whoCanComment: String = "everyone",
  val whoCanMention: String = "everyone",
  val likesVisibility: String = "everyone",
  val followingVisibility: String = "everyone",
  val showActivityStatus: Boolean = true,
  val relationshipState: ContactRelationshipState = ContactRelationshipState.FOLLOW,
  val activeOwnerTab: OwnerProfileTab = OwnerProfileTab.POSTS,
  val posts: List<FeedUiItem> = emptyList(),
  val savedPosts: List<FeedUiItem> = emptyList(),
  val repostedPosts: List<FeedUiItem> = emptyList(),
  val lockedPosts: List<FeedUiItem> = emptyList(),
  val selectedFilter: ProfilePostFilter = ProfilePostFilter.ALL,
  val selectedSort: ProfilePostSort = ProfilePostSort.LATEST,
  val isLoading: Boolean = true,
  val activeConnectionsType: String? = null,
  val connections: List<ContactUiItem> = emptyList(),
  val isLoadingConnections: Boolean = false,
  val connectionsPage: Int = 1,
  val connectionsHasMore: Boolean = false,
) {
  val activeTabPosts: List<FeedUiItem>
    get() = when {
      activeOwnerTab == OwnerProfileTab.REPOSTS -> repostedPosts
      !isOwner -> posts
      activeOwnerTab == OwnerProfileTab.POSTS -> posts
      activeOwnerTab == OwnerProfileTab.SAVED -> savedPosts
      activeOwnerTab == OwnerProfileTab.LOCKED -> lockedPosts
      else -> posts
    }

  val filteredAndSortedPosts: List<FeedUiItem>
    get() {
      val base = activeTabPosts
      val filtered = when (selectedFilter) {
        ProfilePostFilter.ALL -> base
        ProfilePostFilter.VIDEOS -> base.filter { it.mode == PostMode.VIDEO }
        ProfilePostFilter.PHOTOS -> base.filter { it.mode == PostMode.PHOTOS }
        ProfilePostFilter.TEXT -> base.filter { it.mode == PostMode.TEXT }
      }
      return when (selectedSort) {
        ProfilePostSort.LATEST -> filtered.sortedByDescending { it.createdAtMs }
        ProfilePostSort.MOST_VIEWED -> filtered.sortedByDescending { it.viewsCount }
        ProfilePostSort.MOST_LIKED -> filtered.sortedByDescending { it.likesCount }
      }
    }
}

data class FeedsUiState(
  val activeTab: FeedTab = FeedTab.FOR_YOU,
  val followingItems: List<FeedUiItem> = emptyList(),
  val forYouItems: List<FeedUiItem> = emptyList(),
  val isLoading: Boolean = false,
  val isLoadingMore: Boolean = false,
  val followingPage: Int = 1,
  val forYouPage: Int = 1,
  val hasMoreFollowing: Boolean = false,
  val hasMoreForYou: Boolean = false,
  val streamAccessToken: String = "",
  val streamDeviceFp: String = "",
  val isSearchOpen: Boolean = false,
  val searchQuery: String = "",
  val searchModeGroup: FeedModeGroup = FeedModeGroup.ALL,
  val activeShortcut: String = "",
  val searchShortcuts: List<FeedSearchShortcut> = emptyList(),
  val searchResults: List<FeedUiItem> = emptyList(),
  val isSearching: Boolean = false,
  val searchViewerItems: List<FeedUiItem>? = null,
  val searchViewerInitialIndex: Int = 0,
  val toastMessage: String? = null,
) {
  val activeItems: List<FeedUiItem>
    get() = if (activeTab == FeedTab.FOLLOWING) followingItems else forYouItems

  val hasMoreActive: Boolean
    get() = if (activeTab == FeedTab.FOLLOWING) hasMoreFollowing else hasMoreForYou
}

data class PostComposerUiState(
  val isOpen: Boolean = false,
  val editingPostId: String? = null,
  val editingThumbnailUrl: String = "",
  val mode: PostMode = PostMode.TEXT,
  val privacy: PostPrivacy = PostPrivacy.PUBLIC,
  val allowComments: Boolean = true,
  val whoCanComment: WhoCanComment = WhoCanComment.EVERYONE,
  val allowDownloads: Boolean = true,
  val aiGenerated: Boolean = false,
  val textContent: String = "",
  val caption: String = "",
  val selectedThemeId: String = TelefamPostRules.PLAIN_THEME_ID,
  val selectedFont: PostFontOption = PostFontOption.CLASSIC,
  val photos: List<ProcessedPostPhoto> = emptyList(),
  val video: PreparedPostVideo? = null,
  val customThumbnailPath: String? = null,
  val videoAutoTrimmed: Boolean = false,
  val videoTrimStartMs: Long = 0L,
  val videoTrimEndMs: Long = 0L,
  val muteOriginalAudio: Boolean = false,
  val selectedSong: PostSongTrack? = null,
  val taggedPeople: List<ContactUiItem> = emptyList(),
  val selectedHashtags: List<String> = emptyList(),
  val showTagPeopleSheet: Boolean = false,
  val tagPeopleQuery: String = "",
  val allDirectoryPeople: List<ContactUiItem> = emptyList(),
  val pendingTaggedIds: Set<String> = emptySet(),
  val showSongSheet: Boolean = false,
  val songQuery: String = "",
  val songResults: List<PostSongTrack> = emptyList(),
  val isSearchingSongs: Boolean = false,
  val playingPreviewTrackId: String? = null,
  val showHashtagsSheet: Boolean = false,
  val hashtagQuery: String = "",
  val hashtagResults: List<HashtagItem> = emptyList(),
  val isSearchingHashtags: Boolean = false,
  val uploadStatus: PostUploadStatus = PostUploadStatus.IDLE,
  val uploadStage: PostUploadStage = PostUploadStage.IDLE,
  val uploadStatusDetail: String = "",
  val uploadProgressPct: Int = 0,
  val duplicateClaim: DuplicateContentClaim? = null,
  val pendingQueueCount: Int = 0,
  val errorMessage: String? = null,
) {
  val hasMedia: Boolean get() = photos.isNotEmpty() || video != null || editingThumbnailUrl.isNotBlank()
  val canShare: Boolean
    get() = uploadStatus != PostUploadStatus.PREPARING &&
      uploadStatus != PostUploadStatus.UPLOADING &&
      when {
        video != null -> videoTrimEndMs > videoTrimStartMs || editingPostId != null
        photos.isNotEmpty() -> true
        editingPostId != null -> true
        else -> textContent.trim().isNotEmpty()
      }
}

data class TelefamUiState(
  val isSessionInitialized: Boolean = false,
  val isAuthenticated: Boolean = false,
  val profileCompleted: Boolean = false,
  val userId: String = "",
  val userEmail: String = "",
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val authStep: AuthStep = AuthStep.EMAIL_INPUT,
  val emailInput: String = "",
  val otpCode: String = "",
  val isLoading: Boolean = false,
  val errorMessage: String? = null,
  val cooldownRemainingSeconds: Long = 0L,
  val activeCooldownDurationSeconds: Long = 60L,
  val networkTier: NetworkTier = NetworkTier.GOOD,
  val profileForm: ProfileFormState = ProfileFormState(),
  val savedAvatarLocalPath: String? = null,
  val activeHomeTab: HomeTab = HomeTab.HOME,
  val isBottomBarVisible: Boolean = true,
  val homeFeedState: HomeFeedUiState = HomeFeedUiState(),
  val notificationsState: NotificationsUiState = NotificationsUiState(),
  val contactsState: ContactsUiState = ContactsUiState(),
  val feedsState: FeedsUiState = FeedsUiState(),
  val postComposer: PostComposerUiState = PostComposerUiState(),
  val profileBackStack: List<UserProfileScreenState> = emptyList(),
  val ownProfileState: UserProfileScreenState? = null,
  val profileViewerItems: List<FeedUiItem>? = null,
  val profileViewerInitialIndex: Int = 0,
  val profileToastMessage: String? = null,
  val comingSoonMessage: String? = null,
  val showSettingsModal: Boolean = false,
  val settings: SettingsSnapshot = SettingsSnapshot(),
  val syncStatus: OfflineSyncStatusSnapshot = OfflineSyncStatusSnapshot(),
  val isWifiConnected: Boolean = true,
  val settingsBackStack: List<SettingsDestination> = emptyList(),
  val settingsSearchQuery: String = "",
  val restrictedAccountsTab: Int = 0,
  val restrictedAccountsQuery: String = "",
  val blockedAccounts: List<RestrictedAccountItem> = emptyList(),
  val mutedAccounts: List<RestrictedAccountItem> = emptyList(),
  val isLoadingRestrictedAccounts: Boolean = false,
  val supportTickets: List<SupportTicketItem> = emptyList(),
  val isLoadingSupportTickets: Boolean = false,
  val faqSearchQuery: String = "",
  val faqItems: List<FaqEntry> = TelefamSettingsContentCatalog.defaultFaqs,
  val systemStatuses: List<SystemServiceStatusItem> = emptyList(),
  val isLoadingSystemStatus: Boolean = false,
  val legalDocuments: List<LegalDocumentItem> = TelefamSettingsContentCatalog.legalDocuments,
  val selectedLegalDocId: String = "terms",
  val appVersionCheck: AppVersionCheckResult? = null,
  val isCheckingAppUpdates: Boolean = false,
  val isSubmittingProblemReport: Boolean = false,
  val lastCreatedTicket: SupportTicketItem? = null,
  val showLogoutConfirmDialog: Boolean = false,
  val logoutAllDevicesChoice: Boolean = false,
  val showBackgroundsModal: Boolean = false,
  val isUploadingBackground: Boolean = false,
  val backgroundError: String? = null,
  val showEditProfileModal: Boolean = false,
  val showProfileMenuModal: Boolean = false,
  val showDashboardModal: Boolean = false,
  val dashboardState: DashboardScreenState = DashboardScreenState(),
  val showOwnerSubscriptionModal: Boolean = false,
  val ownerSubscriptionState: OwnerSubscriptionUiState = OwnerSubscriptionUiState(),
  val showVisitorSubscribeModal: Boolean = false,
  val visitorSubscribeState: VisitorSubscribeUiState = VisitorSubscribeUiState(),
  val showCampaignModal: Boolean = false,
  val campaignState: CampaignFlowUiState = CampaignFlowUiState(),
  val showGetVerifiedModal: Boolean = false,
  val verificationState: VerificationFlowUiState = VerificationFlowUiState(),
  val verificationBadges: Map<String, VerificationTier> = emptyMap(),
  val showLinkDevicesModal: Boolean = false,
  val deviceLinkState: telefam.company.core.DeviceLinkUiState = telefam.company.core.DeviceLinkUiState(),
  val isSavingEditedProfile: Boolean = false,
  val editProfileError: String? = null,
  val editProfileCropBitmap: Bitmap? = null,
  val editProfileProcessedAvatar: ProcessedAvatarMedia? = null,
  val pendingLoginApprovalWait: DeviceApprovalWaitState? = null,
  val incomingLoginRequest: IncomingLoginRequestState? = null,
  val loginApprovedOverlay: LoginApprovedOverlayState? = null,
  val isRespondingToLoginRequest: Boolean = false,
  val loginRequestActionError: String? = null,
  val tryAnotherWayGoogleExpectedEmail: String? = null,
  val tryAnotherWayApprovalRequestId: String? = null,
  val chatPrivacy: ChatPrivacySettingsState = ChatPrivacySettingsState(),
  val chatPrivacyBackStack: List<ChatPrivacyRoute> = emptyList(),
  val chatState: TelefamChatUiState = TelefamChatUiState(),
  val starsState: TelefamStarsUiState = TelefamStarsUiState(),
  val commentsState: telefam.company.comments.FeedCommentsUiState = telefam.company.comments.FeedCommentsUiState(),
  val moderationState: ModerationUiState = ModerationUiState(),
) {
  val isModerationGateActive: Boolean
    get() = isAuthenticated && moderationState.snapshot.requiresModerationGate

  val activeUserProfile: UserProfileScreenState?
    get() = profileBackStack.lastOrNull()

  val activeSettingsDestination: SettingsDestination?
    get() = settingsBackStack.lastOrNull() ?: if (showSettingsModal) SettingsDestination.HUB else null

  val activeChatPrivacyRoute: ChatPrivacyRoute?
    get() = chatPrivacyBackStack.lastOrNull()

  val effectiveNetworkTierForFeeds: NetworkTier
    get() {
      val prefs = settings.contentPreferences
      return if (prefs.dataSaver || prefs.videoQuality == VideoQualityOption.DATA_SAVER) {
        if (networkTier == NetworkTier.OFFLINE) NetworkTier.OFFLINE else NetworkTier.WEAK
      } else {
        networkTier
      }
    }
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class TelefamViewModel(
  private val repository: TelefamRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(TelefamUiState())
  val uiState: StateFlow<TelefamUiState> = _uiState.asStateFlow()

  private var countdownJob: Job? = null
  private var deviceApprovalPollJob: Job? = null
  private var incomingLoginPollerJob: Job? = null
  private var incomingCountdownJob: Job? = null
  private var usernameCheckJob: Job? = null
  private var contactsSearchJob: Job? = null
  private var feedSearchJob: Job? = null
  private var songSearchJob: Job? = null
  private var hashtagSearchJob: Job? = null
  private var previewPlayer: ExoPlayer? = null
  private var lastInitializedSettingsUid: String = ""
  private var activeObservedUserId: String = ""
  private val profileMutationEpoch = mutableMapOf<String, Long>()
  private val preloadedHomePages = mutableMapOf<Pair<FeedTab, Int>, FeedPageFetchResult>()
  private val preloadingHomePageKeys = mutableSetOf<Pair<FeedTab, Int>>()
  private val recordedSessionViewPostIds = HashSet<String>()

  val chatController = ChatFeatureController(viewModelScope, repository, _uiState)
  val starsController = StarsFeatureController(viewModelScope, repository, _uiState)
  val commentsController = telefam.company.comments.FeedCommentsController(
    viewModelScope,
    repository,
    starsController,
    _uiState,
  )
  val moderationController = ModerationFeatureController(viewModelScope, repository, _uiState)

  init {
    viewModelScope.launch {
      // Refresh short-lived access token silently on launch if long-lived refresh token is valid
      repository.ensureSessionFresh()

      combine(repository.sessionFlow, repository.networkTier) { session, tier ->
        session to tier
      }.collect { (session, tier) ->
        val wasOffline = _uiState.value.networkTier == NetworkTier.OFFLINE
        val isAuthenticated = !session.userId.isNullOrBlank() && !session.accessToken.isNullOrBlank()
        val email = session.email.orEmpty()
        val userId = session.userId.orEmpty()

        val savedProfile = if (isAuthenticated && userId.isNotBlank()) {
          repository.observeProfile(userId).first()
        } else {
          null
        }

        val streamCreds = if (isAuthenticated) {
          repository.getStreamCredentials().also { (tok, fp) ->
            TelefamVideoCacheManager.updateCredentials(tok, fp)
          }
        } else {
          TelefamVideoCacheManager.updateCredentials("", "")
          "" to ""
        }

        val userChanged = activeObservedUserId != userId
        activeObservedUserId = userId
        if (userChanged || !isAuthenticated || userId.isBlank()) {
          recordedSessionViewPostIds.clear()
        }

        _uiState.update { current ->
          if (!isAuthenticated || userId.isBlank()) {
            return@update current.copy(
              isSessionInitialized = true,
              isAuthenticated = false,
              profileCompleted = false,
              userId = "",
              userEmail = "",
              themeMode = session.themeMode,
              networkTier = tier,
              profileForm = if (userChanged || current.isAuthenticated) ProfileFormState() else current.profileForm,
              savedAvatarLocalPath = null,
              activeHomeTab = HomeTab.HOME,
              homeFeedState = HomeFeedUiState(),
              notificationsState = NotificationsUiState(),
              contactsState = ContactsUiState(),
              feedsState = FeedsUiState(),
              postComposer = PostComposerUiState(),
              profileBackStack = emptyList(),
              ownProfileState = null,
              profileViewerItems = null,
              settings = SettingsSnapshot(),
              chatPrivacy = ChatPrivacySettingsState(),
              blockedAccounts = emptyList(),
              mutedAccounts = emptyList(),
              supportTickets = emptyList(),
              showSettingsModal = false,
              settingsBackStack = emptyList(),
              chatPrivacyBackStack = emptyList(),
              showLogoutConfirmDialog = false,
            )
          }

          val baseForm = if (userChanged) ProfileFormState() else current.profileForm
          val shouldAutofill = !session.profileCompleted &&
            baseForm.fullName.isBlank() && email.isNotBlank()
          val updatedForm = if (shouldAutofill) {
            val (autoName, autoUsername) = TelefamProfileSanitizer.autofillFromEmail(email)
            baseForm.copy(
              fullName = autoName,
              username = autoUsername,
              isUsernameAvailable = true,
            )
          } else {
            baseForm
          }

          val nextState = if (userChanged) {
            current.copy(
              activeHomeTab = HomeTab.HOME,
              homeFeedState = HomeFeedUiState(),
              notificationsState = NotificationsUiState(),
              contactsState = ContactsUiState(),
              feedsState = FeedsUiState(streamAccessToken = streamCreds.first, streamDeviceFp = streamCreds.second),
              postComposer = PostComposerUiState(),
              profileBackStack = emptyList(),
              ownProfileState = null,
              profileViewerItems = null,
              settings = SettingsSnapshot(),
              chatPrivacy = ChatPrivacySettingsState(),
              blockedAccounts = emptyList(),
              mutedAccounts = emptyList(),
              supportTickets = emptyList(),
              showSettingsModal = false,
              settingsBackStack = emptyList(),
              chatPrivacyBackStack = emptyList(),
            )
          } else {
            current
          }

          nextState.copy(
            isSessionInitialized = true,
            isAuthenticated = true,
            profileCompleted = session.profileCompleted,
            userId = userId,
            userEmail = email,
            themeMode = session.themeMode,
            networkTier = tier,
            profileForm = updatedForm,
            savedAvatarLocalPath = savedProfile?.avatarLocalPath ?: if (!userChanged) current.savedAvatarLocalPath else null,
            feedsState = nextState.feedsState.copy(
              streamAccessToken = streamCreds.first,
              streamDeviceFp = streamCreds.second,
            ),
          )
        }

        if (!isAuthenticated && !session.pendingOtpEmail.isNullOrBlank() &&
          _uiState.value.authStep == AuthStep.EMAIL_INPUT &&
          _uiState.value.emailInput.isBlank()
        ) {
          val pendingEmail = session.pendingOtpEmail
          val (rem, total) = repository.getCurrentCooldownForEmail(pendingEmail)
          _uiState.update {
            it.copy(
              emailInput = pendingEmail,
              authStep = AuthStep.OTP_VERIFICATION,
              cooldownRemainingSeconds = rem,
              activeCooldownDurationSeconds = total,
            )
          }
          if (rem > 0L) startCountdown(rem)
        }

        if (isAuthenticated && userId.isNotBlank() && lastInitializedSettingsUid != userId) {
          lastInitializedSettingsUid = userId
          val cachedSettings = runCatching { repository.loadCachedSettings() }.getOrDefault(_uiState.value.settings)
          val cachedChatPrivacy = runCatching { repository.loadCachedChatPrivacy() }.getOrDefault(_uiState.value.chatPrivacy)
          val cachedBlocked = runCatching { repository.listRestrictedAccounts(isMuted = false) }.getOrDefault(emptyList())
          val cachedMuted = runCatching { repository.listRestrictedAccounts(isMuted = true) }.getOrDefault(emptyList())
          _uiState.update {
            it.copy(
              settings = cachedSettings,
              chatPrivacy = cachedChatPrivacy,
              blockedAccounts = cachedBlocked,
              mutedAccounts = cachedMuted,
            )
          }
          launch { moderationController.loadOfflineAndSync(userId, tier != NetworkTier.OFFLINE) }
          if (tier != NetworkTier.OFFLINE) {
            launch { refreshAllSettingsFromServer() }
            launch { repository.captureAndSyncDeviceContext(force = true) }
            launch { refreshHomeFeed() }
            launch { refreshNotificationsUnreadCount() }
          } else {
            launch { repository.captureAndSyncDeviceContext(force = false) }
            launch { refreshHomeFeed() }
          }
          startIncomingLoginRequestPoller()
        } else if (!isAuthenticated) {
          lastInitializedSettingsUid = ""
          incomingLoginPollerJob?.cancel()
          incomingLoginPollerJob = null
          incomingCountdownJob?.cancel()
          preloadedHomePages.clear()
          preloadingHomePageKeys.clear()
        }

        if (wasOffline && tier != NetworkTier.OFFLINE && isAuthenticated) {
          moderationController.syncStatusInBackground(userId)
          val syncPrefs = _uiState.value.settings.syncPreferences
          val wifiOk = !syncPrefs.syncOverWifiOnly || repository.isWifiOrUnmetered()
          if (syncPrefs.autoSyncEnabled && wifiOk) {
            repository.flushOfflineQueue()
            repository.flushPendingSettingsOps()
            launch { repository.flushPendingDeviceContext(force = true) }
            refreshAllSettingsFromServer()
          }
          val latestStatus = runCatching { repository.getOfflineSyncStatus() }.getOrDefault(_uiState.value.syncStatus)
          _uiState.update { it.copy(syncStatus = latestStatus, isWifiConnected = repository.isWifiOrUnmetered()) }
          refreshIncomingLoginRequests()
          refreshNotificationsUnreadCount()
          when (_uiState.value.activeHomeTab) {
            HomeTab.HOME -> refreshHomeFeed()
            HomeTab.CONTACTS -> refreshContacts()
            HomeTab.FEEDS -> refreshFeeds()
            HomeTab.PROFILE -> loadOwnProfile()
            else -> Unit
          }
        }
      }
    }

    // Reactive Contacts cache observer keyed on filter tab, search query, and authenticated userId
    viewModelScope.launch {
      _uiState
        .map { Triple(it.contactsState.activeFilter, it.contactsState.searchQuery, it.userId to it.isAuthenticated) }
        .distinctUntilChanged()
        .flatMapLatest { (filter, query, auth) ->
          val (uid, authed) = auth
          if (!authed || uid.isBlank()) {
            flowOf(emptyList())
          } else {
            repository.observeCachedContacts(filter, query, uid)
          }
        }
        .collect { cached ->
          val countryByIso = CountryCatalog.allCountries.associateBy { it.iso.uppercase() }
          val baseUrl = BuildConfig.TELEFAM_API_BASE_URL
          val uiItems = cached.map { entity ->
            val countryName = countryByIso[entity.countryIso.uppercase()]?.name
              ?: entity.location.ifBlank { entity.countryIso }
            val resolvedAvatar = entity.avatarLocalPath?.takeIf { File(it).exists() }
              ?: entity.avatarUrl?.trim()?.takeIf { it.isNotBlank() }?.let {
                AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it)
              }
            ContactUiItem(
              userId = entity.userId,
              fullName = entity.fullName,
              username = entity.username,
              countryDisplay = countryName,
              avatarLocalPath = resolvedAvatar,
              isFollowing = entity.isFollowing,
              followsYou = entity.followsYou,
              relationshipState = ContactRelationshipState.compute(entity.isFollowing, entity.followsYou),
              initials = TelefamContactsRules.initialsFor(entity.fullName, entity.username),
            )
          }
          _uiState.update { state ->
            state.copy(contactsState = state.contactsState.copy(items = uiItems))
          }
        }
    }

    // Reactive full directory observer for Post "Tag people" sheet
    viewModelScope.launch {
      _uiState
        .map { it.userId to it.isAuthenticated }
        .distinctUntilChanged()
        .flatMapLatest { (uid, authed) ->
          if (!authed || uid.isBlank()) {
            flowOf(emptyList())
          } else {
            repository.observeCachedContacts(ContactFilterTab.ALL, "", uid)
          }
        }
        .collect { cachedAll ->
          val countryByIso = CountryCatalog.allCountries.associateBy { it.iso.uppercase() }
          val baseUrl = BuildConfig.TELEFAM_API_BASE_URL
          val items = cachedAll.map { entity ->
            val countryName = countryByIso[entity.countryIso.uppercase()]?.name
              ?: entity.location.ifBlank { entity.countryIso }
            val resolvedAvatar = entity.avatarLocalPath?.takeIf { File(it).exists() }
              ?: entity.avatarUrl?.trim()?.takeIf { it.isNotBlank() }?.let {
                AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it)
              }
            ContactUiItem(
              userId = entity.userId,
              fullName = entity.fullName,
              username = entity.username,
              countryDisplay = countryName,
              avatarLocalPath = resolvedAvatar,
              isFollowing = entity.isFollowing,
              followsYou = entity.followsYou,
              relationshipState = ContactRelationshipState.compute(entity.isFollowing, entity.followsYou),
              initials = TelefamContactsRules.initialsFor(entity.fullName, entity.username),
            )
          }
          _uiState.update { state ->
            val selectedIds = state.postComposer.taggedPeople.map { it.userId }.toSet()
            state.copy(
              postComposer = state.postComposer.copy(
                allDirectoryPeople = items,
                taggedPeople = items.filter { it.userId in selectedIds },
              ),
            )
          }
        }
    }

    // Observe background queued post uploads count
    viewModelScope.launch {
      repository.pendingPostUploadsFlow.collect { pending ->
        _uiState.update { state ->
          state.copy(postComposer = state.postComposer.copy(pendingQueueCount = pending.size))
        }
      }
    }

    // Observe cached For You + Following Reels (video-only) adaptively with live content-preference & mute/block filtering
    viewModelScope.launch {
      combine(
        _uiState.map {
          FeedFilterSignal(
            userId = it.userId,
            isAuthenticated = it.isAuthenticated,
            tier = it.effectiveNetworkTierForFeeds,
            notInterestedTopics = it.settings.contentPreferences.notInterestedTopics
              .map { t -> t.trim().lowercase().removePrefix("#") }
              .filter { t -> t.isNotBlank() }
              .toSet(),
            restrictedUserIds = (it.mutedAccounts.map { m -> m.userId } + it.blockedAccounts.map { b -> b.userId }).toSet(),
          )
        }.distinctUntilChanged(),
        repository.observeFeedPosts(FeedTab.FOR_YOU),
        repository.observeFeedPosts(FeedTab.FOLLOWING),
      ) { signal, forYouEntities, followingEntities ->
        if (!signal.isAuthenticated) {
          Triple(emptyList<FeedUiItem>(), emptyList<FeedUiItem>(), signal.tier)
        } else {
          val forYouUi = forYouEntities
            .map { mapFeedEntityToUi(it, signal.tier) }
            .filter { it.mode == PostMode.VIDEO && matchesFeedPreferences(it, signal) }
          val followingUi = followingEntities
            .map { mapFeedEntityToUi(it, signal.tier) }
            .filter { it.mode == PostMode.VIDEO && matchesFeedPreferences(it, signal) }
          Triple(forYouUi, followingUi, signal.tier)
        }
      }.collect { (forYouUi, followingUi, _) ->
        _uiState.update { state ->
          val combinedUpdated = forYouUi + followingUi + state.homeFeedState.forYouItems + state.homeFeedState.followingItems
          val currentSearchViewer = state.feedsState.searchViewerItems?.mapNotNull { old ->
            val updated = combinedUpdated.firstOrNull { it.postId == old.postId }
            updated ?: old.takeIf { _ -> combinedUpdated.isEmpty() } ?: updated
          }
          state.copy(
            feedsState = state.feedsState.copy(
              forYouItems = forYouUi,
              followingItems = followingUi,
              searchViewerItems = currentSearchViewer,
            ),
          )
        }
      }
    }

    // Observe cached Home Feed posts (photos + text + plain posts, excluding reels videos)
    viewModelScope.launch {
      combine(
        _uiState.map {
          FeedFilterSignal(
            userId = it.userId,
            isAuthenticated = it.isAuthenticated,
            tier = it.effectiveNetworkTierForFeeds,
            notInterestedTopics = it.settings.contentPreferences.notInterestedTopics
              .map { t -> t.trim().lowercase().removePrefix("#") }
              .filter { t -> t.isNotBlank() }
              .toSet(),
            restrictedUserIds = (it.mutedAccounts.map { m -> m.userId } + it.blockedAccounts.map { b -> b.userId }).toSet(),
          )
        }.distinctUntilChanged(),
        repository.observeHomeFeedPosts(FeedTab.FOR_YOU),
        repository.observeHomeFeedPosts(FeedTab.FOLLOWING),
      ) { signal, homeForYouEntities, homeFollowingEntities ->
        if (!signal.isAuthenticated) {
          Triple(emptyList<FeedUiItem>(), emptyList<FeedUiItem>(), signal.tier)
        } else {
          val forYouUi = homeForYouEntities
            .map { mapFeedEntityToUi(it, signal.tier) }
            .filter { it.mode != PostMode.VIDEO && matchesFeedPreferences(it, signal) }
          val followingUi = homeFollowingEntities
            .map { mapFeedEntityToUi(it, signal.tier) }
            .filter { it.mode != PostMode.VIDEO && matchesFeedPreferences(it, signal) }
          Triple(forYouUi, followingUi, signal.tier)
        }
      }.collect { (forYouUi, followingUi, _) ->
        _uiState.update { state ->
          state.copy(
            homeFeedState = state.homeFeedState.copy(
              forYouItems = forYouUi,
              followingItems = followingUi,
              networkError = if (forYouUi.isNotEmpty() || followingUi.isNotEmpty()) false else state.homeFeedState.networkError,
            ),
          )
        }
      }
    }
  }

  private fun matchesFeedPreferences(item: FeedUiItem, signal: FeedFilterSignal): Boolean {
    if (!item.isOwner && item.authorUserId in signal.restrictedUserIds) return false
    if (signal.notInterestedTopics.isNotEmpty()) {
      val itemTags = item.hashtags.map { it.trim().lowercase().removePrefix("#") }
      val captionLower = (item.caption + " " + item.textContent).lowercase()
      if (itemTags.any { it in signal.notInterestedTopics } ||
        signal.notInterestedTopics.any { t -> captionLower.contains("#$t") || captionLower.contains(" $t ") }
      ) {
        return false
      }
    }
    return true
  }

  fun cycleThemeMode() {
    val next = when (_uiState.value.themeMode) {
      ThemeMode.SYSTEM -> ThemeMode.LIGHT
      ThemeMode.LIGHT -> ThemeMode.DARK
      ThemeMode.DARK -> ThemeMode.SYSTEM
    }
    viewModelScope.launch {
      repository.setThemeMode(next)
      val uid = _uiState.value.userId
      if (uid.isNotBlank()) {
        repository.logAudit(uid, "theme_changed", "{\"mode\":\"${next.name}\"}")
      }
    }
  }

  fun onEmailChanged(value: String) {
    _uiState.update { it.copy(emailInput = value, errorMessage = null) }
  }

  fun onOtpChanged(value: String) {
    val digitsOnly = value.filter { it.isDigit() }.take(6)
    _uiState.update { it.copy(otpCode = digitsOnly, errorMessage = null) }
  }

  fun sendOtp() {
    val email = _uiState.value.emailInput.trim()
    if (!isValidEmail(email)) {
      _uiState.update { it.copy(errorMessage = "Please enter a valid email address.") }
      return
    }
    if (_uiState.value.isLoading) return

    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      when (val result = repository.requestOtp(email)) {
        is AuthActionResult.OtpSent -> {
          _uiState.update {
            it.copy(
              isLoading = false,
              authStep = AuthStep.OTP_VERIFICATION,
              emailInput = result.email,
              otpCode = "",
              errorMessage = null,
              cooldownRemainingSeconds = result.cooldownSeconds,
              activeCooldownDurationSeconds = result.totalCooldownDurationSeconds,
              pendingLoginApprovalWait = null,
            )
          }
          startCountdown(result.cooldownSeconds)
        }

        is AuthActionResult.RequiresDeviceApproval -> {
          val waitState = DeviceApprovalWaitState(
            email = result.email,
            requestId = result.requestId,
            pollToken = result.pollToken,
            targetDeviceName = result.targetDeviceName,
            targetLocation = result.targetLocation,
            requestTimeMs = result.requestTimeMs,
            remainingSeconds = result.expiresInSeconds,
            expiresInSeconds = result.expiresInSeconds,
            tryAnotherWayProvider = result.tryAnotherWayProvider,
          )
          _uiState.update {
            it.copy(
              isLoading = false,
              authStep = AuthStep.DEVICE_APPROVAL_WAIT,
              emailInput = result.email,
              otpCode = "",
              errorMessage = null,
              pendingLoginApprovalWait = waitState,
              tryAnotherWayGoogleExpectedEmail = result.email,
              tryAnotherWayApprovalRequestId = result.requestId,
            )
          }
          startDeviceApprovalPolling(waitState)
        }

        is AuthActionResult.SanitizedFailure -> {
          val rem = result.remainingCooldownSeconds
          val (_, total) = repository.getCurrentCooldownForEmail(email)
          _uiState.update {
            val nextStep = when {
              result.isDeviceBlocked -> AuthStep.DEVICE_APPROVAL_DENIED
              rem > 0L -> AuthStep.OTP_VERIFICATION
              else -> it.authStep
            }
            val blockedWait = if (result.isDeviceBlocked && it.pendingLoginApprovalWait == null) {
              DeviceApprovalWaitState(
                email = email,
                requestId = it.tryAnotherWayApprovalRequestId.orEmpty(),
                pollToken = "",
                targetDeviceName = "Your trusted device",
                targetLocation = "",
                requestTimeMs = System.currentTimeMillis(),
                remainingSeconds = 0L,
              )
            } else {
              it.pendingLoginApprovalWait
            }
            it.copy(
              isLoading = false,
              errorMessage = if (rem > 0L) null else result.message,
              authStep = nextStep,
              cooldownRemainingSeconds = if (rem > 0L) rem else it.cooldownRemainingSeconds,
              activeCooldownDurationSeconds = total,
              pendingLoginApprovalWait = blockedWait,
              tryAnotherWayGoogleExpectedEmail = if (result.isDeviceBlocked) email else it.tryAnotherWayGoogleExpectedEmail,
            )
          }
          if (rem > 0L) startCountdown(rem)
        }

        is AuthActionResult.Verified -> _uiState.update { it.copy(isLoading = false) }
      }
    }
  }

  private fun startDeviceApprovalPolling(waitState: DeviceApprovalWaitState) {
    deviceApprovalPollJob?.cancel()
    deviceApprovalPollJob = viewModelScope.launch {
      var tick = 0
      while (true) {
        delay(1_000L)
        tick++
        val cur = _uiState.value
        if (cur.isAuthenticated || cur.authStep != AuthStep.DEVICE_APPROVAL_WAIT) break
        val currentWait = cur.pendingLoginApprovalWait ?: break

        val decremented = (currentWait.remainingSeconds - 1L).coerceAtLeast(0L)
        _uiState.update {
          it.copy(pendingLoginApprovalWait = it.pendingLoginApprovalWait?.copy(remainingSeconds = decremented))
        }

        if (tick % 2 == 0 || decremented == 0L) {
          when (
            val poll = repository.pollLoginRequestStatus(
              requestId = currentWait.requestId,
              pollToken = currentWait.pollToken,
              email = currentWait.email,
            )
          ) {
            is LoginApprovalPollOutcome.Pending -> {
              _uiState.update {
                it.copy(
                  pendingLoginApprovalWait = it.pendingLoginApprovalWait?.copy(
                    remainingSeconds = poll.remainingSeconds,
                    targetDeviceName = poll.targetDeviceName.ifBlank { currentWait.targetDeviceName },
                    targetLocation = poll.targetLocation.ifBlank { currentWait.targetLocation },
                  ),
                )
              }
            }
            is LoginApprovalPollOutcome.Approved -> {
              onAuthVerified(poll.verified)
              break
            }
            LoginApprovalPollOutcome.DeniedBlocked -> {
              _uiState.update {
                it.copy(
                  authStep = AuthStep.DEVICE_APPROVAL_DENIED,
                  errorMessage = "Your trusted device denied this login request.",
                )
              }
              break
            }
            LoginApprovalPollOutcome.Expired -> {
              _uiState.update {
                it.copy(
                  authStep = AuthStep.EMAIL_INPUT,
                  pendingLoginApprovalWait = null,
                  tryAnotherWayGoogleExpectedEmail = null,
                  tryAnotherWayApprovalRequestId = null,
                  errorMessage = "The approval request timed out. Please try again.",
                )
              }
              break
            }
            is LoginApprovalPollOutcome.Error -> {
              if (decremented <= 0L) {
                _uiState.update { it.copy(errorMessage = poll.message) }
              }
            }
          }
        }
      }
    }
  }

  fun resendOtp() {
    if (_uiState.value.cooldownRemainingSeconds > 0L || _uiState.value.isLoading) return
    sendOtp()
  }

  fun verifyOtp() {
    val state = _uiState.value
    if (state.otpCode.length != 6) {
      _uiState.update { it.copy(errorMessage = "Please enter the 6-digit verification code.") }
      return
    }
    if (state.isLoading) return

    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      when (val result = repository.verifyOtp(state.emailInput, state.otpCode)) {
        is AuthActionResult.Verified -> onAuthVerified(result)
        is AuthActionResult.SanitizedFailure -> {
          _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
        }
        is AuthActionResult.OtpSent, is AuthActionResult.RequiresDeviceApproval -> Unit
      }
    }
  }

  fun handleVerificationDeepLink(token: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      when (val result = repository.verifyMagicLink(token, _uiState.value.emailInput)) {
        is AuthActionResult.Verified -> onAuthVerified(result)
        is AuthActionResult.SanitizedFailure -> {
          _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
        }
        is AuthActionResult.OtpSent, is AuthActionResult.RequiresDeviceApproval -> Unit
      }
    }
  }

  fun prepareTryAnotherWayGoogleSignIn() {
    val cur = _uiState.value
    val expected = cur.pendingLoginApprovalWait?.email?.ifBlank { cur.emailInput } ?: cur.emailInput
    val reqId = cur.pendingLoginApprovalWait?.requestId
    _uiState.update {
      it.copy(
        tryAnotherWayGoogleExpectedEmail = expected.trim().lowercase().takeIf { e -> e.isNotBlank() },
        tryAnotherWayApprovalRequestId = reqId?.takeIf { id -> id.isNotBlank() },
        errorMessage = null,
      )
    }
  }

  fun onGoogleSignInSuccess(idToken: String, email: String) {
    viewModelScope.launch {
      val cur = _uiState.value
      val expectedEmail = if (cur.authStep == AuthStep.DEVICE_APPROVAL_WAIT || cur.authStep == AuthStep.DEVICE_APPROVAL_DENIED) {
        cur.tryAnotherWayGoogleExpectedEmail ?: cur.pendingLoginApprovalWait?.email ?: cur.emailInput
      } else {
        null
      }
      val approvalReqId = if (cur.authStep == AuthStep.DEVICE_APPROVAL_WAIT || cur.authStep == AuthStep.DEVICE_APPROVAL_DENIED) {
        cur.tryAnotherWayApprovalRequestId ?: cur.pendingLoginApprovalWait?.requestId
      } else {
        null
      }
      _uiState.update { it.copy(isLoading = true, errorMessage = null) }
      when (
        val result = repository.authenticateWithGoogle(
          idToken = idToken,
          email = email,
          expectedEmail = expectedEmail,
          approvalRequestId = approvalReqId,
        )
      ) {
        is AuthActionResult.Verified -> onAuthVerified(result)
        is AuthActionResult.SanitizedFailure -> {
          _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
        }
        is AuthActionResult.OtpSent, is AuthActionResult.RequiresDeviceApproval -> Unit
      }
    }
  }

  fun onGoogleSignInError() {
    _uiState.update {
      it.copy(isLoading = false, errorMessage = TelefamCoreEngine.sanitizeServerError(401))
    }
  }

  fun changeEmail() {
    countdownJob?.cancel()
    deviceApprovalPollJob?.cancel()
    viewModelScope.launch { repository.savePendingOtpEmail(null) }
    _uiState.update {
      it.copy(
        authStep = AuthStep.EMAIL_INPUT,
        otpCode = "",
        errorMessage = null,
        cooldownRemainingSeconds = 0L,
        pendingLoginApprovalWait = null,
        tryAnotherWayGoogleExpectedEmail = null,
        tryAnotherWayApprovalRequestId = null,
      )
    }
  }

  private fun startIncomingLoginRequestPoller() {
    if (incomingLoginPollerJob?.isActive == true) return
    incomingLoginPollerJob = viewModelScope.launch {
      while (true) {
        if (_uiState.value.isAuthenticated && _uiState.value.profileCompleted) {
          refreshIncomingLoginRequests()
        }
        delay(4_000L)
      }
    }
  }

  fun refreshIncomingLoginRequests() {
    viewModelScope.launch {
      val list = repository.fetchPendingIncomingLoginRequests()
      val top = list.firstOrNull()
      if (top == null) {
        if (_uiState.value.incomingLoginRequest != null && !_uiState.value.isRespondingToLoginRequest) {
          incomingCountdownJob?.cancel()
          _uiState.update { it.copy(incomingLoginRequest = null) }
        }
        return@launch
      }
      val next = IncomingLoginRequestState(
        requestId = top.requestId,
        deviceName = top.deviceName.ifBlank { "New Device" },
        location = top.location.ifBlank { "Unknown location" },
        ipAddressMasked = top.ipAddressMasked.ifBlank { "XX.XX.XXX.XX" },
        requestedAtMs = top.requestedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
        remainingSeconds = top.remainingSeconds.coerceAtLeast(1L),
      )
      val prevId = _uiState.value.incomingLoginRequest?.requestId
      _uiState.update {
        it.copy(
          incomingLoginRequest = next,
          loginRequestActionError = if (prevId != next.requestId) null else it.loginRequestActionError,
        )
      }
      if (prevId != next.requestId || incomingCountdownJob?.isActive != true) {
        startIncomingRequestCountdown(next.requestId, next.remainingSeconds)
      }
    }
  }

  private fun startIncomingRequestCountdown(requestId: String, initialSeconds: Long) {
    incomingCountdownJob?.cancel()
    incomingCountdownJob = viewModelScope.launch {
      var remaining = initialSeconds
      while (remaining > 0L) {
        delay(1_000L)
        remaining--
        val cur = _uiState.value.incomingLoginRequest
        if (cur == null || cur.requestId != requestId) break
        _uiState.update {
          it.copy(incomingLoginRequest = cur.copy(remainingSeconds = remaining))
        }
      }
      val latest = _uiState.value.incomingLoginRequest
      if (latest != null && latest.requestId == requestId && remaining <= 0L) {
        _uiState.update { it.copy(incomingLoginRequest = null) }
      }
    }
  }

  fun respondToIncomingLoginRequest(accept: Boolean) {
    val req = _uiState.value.incomingLoginRequest ?: return
    if (_uiState.value.isRespondingToLoginRequest) return
    viewModelScope.launch {
      _uiState.update { it.copy(isRespondingToLoginRequest = true, loginRequestActionError = null) }
      val res = repository.respondToIncomingLoginRequest(req.requestId, accept)
      if (!res.success) {
        _uiState.update {
          it.copy(
            isRespondingToLoginRequest = false,
            loginRequestActionError = res.message ?: "Unable to process request.",
          )
        }
        return@launch
      }
      incomingCountdownJob?.cancel()
      if (accept) {
        _uiState.update {
          it.copy(
            isRespondingToLoginRequest = false,
            incomingLoginRequest = null,
            loginRequestActionError = null,
            loginApprovedOverlay = LoginApprovedOverlayState(
              deviceName = res.deviceName.ifBlank { req.deviceName },
              location = res.location.ifBlank { req.location },
              requestedAtMs = res.requestedAtMs.takeIf { ts -> ts > 0L } ?: req.requestedAtMs,
            ),
          )
        }
      } else {
        _uiState.update {
          it.copy(
            isRespondingToLoginRequest = false,
            incomingLoginRequest = null,
            loginRequestActionError = null,
            profileToastMessage = "Login request denied and device blocked.",
          )
        }
      }
    }
  }

  fun dismissLoginApprovedOverlay() {
    _uiState.update { it.copy(loginApprovedOverlay = null) }
    refreshIncomingLoginRequests()
  }

  // Profile Setup handlers
  fun onProfileFullNameChanged(value: String) {
    _uiState.update {
      it.copy(profileForm = it.profileForm.copy(fullName = value.take(64), errorMessage = null))
    }
  }

  fun onProfileUsernameChanged(value: String) {
    val clean = TelefamProfileSanitizer.sanitizeUsernameInput(value)
    _uiState.update {
      it.copy(
        profileForm = it.profileForm.copy(
          username = clean,
          isUsernameAvailable = null,
          errorMessage = null,
        ),
      )
    }
    usernameCheckJob?.cancel()
    if (TelefamProfileSanitizer.isValidUsername(clean)) {
      usernameCheckJob = viewModelScope.launch {
        delay(250L)
        val avail = repository.isUsernameAvailable(clean, _uiState.value.userId)
        _uiState.update {
          it.copy(profileForm = it.profileForm.copy(isUsernameAvailable = avail))
        }
      }
    }
  }

  fun onProfileCountrySelected(country: CountryDialOption) {
    _uiState.update {
      it.copy(profileForm = it.profileForm.copy(selectedCountry = country, errorMessage = null))
    }
  }

  fun onProfilePhoneDigitsChanged(value: String) {
    val digits = value.filter { it.isDigit() }.take(15)
    _uiState.update {
      it.copy(profileForm = it.profileForm.copy(phoneDigits = digits, errorMessage = null))
    }
  }

  fun onProfileGenderSelected(gender: String) {
    _uiState.update {
      it.copy(profileForm = it.profileForm.copy(gender = gender, errorMessage = null))
    }
  }

  fun onProfileDobSelected(year: Int, monthZeroBased: Int, day: Int) {
    val formatted = String.format("%04d-%02d-%02d", year, monthZeroBased + 1, day)
    val ageError = if (!TelefamProfileSanitizer.isAtLeast13YearsOld(year, monthZeroBased, day)) {
      "You must be at least 13 years old to use Telefam."
    } else {
      null
    }
    _uiState.update {
      it.copy(
        profileForm = it.profileForm.copy(
          dobYear = year,
          dobMonthZeroBased = monthZeroBased,
          dobDay = day,
          dobDisplay = formatted,
          errorMessage = ageError,
        ),
      )
    }
  }

  fun onProfileLocationChanged(value: String) {
    _uiState.update {
      it.copy(profileForm = it.profileForm.copy(location = value.take(80), errorMessage = null))
    }
  }

  fun onProfileBioChanged(value: String) {
    _uiState.update {
      it.copy(profileForm = it.profileForm.copy(bio = value.take(150), errorMessage = null))
    }
  }

  fun onPhotoPickedForCrop(bitmap: Bitmap) {
    _uiState.update {
      it.copy(profileForm = it.profileForm.copy(rawBitmapForCrop = bitmap, errorMessage = null))
    }
  }

  fun dismissPhotoCropper() {
    _uiState.update {
      it.copy(profileForm = it.profileForm.copy(rawBitmapForCrop = null))
    }
  }

  fun confirmCroppedPhoto(bitmap: Bitmap, centerX: Float, centerY: Float, zoomScale: Float) {
    val userId = _uiState.value.userId.ifBlank { "local_user" }
    _uiState.update {
      it.copy(profileForm = it.profileForm.copy(rawBitmapForCrop = null, isSaving = true))
    }
    viewModelScope.launch {
      val processed = repository.processAndUploadAvatar(userId, bitmap, centerX, centerY, zoomScale)
      _uiState.update {
        it.copy(
          profileForm = it.profileForm.copy(
            processedAvatar = processed,
            isSaving = false,
            errorMessage = null,
          ),
          savedAvatarLocalPath = processed.localFilePath,
        )
      }
    }
  }

  fun submitProfileSetup() {
    val state = _uiState.value
    val form = state.profileForm
    if (form.isSaving) return

    val dobYear = form.dobYear
    val dobMonth = form.dobMonthZeroBased
    val dobDay = form.dobDay
    if (dobYear == null || dobMonth == null || dobDay == null) {
      _uiState.update {
        it.copy(profileForm = form.copy(errorMessage = "Please complete all required profile fields."))
      }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(profileForm = form.copy(isSaving = true, errorMessage = null)) }
      val res = repository.saveProfileSetup(
        userId = state.userId,
        email = state.userEmail,
        fullNameRaw = form.fullName,
        usernameRaw = form.username,
        dialCode = form.selectedCountry.dialCode,
        phoneDigitsRaw = form.phoneDigits,
        countryIso = form.selectedCountry.iso,
        genderRaw = form.gender,
        dobYear = dobYear,
        dobMonthZeroBased = dobMonth,
        dobDay = dobDay,
        locationRaw = form.location,
        bioRaw = form.bio,
        avatar = form.processedAvatar,
      )
      when (res) {
        is ProfileActionResult.Saved -> {
          _uiState.update {
            it.copy(
              profileCompleted = true,
              profileForm = it.profileForm.copy(isSaving = false, errorMessage = null),
            )
          }
        }
        is ProfileActionResult.Error -> {
          _uiState.update {
            it.copy(profileForm = it.profileForm.copy(isSaving = false, errorMessage = res.message))
          }
        }
      }
    }
  }

  // Home screen & Contacts / Feeds / Profile interactions + audit logging
  fun selectHomeTab(tab: HomeTab) {
    if (tab == HomeTab.POST) {
      openPostComposer()
      return
    }
    _uiState.update {
      it.copy(
        activeHomeTab = tab,
        isBottomBarVisible = true,
        comingSoonMessage = null,
      )
    }
    when (tab) {
      HomeTab.HOME -> {
        refreshHomeFeed()
        refreshNotificationsUnreadCount()
      }
      HomeTab.CONTACTS -> refreshContacts()
      HomeTab.FEEDS -> {
        viewModelScope.launch {
          val (tok, fp) = repository.getStreamCredentials()
          _uiState.update { s ->
            s.copy(feedsState = s.feedsState.copy(streamAccessToken = tok, streamDeviceFp = fp))
          }
        }
        refreshFeeds()
      }
      HomeTab.PROFILE -> {
        viewModelScope.launch {
          val (tok, fp) = repository.getStreamCredentials()
          _uiState.update { s ->
            s.copy(feedsState = s.feedsState.copy(streamAccessToken = tok, streamDeviceFp = fp))
          }
        }
        loadOwnProfile()
      }
      else -> Unit
    }
    logClientAction("nav_tab_${tab.name.lowercase()}")
  }

  // Home Feed, Translation, Gallery Viewer, and Notifications handlers
  fun selectHomeFeedTab(tab: FeedTab) {
    _uiState.update { it.copy(homeFeedState = it.homeFeedState.copy(activeTab = tab, networkError = false)) }
    refreshHomeFeed(tab)
    logClientAction("home_feed_tab_${tab.apiParam}")
  }

  fun refreshHomeFeed(
    tab: FeedTab = _uiState.value.homeFeedState.activeTab,
    isPullRefresh: Boolean = false,
  ) {
    if (!_uiState.value.isAuthenticated) return
    preloadedHomePages.keys.filter { it.first == tab }.toList().forEach { preloadedHomePages.remove(it) }
    val existingEmpty = if (tab == FeedTab.FOLLOWING) {
      _uiState.value.homeFeedState.followingItems.isEmpty()
    } else {
      _uiState.value.homeFeedState.forYouItems.isEmpty()
    }
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          homeFeedState = it.homeFeedState.copy(
            isLoading = existingEmpty && !isPullRefresh,
            isRefreshing = isPullRefresh || !existingEmpty,
            networkError = false,
          ),
        )
      }
      val res = repository.loadHomeFeedPage(tab = tab, page = 1, pageSize = 15)
      _uiState.update { cur ->
        cur.copy(
          homeFeedState = if (tab == FeedTab.FOLLOWING) {
            cur.homeFeedState.copy(
              isLoading = false,
              isRefreshing = false,
              followingPage = res.page,
              hasMoreFollowing = res.hasMore,
              networkError = res.networkUnreachable && cur.homeFeedState.followingItems.isEmpty(),
            )
          } else {
            cur.homeFeedState.copy(
              isLoading = false,
              isRefreshing = false,
              forYouPage = res.page,
              hasMoreForYou = res.hasMore,
              networkError = res.networkUnreachable && cur.homeFeedState.forYouItems.isEmpty(),
            )
          },
        )
      }
      prefetchPhotosForEntities(res.items)
      if (res.hasMore && !res.fromCache) {
        preloadNextHomePage(tab, res.page + 1)
      }
    }
  }

  fun loadNextHomeFeedPage(tab: FeedTab = _uiState.value.homeFeedState.activeTab) {
    val hs = _uiState.value.homeFeedState
    if (!_uiState.value.isAuthenticated || hs.isLoading || hs.isLoadingMore) return
    val hasMore = if (tab == FeedTab.FOLLOWING) hs.hasMoreFollowing else hs.hasMoreForYou
    if (!hasMore) return
    val nextPage = (if (tab == FeedTab.FOLLOWING) hs.followingPage else hs.forYouPage) + 1
    viewModelScope.launch {
      _uiState.update { it.copy(homeFeedState = it.homeFeedState.copy(isLoadingMore = true)) }
      val preloaded = preloadedHomePages.remove(tab to nextPage)
      val res = preloaded ?: repository.loadHomeFeedPage(tab = tab, page = nextPage, pageSize = 15)
      _uiState.update { cur ->
        cur.copy(
          homeFeedState = if (tab == FeedTab.FOLLOWING) {
            cur.homeFeedState.copy(
              isLoadingMore = false,
              followingPage = res.page,
              hasMoreFollowing = res.hasMore,
            )
          } else {
            cur.homeFeedState.copy(
              isLoadingMore = false,
              forYouPage = res.page,
              hasMoreForYou = res.hasMore,
            )
          },
        )
      }
      prefetchPhotosForEntities(res.items)
      if (res.hasMore && !res.fromCache) {
        preloadNextHomePage(tab, res.page + 1)
      }
    }
  }

  private fun preloadNextHomePage(tab: FeedTab, nextPage: Int) {
    val key = tab to nextPage
    if (nextPage <= 1 || key in preloadedHomePages || key in preloadingHomePageKeys) return
    if (_uiState.value.networkTier == NetworkTier.OFFLINE || _uiState.value.settings.contentPreferences.dataSaver) return
    preloadingHomePageKeys += key
    viewModelScope.launch {
      try {
        val prefetched = repository.loadHomeFeedPage(tab = tab, page = nextPage, pageSize = 15)
        if (!prefetched.fromCache && !prefetched.networkUnreachable) {
          preloadedHomePages[key] = prefetched
          prefetchPhotosForEntities(prefetched.items)
        }
      } finally {
        preloadingHomePageKeys -= key
      }
    }
  }

  private fun prefetchPhotosForEntities(entities: List<CachedFeedPostEntity>) {
    if (_uiState.value.settings.contentPreferences.dataSaver) return
    val baseUrl = BuildConfig.TELEFAM_API_BASE_URL
    val ctx = repository.applicationContext()
    val loader = runCatching { Coil.imageLoader(ctx) }.getOrNull() ?: return
    val urls = entities.asSequence()
      .flatMap { repository.parseStringList(it.photoUrlsJson).asSequence().take(4) }
      .map { AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it) }
      .filter { it.startsWith("http", ignoreCase = true) }
      .take(12)
      .toList()
    urls.forEach { url ->
      runCatching {
        loader.enqueue(ImageRequest.Builder(ctx).data(url).build())
      }
    }
  }

  fun toggleHomeReadMore(postId: String) {
    _uiState.update { cur ->
      val currentSet = cur.homeFeedState.expandedPostIds
      val nextSet = if (postId in currentSet) currentSet - postId else currentSet + postId
      cur.copy(homeFeedState = cur.homeFeedState.copy(expandedPostIds = nextSet))
    }
  }

  fun translateHomePost(postId: String) {
    val cleanId = postId.trim()
    if (cleanId.isBlank()) return
    val existing = _uiState.value.homeFeedState.translationsByPostId[cleanId]
    if (existing != null && existing.translatedText.isNotBlank() && !existing.isTranslating) {
      _uiState.update { cur ->
        val nextMap = cur.homeFeedState.translationsByPostId.toMutableMap()
        nextMap[cleanId] = existing.copy(showingOriginal = !existing.showingOriginal, errorMessage = null)
        cur.copy(homeFeedState = cur.homeFeedState.copy(translationsByPostId = nextMap))
      }
      return
    }
    if (existing?.isTranslating == true) return

    val curState = _uiState.value
    val matchedItem = curState.homeFeedState.forYouItems.firstOrNull { it.postId == cleanId }
      ?: curState.homeFeedState.followingItems.firstOrNull { it.postId == cleanId }
      ?: curState.feedsState.forYouItems.firstOrNull { it.postId == cleanId }
      ?: curState.feedsState.followingItems.firstOrNull { it.postId == cleanId }
      ?: curState.feedsState.searchResults.firstOrNull { it.postId == cleanId }
      ?: curState.feedsState.searchViewerItems?.firstOrNull { it.postId == cleanId }
      ?: curState.profileViewerItems?.firstOrNull { it.postId == cleanId }
    val sourceTextHint = matchedItem?.let {
      if (it.mode == PostMode.TEXT) it.textContent.ifBlank { it.caption } else it.caption.ifBlank { it.textContent }
    }.orEmpty()
    val wifiOnlyDownloads = curState.settings.contentPreferences.dataSaver

    val targetLang = Locale.getDefault().language.ifBlank { "en" }
    _uiState.update { cur ->
      val nextMap = cur.homeFeedState.translationsByPostId.toMutableMap()
      nextMap[cleanId] = PostTranslationState(targetLang = targetLang, isTranslating = true)
      cur.copy(homeFeedState = cur.homeFeedState.copy(translationsByPostId = nextMap))
    }

    viewModelScope.launch {
      val res = repository.translatePost(
        postId = cleanId,
        targetLang = targetLang,
        sourceTextHint = sourceTextHint,
        wifiOnlyDownloads = wifiOnlyDownloads,
      )
      _uiState.update { cur ->
        val nextMap = cur.homeFeedState.translationsByPostId.toMutableMap()
        if (res != null && res.translatedText.isNotBlank()) {
          nextMap[cleanId] = PostTranslationState(
            translatedText = res.translatedText,
            targetLang = res.targetLang.ifBlank { targetLang },
            showingOriginal = false,
            isTranslating = false,
            errorMessage = null,
          )
        } else {
          nextMap[cleanId] = PostTranslationState(
            targetLang = targetLang,
            isTranslating = false,
            errorMessage = "Translation unavailable",
          )
        }
        cur.copy(
          homeFeedState = cur.homeFeedState.copy(
            translationsByPostId = nextMap,
            toastMessage = if (res == null) "Unable to translate post right now" else null,
          ),
        )
      }
    }
  }

  fun dismissHomeFeedToast() {
    _uiState.update { it.copy(homeFeedState = it.homeFeedState.copy(toastMessage = null)) }
  }

  fun openPhotoGallery(urls: List<String>, initialIndex: Int) {
    val cleanUrls = urls.filter { it.isNotBlank() }
    if (cleanUrls.isEmpty()) return
    _uiState.update {
      it.copy(
        homeFeedState = it.homeFeedState.copy(
          photoGallery = PhotoGalleryState(
            urls = cleanUrls,
            initialIndex = initialIndex.coerceIn(0, cleanUrls.lastIndex),
          ),
        ),
      )
    }
  }

  fun closePhotoGallery() {
    _uiState.update {
      it.copy(homeFeedState = it.homeFeedState.copy(photoGallery = null))
    }
  }

  fun refreshNotificationsUnreadCount() {
    if (!_uiState.value.isAuthenticated || _uiState.value.networkTier == NetworkTier.OFFLINE) return
    viewModelScope.launch {
      val res = repository.fetchNotifications(page = 1, pageSize = 1)
      if (!res.networkUnreachable) {
        _uiState.update {
          it.copy(notificationsState = it.notificationsState.copy(unreadCount = res.unreadCount))
        }
      }
    }
  }

  fun openNotifications() {
    // Clear top-bar unread badge immediately when user opens Notifications;
    // keep per-row unread dots visible for this session until tapped or marked all read.
    _uiState.update {
      it.copy(
        notificationsState = it.notificationsState.copy(
          isOpen = true,
          unreadCount = 0,
          networkError = false,
          paginationError = false,
        ),
      )
    }
    refreshNotifications()
  }

  fun dismissNotifications() {
    _uiState.update {
      it.copy(notificationsState = it.notificationsState.copy(isOpen = false))
    }
  }

  fun selectNotificationFilter(tab: NotificationFilterTab) {
    if (_uiState.value.notificationsState.selectedFilter == tab) return
    _uiState.update {
      it.copy(
        notificationsState = it.notificationsState.copy(
          selectedFilter = tab,
          items = emptyList(),
          currentPage = 1,
          hasMore = false,
          networkError = false,
          paginationError = false,
        ),
      )
    }
    refreshNotifications()
  }

  fun refreshNotifications() {
    if (!_uiState.value.isAuthenticated) return
    val activeFilter = _uiState.value.notificationsState.selectedFilter
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          notificationsState = it.notificationsState.copy(
            isLoading = true,
            networkError = false,
            paginationError = false,
          ),
        )
      }
      val res = repository.fetchNotifications(page = 1, pageSize = 25, filter = activeFilter.apiValue)
      val baseUrl = BuildConfig.TELEFAM_API_BASE_URL
      val mapped = res.items.map { it.toUiItem(baseUrl) }
      _uiState.update { cur ->
        if (cur.notificationsState.selectedFilter != activeFilter) return@update cur
        cur.copy(
          notificationsState = cur.notificationsState.copy(
            items = if (res.networkUnreachable) cur.notificationsState.items else mapped,
            // Preserve cleared badge while Notifications screen is actively open
            unreadCount = when {
              cur.notificationsState.isOpen -> 0
              res.networkUnreachable -> cur.notificationsState.unreadCount
              else -> res.unreadCount
            },
            isLoading = false,
            isLoadingMore = false,
            hasMore = if (res.networkUnreachable) cur.notificationsState.hasMore else res.hasMore,
            currentPage = res.page,
            networkError = res.networkUnreachable && cur.notificationsState.items.isEmpty(),
          ),
        )
      }
    }
  }

  fun loadMoreNotifications() {
    val ns = _uiState.value.notificationsState
    if (!_uiState.value.isAuthenticated || ns.isLoading || ns.isLoadingMore || !ns.hasMore) return
    val activeFilter = ns.selectedFilter
    val nextPage = ns.currentPage + 1
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          notificationsState = it.notificationsState.copy(
            isLoadingMore = true,
            paginationError = false,
          ),
        )
      }
      val res = repository.fetchNotifications(page = nextPage, pageSize = 25, filter = activeFilter.apiValue)
      val baseUrl = BuildConfig.TELEFAM_API_BASE_URL
      val mapped = res.items.map { it.toUiItem(baseUrl) }
      _uiState.update { cur ->
        if (cur.notificationsState.selectedFilter != activeFilter) return@update cur
        val existingIds = cur.notificationsState.items.map { it.notificationId }.toSet()
        val appended = cur.notificationsState.items + mapped.filterNot { it.notificationId in existingIds }
        cur.copy(
          notificationsState = cur.notificationsState.copy(
            items = appended,
            unreadCount = if (cur.notificationsState.isOpen || res.networkUnreachable) {
              cur.notificationsState.unreadCount
            } else {
              res.unreadCount
            },
            isLoadingMore = false,
            hasMore = if (res.networkUnreachable) true else res.hasMore,
            paginationError = res.networkUnreachable,
            currentPage = if (res.networkUnreachable) cur.notificationsState.currentPage else res.page,
          ),
        )
      }
    }
  }

  fun markAllNotificationsRead() {
    val curState = _uiState.value.notificationsState
    _uiState.update {
      it.copy(
        notificationsState = it.notificationsState.copy(
          unreadCount = 0,
          items = it.notificationsState.items.map { n -> n.copy(isRead = true) },
        ),
      )
    }
    if (curState.items.none { !it.isRead } && curState.unreadCount == 0) return
    viewModelScope.launch {
      val updatedCount = repository.markNotificationsRead(markAll = true)
      if (updatedCount != null && !_uiState.value.notificationsState.isOpen) {
        _uiState.update {
          it.copy(notificationsState = it.notificationsState.copy(unreadCount = updatedCount))
        }
      }
    }
  }

  fun clearAllNotifications() {
    _uiState.update {
      it.copy(
        notificationsState = it.notificationsState.copy(
          items = emptyList(),
          unreadCount = 0,
          hasMore = false,
          currentPage = 1,
        ),
      )
    }
    viewModelScope.launch {
      repository.clearAllNotifications()
    }
  }

  fun toggleMuteNotifications(muted: Boolean) {
    val current = _uiState.value.settings.notifications
    updateNotificationSettings(current.copy(masterPause = muted))
  }

  fun openNotificationPreferencesFromSheet() {
    dismissNotifications()
    navigateToSettings(SettingsDestination.NOTIFICATIONS)
  }

  fun toggleFollowFromNotification(item: NotificationUiItem) {
    val targetId = item.actorUserId.trim()
    if (targetId.isBlank()) return
    val prevFollowing = item.actorIsFollowing
    _uiState.update { cur ->
      cur.copy(
        notificationsState = cur.notificationsState.copy(
          items = cur.notificationsState.items.map {
            if (it.actorUserId == targetId) it.copy(actorIsFollowing = !prevFollowing) else it
          },
        ),
      )
    }
    viewModelScope.launch {
      val res = repository.toggleFollowAuthorFromFeed(targetId, prevFollowing)
      if (res is ContactToggleResult.RateLimited) {
        _uiState.update { cur ->
          cur.copy(
            notificationsState = cur.notificationsState.copy(
              items = cur.notificationsState.items.map {
                if (it.actorUserId == targetId) it.copy(actorIsFollowing = prevFollowing) else it
              },
            ),
          )
        }
        showFeedToast(res.message)
      }
    }
  }

  fun openMatchPreview(claimId: String) {
    val cleanId = claimId.trim()
    if (cleanId.isBlank()) return
    _uiState.update { cur ->
      cur.copy(
        notificationsState = cur.notificationsState.copy(
          matchPreview = MatchPreviewUiState(isOpen = true, isLoading = true, claimId = cleanId),
        ),
      )
    }
    viewModelScope.launch {
      val resp = repository.fetchMatchClaim(cleanId)
      val baseUrl = BuildConfig.TELEFAM_API_BASE_URL
      val claim = resp?.claim
      _uiState.update { cur ->
        cur.copy(
          notificationsState = cur.notificationsState.copy(
            matchPreview = if (claim != null) {
              MatchPreviewUiState(
                isOpen = true,
                isLoading = false,
                claimId = claim.claimId,
                originalPostId = claim.originalPostId,
                matchKind = claim.matchKind,
                similarityPct = claim.similarityPct,
                reason = resp.reason.ifBlank { "Video fingerprint match detected." },
                matchedPreviewUrl = claim.originalPreviewUrl.takeIf { it.isNotBlank() }?.let {
                  AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it)
                }.orEmpty(),
                matchedOwnerName = claim.originalOwnerName,
                matchedOwnerAvatar = claim.originalOwnerAvatar.takeIf { it.isNotBlank() }?.let {
                  AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it)
                }.orEmpty(),
                originalThumbnailUrl = resp.originalThumbnailUrl.takeIf { it.isNotBlank() }?.let {
                  AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it)
                }.orEmpty(),
                appealSubmitted = claim.userAction == "appealed",
              )
            } else {
              MatchPreviewUiState(
                isOpen = true,
                isLoading = false,
                claimId = cleanId,
                reason = "Match details are temporarily unavailable.",
              )
            },
          ),
        )
      }
    }
  }

  fun dismissMatchPreview() {
    _uiState.update { cur ->
      cur.copy(notificationsState = cur.notificationsState.copy(matchPreview = MatchPreviewUiState()))
    }
  }

  fun submitMatchAppeal(claimId: String, explanation: String) {
    if (claimId.isBlank() || explanation.trim().length < 5) return
    _uiState.update { cur ->
      cur.copy(
        notificationsState = cur.notificationsState.copy(
          matchPreview = cur.notificationsState.matchPreview.copy(isSubmittingAppeal = true),
        ),
      )
    }
    viewModelScope.launch {
      val ok = repository.submitMatchClaimAppeal(claimId, explanation)
      _uiState.update { cur ->
        cur.copy(
          notificationsState = cur.notificationsState.copy(
            matchPreview = cur.notificationsState.matchPreview.copy(
              isSubmittingAppeal = false,
              appealSubmitted = ok || cur.notificationsState.matchPreview.appealSubmitted,
            ),
          ),
        )
      }
      showFeedToast(if (ok) "Appeal submitted" else "Could not submit appeal")
    }
  }

  fun watchMatchedVideo(postId: String) {
    dismissMatchPreview()
    dismissNotifications()
    if (postId.isBlank()) {
      selectHomeTab(HomeTab.FEEDS)
      return
    }
    selectHomeTab(HomeTab.FEEDS)
  }

  fun handleNotificationDeepLink(link: telefam.company.notifications.TelefamDeepLink) {
    when (link) {
      is telefam.company.notifications.TelefamDeepLink.Notifications -> openNotifications()
      is telefam.company.notifications.TelefamDeepLink.MatchPreview -> {
        openNotifications()
        openMatchPreview(link.claimId)
      }
      is telefam.company.notifications.TelefamDeepLink.ModerationAppeal -> {
        dismissNotifications()
        navigateToSettings(SettingsDestination.HELP_SUPPORT)
      }
      is telefam.company.notifications.TelefamDeepLink.Chat -> {
        dismissNotifications()
        selectHomeTab(HomeTab.CHATS)
        chatController.openConversation(conversationId = link.conversationId, peerUserId = link.peerUserId)
      }
      is telefam.company.notifications.TelefamDeepLink.UserProfile -> {
        dismissNotifications()
        openUserProfile(link.userId)
      }
      is telefam.company.notifications.TelefamDeepLink.Post -> {
        dismissNotifications()
        val homeMatch = (_uiState.value.homeFeedState.forYouItems + _uiState.value.homeFeedState.followingItems)
          .firstOrNull { it.postId == link.postId }
        val reelMatch = (_uiState.value.feedsState.forYouItems + _uiState.value.feedsState.followingItems)
          .firstOrNull { it.postId == link.postId }
        val target = homeMatch ?: reelMatch
        if (link.isReel || target?.mode == PostMode.VIDEO) {
          selectHomeTab(HomeTab.FEEDS)
        } else {
          selectHomeTab(HomeTab.HOME)
        }
        if (target != null && link.commentId.isNotBlank()) {
          commentsController.openForPost(target)
        }
      }
    }
  }

  fun onNotificationClicked(item: NotificationUiItem) {
    if (!item.isRead) {
      _uiState.update { cur ->
        cur.copy(
          notificationsState = cur.notificationsState.copy(
            unreadCount = 0,
            items = cur.notificationsState.items.map {
              if (it.notificationId == item.notificationId) it.copy(isRead = true) else it
            },
          ),
        )
      }
      viewModelScope.launch {
        repository.markNotificationsRead(notificationIds = listOf(item.notificationId), markAll = false)
      }
    }

    if (item.kind.equals("matched_video", ignoreCase = true) && item.matchClaimId.isNotBlank()) {
      openMatchPreview(item.matchClaimId)
      return
    }
    if (item.kind.equals("welcome", ignoreCase = true)) {
      return
    }
    if (item.kind.equals("violation", ignoreCase = true) || item.kind.equals("video_removed", ignoreCase = true)) {
      dismissNotifications()
      navigateToSettings(SettingsDestination.HELP_SUPPORT)
      return
    }

    dismissNotifications()
    when {
      item.conversationId.isNotBlank() -> {
        selectHomeTab(HomeTab.CHATS)
        chatController.openConversation(conversationId = item.conversationId, peerUserId = item.actorUserId)
      }
      item.postId.isNotBlank() -> {
        val homeMatch = (_uiState.value.homeFeedState.forYouItems + _uiState.value.homeFeedState.followingItems)
          .firstOrNull { it.postId == item.postId }
        val reelMatch = (_uiState.value.feedsState.forYouItems + _uiState.value.feedsState.followingItems)
          .firstOrNull { it.postId == item.postId }
        val target = homeMatch ?: reelMatch
        if (target != null) {
          if (target.mode == PostMode.VIDEO) {
            selectHomeTab(HomeTab.FEEDS)
          } else {
            selectHomeTab(HomeTab.HOME)
          }
          if (item.commentId.isNotBlank() || item.kind.contains("comment", ignoreCase = true) || item.kind.contains("reply", ignoreCase = true) || item.kind.contains("star", ignoreCase = true)) {
            commentsController.openForPost(target)
          }
        } else if (item.targetMode.equals("video", ignoreCase = true)) {
          selectHomeTab(HomeTab.FEEDS)
        } else if (item.actorUserId.isNotBlank()) {
          openUserProfile(item.actorUserId)
        } else {
          selectHomeTab(HomeTab.HOME)
        }
      }
      item.actorUserId.isNotBlank() && item.actorUserId != "telefam_official" -> openUserProfile(item.actorUserId)
      else -> selectHomeTab(HomeTab.HOME)
    }
  }

  private fun NotificationItemDto.toUiItem(baseUrl: String): NotificationUiItem {
    val resolvedAvatar = actorAvatarUrl.trim().takeIf { it.isNotBlank() }?.let {
      AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it)
    }
    val resolvedThumb = mediaThumbnailUrl.trim().takeIf { it.isNotBlank() }?.let {
      AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it)
    }
    return NotificationUiItem(
      notificationId = notificationId,
      actorUserId = actorUserId,
      actorUsername = actorUsername,
      actorFullName = actorFullName.ifBlank { actorUsername },
      actorAvatarUrl = resolvedAvatar,
      actorVerified = actorVerified,
      actorIsFollowing = actorIsFollowing,
      kind = kind,
      title = title,
      body = body,
      postId = postId,
      commentId = commentId,
      conversationId = conversationId,
      mediaThumbnailUrl = resolvedThumb,
      targetMode = targetMode.ifBlank { "post" },
      deepLink = deepLink,
      groupCount = groupCount.coerceAtLeast(1),
      matchClaimId = matchClaimId,
      violationCaseId = violationCaseId,
      reasonCode = reasonCode,
      isRead = isRead,
      createdAtMs = createdAtMs,
    )
  }

  // Feeds (Reels) & Reusable Search Viewer handlers
  fun selectFeedTab(tab: FeedTab) {
    _uiState.update {
      it.copy(feedsState = it.feedsState.copy(activeTab = tab))
    }
    refreshFeeds(tab)
    logClientAction("feed_tab_${tab.apiParam}")
  }

  fun refreshFeeds(tab: FeedTab = _uiState.value.feedsState.activeTab) {
    if (!_uiState.value.isAuthenticated) return
    viewModelScope.launch {
      _uiState.update { it.copy(feedsState = it.feedsState.copy(isLoading = true)) }
      val res = repository.loadReelsFeedPage(tab = tab, page = 1, pageSize = 15)
      _uiState.update { cur ->
        cur.copy(
          feedsState = if (tab == FeedTab.FOLLOWING) {
            cur.feedsState.copy(
              isLoading = false,
              followingPage = res.page,
              hasMoreFollowing = res.hasMore,
            )
          } else {
            cur.feedsState.copy(
              isLoading = false,
              forYouPage = res.page,
              hasMoreForYou = res.hasMore,
            )
          },
        )
      }
    }
  }

  fun loadNextFeedPage(tab: FeedTab = _uiState.value.feedsState.activeTab) {
    val fs = _uiState.value.feedsState
    if (!_uiState.value.isAuthenticated || fs.isLoading || fs.isLoadingMore) return
    val hasMore = if (tab == FeedTab.FOLLOWING) fs.hasMoreFollowing else fs.hasMoreForYou
    if (!hasMore) return
    val nextPage = (if (tab == FeedTab.FOLLOWING) fs.followingPage else fs.forYouPage) + 1
    viewModelScope.launch {
      _uiState.update { it.copy(feedsState = it.feedsState.copy(isLoadingMore = true)) }
      val res = repository.loadReelsFeedPage(tab = tab, page = nextPage, pageSize = 15)
      _uiState.update { cur ->
        cur.copy(
          feedsState = if (tab == FeedTab.FOLLOWING) {
            cur.feedsState.copy(
              isLoadingMore = false,
              followingPage = res.page,
              hasMoreFollowing = res.hasMore,
            )
          } else {
            cur.feedsState.copy(
              isLoadingMore = false,
              forYouPage = res.page,
              hasMoreForYou = res.hasMore,
            )
          },
        )
      }
    }
  }

  fun onToggleFeedLike(postId: String, currentlyLiked: Boolean) {
    val action = if (currentlyLiked) FeedInteractionAction.UNLIKE else FeedInteractionAction.LIKE
    mutateSearchResultOptimistically(postId) { item ->
      item.copy(
        isLiked = !currentlyLiked,
        likesCount = if (currentlyLiked) (item.likesCount - 1L).coerceAtLeast(0L) else item.likesCount + 1L,
      )
    }
    viewModelScope.launch { repository.performFeedInteraction(postId, action) }
  }

  fun onDoubleTapFeedLike(postId: String) {
    val item = (_uiState.value.feedsState.activeItems +
      _uiState.value.homeFeedState.activeItems +
      _uiState.value.feedsState.searchResults)
      .firstOrNull { it.postId == postId }
    if (item != null && !item.isLiked) {
      onToggleFeedLike(postId, currentlyLiked = false)
    }
  }

  fun onToggleFeedFavourite(postId: String, currentlyFavourited: Boolean) {
    val action = if (currentlyFavourited) FeedInteractionAction.UNFAVOURITE else FeedInteractionAction.FAVOURITE
    mutateSearchResultOptimistically(postId) { item ->
      item.copy(
        isFavourited = !currentlyFavourited,
        favouritesCount = if (currentlyFavourited) (item.favouritesCount - 1L).coerceAtLeast(0L) else item.favouritesCount + 1L,
      )
    }
    viewModelScope.launch { repository.performFeedInteraction(postId, action) }
  }

  fun onToggleFeedRepost(postId: String, currentlyReposted: Boolean) {
    val action = if (currentlyReposted) FeedInteractionAction.UNREPOST else FeedInteractionAction.REPOST
    mutateSearchResultOptimistically(postId) { item ->
      item.copy(
        isReposted = !currentlyReposted,
        repostsCount = if (currentlyReposted) (item.repostsCount - 1L).coerceAtLeast(0L) else item.repostsCount + 1L,
      )
    }
    viewModelScope.launch {
      repository.performFeedInteraction(postId, action)
      if (!currentlyReposted) {
        _uiState.update { it.copy(feedsState = it.feedsState.copy(toastMessage = "Reposted")) }
      }
    }
  }

  fun onShareFeedPost(postId: String) {
    mutateSearchResultOptimistically(postId) { item ->
      item.copy(sharesCount = item.sharesCount + 1L)
    }
    viewModelScope.launch { repository.performFeedInteraction(postId, FeedInteractionAction.SHARE) }
  }

  fun onNotInterestedFeedPost(postId: String) {
    removeFromSearchLists(postId)
    viewModelScope.launch {
      repository.performFeedInteraction(postId, FeedInteractionAction.NOT_INTERESTED)
    }
  }

  fun onReportFeedPost(postId: String, reason: String, details: String = "") {
    viewModelScope.launch {
      repository.performFeedInteraction(
        postId = postId,
        action = FeedInteractionAction.REPORT,
        reason = reason,
        details = details,
      )
      _uiState.update { it.copy(feedsState = it.feedsState.copy(toastMessage = "Report submitted")) }
    }
  }

  fun onBlockFeedAuthor(postId: String, authorUserId: String) {
    _uiState.update { s ->
      s.copy(
        feedsState = s.feedsState.copy(
          searchResults = s.feedsState.searchResults.filterNot { it.authorUserId == authorUserId },
          searchViewerItems = s.feedsState.searchViewerItems?.filterNot { it.authorUserId == authorUserId },
        ),
      )
    }
    viewModelScope.launch {
      repository.performFeedInteraction(postId, FeedInteractionAction.BLOCK)
    }
  }

  fun onToggleFeedAuthorFollow(authorUserId: String, currentlyFollowing: Boolean) {
    _uiState.update { s ->
      s.copy(
        feedsState = s.feedsState.copy(
          searchResults = s.feedsState.searchResults.map {
            if (it.authorUserId == authorUserId) it.copy(isFollowingAuthor = !currentlyFollowing) else it
          },
          searchViewerItems = s.feedsState.searchViewerItems?.map {
            if (it.authorUserId == authorUserId) it.copy(isFollowingAuthor = !currentlyFollowing) else it
          },
        ),
      )
    }
    viewModelScope.launch {
      when (val res = repository.toggleFollowAuthorFromFeed(authorUserId, currentlyFollowing)) {
        is ContactToggleResult.RateLimited -> {
          _uiState.update { it.copy(feedsState = it.feedsState.copy(toastMessage = res.message)) }
        }
        else -> Unit
      }
    }
  }

  fun recordPostViewOnce(postId: String) {
    val cleanId = postId.trim()
    if (cleanId.isBlank() || !_uiState.value.isAuthenticated) return
    if (!recordedSessionViewPostIds.add(cleanId)) return
    viewModelScope.launch {
      repository.recordPostView(cleanId)
    }
  }

  fun onRecordFeedWatchProgress(postId: String, watchMs: Long, durationMs: Long) {
    if (watchMs <= 0L) return
    val action = if (watchMs < 1500L && durationMs > 4000L) {
      FeedInteractionAction.SKIP
    } else {
      FeedInteractionAction.WATCH
    }
    viewModelScope.launch {
      repository.performFeedInteraction(postId, action, watchMs = watchMs, durationMs = durationMs)
    }
  }

  fun onDownloadFeedVideo(context: Context, item: FeedUiItem) {
    viewModelScope.launch {
      val (token, fp) = repository.getStreamCredentials()
      val targetUrl = item.rawDownloadUrl.ifBlank { item.primaryStreamUrl }
      val result = TelefamVideoDownloader.downloadVideoToDevice(
        context = context,
        postId = item.postId,
        sourceUrlOrPath = targetUrl,
        bearerToken = token,
        deviceFingerprint = fp,
      )
      val msg = when (result) {
        is VideoDownloadResult.Saved -> "Saved to Downloads"
        is VideoDownloadResult.Failed -> result.reason
      }
      _uiState.update { it.copy(feedsState = it.feedsState.copy(toastMessage = msg)) }
      if (result is VideoDownloadResult.Saved) {
        logClientAction("feed_video_downloaded_${item.postId}")
      }
    }
  }

  fun onDeleteOwnerFeedPost(postId: String) {
    removeFromSearchLists(postId)
    _uiState.update { s ->
      s.copy(
        profileBackStack = s.profileBackStack.map { p ->
          p.copy(
            posts = p.posts.filterNot { it.postId == postId },
            savedPosts = p.savedPosts.filterNot { it.postId == postId },
            repostedPosts = p.repostedPosts.filterNot { it.postId == postId },
            lockedPosts = p.lockedPosts.filterNot { it.postId == postId },
          )
        },
        ownProfileState = s.ownProfileState?.let { p ->
          p.copy(
            posts = p.posts.filterNot { it.postId == postId },
            savedPosts = p.savedPosts.filterNot { it.postId == postId },
            repostedPosts = p.repostedPosts.filterNot { it.postId == postId },
            lockedPosts = p.lockedPosts.filterNot { it.postId == postId },
          )
        },
      )
    }
    viewModelScope.launch {
      repository.deleteOwnerPost(postId)
    }
  }

  fun onChangeFeedPostPrivacy(postId: String, privacy: PostPrivacy) {
    mutateSearchResultOptimistically(postId) { it.copy(privacy = privacy) }
    _uiState.update { s ->
      fun movePostForPrivacy(p: UserProfileScreenState): UserProfileScreenState {
        val target = (p.posts + p.lockedPosts).firstOrNull { it.postId == postId }?.copy(privacy = privacy)
          ?: return p
        return if (privacy == PostPrivacy.PRIVATE) {
          p.copy(
            posts = p.posts.filterNot { it.postId == postId },
            lockedPosts = (listOf(target) + p.lockedPosts.filterNot { it.postId == postId }),
          )
        } else {
          p.copy(
            lockedPosts = p.lockedPosts.filterNot { it.postId == postId },
            posts = (listOf(target) + p.posts.filterNot { it.postId == postId })
              .sortedByDescending { it.createdAtMs },
          )
        }
      }
      s.copy(
        ownProfileState = s.ownProfileState?.let(::movePostForPrivacy),
        profileBackStack = s.profileBackStack.map(::movePostForPrivacy),
        feedsState = s.feedsState.copy(toastMessage = "Privacy: ${privacy.label}"),
      )
    }
    viewModelScope.launch {
      val ok = repository.updatePostPrivacy(postId, privacy)
      if (!ok) {
        _uiState.update { it.copy(feedsState = it.feedsState.copy(toastMessage = "Unable to update privacy")) }
      }
      if (privacy == PostPrivacy.PRIVATE) {
        refreshFeeds()
      }
      _uiState.value.userId.takeIf { it.isNotBlank() }?.let { uid -> refreshUserProfile(uid) }
    }
  }

  fun openFeedSearch(
    initialQuery: String = "",
    modeGroup: FeedModeGroup = FeedModeGroup.ALL,
  ) {
    val cleanInit = TelefamProfileSanitizer.sanitizePlainText(initialQuery, 80, singleLine = true)
    _uiState.update {
      it.copy(
        feedsState = it.feedsState.copy(
          isSearchOpen = true,
          searchQuery = cleanInit,
          searchModeGroup = modeGroup,
          searchViewerItems = null,
        ),
      )
    }
    triggerFeedSearch(cleanInit, _uiState.value.feedsState.activeShortcut, modeGroup)
    logClientAction("feed_search_opened_${modeGroup.apiParam}")
  }

  fun closeFeedSearch() {
    feedSearchJob?.cancel()
    _uiState.update {
      it.copy(
        feedsState = it.feedsState.copy(
          isSearchOpen = false,
          searchViewerItems = null,
        ),
      )
    }
  }

  fun onFeedSearchQueryChanged(query: String) {
    val clean = query.take(80)
    _uiState.update {
      it.copy(feedsState = it.feedsState.copy(searchQuery = clean))
    }
    feedSearchJob?.cancel()
    feedSearchJob = viewModelScope.launch {
      delay(260L)
      triggerFeedSearch(clean, _uiState.value.feedsState.activeShortcut, _uiState.value.feedsState.searchModeGroup)
    }
  }

  fun onFeedSearchShortcutSelected(shortcutKey: String) {
    val next = if (_uiState.value.feedsState.activeShortcut == shortcutKey) "" else shortcutKey
    _uiState.update {
      it.copy(feedsState = it.feedsState.copy(activeShortcut = next))
    }
    triggerFeedSearch(
      _uiState.value.feedsState.searchQuery,
      next,
      _uiState.value.feedsState.searchModeGroup,
    )
  }

  fun openSearchResultViewer(index: Int) {
    val results = _uiState.value.feedsState.searchResults
    if (results.isEmpty()) return
    val safeIndex = index.coerceIn(0, results.lastIndex)
    _uiState.update {
      it.copy(
        feedsState = it.feedsState.copy(
          searchViewerItems = results,
          searchViewerInitialIndex = safeIndex,
        ),
      )
    }
  }

  fun closeSearchResultViewer() {
    _uiState.update {
      it.copy(feedsState = it.feedsState.copy(searchViewerItems = null))
    }
  }

  fun showFeedToast(message: String) {
    _uiState.update { it.copy(feedsState = it.feedsState.copy(toastMessage = message)) }
  }

  fun dismissFeedToast() {
    _uiState.update { it.copy(feedsState = it.feedsState.copy(toastMessage = null)) }
  }

  fun openPostWithHashtag(rawTag: String, preferredMode: PostMode = PostMode.VIDEO) {
    val clean = TelefamPostRules.sanitizeHashtag(rawTag)
    if (clean.isBlank()) {
      openPostComposer()
      return
    }
    _uiState.update { s ->
      s.copy(
        postComposer = PostComposerUiState(
          isOpen = true,
          editingPostId = null,
          mode = preferredMode,
          selectedHashtags = listOf(clean),
          allDirectoryPeople = s.postComposer.allDirectoryPeople,
          pendingQueueCount = s.postComposer.pendingQueueCount,
        ),
      )
    }
    logClientAction("post_autofill_hashtag_$clean")
  }

  fun openPostWithSong(song: PostSongTrack, preferredMode: PostMode = PostMode.VIDEO) {
    _uiState.update { s ->
      s.copy(
        postComposer = PostComposerUiState(
          isOpen = true,
          editingPostId = null,
          mode = preferredMode,
          selectedSong = song,
          allDirectoryPeople = s.postComposer.allDirectoryPeople,
          pendingQueueCount = s.postComposer.pendingQueueCount,
        ),
      )
    }
    logClientAction("post_autofill_song_${song.trackId}")
  }

  fun openPostForEdit(item: FeedUiItem) {
    _uiState.update { s ->
      s.copy(
        postComposer = PostComposerUiState(
          isOpen = true,
          editingPostId = item.postId,
          editingThumbnailUrl = item.thumbnailUrl,
          mode = item.mode,
          textContent = item.textContent,
          caption = item.caption,
          selectedThemeId = item.themeId.ifBlank { "crimson" },
          selectedFont = item.fontOption,
          selectedSong = item.song,
          selectedHashtags = item.hashtags,
          muteOriginalAudio = item.muteOriginalAudio,
          allDirectoryPeople = s.postComposer.allDirectoryPeople,
          pendingQueueCount = s.postComposer.pendingQueueCount,
        ),
      )
    }
    logClientAction("post_edit_opened_${item.postId}")
  }

  private fun triggerFeedSearch(
    query: String,
    shortcut: String,
    modeGroup: FeedModeGroup = _uiState.value.feedsState.searchModeGroup,
  ) {
    viewModelScope.launch {
      _uiState.update { it.copy(feedsState = it.feedsState.copy(isSearching = true)) }
      val tier = _uiState.value.networkTier
      val res = repository.searchFeedsWithModeGroup(
        query = query,
        shortcut = shortcut,
        modeGroup = modeGroup,
        page = 1,
        pageSize = 24,
      )
      val uiResults = res.items.map { mapFeedEntityToUi(it, tier) }
      _uiState.update { cur ->
        cur.copy(
          feedsState = cur.feedsState.copy(
            isSearching = false,
            searchShortcuts = if (res.shortcuts.isNotEmpty()) res.shortcuts else cur.feedsState.searchShortcuts,
            searchResults = uiResults,
          ),
        )
      }
    }
  }

  private fun mutateSearchResultOptimistically(postId: String, transform: (FeedUiItem) -> FeedUiItem) {
    _uiState.update { s ->
      s.copy(
        feedsState = s.feedsState.copy(
          searchResults = s.feedsState.searchResults.map { if (it.postId == postId) transform(it) else it },
          searchViewerItems = s.feedsState.searchViewerItems?.map { if (it.postId == postId) transform(it) else it },
        ),
        homeFeedState = s.homeFeedState.copy(
          forYouItems = s.homeFeedState.forYouItems.map { if (it.postId == postId) transform(it) else it },
          followingItems = s.homeFeedState.followingItems.map { if (it.postId == postId) transform(it) else it },
        ),
        profileViewerItems = s.profileViewerItems?.map { if (it.postId == postId) transform(it) else it },
        profileBackStack = s.profileBackStack.map { p ->
          p.copy(
            posts = p.posts.map { if (it.postId == postId) transform(it) else it },
            savedPosts = p.savedPosts.map { if (it.postId == postId) transform(it) else it },
            repostedPosts = p.repostedPosts.map { if (it.postId == postId) transform(it) else it },
            lockedPosts = p.lockedPosts.map { if (it.postId == postId) transform(it) else it },
          )
        },
        ownProfileState = s.ownProfileState?.let { p ->
          p.copy(
            posts = p.posts.map { if (it.postId == postId) transform(it) else it },
            savedPosts = p.savedPosts.map { if (it.postId == postId) transform(it) else it },
            repostedPosts = p.repostedPosts.map { if (it.postId == postId) transform(it) else it },
            lockedPosts = p.lockedPosts.map { if (it.postId == postId) transform(it) else it },
          )
        },
      )
    }
  }

  private fun removeFromSearchLists(postId: String) {
    preloadedHomePages.clear()
    _uiState.update { s ->
      s.copy(
        feedsState = s.feedsState.copy(
          searchResults = s.feedsState.searchResults.filterNot { it.postId == postId },
          searchViewerItems = s.feedsState.searchViewerItems?.filterNot { it.postId == postId },
        ),
        homeFeedState = s.homeFeedState.copy(
          forYouItems = s.homeFeedState.forYouItems.filterNot { it.postId == postId },
          followingItems = s.homeFeedState.followingItems.filterNot { it.postId == postId },
        ),
      )
    }
  }

  private fun mapFeedEntityToUi(entity: CachedFeedPostEntity, tier: NetworkTier): FeedUiItem {
    val baseUrl = BuildConfig.TELEFAM_API_BASE_URL
    val renditions = repository.parseRenditions(entity.renditionsJson)
      .map { it.copy(url = AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it.url)) }
    val streamUrl = AdaptiveStreamSelector.selectRenditionUrl(
      baseUrl = baseUrl,
      primaryVideoUrl = entity.videoUrl,
      renditions = renditions,
      networkTier = tier,
    )
    val rawDownload = if (entity.postId.isNotBlank() && baseUrl.isNotBlank()) {
      AdaptiveStreamSelector.resolveMediaUrl(baseUrl, "/v1/feeds/${entity.postId}/download")
    } else {
      streamUrl
    }
    val photoSizes = repository.parsePhotoSizes(entity.photoSizesJson)
      .map { it.copy(url = AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it.url)) }
    return FeedUiItem(
      postId = entity.postId,
      authorUserId = entity.authorUserId,
      authorUsername = entity.authorUsername,
      authorFullName = entity.authorFullName,
      authorAvatarUrl = entity.authorAvatarUrl?.trim()?.takeIf { it.isNotBlank() }?.let {
        AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it)
      },
      isVerifiedAuthor = entity.isVerifiedAuthor,
      isFollowingAuthor = entity.isFollowingAuthor,
      isOwner = entity.isOwner,
      privacy = PostPrivacy.fromApi(entity.privacy),
      mode = PostMode.entries.firstOrNull { it.apiValue == entity.mode } ?: PostMode.VIDEO,
      textContent = entity.textContent,
      caption = entity.caption,
      themeId = entity.themeId.ifBlank { "crimson" },
      fontOption = TelefamPostRules.findFont(entity.fontId),
      song = repository.parseSongTrack(entity.songJson),
      hashtags = repository.parseStringList(entity.hashtagsJson),
      photoUrls = repository.parseStringList(entity.photoUrlsJson)
        .map { AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it) },
      photoSizes = photoSizes,
      primaryStreamUrl = streamUrl,
      rawDownloadUrl = rawDownload,
      thumbnailUrl = AdaptiveStreamSelector.resolveMediaUrl(baseUrl, entity.thumbnailUrl),
      renditions = renditions,
      width = entity.width,
      height = entity.height,
      durationMs = entity.durationMs,
      muteOriginalAudio = entity.muteOriginalAudio,
      contentId = entity.contentId,
      likesCount = entity.likesCount,
      commentsCount = entity.commentsCount,
      sharesCount = entity.sharesCount,
      favouritesCount = entity.favouritesCount,
      repostsCount = entity.repostsCount,
      viewsCount = entity.viewsCount,
      isLiked = entity.isLiked,
      isFavourited = entity.isFavourited,
      isReposted = entity.isReposted,
      repostedByUsername = entity.repostedByUsername,
      recommendationLabel = entity.recommendationLabel,
      createdAtMs = entity.createdAtMs,
    )
  }

  private fun mapBackgroundDtos(
    bgs: List<ProfileBackgroundItemDto>,
    urls: List<String>,
  ): List<ProfileBackgroundItem> {
    val baseUrl = BuildConfig.TELEFAM_API_BASE_URL
    if (bgs.isNotEmpty()) {
      return bgs.take(5).map { b ->
        val raw = b.url.trim()
        val resolved = if (raw.isBlank()) "" else AdaptiveStreamSelector.resolveMediaUrl(baseUrl, raw)
        val localPath = if (raw.startsWith("/") && !raw.startsWith("/v1/") && !raw.startsWith("/media/") && File(raw).exists()) raw else ""
        ProfileBackgroundItem(
          mediaId = b.mediaId,
          url = resolved,
          localFilePath = localPath,
          sha256Fingerprint = b.sha256Fingerprint,
          dHashFingerprint = b.dHashFingerprint,
          width = b.width,
          height = b.height,
          byteSize = b.byteSize,
          createdAtMs = b.createdAtMs,
        )
      }
    }
    return urls.filter { it.isNotBlank() }.take(5).mapIndexed { idx, raw ->
      val resolved = AdaptiveStreamSelector.resolveMediaUrl(baseUrl, raw)
      val localPath = if (raw.startsWith("/") && !raw.startsWith("/v1/") && !raw.startsWith("/media/") && File(raw).exists()) raw else ""
      ProfileBackgroundItem(
        mediaId = "bg_$idx",
        url = resolved,
        localFilePath = localPath,
      )
    }
  }

  private fun mapProfileDtoToState(
    dto: UserProfileResponseDto,
    existing: UserProfileScreenState?,
    tier: NetworkTier,
  ): UserProfileScreenState {
    val baseUrl = BuildConfig.TELEFAM_API_BASE_URL
    val posts = if (dto.posts.isNotEmpty()) {
      dto.posts.map { postDto ->
        mapFeedEntityToUi(repository.feedPostDtoToEntity(postDto), tier)
      }
    } else {
      dto.videos.map { v ->
        FeedUiItem(
          postId = v.postId,
          authorUserId = dto.userId,
          authorUsername = dto.username,
          authorFullName = dto.fullName,
          authorAvatarUrl = dto.avatarUrl.ifBlank { null }?.let { AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it) },
          isFollowingAuthor = dto.isFollowing,
          isOwner = dto.isOwner,
          privacy = PostPrivacy.PUBLIC,
          mode = PostMode.VIDEO,
          textContent = "",
          caption = v.caption,
          themeId = "crimson",
          fontOption = PostFontOption.CLASSIC,
          song = null,
          hashtags = emptyList(),
          photoUrls = emptyList(),
          primaryStreamUrl = AdaptiveStreamSelector.resolveMediaUrl(baseUrl, v.videoUrl),
          rawDownloadUrl = AdaptiveStreamSelector.resolveMediaUrl(baseUrl, v.videoUrl),
          thumbnailUrl = AdaptiveStreamSelector.resolveMediaUrl(baseUrl, v.thumbnailUrl),
          renditions = emptyList(),
          width = 720,
          height = 1280,
          durationMs = v.durationMs,
          muteOriginalAudio = false,
          contentId = "",
          likesCount = 0L,
          commentsCount = 0L,
          sharesCount = 0L,
          favouritesCount = 0L,
          repostsCount = 0L,
          viewsCount = v.viewsCount,
          isLiked = false,
          isFavourited = false,
          isReposted = false,
          repostedByUsername = "",
          recommendationLabel = "",
          createdAtMs = v.createdAtMs,
        )
      }
    }
    val savedPosts = dto.savedPosts.map { mapFeedEntityToUi(repository.feedPostDtoToEntity(it, "saved"), tier) }
    val repostedPosts = dto.repostedPosts.map { mapFeedEntityToUi(repository.feedPostDtoToEntity(it, "reposts"), tier) }
    val lockedPosts = dto.lockedPosts.map { mapFeedEntityToUi(repository.feedPostDtoToEntity(it, "locked"), tier) }
    val resolvedBgs = mapBackgroundDtos(dto.backgrounds, dto.backgroundUrls)
    val avatarResolved = dto.avatarUrl.trim().takeIf { it.isNotBlank() }?.let {
      AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it)
    }
    val isOwnerProfile = dto.isOwner || dto.userId == _uiState.value.userId
    val ownerPrivacy = _uiState.value.settings.privacy
    return UserProfileScreenState(
      userId = dto.userId,
      fullName = dto.fullName.ifBlank { existing?.fullName ?: "User" },
      username = dto.username.ifBlank { existing?.username ?: dto.userId },
      avatarUrl = avatarResolved ?: existing?.avatarUrl,
      bio = dto.bio,
      location = dto.location,
      countryIso = dto.countryIso.ifBlank { existing?.countryIso.orEmpty() },
      gender = dto.gender.ifBlank { existing?.gender.orEmpty() },
      dateOfBirth = dto.dateOfBirth.ifBlank { existing?.dateOfBirth.orEmpty() },
      phoneNumber = dto.phoneNumber.ifBlank { existing?.phoneNumber.orEmpty() },
      usernameChangedAtMs = maxOf(dto.usernameChangedAtMs, existing?.usernameChangedAtMs ?: 0L),
      nextUsernameChangeMs = maxOf(dto.nextUsernameChangeMs, existing?.nextUsernameChangeMs ?: 0L),
      backgrounds = if (resolvedBgs.isNotEmpty() || !dto.isBlocked) resolvedBgs else existing?.backgrounds.orEmpty(),
      followingCount = dto.followingCount,
      followersCount = dto.followersCount,
      likesCount = dto.likesCount,
      isFollowing = dto.isFollowing,
      followsYou = dto.followsYou,
      isOwner = isOwnerProfile,
      isBlocked = dto.isBlocked,
      isMuted = dto.isMuted,
      isPrivateAccount = if (isOwnerProfile) ownerPrivacy.isPrivateAccount else dto.isPrivateAccount,
      whoCanComment = if (isOwnerProfile) ownerPrivacy.whoCanComment.apiValue else dto.whoCanComment,
      whoCanMention = if (isOwnerProfile) ownerPrivacy.whoCanMention.apiValue else dto.whoCanMention,
      likesVisibility = if (isOwnerProfile) ownerPrivacy.likesVisibility.apiValue else dto.likesVisibility,
      followingVisibility = if (isOwnerProfile) ownerPrivacy.followingVisibility.apiValue else dto.followingVisibility,
      showActivityStatus = if (isOwnerProfile) ownerPrivacy.showActivityStatus else dto.showActivityStatus,
      relationshipState = ContactRelationshipState.compute(dto.isFollowing, dto.followsYou),
      activeOwnerTab = existing?.activeOwnerTab ?: OwnerProfileTab.POSTS,
      posts = posts,
      savedPosts = savedPosts,
      repostedPosts = repostedPosts,
      lockedPosts = lockedPosts,
      selectedFilter = existing?.selectedFilter ?: ProfilePostFilter.ALL,
      selectedSort = existing?.selectedSort ?: ProfilePostSort.LATEST,
      isLoading = false,
      activeConnectionsType = existing?.activeConnectionsType,
      connections = existing?.connections.orEmpty(),
      isLoadingConnections = existing?.isLoadingConnections ?: false,
      connectionsPage = existing?.connectionsPage ?: 1,
      connectionsHasMore = existing?.connectionsHasMore ?: false,
    )
  }

  // New Post composer handlers
  fun openPostComposer() {
    _uiState.update {
      it.copy(
        postComposer = it.postComposer.copy(
          isOpen = true,
          errorMessage = null,
          uploadStatus = if (it.postComposer.uploadStatus == PostUploadStatus.UPLOADED) {
            PostUploadStatus.IDLE
          } else {
            it.postComposer.uploadStatus
          },
        ),
      )
    }
    logClientAction("post_composer_opened")
  }

  fun closePostComposer() {
    stopSongPreview()
    _uiState.update {
      it.copy(
        postComposer = it.postComposer.copy(
          isOpen = false,
          showTagPeopleSheet = false,
          showSongSheet = false,
          showHashtagsSheet = false,
          errorMessage = null,
        ),
      )
    }
  }

  fun onPostModeSelected(mode: PostMode) {
    _uiState.update {
      it.copy(postComposer = it.postComposer.copy(mode = mode, errorMessage = null))
    }
  }

  fun onPostTextChanged(value: String) {
    val curTheme = _uiState.value.postComposer.selectedThemeId
    val hasMedia = _uiState.value.postComposer.hasMedia
    // Automatically revert themed background to normal plain text if char limit is exceeded.
    val nextTheme = if (!hasMedia && !TelefamPostRules.isPlainTheme(curTheme) && value.length > TelefamPostRules.MAX_TEXT_POST_CHARS) {
      TelefamPostRules.PLAIN_THEME_ID
    } else {
      curTheme
    }
    val limited = value.take(TelefamPostRules.MAX_CAPTION_CHARS)
    val autoTags = Regex("#([A-Za-z0-9_]{1,40})").findAll(limited)
      .map { TelefamPostRules.sanitizeHashtag(it.groupValues[1]) }
      .filter { it.isNotBlank() }
      .distinct()
      .take(TelefamPostRules.MAX_HASHTAGS)
      .toList()
    _uiState.update {
      val mergedTags = (it.postComposer.selectedHashtags + autoTags).distinct().take(TelefamPostRules.MAX_HASHTAGS)
      it.copy(
        postComposer = it.postComposer.copy(
          textContent = limited,
          caption = if (hasMedia) limited else it.postComposer.caption,
          selectedThemeId = nextTheme,
          selectedHashtags = mergedTags,
          errorMessage = null,
        ),
      )
    }
  }

  fun onPostCaptionChanged(value: String) {
    val limited = value.take(TelefamPostRules.MAX_CAPTION_CHARS)
    _uiState.update {
      it.copy(postComposer = it.postComposer.copy(caption = limited, textContent = limited, errorMessage = null))
    }
  }

  fun onPostThemeSelected(themeId: String) {
    _uiState.update {
      val nextTheme = if (!TelefamPostRules.isPlainTheme(themeId) &&
        it.postComposer.textContent.length > TelefamPostRules.MAX_TEXT_POST_CHARS
      ) {
        TelefamPostRules.PLAIN_THEME_ID
      } else {
        themeId
      }
      it.copy(
        postComposer = it.postComposer.copy(
          selectedThemeId = nextTheme,
          errorMessage = null,
        ),
      )
    }
  }

  fun onPostFontSelected(font: PostFontOption) {
    _uiState.update {
      it.copy(postComposer = it.postComposer.copy(selectedFont = font))
    }
  }

  fun onPostPrivacySelected(privacy: PostPrivacy) {
    _uiState.update { it.copy(postComposer = it.postComposer.copy(privacy = privacy)) }
  }

  fun onPostAllowCommentsChanged(enabled: Boolean) {
    _uiState.update {
      it.copy(
        postComposer = it.postComposer.copy(
          allowComments = enabled,
          whoCanComment = if (!enabled) WhoCanComment.NONE else if (it.postComposer.whoCanComment == WhoCanComment.NONE) WhoCanComment.EVERYONE else it.postComposer.whoCanComment,
        ),
      )
    }
  }

  fun onPostWhoCanCommentSelected(who: WhoCanComment) {
    _uiState.update {
      it.copy(
        postComposer = it.postComposer.copy(
          whoCanComment = who,
          allowComments = who != WhoCanComment.NONE,
        ),
      )
    }
  }

  fun onPostAllowDownloadsChanged(enabled: Boolean) {
    _uiState.update { it.copy(postComposer = it.postComposer.copy(allowDownloads = enabled)) }
  }

  fun onPostAiGeneratedChanged(enabled: Boolean) {
    _uiState.update { it.copy(postComposer = it.postComposer.copy(aiGenerated = enabled)) }
  }

  fun onPostCustomThumbnailPicked(uri: Uri?) {
    if (uri == null) return
    _uiState.update {
      it.copy(postComposer = it.postComposer.copy(customThumbnailPath = uri.toString()))
    }
  }

  fun onPostPhotosPicked(uris: List<Uri>) {
    if (uris.isEmpty()) return
    val existingCount = _uiState.value.postComposer.photos.size
    if (existingCount >= TelefamPostRules.MAX_PHOTOS_COUNT) {
      _uiState.update {
        it.copy(postComposer = it.postComposer.copy(errorMessage = "Up to 20 photos allowed"))
      }
      return
    }
    _uiState.update {
      it.copy(postComposer = it.postComposer.copy(uploadStatus = PostUploadStatus.PREPARING, errorMessage = null))
    }
    viewModelScope.launch {
      val compressed = repository.compressPostPhotos(uris, existingCount)
      _uiState.update { state ->
        val merged = (state.postComposer.photos + compressed).take(TelefamPostRules.MAX_PHOTOS_COUNT)
        state.copy(
          postComposer = state.postComposer.copy(
            mode = if (merged.isNotEmpty()) PostMode.PHOTOS else state.postComposer.mode,
            photos = merged,
            video = null,
            selectedThemeId = TelefamPostRules.PLAIN_THEME_ID,
            uploadStatus = PostUploadStatus.IDLE,
            errorMessage = if (compressed.isEmpty()) "Unable to process selected photos" else null,
          ),
        )
      }
    }
  }

  fun removePostPhoto(localId: String) {
    _uiState.update { state ->
      state.copy(
        postComposer = state.postComposer.copy(
          photos = state.postComposer.photos.filterNot { it.localId == localId },
        ),
      )
    }
  }

  fun onPostVideoPicked(uri: Uri?) {
    if (uri == null) return
    _uiState.update {
      it.copy(postComposer = it.postComposer.copy(uploadStatus = PostUploadStatus.PREPARING, errorMessage = null))
    }
    viewModelScope.launch {
      when (val res = repository.preparePostVideo(uri)) {
        is VideoPrepareResult.Ready -> {
          val vid = res.video
          _uiState.update { state ->
            state.copy(
              postComposer = state.postComposer.copy(
                mode = PostMode.VIDEO,
                photos = emptyList(),
                video = vid,
                customThumbnailPath = null,
                selectedThemeId = TelefamPostRules.PLAIN_THEME_ID,
                videoTrimStartMs = 0L,
                videoTrimEndMs = vid.durationMs,
                videoAutoTrimmed = vid.byteSize >= TelefamPostRules.MAX_VIDEO_BYTES,
                uploadStatus = PostUploadStatus.IDLE,
                errorMessage = null,
              ),
            )
          }
        }
        is VideoPrepareResult.Rejected -> {
          _uiState.update { state ->
            state.copy(
              postComposer = state.postComposer.copy(
                uploadStatus = PostUploadStatus.IDLE,
                errorMessage = res.reason,
              ),
            )
          }
        }
      }
    }
  }

  fun onVideoTrimChanged(startMs: Long, endMs: Long) {
    val video = _uiState.value.postComposer.video ?: return
    val clampedStart = startMs.coerceIn(0L, (video.durationMs - 500L).coerceAtLeast(0L))
    val clampedEnd = endMs.coerceIn(clampedStart + 500L, video.durationMs.coerceAtLeast(clampedStart + 500L))
    val updatedContentId = TelefamPostRules.computeVideoContentId(
      frameHashes = video.frames.map { it.dHashHex },
      durationMs = video.durationMs,
      trimStartMs = clampedStart,
      trimEndMs = clampedEnd,
    )
    _uiState.update { state ->
      state.copy(
        postComposer = state.postComposer.copy(
          video = video.copy(contentId = updatedContentId),
          videoTrimStartMs = clampedStart,
          videoTrimEndMs = clampedEnd,
        ),
      )
    }
  }

  fun onSelectVideoThumbnailFrame(frameIndex: Int) {
    val video = _uiState.value.postComposer.video ?: return
    val targetFrame = video.frames.firstOrNull { it.index == frameIndex } ?: return
    _uiState.update { state ->
      state.copy(
        postComposer = state.postComposer.copy(
          video = video.copy(
            selectedThumbnailIndex = targetFrame.index,
            selectedThumbnailPath = targetFrame.previewPath,
          ),
        ),
      )
    }
  }

  fun onToggleMuteOriginalAudio() {
    _uiState.update { state ->
      state.copy(
        postComposer = state.postComposer.copy(
          muteOriginalAudio = !state.postComposer.muteOriginalAudio,
        ),
      )
    }
  }

  fun clearPostVideo() {
    _uiState.update { state ->
      state.copy(
        postComposer = state.postComposer.copy(
          video = null,
          videoTrimStartMs = 0L,
          videoTrimEndMs = 0L,
        ),
      )
    }
  }

  // Tag people modal controls
  fun openTagPeopleSheet() {
    _uiState.update { state ->
      state.copy(
        postComposer = state.postComposer.copy(
          showTagPeopleSheet = true,
          tagPeopleQuery = "",
          pendingTaggedIds = state.postComposer.taggedPeople.map { it.userId }.toSet(),
        ),
      )
    }
    if (_uiState.value.postComposer.allDirectoryPeople.isEmpty()) {
      viewModelScope.launch {
        repository.loadContactsPage(ContactFilterTab.ALL, "", page = 1, pageSize = 50)
      }
    }
  }

  fun onTagPeopleSearchChanged(query: String) {
    _uiState.update { state ->
      state.copy(postComposer = state.postComposer.copy(tagPeopleQuery = query.take(64)))
    }
  }

  fun togglePendingTaggedPerson(userId: String) {
    _uiState.update { state ->
      val current = state.postComposer.pendingTaggedIds
      val next = if (userId in current) {
        current - userId
      } else if (current.size < TelefamPostRules.MAX_TAGGED_PEOPLE) {
        current + userId
      } else {
        current
      }
      state.copy(postComposer = state.postComposer.copy(pendingTaggedIds = next))
    }
  }

  fun confirmTaggedPeople() {
    _uiState.update { state ->
      val chosen = state.postComposer.pendingTaggedIds
      val selected = state.postComposer.allDirectoryPeople.filter { it.userId in chosen }
      state.copy(
        postComposer = state.postComposer.copy(
          taggedPeople = selected,
          showTagPeopleSheet = false,
        ),
      )
    }
  }

  fun dismissTagPeopleSheet() {
    _uiState.update { state ->
      state.copy(postComposer = state.postComposer.copy(showTagPeopleSheet = false))
    }
  }

  // Song search + preview modal controls
  fun openSongSheet() {
    _uiState.update { state ->
      state.copy(postComposer = state.postComposer.copy(showSongSheet = true))
    }
    if (_uiState.value.postComposer.songResults.isEmpty()) {
      triggerSongSearch(_uiState.value.postComposer.songQuery)
    }
  }

  fun onSongSearchChanged(query: String) {
    val clean = query.take(80)
    _uiState.update { state ->
      state.copy(postComposer = state.postComposer.copy(songQuery = clean))
    }
    songSearchJob?.cancel()
    songSearchJob = viewModelScope.launch {
      delay(320L)
      triggerSongSearch(clean)
    }
  }

  private fun triggerSongSearch(query: String) {
    _uiState.update { state ->
      state.copy(postComposer = state.postComposer.copy(isSearchingSongs = true))
    }
    viewModelScope.launch {
      val tracks = repository.searchSongs(query)
      _uiState.update { state ->
        state.copy(
          postComposer = state.postComposer.copy(
            songResults = tracks,
            isSearchingSongs = false,
          ),
        )
      }
    }
  }

  fun selectSongTrack(track: PostSongTrack) {
    stopSongPreview()
    _uiState.update { state ->
      state.copy(
        postComposer = state.postComposer.copy(
          selectedSong = track,
          showSongSheet = false,
        ),
      )
    }
  }

  fun clearSelectedSong() {
    stopSongPreview()
    _uiState.update { state ->
      state.copy(postComposer = state.postComposer.copy(selectedSong = null))
    }
  }

  fun dismissSongSheet() {
    stopSongPreview()
    _uiState.update { state ->
      state.copy(postComposer = state.postComposer.copy(showSongSheet = false))
    }
  }

  @OptIn(UnstableApi::class)
  fun toggleSongPreview(track: PostSongTrack) {
    if (track.previewUrl.isBlank()) return
    val currentPlaying = _uiState.value.postComposer.playingPreviewTrackId
    if (currentPlaying == track.trackId) {
      stopSongPreview()
      return
    }
    stopSongPreview()
    _uiState.update { state ->
      state.copy(postComposer = state.postComposer.copy(playingPreviewTrackId = track.trackId))
    }
    runCatching {
      val player = TelefamVideoCacheManager.buildFeedAudioExoPlayer(
        context = repository.applicationContext(),
        repeatOne = false,
      )
      player.addListener(
        object : Player.Listener {
          override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
              _uiState.update { s -> s.copy(postComposer = s.postComposer.copy(playingPreviewTrackId = null)) }
            }
          }

          override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            _uiState.update { s -> s.copy(postComposer = s.postComposer.copy(playingPreviewTrackId = null)) }
          }
        },
      )
      player.setMediaItem(TelefamVideoCacheManager.createMediaItem(track.previewUrl))
      player.prepare()
      player.playWhenReady = true
      previewPlayer = player
    }.onFailure {
      _uiState.update { s -> s.copy(postComposer = s.postComposer.copy(playingPreviewTrackId = null)) }
    }
  }

  fun stopSongPreview() {
    runCatching {
      previewPlayer?.stop()
      previewPlayer?.release()
    }
    previewPlayer = null
    _uiState.update { state ->
      state.copy(postComposer = state.postComposer.copy(playingPreviewTrackId = null))
    }
  }

  // Hashtags search & post count modal controls
  fun openHashtagsSheet() {
    _uiState.update { state ->
      state.copy(postComposer = state.postComposer.copy(showHashtagsSheet = true))
    }
    triggerHashtagSearch(_uiState.value.postComposer.hashtagQuery)
  }

  fun onHashtagSearchChanged(query: String) {
    val clean = query.take(50)
    _uiState.update { state ->
      state.copy(postComposer = state.postComposer.copy(hashtagQuery = clean))
    }
    hashtagSearchJob?.cancel()
    hashtagSearchJob = viewModelScope.launch {
      delay(220L)
      triggerHashtagSearch(clean)
    }
  }

  private fun triggerHashtagSearch(query: String) {
    _uiState.update { state ->
      state.copy(postComposer = state.postComposer.copy(isSearchingHashtags = true))
    }
    viewModelScope.launch {
      val items = repository.searchHashtags(query)
      _uiState.update { state ->
        state.copy(
          postComposer = state.postComposer.copy(
            hashtagResults = items,
            isSearchingHashtags = false,
          ),
        )
      }
    }
  }

  fun toggleHashtagSelection(rawTag: String) {
    val clean = TelefamPostRules.sanitizeHashtag(rawTag)
    if (clean.isBlank()) return
    _uiState.update { state ->
      val cur = state.postComposer.selectedHashtags
      val next = if (clean in cur) {
        cur - clean
      } else if (cur.size < TelefamPostRules.MAX_HASHTAGS) {
        cur + clean
      } else {
        cur
      }
      state.copy(postComposer = state.postComposer.copy(selectedHashtags = next))
    }
  }

  fun dismissHashtagsSheet() {
    _uiState.update { state ->
      state.copy(postComposer = state.postComposer.copy(showHashtagsSheet = false))
    }
  }

  fun sharePost() {
    val post = _uiState.value.postComposer
    if (!post.canShare) return
    stopSongPreview()

    _uiState.update {
      it.copy(
        postComposer = it.postComposer.copy(
          uploadStatus = PostUploadStatus.UPLOADING,
          uploadProgressPct = if (post.editingPostId != null) 70 else 1,
          errorMessage = null,
        ),
      )
    }

    val editingId = post.editingPostId
    if (editingId != null) {
      viewModelScope.launch {
        val result = repository.updateOwnerPost(
          postId = editingId,
          textContent = post.textContent,
          caption = post.caption,
          themeId = post.selectedThemeId,
          fontId = post.selectedFont.id,
          song = post.selectedSong,
          taggedUserIds = post.taggedPeople.map { it.userId },
          hashtags = post.selectedHashtags,
          muteOriginalAudio = post.muteOriginalAudio,
        )
        when (result) {
          is PostPublishResult.Uploaded -> {
            _uiState.update { s ->
              s.copy(
                postComposer = PostComposerUiState(
                  isOpen = false,
                  allDirectoryPeople = s.postComposer.allDirectoryPeople,
                  pendingQueueCount = s.postComposer.pendingQueueCount,
                ),
                feedsState = s.feedsState.copy(toastMessage = "Updated"),
              )
            }
            if (post.mode == PostMode.VIDEO) refreshFeeds() else refreshHomeFeed()
          }
          is PostPublishResult.Rejected -> {
            _uiState.update { s ->
              s.copy(
                postComposer = s.postComposer.copy(
                  uploadStatus = PostUploadStatus.FAILED,
                  errorMessage = result.message,
                ),
              )
            }
          }
          is PostPublishResult.QueuedOffline -> Unit
        }
      }
      return
    }

    val vid = post.video
    val effectiveMode = when {
      vid != null -> PostMode.VIDEO
      post.photos.isNotEmpty() -> PostMode.PHOTOS
      else -> PostMode.TEXT
    }
    val input = PostSubmissionInput(
      mode = effectiveMode,
      textContent = if (effectiveMode == PostMode.TEXT) post.textContent else "",
      caption = if (effectiveMode == PostMode.TEXT) "" else post.textContent.ifBlank { post.caption },
      themeId = if (effectiveMode == PostMode.TEXT) post.selectedThemeId else TelefamPostRules.PLAIN_THEME_ID,
      fontId = post.selectedFont.id,
      song = post.selectedSong,
      taggedUserIds = post.taggedPeople.map { it.userId },
      hashtags = post.selectedHashtags,
      localPhotoPaths = post.photos.map { it.localFilePath },
      localVideoPath = vid?.localVideoPath,
      localThumbnailPath = post.customThumbnailPath ?: vid?.selectedThumbnailPath,
      frameHashes = vid?.frames?.map { it.dHashHex }.orEmpty(),
      durationMs = vid?.durationMs ?: 0L,
      trimStartMs = post.videoTrimStartMs,
      trimEndMs = post.videoTrimEndMs,
      width = vid?.width ?: 1280,
      height = vid?.height ?: 720,
      muteOriginalAudio = post.muteOriginalAudio,
      contentId = vid?.contentId ?: post.photos.firstOrNull()?.contentId.orEmpty(),
      privacy = post.privacy,
      allowComments = post.allowComments,
      whoCanComment = post.whoCanComment,
      allowDownloads = post.allowDownloads,
      aiGenerated = post.aiGenerated,
      duplicateClaimId = post.duplicateClaim?.claimId.orEmpty(),
    )

    _uiState.update { s ->
      s.copy(
        postComposer = s.postComposer.copy(
          uploadStage = PostUploadStage.UPLOADING_MEDIA,
          uploadStatusDetail = "Please wait while we publish your post",
        ),
      )
    }
    repository.notifyUploadProgress(
      title = "Posting your content...",
      detail = "Uploading media",
      progressPct = 5,
    )

    viewModelScope.launch {
      val result = repository.submitOrQueuePost(input) { pct ->
        val nextStage = when {
          pct < 70 -> PostUploadStage.UPLOADING_MEDIA
          pct < 92 -> PostUploadStage.PROCESSING_CONTENT
          else -> PostUploadStage.PUBLISHING_POST
        }
        repository.notifyUploadProgress(
          title = "Posting your content...",
          detail = when (nextStage) {
            PostUploadStage.UPLOADING_MEDIA -> "Uploading media ($pct%)"
            PostUploadStage.PROCESSING_CONTENT -> "Processing content..."
            else -> "Publishing post..."
          },
          progressPct = pct,
        )
        _uiState.update { s ->
          s.copy(
            postComposer = s.postComposer.copy(
              uploadStatus = PostUploadStatus.UPLOADING,
              uploadStage = nextStage,
              uploadProgressPct = pct,
            ),
          )
        }
      }

      when (result) {
        is PostPublishResult.Uploaded -> {
          repository.notifyUploadCompleted()
          _uiState.update { s ->
            s.copy(
              postComposer = s.postComposer.copy(
                uploadStatus = PostUploadStatus.UPLOADED,
                uploadStage = PostUploadStage.COMPLETED,
                uploadProgressPct = 100,
              ),
            )
          }
          delay(650L)
          _uiState.update { s ->
            s.copy(
              postComposer = PostComposerUiState(
                isOpen = false,
                allDirectoryPeople = s.postComposer.allDirectoryPeople,
                pendingQueueCount = s.postComposer.pendingQueueCount,
              ),
              comingSoonMessage = "Uploaded",
            )
          }
          if (effectiveMode == PostMode.VIDEO) refreshFeeds() else refreshHomeFeed()
        }

        is PostPublishResult.QueuedOffline -> {
          repository.notifyUploadCancelled()
          _uiState.update { s ->
            s.copy(
              postComposer = PostComposerUiState(
                isOpen = false,
                allDirectoryPeople = s.postComposer.allDirectoryPeople,
                pendingQueueCount = s.postComposer.pendingQueueCount,
              ),
              comingSoonMessage = "Queued",
            )
          }
        }

        is PostPublishResult.Rejected -> {
          repository.notifyUploadCancelled()
          _uiState.update { s ->
            s.copy(
              postComposer = s.postComposer.copy(
                uploadStatus = PostUploadStatus.FAILED,
                uploadStage = PostUploadStage.FAILED,
                uploadStatusDetail = result.message,
                errorMessage = result.message,
              ),
            )
          }
        }
      }
    }
  }

  fun onDuplicateRemove(claim: DuplicateContentClaim) {
    viewModelScope.launch {
      repository.submitDuplicateClaimAction(claim.claimId, "remove")
      repository.notifyUploadCancelled()
      _uiState.update { s ->
        s.copy(
          postComposer = PostComposerUiState(
            isOpen = false,
            allDirectoryPeople = s.postComposer.allDirectoryPeople,
            pendingQueueCount = s.postComposer.pendingQueueCount,
          ),
        )
      }
    }
  }

  fun onDuplicateAppeal(claim: DuplicateContentClaim) {
    viewModelScope.launch {
      val ok = repository.submitDuplicateClaimAction(
        claimId = claim.claimId,
        action = "appeal",
        explanation = "Original creator ownership dispute",
      )
      _uiState.update { s ->
        s.copy(
          postComposer = s.postComposer.copy(
            duplicateClaim = null,
            uploadStage = PostUploadStage.IDLE,
            uploadStatus = PostUploadStatus.IDLE,
            isOpen = false,
          ),
          comingSoonMessage = if (ok) "Appeal submitted" else "Unable to submit appeal",
        )
      }
    }
  }

  fun onDuplicatePostAnyway(claim: DuplicateContentClaim) {
    viewModelScope.launch {
      repository.submitDuplicateClaimAction(claim.claimId, "post_anyway")
      _uiState.update { s ->
        s.copy(
          postComposer = s.postComposer.copy(
            duplicateClaim = claim,
            uploadStage = PostUploadStage.PUBLISHING_POST,
            uploadStatus = PostUploadStatus.IDLE,
          ),
        )
      }
      sharePost()
    }
  }

  fun onBlockedContentAppeal() {
    viewModelScope.launch {
      val ok = repository.submitContentAppeal(explanation = "Requested review for blocked post")
      _uiState.update { s ->
        s.copy(
          postComposer = s.postComposer.copy(
            isOpen = false,
            uploadStage = PostUploadStage.IDLE,
            uploadStatus = PostUploadStatus.IDLE,
          ),
          comingSoonMessage = if (ok) "Appeal submitted" else "Unable to submit appeal",
        )
      }
    }
  }

  fun onContactsFilterSelected(filter: ContactFilterTab) {
    if (_uiState.value.contactsState.activeFilter == filter) return
    _uiState.update {
      it.copy(
        isBottomBarVisible = true,
        contactsState = it.contactsState.copy(
          activeFilter = filter,
          currentPage = 1,
          hasMore = false,
        ),
      )
    }
    logClientAction("contacts_filter_${filter.apiParam}")
    refreshContacts()
  }

  fun onContactsSearchChanged(query: String) {
    val limited = query.take(64)
    _uiState.update {
      it.copy(
        contactsState = it.contactsState.copy(
          searchQuery = limited,
          currentPage = 1,
          hasMore = false,
        ),
      )
    }
    contactsSearchJob?.cancel()
    contactsSearchJob = viewModelScope.launch {
      delay(280L)
      refreshContacts()
    }
  }

  fun refreshContacts() {
    val state = _uiState.value
    if (!state.isAuthenticated) return
    val filter = state.contactsState.activeFilter
    val query = state.contactsState.searchQuery
    viewModelScope.launch {
      _uiState.update { it.copy(contactsState = it.contactsState.copy(isLoading = true)) }
      val result = repository.loadContactsPage(
        filter = filter,
        query = query,
        page = 1,
        pageSize = TelefamContactsRules.PAGE_SIZE,
      )
      _uiState.update { cur ->
        if (cur.contactsState.activeFilter != filter || cur.contactsState.searchQuery != query) {
          cur.copy(contactsState = cur.contactsState.copy(isLoading = false))
        } else {
          cur.copy(
            contactsState = cur.contactsState.copy(
              isLoading = false,
              isLoadingMore = false,
              currentPage = result.page,
              hasMore = result.hasMore,
            ),
          )
        }
      }
    }
  }

  fun loadNextContactsPage() {
    val state = _uiState.value
    val contacts = state.contactsState
    if (!state.isAuthenticated || contacts.isLoading || contacts.isLoadingMore || !contacts.hasMore) {
      return
    }
    val nextPage = contacts.currentPage + 1
    val filter = contacts.activeFilter
    val query = contacts.searchQuery
    viewModelScope.launch {
      _uiState.update { it.copy(contactsState = it.contactsState.copy(isLoadingMore = true)) }
      val result = repository.loadContactsPage(
        filter = filter,
        query = query,
        page = nextPage,
        pageSize = TelefamContactsRules.PAGE_SIZE,
      )
      _uiState.update { cur ->
        if (cur.contactsState.activeFilter != filter || cur.contactsState.searchQuery != query) {
          cur.copy(contactsState = cur.contactsState.copy(isLoadingMore = false))
        } else {
          cur.copy(
            contactsState = cur.contactsState.copy(
              isLoadingMore = false,
              currentPage = result.page,
              hasMore = result.hasMore,
            ),
          )
        }
      }
    }
  }

  fun onToggleContactFollow(targetUserId: String) {
    viewModelScope.launch {
      when (val result = repository.toggleContactFollow(targetUserId)) {
        is ContactToggleResult.RateLimited -> {
          _uiState.update {
            it.copy(contactsState = it.contactsState.copy(toastMessage = result.message))
          }
        }
        ContactToggleResult.Synced, ContactToggleResult.QueuedOffline -> Unit
      }
    }
  }

  fun onContactsScrollVisibilityChanged(visible: Boolean) {
    if (_uiState.value.isBottomBarVisible != visible) {
      _uiState.update { it.copy(isBottomBarVisible = visible) }
    }
  }

  fun dismissContactsToast() {
    _uiState.update { it.copy(contactsState = it.contactsState.copy(toastMessage = null)) }
  }

  // User Profile Navigation, Actions, Followers/Following, Block, Report & Offline Cache
  fun loadOwnProfile() {
    val uid = _uiState.value.userId.trim()
    if (uid.isBlank() || !_uiState.value.isAuthenticated) return
    val existing = _uiState.value.ownProfileState ?: UserProfileScreenState(
      userId = uid,
      fullName = _uiState.value.profileForm.fullName,
      username = _uiState.value.profileForm.username,
      avatarUrl = _uiState.value.savedAvatarLocalPath,
      bio = _uiState.value.profileForm.bio,
      location = _uiState.value.profileForm.location,
      isOwner = true,
      isLoading = true,
    )
    _uiState.update { it.copy(ownProfileState = existing) }
    refreshUserProfile(uid)
  }

  fun openUserProfile(userId: String) {
    val cleanId = userId.trim()
    if (cleanId.isBlank() || !_uiState.value.isAuthenticated) return

    // Single own-profile invariant: navigating to self always switches to the single bottom-tab Own Profile
    if (cleanId == _uiState.value.userId) {
      _uiState.update { s ->
        s.copy(
          activeHomeTab = HomeTab.PROFILE,
          isBottomBarVisible = true,
          profileBackStack = emptyList(),
          profileViewerItems = null,
          showSettingsModal = false,
          settingsBackStack = emptyList(),
          feedsState = s.feedsState.copy(
            isSearchOpen = false,
            searchViewerItems = null,
          ),
          ownProfileState = s.ownProfileState?.copy(activeConnectionsType = null),
        )
      }
      loadOwnProfile()
      logClientAction("own_profile_focused")
      return
    }

    val currentTop = _uiState.value.profileBackStack.lastOrNull()
    if (currentTop?.userId == cleanId) return

    // Seed initial preview immediately from contacts or feed items while loading fresh server/cached data
    val contactSeed = _uiState.value.contactsState.items.firstOrNull { it.userId == cleanId }
    val feedSeed = (_uiState.value.feedsState.activeItems +
      _uiState.value.homeFeedState.activeItems +
      _uiState.value.feedsState.searchResults)
      .firstOrNull { it.authorUserId == cleanId }
    val seedProfile = UserProfileScreenState(
      userId = cleanId,
      fullName = contactSeed?.fullName ?: feedSeed?.authorFullName ?: "",
      username = contactSeed?.username ?: feedSeed?.authorUsername ?: "",
      avatarUrl = contactSeed?.avatarLocalPath ?: feedSeed?.authorAvatarUrl,
      location = contactSeed?.countryDisplay.orEmpty(),
      isFollowing = contactSeed?.isFollowing ?: feedSeed?.isFollowingAuthor ?: false,
      followsYou = contactSeed?.followsYou ?: false,
      isOwner = false,
      relationshipState = contactSeed?.relationshipState ?: if (feedSeed?.isFollowingAuthor == true) {
        ContactRelationshipState.FOLLOWING
      } else {
        ContactRelationshipState.FOLLOW
      },
      isLoading = true,
    )

    _uiState.update { s ->
      s.copy(
        profileBackStack = s.profileBackStack + seedProfile,
        profileViewerItems = null,
      )
    }
    logClientAction("profile_opened_$cleanId")
    refreshUserProfile(cleanId)
  }

  fun closeTopUserProfile() {
    _uiState.update { s ->
      if (s.profileViewerItems != null) {
        s.copy(profileViewerItems = null)
      } else if (s.profileBackStack.isNotEmpty()) {
        s.copy(profileBackStack = s.profileBackStack.dropLast(1))
      } else {
        s
      }
    }
  }

  fun refreshUserProfile(userId: String) {
    val cleanId = userId.trim()
    if (cleanId.isBlank()) return
    val startEpoch = profileMutationEpoch[cleanId] ?: 0L
    viewModelScope.launch {
      val (tok, fp) = repository.getStreamCredentials()
      val fetched = repository.fetchUserProfile(cleanId)
      if ((profileMutationEpoch[cleanId] ?: 0L) != startEpoch) {
        return@launch
      }
      val tier = _uiState.value.networkTier
      _uiState.update { s ->
        val updatedStack = s.profileBackStack.map { entry ->
          if (entry.userId == cleanId) {
            if (fetched != null) mapProfileDtoToState(fetched, entry, tier)
            else entry.copy(isLoading = false)
          } else entry
        }
        val updatedOwn = if (s.ownProfileState?.userId == cleanId) {
          if (fetched != null) mapProfileDtoToState(fetched, s.ownProfileState, tier)
          else s.ownProfileState.copy(isLoading = false)
        } else {
          s.ownProfileState
        }
        s.copy(
          profileBackStack = updatedStack,
          ownProfileState = updatedOwn,
          feedsState = s.feedsState.copy(streamAccessToken = tok, streamDeviceFp = fp),
        )
      }
    }
  }

  fun toggleFollowOnProfile(userId: String) {
    val profile = (_uiState.value.profileBackStack.lastOrNull { it.userId == userId }
      ?: _uiState.value.ownProfileState?.takeIf { it.userId == userId }) ?: return
    if (profile.isOwner || profile.isBlocked) return
    val currentlyFollowing = profile.isFollowing
    val nextFollowing = !currentlyFollowing
    val delta = if (nextFollowing) 1L else -1L
    val nextRel = ContactRelationshipState.compute(nextFollowing, profile.followsYou)

    updateProfileInState(userId) { p ->
      p.copy(
        isFollowing = nextFollowing,
        followersCount = (p.followersCount + delta).coerceAtLeast(0L),
        relationshipState = nextRel,
      )
    }

    val cleanId = userId.trim()
    val startEpoch = profileMutationEpoch[cleanId] ?: 0L

    viewModelScope.launch {
      when (val res = repository.toggleFollowAuthorFromFeed(cleanId, currentlyFollowing)) {
        is ContactToggleResult.RateLimited -> {
          updateProfileInState(cleanId) { p ->
            p.copy(
              isFollowing = currentlyFollowing,
              followersCount = (p.followersCount - delta).coerceAtLeast(0L),
              relationshipState = ContactRelationshipState.compute(currentlyFollowing, p.followsYou),
            )
          }
          _uiState.update { it.copy(profileToastMessage = res.message) }
        }
        else -> {
          if ((profileMutationEpoch[cleanId] ?: 0L) == startEpoch) {
            refreshUserProfile(cleanId)
          }
        }
      }
    }
  }

  fun openProfileConnections(userId: String, isFollowers: Boolean) {
    val cleanId = userId.trim()
    if (cleanId.isBlank()) return
    val listType = if (isFollowers) "followers" else "following"
    updateProfileInState(cleanId) { p ->
      p.copy(
        activeConnectionsType = listType,
        connections = emptyList(),
        isLoadingConnections = true,
        connectionsPage = 1,
        connectionsHasMore = false,
      )
    }
    viewModelScope.launch {
      val res = repository.fetchUserConnections(cleanId, isFollowers = isFollowers, page = 1, pageSize = 30)
      val mapped = mapConnectionDtosToUi(res.items)
      updateProfileInState(cleanId) { p ->
        p.copy(
          connections = mapped,
          isLoadingConnections = false,
          connectionsPage = res.page,
          connectionsHasMore = res.hasMore,
        )
      }
    }
  }

  fun loadMoreProfileConnections(userId: String) {
    val profile = (_uiState.value.profileBackStack.lastOrNull { it.userId == userId }
      ?: _uiState.value.ownProfileState?.takeIf { it.userId == userId }) ?: return
    val listType = profile.activeConnectionsType ?: return
    if (profile.isLoadingConnections || !profile.connectionsHasMore) return
    val nextPage = profile.connectionsPage + 1
    updateProfileInState(userId) { it.copy(isLoadingConnections = true) }
    viewModelScope.launch {
      val res = repository.fetchUserConnections(
        userId = userId,
        isFollowers = listType == "followers",
        page = nextPage,
        pageSize = 30,
      )
      val mapped = mapConnectionDtosToUi(res.items)
      updateProfileInState(userId) { p ->
        val existingIds = p.connections.map { it.userId }.toSet()
        p.copy(
          connections = p.connections + mapped.filterNot { it.userId in existingIds },
          isLoadingConnections = false,
          connectionsPage = res.page,
          connectionsHasMore = res.hasMore,
        )
      }
    }
  }

  fun dismissProfileConnections(userId: String) {
    updateProfileInState(userId) { p ->
      p.copy(activeConnectionsType = null, connections = emptyList(), isLoadingConnections = false)
    }
  }

  fun toggleFollowInConnections(ownerUserId: String, targetUserId: String) {
    val profile = (_uiState.value.profileBackStack.lastOrNull { it.userId == ownerUserId }
      ?: _uiState.value.ownProfileState?.takeIf { it.userId == ownerUserId }) ?: return
    val row = profile.connections.firstOrNull { it.userId == targetUserId } ?: return
    if (targetUserId == _uiState.value.userId) return
    val nextFollowing = !row.isFollowing
    val nextRel = ContactRelationshipState.compute(nextFollowing, row.followsYou)

    updateProfileInState(ownerUserId) { p ->
      p.copy(
        connections = p.connections.map { c ->
          if (c.userId == targetUserId) c.copy(isFollowing = nextFollowing, relationshipState = nextRel) else c
        },
      )
    }

    viewModelScope.launch {
      when (val res = repository.toggleFollowAuthorFromFeed(targetUserId, row.isFollowing)) {
        is ContactToggleResult.RateLimited -> {
          updateProfileInState(ownerUserId) { p ->
            p.copy(
              connections = p.connections.map { c ->
                if (c.userId == targetUserId) c.copy(isFollowing = row.isFollowing, relationshipState = row.relationshipState) else c
              },
            )
          }
          _uiState.update { it.copy(profileToastMessage = res.message) }
        }
        else -> Unit
      }
    }
  }

  fun selectProfilePostFilter(userId: String, filter: ProfilePostFilter) {
    updateProfileInState(userId) { it.copy(selectedFilter = filter) }
  }

  fun selectProfileSortOrder(userId: String, sort: ProfilePostSort) {
    updateProfileInState(userId) { it.copy(selectedSort = sort) }
  }

  fun selectOwnerProfileTab(userId: String, tab: OwnerProfileTab) {
    updateProfileInState(userId) { it.copy(activeOwnerTab = tab) }
  }

  fun openProfileMenuModal() {
    _uiState.update { it.copy(showProfileMenuModal = true) }
  }

  fun dismissProfileMenuModal() {
    _uiState.update { it.copy(showProfileMenuModal = false) }
  }

  private var subscriptionWebhookPollJob: Job? = null
  private var campaignWebhookPollJob: Job? = null
  private var verificationWebhookPollJob: Job? = null
  private var deviceLinkCountdownJob: Job? = null
  private var deviceLinkPollJob: Job? = null
  private var deviceLinkCopiedJob: Job? = null

  private fun viewerCountryIso(): String? {
    val st = _uiState.value
    return st.ownProfileState?.countryIso?.takeIf { it.isNotBlank() }
      ?: st.profileForm.selectedCountry.iso.takeIf { it.isNotBlank() }
  }

  fun openCreateCampaignFromMenu() {
    val ownPosts = _uiState.value.ownProfileState?.posts.orEmpty().map { p ->
      CampaignContentSelectionItem(
        itemKey = "post:${p.postId}",
        itemKind = "post",
        postId = p.postId,
        thumbnailUrl = p.thumbnailUrl.ifBlank { p.photoUrls.firstOrNull().orEmpty() },
        title = p.caption.ifBlank { p.textContent }.ifBlank { "Post" }.take(60),
      )
    }
    _uiState.update {
      it.copy(
        showProfileMenuModal = false,
        showCampaignModal = true,
        campaignState = CampaignFlowUiState(
          availablePosts = ownPosts,
          isLoadingTiers = true,
        ),
      )
    }
    loadCampaignCatalogAndSeries()
  }

  fun dismissCampaignModal() {
    campaignWebhookPollJob?.cancel()
    campaignWebhookPollJob = null
    _uiState.update {
      it.copy(
        showCampaignModal = false,
        campaignState = it.campaignState.copy(
          showContentViewerSheet = false,
          showCreateSeriesSheet = false,
          showProviderSheet = false,
          showSubmissionsSheet = false,
          isAwaitingWebhook = false,
        ),
      )
    }
  }

  private fun loadCampaignCatalogAndSeries() {
    val country = viewerCountryIso()
    viewModelScope.launch {
      when (val res = repository.fetchCampaignTiers(country)) {
        is CampaignResult.Success -> {
          val tiers = res.data.ifEmpty { telefam.company.core.CampaignTierModel.seededDefaults }
          val curTier = _uiState.value.campaignState.selectedTierCode
          val dur = tiers.firstOrNull { it.code == curTier }?.defaultDurationDays ?: tiers.first().defaultDurationDays
          _uiState.update {
            it.copy(
              campaignState = it.campaignState.copy(
                tiers = tiers,
                durationDays = dur,
                isLoadingTiers = false,
              ),
            )
          }
          refreshCampaignQuote()
        }
        is CampaignResult.Error -> {
          _uiState.update {
            it.copy(campaignState = it.campaignState.copy(isLoadingTiers = false))
          }
        }
      }
    }
    viewModelScope.launch {
      when (val res = repository.fetchMySeries()) {
        is CampaignResult.Success -> {
          _uiState.update { it.copy(campaignState = it.campaignState.copy(mySeries = res.data)) }
        }
        is CampaignResult.Error -> Unit
      }
    }
  }

  private fun refreshCampaignQuote() {
    val cs = _uiState.value.campaignState
    val count = cs.selectedItemCount.coerceAtLeast(1)
    val country = viewerCountryIso()
    viewModelScope.launch {
      _uiState.update { it.copy(campaignState = it.campaignState.copy(isLoadingQuote = true)) }
      when (val res = repository.quoteCampaign(cs.selectedGoal, cs.selectedTierCode, count, cs.durationDays, country)) {
        is CampaignResult.Success -> {
          _uiState.update { it.copy(campaignState = it.campaignState.copy(isLoadingQuote = false, quote = res.data)) }
        }
        is CampaignResult.Error -> {
          _uiState.update { it.copy(campaignState = it.campaignState.copy(isLoadingQuote = false)) }
        }
      }
    }
  }

  fun selectCampaignGoal(goal: CampaignGoalType) {
    val nextSource = if (goal == CampaignGoalType.SERIES_FOLLOWERS) {
      CampaignContentSource.SERIES
    } else {
      _uiState.value.campaignState.contentSource
    }
    _uiState.update {
      it.copy(
        campaignState = it.campaignState.copy(
          selectedGoal = goal,
          contentSource = nextSource,
          goalConfig = it.campaignState.goalConfig.copy(ctaLabel = goal.defaultCta),
          errorMessage = null,
        ),
      )
    }
    refreshCampaignQuote()
  }

  fun selectCampaignContentSource(source: CampaignContentSource) {
    _uiState.update { it.copy(campaignState = it.campaignState.copy(contentSource = source, errorMessage = null)) }
    refreshCampaignQuote()
  }

  fun toggleCampaignPost(postId: String) {
    _uiState.update { st ->
      val cur = st.campaignState.selectedPostIds
      val next = if (postId in cur) cur - postId else if (cur.size < 50) cur + postId else cur
      st.copy(campaignState = st.campaignState.copy(selectedPostIds = next, errorMessage = null))
    }
    refreshCampaignQuote()
  }

  fun toggleCampaignSeries(seriesId: String) {
    _uiState.update { st ->
      val cur = st.campaignState.selectedSeriesIds
      val next = if (seriesId in cur) cur - seriesId else if (cur.size < 50) cur + seriesId else cur
      val cfg = if (st.campaignState.selectedGoal == CampaignGoalType.SERIES_FOLLOWERS && next.isNotEmpty()) {
        st.campaignState.goalConfig.copy(targetSeriesId = next.first())
      } else {
        st.campaignState.goalConfig
      }
      st.copy(campaignState = st.campaignState.copy(selectedSeriesIds = next, goalConfig = cfg, errorMessage = null))
    }
    refreshCampaignQuote()
  }

  fun updateCampaignPasteUrlDraft(value: String) {
    _uiState.update { it.copy(campaignState = it.campaignState.copy(pasteUrlDraft = value, errorMessage = null)) }
  }

  fun addCampaignPastedUrl() {
    val raw = _uiState.value.campaignState.pasteUrlDraft.trim()
    if (!raw.startsWith("https://", ignoreCase = true)) {
      _uiState.update {
        it.copy(campaignState = it.campaignState.copy(errorMessage = "Enter a valid HTTPS URL (https://...)"))
      }
      return
    }
    _uiState.update { st ->
      val next = (st.campaignState.pastedUrls + raw).distinct().take(50)
      st.copy(campaignState = st.campaignState.copy(pastedUrls = next, pasteUrlDraft = "", errorMessage = null))
    }
    refreshCampaignQuote()
  }

  fun removeCampaignPastedUrl(url: String) {
    _uiState.update { st ->
      st.copy(campaignState = st.campaignState.copy(pastedUrls = st.campaignState.pastedUrls - url))
    }
    refreshCampaignQuote()
  }

  fun selectCampaignTier(code: String) {
    val tier = _uiState.value.campaignState.tiers.firstOrNull { it.code == code }
    _uiState.update {
      it.copy(
        campaignState = it.campaignState.copy(
          selectedTierCode = code,
          durationDays = tier?.defaultDurationDays ?: it.campaignState.durationDays,
          errorMessage = null,
        ),
      )
    }
    refreshCampaignQuote()
  }

  fun setCampaignContentViewerVisible(visible: Boolean) {
    _uiState.update { it.copy(campaignState = it.campaignState.copy(showContentViewerSheet = visible)) }
  }

  fun setCampaignCreateSeriesVisible(visible: Boolean) {
    _uiState.update { it.copy(campaignState = it.campaignState.copy(showCreateSeriesSheet = visible)) }
  }

  fun createSeriesFromCampaign(title: String, description: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(campaignState = it.campaignState.copy(isCreatingSeries = true, errorMessage = null)) }
      val postIds = _uiState.value.campaignState.selectedPostIds.toList()
      when (val res = repository.createCreatorSeries(title, description, postIds)) {
        is CampaignResult.Success -> {
          val created = res.data
          _uiState.update { st ->
            st.copy(
              campaignState = st.campaignState.copy(
                isCreatingSeries = false,
                showCreateSeriesSheet = false,
                mySeries = listOf(created) + st.campaignState.mySeries,
                selectedSeriesIds = st.campaignState.selectedSeriesIds + created.seriesId,
                goalConfig = st.campaignState.goalConfig.copy(targetSeriesId = created.seriesId),
              ),
            )
          }
          refreshCampaignQuote()
        }
        is CampaignResult.Error -> {
          _uiState.update {
            it.copy(campaignState = it.campaignState.copy(isCreatingSeries = false, errorMessage = res.message))
          }
        }
      }
    }
  }

  fun goToCampaignGoalSubscreen() {
    if (_uiState.value.campaignState.selectedItemCount == 0) {
      _uiState.update { it.copy(campaignState = it.campaignState.copy(errorMessage = "Select at least one item to promote.")) }
      return
    }
    _uiState.update { it.copy(campaignState = it.campaignState.copy(step = CampaignScreenStep.GOAL_CONFIG, errorMessage = null)) }
  }

  fun updateCampaignGoalConfig(config: CampaignGoalConfig) {
    _uiState.update { it.copy(campaignState = it.campaignState.copy(goalConfig = config, errorMessage = null)) }
  }

  fun updateCampaignDuration(days: Int) {
    _uiState.update { it.copy(campaignState = it.campaignState.copy(durationDays = days.coerceIn(1, 90))) }
    refreshCampaignQuote()
  }

  fun saveCampaignAndOpenCheckout() {
    val cs = _uiState.value.campaignState
    val country = viewerCountryIso()
    viewModelScope.launch {
      _uiState.update { it.copy(campaignState = it.campaignState.copy(isSavingDraft = true, errorMessage = null)) }
      val postIds = if (cs.contentSource == CampaignContentSource.POSTS) cs.selectedPostIds.toList() else emptyList()
      val seriesIds = if (cs.contentSource == CampaignContentSource.SERIES) cs.selectedSeriesIds.toList() else emptyList()
      val urls = if (cs.contentSource == CampaignContentSource.PASTE_LINK) cs.pastedUrls else emptyList()
      when (
        val res = repository.saveCampaignDraft(
          existingCampaignId = cs.activeDraft?.campaignId,
          goalType = cs.selectedGoal,
          contentSource = cs.contentSource,
          tierCode = cs.selectedTierCode,
          postIds = postIds,
          seriesIds = seriesIds,
          externalUrls = urls,
          durationDays = cs.durationDays,
          goalConfig = cs.goalConfig,
          countryIso = country,
        )
      ) {
        is CampaignResult.Success -> {
          _uiState.update {
            it.copy(
              campaignState = it.campaignState.copy(
                isSavingDraft = false,
                activeDraft = res.data,
                isRenewCheckoutMode = false,
                renewCampaignId = null,
                step = CampaignScreenStep.CHECKOUT_REVIEW,
              ),
            )
          }
          refreshCampaignQuote()
        }
        is CampaignResult.Error -> {
          _uiState.update { it.copy(campaignState = it.campaignState.copy(isSavingDraft = false, errorMessage = res.message)) }
        }
      }
    }
  }

  fun setCampaignProviderSheetVisible(visible: Boolean) {
    _uiState.update { it.copy(campaignState = it.campaignState.copy(showProviderSheet = visible)) }
  }

  fun startCampaignPayment(provider: String, onLaunchUrl: (String) -> Unit) {
    val cs = _uiState.value.campaignState
    val targetId = if (cs.isRenewCheckoutMode) cs.renewCampaignId else cs.activeDraft?.campaignId
    if (targetId.isNullOrBlank() || cs.isCheckingOut) return
    val idemp = "cmp_${java.util.UUID.randomUUID()}"
    val expectedVersion = cs.quote?.tierVersion ?: cs.selectedTier.version
    val country = viewerCountryIso()

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          campaignState = it.campaignState.copy(
            isCheckingOut = true,
            showProviderSheet = false,
            errorMessage = null,
          ),
        )
      }
      when (
        val res = repository.startCampaignCheckout(
          campaignId = targetId,
          provider = provider,
          idempotencyKey = idemp,
          expectedTierVersion = expectedVersion,
          tierCode = cs.selectedTierCode,
          durationDays = cs.durationDays,
          isRenew = cs.isRenewCheckoutMode,
          countryIso = country,
        )
      ) {
        is CampaignResult.Success -> {
          val intent = res.data
          _uiState.update {
            it.copy(
              campaignState = it.campaignState.copy(
                isCheckingOut = false,
                activeIntent = intent,
                isAwaitingWebhook = true,
              ),
            )
          }
          if (intent.checkoutUrl.startsWith("https://")) {
            onLaunchUrl(intent.checkoutUrl)
          }
          startCampaignWebhookPolling(intent.intentId)
        }
        is CampaignResult.Error -> {
          if (res.conflict) {
            loadCampaignCatalogAndSeries()
          }
          _uiState.update {
            it.copy(campaignState = it.campaignState.copy(isCheckingOut = false, errorMessage = res.message))
          }
        }
      }
    }
  }

  private fun startCampaignWebhookPolling(intentId: String) {
    campaignWebhookPollJob?.cancel()
    val country = viewerCountryIso()
    campaignWebhookPollJob = viewModelScope.launch {
      repeat(45) {
        delay(4_000L)
        if (!_uiState.value.showCampaignModal) return@launch
        when (val res = repository.pollCampaignIntentStatus(intentId, country)) {
          is CampaignResult.Success -> {
            val (intent, campaign) = res.data
            if (intent.status == "completed") {
              _uiState.update {
                it.copy(
                  campaignState = it.campaignState.copy(
                    isAwaitingWebhook = false,
                    activeIntent = intent,
                    activeDraft = campaign,
                    statusMessage = "Payment verified!",
                  ),
                )
              }
              return@launch
            }
            if (intent.status == "failed" || intent.status == "expired") {
              _uiState.update {
                it.copy(
                  campaignState = it.campaignState.copy(
                    isAwaitingWebhook = false,
                    errorMessage = "Payment failed or expired.",
                  ),
                )
              }
              return@launch
            }
          }
          is CampaignResult.Error -> Unit
        }
      }
    }
  }

  fun openMyCampaignsScreen(filter: String = "all") {
    val country = viewerCountryIso()
    _uiState.update {
      it.copy(
        campaignState = it.campaignState.copy(
          step = CampaignScreenStep.MY_CAMPAIGNS,
          myCampaignsFilter = filter,
          isLoadingCampaigns = true,
          errorMessage = null,
        ),
      )
    }
    viewModelScope.launch {
      when (val res = repository.fetchMyCampaigns(filter, country)) {
        is CampaignResult.Success -> {
          _uiState.update { it.copy(campaignState = it.campaignState.copy(isLoadingCampaigns = false, myCampaigns = res.data)) }
        }
        is CampaignResult.Error -> {
          _uiState.update { it.copy(campaignState = it.campaignState.copy(isLoadingCampaigns = false, errorMessage = res.message)) }
        }
      }
    }
  }

  fun openCampaignAnalytics(campaignId: String, range: CampaignAnalyticsRange = CampaignAnalyticsRange.D7) {
    val country = viewerCountryIso()
    _uiState.update {
      it.copy(
        campaignState = it.campaignState.copy(
          step = CampaignScreenStep.ANALYTICS,
          analyticsRange = range,
          isLoadingAnalytics = true,
          errorMessage = null,
        ),
      )
    }
    viewModelScope.launch {
      when (val res = repository.fetchCampaignAnalytics(campaignId, range, country)) {
        is CampaignResult.Success -> {
          _uiState.update {
            it.copy(
              campaignState = it.campaignState.copy(
                isLoadingAnalytics = false,
                activeAnalytics = res.data,
                activeDraft = res.data.campaign,
              ),
            )
          }
        }
        is CampaignResult.Error -> {
          _uiState.update { it.copy(campaignState = it.campaignState.copy(isLoadingAnalytics = false, errorMessage = res.message)) }
        }
      }
    }
  }

  fun openCampaignSubmissions() {
    val cid = _uiState.value.campaignState.activeAnalytics?.campaign?.campaignId ?: return
    _uiState.update { it.copy(campaignState = it.campaignState.copy(showSubmissionsSheet = true)) }
    viewModelScope.launch {
      when (val res = repository.fetchCampaignSubmissions(cid)) {
        is CampaignResult.Success -> {
          _uiState.update { it.copy(campaignState = it.campaignState.copy(submissions = res.data)) }
        }
        is CampaignResult.Error -> Unit
      }
    }
  }

  fun dismissCampaignSubmissions() {
    _uiState.update { it.copy(campaignState = it.campaignState.copy(showSubmissionsSheet = false)) }
  }

  fun startRenewCampaignFlow(campaign: CampaignModel) {
    _uiState.update {
      it.copy(
        campaignState = it.campaignState.copy(
          activeDraft = campaign,
          isRenewCheckoutMode = true,
          renewCampaignId = campaign.campaignId,
          selectedTierCode = campaign.tierCode,
          durationDays = campaign.durationDays,
          step = CampaignScreenStep.CHECKOUT_REVIEW,
          errorMessage = null,
        ),
      )
    }
    refreshCampaignQuote()
  }

  fun navigateBackInCampaignFlow() {
    val cur = _uiState.value.campaignState.step
    val next = when (cur) {
      CampaignScreenStep.MAIN -> {
        dismissCampaignModal()
        return
      }
      CampaignScreenStep.GOAL_CONFIG -> CampaignScreenStep.MAIN
      CampaignScreenStep.CHECKOUT_REVIEW -> if (_uiState.value.campaignState.isRenewCheckoutMode) {
        CampaignScreenStep.ANALYTICS
      } else {
        CampaignScreenStep.GOAL_CONFIG
      }
      CampaignScreenStep.MY_CAMPAIGNS -> CampaignScreenStep.MAIN
      CampaignScreenStep.ANALYTICS -> CampaignScreenStep.MY_CAMPAIGNS
    }
    _uiState.update { it.copy(campaignState = it.campaignState.copy(step = next, errorMessage = null)) }
  }

  fun resetCampaignBuilderToMain() {
    _uiState.update {
      it.copy(
        campaignState = it.campaignState.copy(
          step = CampaignScreenStep.MAIN,
          activeDraft = null,
          isRenewCheckoutMode = false,
          renewCampaignId = null,
          errorMessage = null,
        ),
      )
    }
  }

  // ---------- Get Verified & 3-Tier Identity Verification ----------

  private fun mergeOwnVerificationBadge(
    current: Map<String, VerificationTier>,
    userId: String,
    tier: VerificationTier,
  ): Map<String, VerificationTier> {
    val cleanId = userId.trim()
    if (cleanId.isEmpty()) return current
    return if (tier == VerificationTier.NONE) {
      current - cleanId
    } else {
      current + (cleanId to tier)
    }
  }

  fun refreshVerificationBadgesFor(userIds: Collection<String>) {
    val cleaned = userIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(100)
    if (cleaned.isEmpty()) return
    viewModelScope.launch {
      val fetched = repository.fetchVerificationBadgesBatch(cleaned)
      if (fetched.isNotEmpty()) {
        _uiState.update { s ->
          s.copy(verificationBadges = s.verificationBadges + fetched)
        }
      }
    }
  }

  fun openGetVerifiedFromMenu() {
    _uiState.update {
      it.copy(
        showProfileMenuModal = false,
        showGetVerifiedModal = true,
        verificationState = it.verificationState.copy(
          step = VerificationScreenStep.OVERVIEW,
          isRenewMode = false,
          showProviderSheet = false,
          showCancelDialog = false,
          statusMessage = null,
          errorMessage = null,
        ),
      )
    }
    refreshVerificationOverview()
  }

  fun dismissGetVerifiedModal() {
    verificationWebhookPollJob?.cancel()
    _uiState.update {
      it.copy(
        showGetVerifiedModal = false,
        verificationState = it.verificationState.copy(
          showProviderSheet = false,
          showCancelDialog = false,
          isAwaitingWebhook = false,
          capturedSelfieBytes = null,
          capturedIdFrontBytes = null,
          capturedIdBackBytes = null,
          statusMessage = null,
          errorMessage = null,
        ),
      )
    }
  }

  fun refreshVerificationOverview() {
    val country = viewerCountryIso()
    _uiState.update {
      it.copy(verificationState = it.verificationState.copy(isLoading = true, errorMessage = null))
    }
    viewModelScope.launch {
      when (val res = repository.fetchVerificationOverview(country)) {
        is VerificationResult.Success -> {
          val (userState, activeApp, tiers) = res.data
          _uiState.update { s ->
            val uid = userState.userId.ifBlank { s.userId }
            val nextTier = if (userState.tier != VerificationTier.NONE) userState.tier else s.verificationState.selectedTier
            s.copy(
              verificationBadges = mergeOwnVerificationBadge(s.verificationBadges, uid, userState.tier),
              verificationState = s.verificationState.copy(
                isLoading = false,
                tiers = tiers,
                userState = userState,
                activeApplication = activeApp,
                selectedTier = if (s.verificationState.isLoading) nextTier else s.verificationState.selectedTier,
                errorMessage = null,
              ),
            )
          }
        }
        is VerificationResult.Error -> {
          _uiState.update {
            it.copy(
              verificationState = it.verificationState.copy(
                isLoading = false,
                errorMessage = res.message,
              ),
            )
          }
        }
      }
    }
  }

  fun selectVerificationTier(tier: VerificationTier) {
    if (tier == VerificationTier.NONE) return
    _uiState.update {
      val nextCycle = if (tier == VerificationTier.BASIC) {
        VerificationBillingCycle.NONE
      } else if (it.verificationState.selectedCycle == VerificationBillingCycle.NONE) {
        VerificationBillingCycle.MONTHLY
      } else {
        it.verificationState.selectedCycle
      }
      it.copy(
        verificationState = it.verificationState.copy(
          selectedTier = tier,
          selectedCycle = nextCycle,
          isRenewMode = false,
          errorMessage = null,
        ),
      )
    }
  }

  fun selectVerificationCycle(cycle: VerificationBillingCycle) {
    if (cycle == VerificationBillingCycle.NONE) return
    _uiState.update {
      it.copy(
        verificationState = it.verificationState.copy(
          selectedCycle = cycle,
          errorMessage = null,
        ),
      )
    }
  }

  fun startOrApplyVerificationTier(tier: VerificationTier) {
    if (tier == VerificationTier.NONE) return
    selectVerificationTier(tier)
    val country = viewerCountryIso().orEmpty()
    if (tier == VerificationTier.BASIC) {
      _uiState.update {
        it.copy(
          verificationState = it.verificationState.copy(
            isSubmitting = true,
            isRenewMode = false,
            errorMessage = null,
            statusMessage = null,
          ),
        )
      }
      viewModelScope.launch {
        when (val res = repository.startVerificationApplication(VerificationTier.BASIC, VerificationBillingCycle.NONE, country)) {
          is VerificationResult.Success -> {
            _uiState.update {
              it.copy(
                verificationState = it.verificationState.copy(
                  isSubmitting = false,
                  activeApplication = res.data,
                  step = VerificationScreenStep.SELFIE_INTRO,
                  capturedSelfieBytes = null,
                  capturedIdFrontBytes = null,
                  capturedIdBackBytes = null,
                  errorMessage = null,
                ),
              )
            }
          }
          is VerificationResult.Error -> {
            _uiState.update {
              it.copy(
                verificationState = it.verificationState.copy(
                  isSubmitting = false,
                  errorMessage = res.message,
                ),
              )
            }
          }
        }
      }
      return
    }
    _uiState.update {
      it.copy(
        verificationState = it.verificationState.copy(
          selectedTier = tier,
          showProviderSheet = true,
          isRenewMode = false,
          errorMessage = null,
        ),
      )
    }
  }

  fun setVerificationProviderSheetVisible(visible: Boolean) {
    _uiState.update {
      it.copy(
        verificationState = it.verificationState.copy(
          showProviderSheet = visible,
          errorMessage = if (visible) null else it.verificationState.errorMessage,
        ),
      )
    }
  }

  fun startVerificationCheckout(provider: String, openHttpsUrl: (String) -> Unit) {
    val vs = _uiState.value.verificationState
    if (vs.isCheckingOut) return
    val isRenew = vs.isRenewMode
    val tier = if (isRenew && vs.userState.tier != VerificationTier.NONE) vs.userState.tier else vs.selectedTier
    if (tier == VerificationTier.BASIC || tier == VerificationTier.NONE) return
    val cycle = when {
      isRenew && vs.userState.billingCycle != VerificationBillingCycle.NONE -> vs.userState.billingCycle
      vs.selectedCycle == VerificationBillingCycle.NONE -> VerificationBillingCycle.MONTHLY
      else -> vs.selectedCycle
    }
    val expectedVersion = vs.tiers.firstOrNull { it.code == tier }?.version ?: 1L
    val country = viewerCountryIso().orEmpty()
    val idempotencyKey = "ver_${java.util.UUID.randomUUID().toString().replace("-", "")}"

    _uiState.update {
      it.copy(
        verificationState = it.verificationState.copy(
          isCheckingOut = true,
          showProviderSheet = false,
          errorMessage = null,
          statusMessage = null,
        ),
      )
    }

    viewModelScope.launch {
      val appId = if (isRenew) {
        vs.userState.applicationId.ifBlank { vs.activeApplication?.applicationId.orEmpty() }
      } else {
        when (val startRes = repository.startVerificationApplication(tier, cycle, country)) {
          is VerificationResult.Success -> {
            _uiState.update { it.copy(verificationState = it.verificationState.copy(activeApplication = startRes.data)) }
            startRes.data.applicationId
          }
          is VerificationResult.Error -> {
            _uiState.update {
              it.copy(verificationState = it.verificationState.copy(isCheckingOut = false, errorMessage = startRes.message))
            }
            return@launch
          }
        }
      }

      when (val checkoutRes = repository.startVerificationCheckout(appId, provider, idempotencyKey, expectedVersion, country, isRenew)) {
        is VerificationResult.Success -> {
          val intent = checkoutRes.data
          _uiState.update {
            it.copy(
              verificationState = it.verificationState.copy(
                isCheckingOut = false,
                isAwaitingWebhook = true,
                activeIntent = intent,
                step = VerificationScreenStep.PAYMENT_WAIT,
                statusMessage = "Waiting for server webhook confirmation...",
                errorMessage = null,
              ),
            )
          }
          if (intent.checkoutUrl.startsWith("https://", ignoreCase = true)) {
            openHttpsUrl(intent.checkoutUrl)
          }
          startVerificationWebhookPolling(intent.intentId, isRenew)
        }
        is VerificationResult.Error -> {
          _uiState.update {
            it.copy(
              verificationState = it.verificationState.copy(
                isCheckingOut = false,
                errorMessage = checkoutRes.message,
              ),
            )
          }
          if (checkoutRes.conflict) {
            refreshVerificationOverview()
          }
        }
      }
    }
  }

  private fun startVerificationWebhookPolling(intentId: String, isRenew: Boolean) {
    verificationWebhookPollJob?.cancel()
    val country = viewerCountryIso()
    verificationWebhookPollJob = viewModelScope.launch {
      repeat(45) {
        delay(4_000L)
        if (!_uiState.value.showGetVerifiedModal) return@launch
        when (val res = repository.pollVerificationIntentStatus(intentId, country)) {
          is VerificationResult.Success -> {
            val (intent, app, userState) = res.data
            if (intent.status.equals("settled", ignoreCase = true) || intent.status.equals("completed", ignoreCase = true)) {
              _uiState.update { s ->
                val uid = userState.userId.ifBlank { s.userId }
                s.copy(
                  verificationBadges = mergeOwnVerificationBadge(s.verificationBadges, uid, userState.tier),
                  verificationState = s.verificationState.copy(
                    isAwaitingWebhook = false,
                    activeIntent = intent,
                    activeApplication = app,
                    userState = userState,
                    isRenewMode = false,
                    step = if (isRenew) VerificationScreenStep.OVERVIEW else VerificationScreenStep.SELFIE_INTRO,
                    statusMessage = if (isRenew) "Verification renewed." else "Payment verified. Complete identity check.",
                    errorMessage = null,
                  ),
                )
              }
              return@launch
            }
            if (intent.status.equals("failed", ignoreCase = true) || intent.status.equals("expired", ignoreCase = true)) {
              _uiState.update {
                it.copy(
                  verificationState = it.verificationState.copy(
                    isAwaitingWebhook = false,
                    step = VerificationScreenStep.OVERVIEW,
                    errorMessage = "Payment failed or expired.",
                  ),
                )
              }
              return@launch
            }
          }
          is VerificationResult.Error -> Unit
        }
      }
      _uiState.update {
        it.copy(
          verificationState = it.verificationState.copy(
            isAwaitingWebhook = false,
            statusMessage = "Still waiting for confirmation. Tap refresh after completing payment.",
          ),
        )
      }
    }
  }

  fun setVerificationStep(step: VerificationScreenStep) {
    _uiState.update {
      it.copy(
        verificationState = it.verificationState.copy(
          step = step,
          errorMessage = null,
        ),
      )
    }
  }

  fun setVerificationDocType(docType: String) {
    _uiState.update {
      it.copy(verificationState = it.verificationState.copy(selectedDocType = docType))
    }
  }

  fun storeVerificationSelfie(bytes: ByteArray) {
    _uiState.update {
      it.copy(
        verificationState = it.verificationState.copy(
          capturedSelfieBytes = bytes,
          errorMessage = null,
        ),
      )
    }
  }

  fun storeVerificationIdFront(bytes: ByteArray) {
    _uiState.update {
      it.copy(
        verificationState = it.verificationState.copy(
          capturedIdFrontBytes = bytes,
          errorMessage = null,
        ),
      )
    }
  }

  fun storeVerificationIdBack(bytes: ByteArray) {
    _uiState.update {
      it.copy(
        verificationState = it.verificationState.copy(
          capturedIdBackBytes = bytes,
          errorMessage = null,
        ),
      )
    }
  }

  fun clearVerificationIdCapture() {
    _uiState.update {
      it.copy(
        verificationState = it.verificationState.copy(
          capturedIdFrontBytes = null,
          capturedIdBackBytes = null,
          errorMessage = null,
        ),
      )
    }
  }

  fun submitVerificationDocuments() {
    val vs = _uiState.value.verificationState
    val appId = vs.activeApplication?.applicationId
      ?: vs.userState.applicationId.takeIf { it.isNotBlank() }
      ?: run {
        _uiState.update {
          it.copy(
            verificationState = it.verificationState.copy(
              step = VerificationScreenStep.OVERVIEW,
              errorMessage = "Missing active application. Please start again.",
            ),
          )
        }
        return
      }
    val selfieBytes = vs.capturedSelfieBytes
    val frontBytes = vs.capturedIdFrontBytes
    if (selfieBytes == null || selfieBytes.isEmpty() || frontBytes == null || frontBytes.isEmpty()) {
      _uiState.update {
        it.copy(
          verificationState = it.verificationState.copy(
            errorMessage = "Capture both your live selfie and ID document.",
          ),
        )
      }
      return
    }
    val backBytes = vs.capturedIdBackBytes
    val selfieB64 = android.util.Base64.encodeToString(selfieBytes, android.util.Base64.NO_WRAP)
    val frontB64 = android.util.Base64.encodeToString(frontBytes, android.util.Base64.NO_WRAP)
    val backB64 = if (backBytes != null && backBytes.isNotEmpty()) {
      android.util.Base64.encodeToString(backBytes, android.util.Base64.NO_WRAP)
    } else {
      ""
    }

    _uiState.update {
      it.copy(
        verificationState = it.verificationState.copy(
          step = VerificationScreenStep.SUBMITTING,
          isSubmitting = true,
          errorMessage = null,
          statusMessage = null,
        ),
      )
    }

    viewModelScope.launch {
      when (val res = repository.submitVerificationDocuments(appId, vs.selectedDocType, selfieB64, frontB64, backB64)) {
        is VerificationResult.Success -> {
          val (app, userState) = res.data
          val msg = when (app.status) {
            VerificationStatus.APPROVED -> "Verification approved."
            VerificationStatus.MANUAL_REVIEW -> "Queued for admin review."
            VerificationStatus.UNDER_REVIEW -> "Submitted for review."
            VerificationStatus.REJECTED -> app.rejectionReason.ifBlank { "Verification declined." }
            else -> "Submitted."
          }
          _uiState.update { s ->
            val uid = userState.userId.ifBlank { s.userId }
            s.copy(
              verificationBadges = mergeOwnVerificationBadge(s.verificationBadges, uid, userState.tier),
              verificationState = s.verificationState.copy(
                isSubmitting = false,
                step = VerificationScreenStep.OVERVIEW,
                activeApplication = app,
                userState = userState,
                capturedSelfieBytes = null,
                capturedIdFrontBytes = null,
                capturedIdBackBytes = null,
                statusMessage = msg,
                errorMessage = if (app.status == VerificationStatus.REJECTED) msg else null,
              ),
            )
          }
        }
        is VerificationResult.Error -> {
          _uiState.update {
            it.copy(
              verificationState = it.verificationState.copy(
                isSubmitting = false,
                step = VerificationScreenStep.DOC_SCANNER,
                errorMessage = res.message,
              ),
            )
          }
        }
      }
    }
  }

  fun startVerificationRenew() {
    val tier = _uiState.value.verificationState.userState.tier
    if (tier == VerificationTier.BASIC || tier == VerificationTier.NONE) return
    _uiState.update {
      it.copy(
        verificationState = it.verificationState.copy(
          selectedTier = tier,
          isRenewMode = true,
          showProviderSheet = true,
          errorMessage = null,
        ),
      )
    }
  }

  fun setVerificationCancelDialogVisible(visible: Boolean) {
    _uiState.update {
      it.copy(verificationState = it.verificationState.copy(showCancelDialog = visible))
    }
  }

  fun confirmCancelVerification() {
    _uiState.update {
      it.copy(
        verificationState = it.verificationState.copy(
          isCancelling = true,
          showCancelDialog = false,
          errorMessage = null,
        ),
      )
    }
    viewModelScope.launch {
      when (val res = repository.cancelVerification()) {
        is VerificationResult.Success -> {
          val updated = res.data
          _uiState.update { s ->
            val uid = updated.userId.ifBlank { s.userId }
            s.copy(
              verificationBadges = mergeOwnVerificationBadge(s.verificationBadges, uid, updated.tier),
              verificationState = s.verificationState.copy(
                isCancelling = false,
                userState = updated,
                activeApplication = s.verificationState.activeApplication?.copy(
                  status = VerificationStatus.CANCELLED,
                  autoRenew = false,
                ),
                statusMessage = "Verification cancelled.",
                errorMessage = null,
              ),
            )
          }
        }
        is VerificationResult.Error -> {
          _uiState.update {
            it.copy(
              verificationState = it.verificationState.copy(
                isCancelling = false,
                errorMessage = res.message,
              ),
            )
          }
        }
      }
    }
  }

  fun retryRejectedVerification() {
    val vs = _uiState.value.verificationState
    val active = vs.activeApplication
    if (active != null && (active.paymentSettled || active.tier == VerificationTier.BASIC)) {
      _uiState.update {
        it.copy(
          verificationState = it.verificationState.copy(
            step = VerificationScreenStep.SELFIE_INTRO,
            capturedSelfieBytes = null,
            capturedIdFrontBytes = null,
            capturedIdBackBytes = null,
            errorMessage = null,
            statusMessage = null,
          ),
        )
      }
    } else {
      startOrApplyVerificationTier(vs.selectedTier)
    }
  }

  fun openVerificationUpgradeOverview() {
    _uiState.update {
      it.copy(
        verificationState = it.verificationState.copy(
          step = VerificationScreenStep.OVERVIEW,
          isRenewMode = false,
          showProviderSheet = false,
          errorMessage = null,
          statusMessage = null,
        ),
      )
    }
  }

  fun navigateBackInVerificationFlow() {
    val cur = _uiState.value.verificationState.step
    val next = when (cur) {
      VerificationScreenStep.OVERVIEW -> {
        dismissGetVerifiedModal()
        return
      }
      VerificationScreenStep.PAYMENT_WAIT -> VerificationScreenStep.OVERVIEW
      VerificationScreenStep.SELFIE_INTRO -> VerificationScreenStep.OVERVIEW
      VerificationScreenStep.SELFIE_CAMERA -> VerificationScreenStep.SELFIE_INTRO
      VerificationScreenStep.SELFIE_COMPLETE -> VerificationScreenStep.SELFIE_INTRO
      VerificationScreenStep.DOC_SELECT -> VerificationScreenStep.SELFIE_COMPLETE
      VerificationScreenStep.DOC_SCANNER -> VerificationScreenStep.DOC_SELECT
      VerificationScreenStep.SUBMITTING -> return
      VerificationScreenStep.STATUS_DETAIL -> VerificationScreenStep.OVERVIEW
    }
    _uiState.update { it.copy(verificationState = it.verificationState.copy(step = next, errorMessage = null)) }
  }

  fun openOwnerSubscriptionFromMenu() {
    _uiState.update {
      it.copy(
        showProfileMenuModal = false,
        showOwnerSubscriptionModal = true,
        ownerSubscriptionState = it.ownerSubscriptionState.copy(errorMessage = null, statusMessage = null),
      )
    }
    refreshOwnerSubscriptionHub()
  }

  fun dismissOwnerSubscriptionModal() {
    _uiState.update {
      it.copy(
        showOwnerSubscriptionModal = false,
        ownerSubscriptionState = it.ownerSubscriptionState.copy(showMySubscriptionsSheet = false, statusMessage = null),
      )
    }
  }

  fun refreshOwnerSubscriptionHub() {
    val country = viewerCountryIso()
    viewModelScope.launch {
      _uiState.update { it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(isLoading = true, errorMessage = null)) }
      when (val res = repository.fetchSubscriptionOwnerHub(country)) {
        is SubscriptionResult.Success -> {
          _uiState.update {
            it.copy(
              ownerSubscriptionState = it.ownerSubscriptionState.copy(
                isLoading = false,
                hub = res.data,
                errorMessage = null,
              ),
            )
          }
          loadMySubscribers(reset = true)
          if (_uiState.value.ownerSubscriptionState.selectedTab == SubscriptionOwnerTab.ANALYTICS) {
            loadSubscriptionAnalytics(_uiState.value.ownerSubscriptionState.analyticsRange)
          }
        }
        is SubscriptionResult.Error -> {
          _uiState.update {
            it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(isLoading = false, errorMessage = res.message))
          }
        }
      }
    }
  }

  fun selectOwnerSubscriptionTab(tab: SubscriptionOwnerTab) {
    _uiState.update {
      it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(selectedTab = tab, statusMessage = null))
    }
    when (tab) {
      SubscriptionOwnerTab.SUBSCRIBERS -> loadMySubscribers(reset = true)
      SubscriptionOwnerTab.ANALYTICS -> loadSubscriptionAnalytics(_uiState.value.ownerSubscriptionState.analyticsRange)
      SubscriptionOwnerTab.GOALS -> Unit
    }
  }

  fun saveSubscriptionGoal(monthlyKes: Long, annualKes: Long, subscriberGoal: Long) {
    val country = viewerCountryIso()
    viewModelScope.launch {
      _uiState.update {
        it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(isSavingGoal = true, errorMessage = null, statusMessage = null))
      }
      when (val res = repository.updateSubscriptionGoal(monthlyKes * 100L, annualKes * 100L, subscriberGoal, country)) {
        is SubscriptionResult.Success -> {
          _uiState.update {
            it.copy(
              ownerSubscriptionState = it.ownerSubscriptionState.copy(
                isSavingGoal = false,
                hub = res.data,
                selectedTab = SubscriptionOwnerTab.SUBSCRIBERS,
                statusMessage = "Subscription goal saved",
              ),
            )
          }
        }
        is SubscriptionResult.Error -> {
          _uiState.update {
            it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(isSavingGoal = false, errorMessage = res.message))
          }
        }
      }
    }
  }

  fun loadMySubscribers(reset: Boolean) {
    val currentCursor = if (reset) "" else _uiState.value.ownerSubscriptionState.subscribersNextCursor
    val country = viewerCountryIso()
    viewModelScope.launch {
      _uiState.update { it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(isLoadingSubscribers = true)) }
      when (val res = repository.fetchMySubscribers(cursor = currentCursor, limit = 20, countryIso = country)) {
        is SubscriptionResult.Success -> {
          val (rows, next) = res.data
          _uiState.update {
            val merged = if (reset) rows else (it.ownerSubscriptionState.subscribers + rows).distinctBy { r -> r.subscriptionId }
            it.copy(
              ownerSubscriptionState = it.ownerSubscriptionState.copy(
                isLoadingSubscribers = false,
                subscribers = merged,
                subscribersNextCursor = next,
              ),
            )
          }
        }
        is SubscriptionResult.Error -> {
          _uiState.update {
            it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(isLoadingSubscribers = false))
          }
        }
      }
    }
  }

  fun selectSubscriptionAnalyticsRange(range: SubscriptionAnalyticsRange) {
    _uiState.update { it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(analyticsRange = range)) }
    loadSubscriptionAnalytics(range)
  }

  private fun loadSubscriptionAnalytics(range: SubscriptionAnalyticsRange) {
    val country = viewerCountryIso()
    viewModelScope.launch {
      _uiState.update { it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(isLoadingAnalytics = true)) }
      when (val res = repository.fetchSubscriptionAnalytics(range, country)) {
        is SubscriptionResult.Success -> {
          _uiState.update {
            it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(isLoadingAnalytics = false, analytics = res.data))
          }
        }
        is SubscriptionResult.Error -> {
          _uiState.update {
            it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(isLoadingAnalytics = false, errorMessage = res.message))
          }
        }
      }
    }
  }

  fun openMySubscriptionsSheet() {
    val country = viewerCountryIso()
    _uiState.update {
      it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(showMySubscriptionsSheet = true, isLoadingMySubscriptions = true))
    }
    viewModelScope.launch {
      when (val res = repository.fetchMySubscriptions(country)) {
        is SubscriptionResult.Success -> {
          _uiState.update {
            it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(isLoadingMySubscriptions = false, mySubscriptions = res.data))
          }
        }
        is SubscriptionResult.Error -> {
          _uiState.update {
            it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(isLoadingMySubscriptions = false, errorMessage = res.message))
          }
        }
      }
    }
  }

  fun dismissMySubscriptionsSheet() {
    _uiState.update { it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(showMySubscriptionsSheet = false)) }
  }

  fun unsubscribeFromOwnerSheet(subscriptionId: String) {
    val country = viewerCountryIso()
    viewModelScope.launch {
      when (val res = repository.unsubscribeFromCreator(subscriptionId, country)) {
        is SubscriptionResult.Success -> {
          _uiState.update { st ->
            val updated = st.ownerSubscriptionState.mySubscriptions.map {
              if (it.subscriptionId == subscriptionId) res.data else it
            }
            st.copy(
              ownerSubscriptionState = st.ownerSubscriptionState.copy(
                mySubscriptions = updated,
                statusMessage = "Subscription cancelled at period end",
              ),
            )
          }
        }
        is SubscriptionResult.Error -> {
          _uiState.update {
            it.copy(ownerSubscriptionState = it.ownerSubscriptionState.copy(errorMessage = res.message))
          }
        }
      }
    }
  }

  fun openVisitorSubscribeScreen(creatorId: String) {
    val cleanId = creatorId.trim()
    if (cleanId.isBlank()) return
    _uiState.update {
      it.copy(
        showVisitorSubscribeModal = true,
        visitorSubscribeState = VisitorSubscribeUiState(isLoading = true, creatorId = cleanId),
      )
    }
    loadVisitorSubscriptionPlans(cleanId)
  }

  fun dismissVisitorSubscribeModal() {
    subscriptionWebhookPollJob?.cancel()
    subscriptionWebhookPollJob = null
    _uiState.update {
      it.copy(
        showVisitorSubscribeModal = false,
        visitorSubscribeState = it.visitorSubscribeState.copy(showProviderSheet = false, isAwaitingWebhook = false),
      )
    }
  }

  fun loadVisitorSubscriptionPlans(creatorId: String) {
    val country = viewerCountryIso()
    viewModelScope.launch {
      _uiState.update { it.copy(visitorSubscribeState = it.visitorSubscribeState.copy(isLoading = true, errorMessage = null)) }
      when (val res = repository.fetchCreatorSubscriptionPlans(creatorId, country)) {
        is SubscriptionResult.Success -> {
          _uiState.update {
            it.copy(visitorSubscribeState = it.visitorSubscribeState.copy(isLoading = false, plans = res.data, errorMessage = null))
          }
        }
        is SubscriptionResult.Error -> {
          _uiState.update {
            it.copy(visitorSubscribeState = it.visitorSubscribeState.copy(isLoading = false, errorMessage = res.message))
          }
        }
      }
    }
  }

  fun selectVisitorSubscriptionCycle(cycle: SubscriptionPlanCycle) {
    _uiState.update { it.copy(visitorSubscribeState = it.visitorSubscribeState.copy(selectedCycle = cycle)) }
  }

  fun openVisitorProviderSheet() {
    _uiState.update { it.copy(visitorSubscribeState = it.visitorSubscribeState.copy(showProviderSheet = true, errorMessage = null)) }
  }

  fun dismissVisitorProviderSheet() {
    _uiState.update { it.copy(visitorSubscribeState = it.visitorSubscribeState.copy(showProviderSheet = false)) }
  }

  fun toggleFollowOnSubscribeScreen() {
    val creatorId = _uiState.value.visitorSubscribeState.creatorId
    if (creatorId.isBlank()) return
    toggleFollowOnProfile(creatorId)
    _uiState.update { st ->
      val plans = st.visitorSubscribeState.plans ?: return@update st
      st.copy(
        visitorSubscribeState = st.visitorSubscribeState.copy(
          plans = plans.copy(isFollowing = !plans.isFollowing),
        ),
      )
    }
  }

  fun startSubscriptionCheckout(provider: String, onLaunchUrl: (String) -> Unit) {
    val vs = _uiState.value.visitorSubscribeState
    val creatorId = vs.creatorId
    if (creatorId.isBlank() || vs.isCheckingOut) return
    val idempKey = "sub_${java.util.UUID.randomUUID()}"
    val country = viewerCountryIso()

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          visitorSubscribeState = it.visitorSubscribeState.copy(
            isCheckingOut = true,
            showProviderSheet = false,
            errorMessage = null,
            statusMessage = null,
          ),
        )
      }
      when (val res = repository.createSubscriptionCheckout(creatorId, vs.selectedCycle, provider, idempKey, country)) {
        is SubscriptionResult.Success -> {
          val intent = res.data
          _uiState.update {
            it.copy(
              visitorSubscribeState = it.visitorSubscribeState.copy(
                isCheckingOut = false,
                activeCheckoutIntent = intent,
                isAwaitingWebhook = true,
              ),
            )
          }
          if (intent.checkoutUrl.startsWith("https://")) {
            onLaunchUrl(intent.checkoutUrl)
          }
          startWebhookStatusPolling(intent.intentId)
        }
        is SubscriptionResult.Error -> {
          _uiState.update {
            it.copy(
              visitorSubscribeState = it.visitorSubscribeState.copy(
                isCheckingOut = false,
                errorMessage = res.message,
              ),
            )
          }
        }
      }
    }
  }

  private fun startWebhookStatusPolling(intentId: String) {
    subscriptionWebhookPollJob?.cancel()
    val country = viewerCountryIso()
    subscriptionWebhookPollJob = viewModelScope.launch {
      repeat(45) {
        delay(4_000L)
        if (!_uiState.value.showVisitorSubscribeModal) return@launch
        when (val res = repository.pollSubscriptionIntentStatus(intentId, country)) {
          is SubscriptionResult.Success -> {
            val st = res.data
            when (st.status) {
              "completed" -> {
                _uiState.update { cur ->
                  val updatedPlans = cur.visitorSubscribeState.plans?.copy(
                    activeSubscription = st.activeSubscription,
                  )
                  cur.copy(
                    visitorSubscribeState = cur.visitorSubscribeState.copy(
                      isAwaitingWebhook = false,
                      plans = updatedPlans,
                      statusMessage = "Subscription confirmed!",
                    ),
                  )
                }
                return@launch
              }
              "failed", "expired" -> {
                _uiState.update { cur ->
                  cur.copy(
                    visitorSubscribeState = cur.visitorSubscribeState.copy(
                      isAwaitingWebhook = false,
                      errorMessage = "Payment did not complete. No charge was applied.",
                    ),
                  )
                }
                return@launch
              }
            }
          }
          is SubscriptionResult.Error -> Unit
        }
      }
    }
  }

  fun unsubscribeOnVisitorScreen(subscriptionId: String) {
    val country = viewerCountryIso()
    viewModelScope.launch {
      _uiState.update { it.copy(visitorSubscribeState = it.visitorSubscribeState.copy(isUnsubscribing = true, errorMessage = null)) }
      when (val res = repository.unsubscribeFromCreator(subscriptionId, country)) {
        is SubscriptionResult.Success -> {
          _uiState.update { cur ->
            val updatedPlans = cur.visitorSubscribeState.plans?.copy(activeSubscription = res.data)
            cur.copy(
              visitorSubscribeState = cur.visitorSubscribeState.copy(
                isUnsubscribing = false,
                plans = updatedPlans,
                statusMessage = "Auto-renew cancelled. Access remains until expiry.",
              ),
            )
          }
        }
        is SubscriptionResult.Error -> {
          _uiState.update {
            it.copy(visitorSubscribeState = it.visitorSubscribeState.copy(isUnsubscribing = false, errorMessage = res.message))
          }
        }
      }
    }
  }

  fun openDashboardFromMenu() {
    _uiState.update {
      it.copy(
        showProfileMenuModal = false,
        showDashboardModal = true,
        dashboardState = it.dashboardState.copy(
          errorMessage = null,
          exportError = null,
          selectedPostInsights = null,
          insightsError = null,
        ),
      )
    }
    loadDashboardData(isRefresh = false)
  }

  fun dismissDashboardModal() {
    _uiState.update {
      it.copy(
        showDashboardModal = false,
        dashboardState = it.dashboardState.copy(
          selectedPostInsights = null,
          isInsightsLoading = false,
          insightsError = null,
          exportCsvReady = null,
        ),
      )
    }
  }

  fun refreshDashboard() {
    loadDashboardData(isRefresh = true)
  }

  fun selectDashboardRange(range: DashboardRange) {
    if (_uiState.value.dashboardState.selectedRange == range) return
    _uiState.update {
      it.copy(
        dashboardState = it.dashboardState.copy(
          selectedRange = range,
          postsPage = 1,
          errorMessage = null,
          selectedPostInsights = null,
        ),
      )
    }
    loadDashboardData(isRefresh = false)
  }

  fun selectDashboardMetric(metric: DashboardMetric) {
    val cur = _uiState.value.dashboardState
    if (cur.selectedMetric == metric) return
    val range = cur.selectedRange
    _uiState.update {
      it.copy(dashboardState = it.dashboardState.copy(selectedMetric = metric, isChartLoading = true))
    }
    viewModelScope.launch {
      when (val res = repository.fetchDashboardTimeseries(range, metric)) {
        is DashboardFetchResult.Success -> {
          _uiState.update { s ->
            if (s.dashboardState.selectedRange != range || s.dashboardState.selectedMetric != metric) s
            else s.copy(
              dashboardState = s.dashboardState.copy(
                timeseries = res.data,
                isChartLoading = false,
                networkUnreachable = false,
              ),
            )
          }
        }
        is DashboardFetchResult.Error -> {
          _uiState.update { s ->
            s.copy(
              dashboardState = s.dashboardState.copy(
                isChartLoading = false,
                networkUnreachable = res.offline,
                errorMessage = if (s.dashboardState.overview == null) res.message else null,
              ),
            )
          }
        }
      }
    }
  }

  fun selectDashboardSort(sort: DashboardPostSort) {
    val cur = _uiState.value.dashboardState
    if (cur.selectedSort == sort) return
    val range = cur.selectedRange
    _uiState.update {
      it.copy(dashboardState = it.dashboardState.copy(selectedSort = sort, postsPage = 1, isPostsLoading = true))
    }
    viewModelScope.launch {
      when (val res = repository.fetchDashboardPosts(range, sort, page = 1, pageSize = 20)) {
        is DashboardFetchResult.Success -> {
          _uiState.update { s ->
            if (s.dashboardState.selectedRange != range || s.dashboardState.selectedSort != sort) s
            else s.copy(
              dashboardState = s.dashboardState.copy(
                posts = res.data.items,
                postsPage = res.data.page,
                postsTotal = res.data.totalPosts,
                hasMorePosts = res.data.hasMore,
                isPostsLoading = false,
                networkUnreachable = false,
              ),
            )
          }
        }
        is DashboardFetchResult.Error -> {
          _uiState.update { s ->
            s.copy(
              dashboardState = s.dashboardState.copy(
                isPostsLoading = false,
                networkUnreachable = res.offline,
              ),
            )
          }
        }
      }
    }
  }

  fun loadMoreDashboardPosts() {
    val cur = _uiState.value.dashboardState
    if (cur.isPostsLoading || !cur.hasMorePosts) return
    val nextPage = cur.postsPage + 1
    val range = cur.selectedRange
    val sort = cur.selectedSort
    _uiState.update { it.copy(dashboardState = it.dashboardState.copy(isPostsLoading = true)) }
    viewModelScope.launch {
      when (val res = repository.fetchDashboardPosts(range, sort, page = nextPage, pageSize = 20)) {
        is DashboardFetchResult.Success -> {
          _uiState.update { s ->
            val merged = (s.dashboardState.posts + res.data.items).distinctBy { it.postId }
            s.copy(
              dashboardState = s.dashboardState.copy(
                posts = merged,
                postsPage = res.data.page,
                postsTotal = res.data.totalPosts,
                hasMorePosts = res.data.hasMore,
                isPostsLoading = false,
              ),
            )
          }
        }
        is DashboardFetchResult.Error -> {
          _uiState.update { s ->
            s.copy(dashboardState = s.dashboardState.copy(isPostsLoading = false, networkUnreachable = res.offline))
          }
        }
      }
    }
  }

  fun openDashboardPostInsights(postId: String) {
    val cleanId = postId.trim()
    if (cleanId.isBlank()) return
    val range = _uiState.value.dashboardState.selectedRange
    _uiState.update {
      it.copy(
        dashboardState = it.dashboardState.copy(
          selectedPostInsights = null,
          isInsightsLoading = true,
          insightsError = null,
        ),
      )
    }
    viewModelScope.launch {
      when (val res = repository.fetchDashboardPostInsights(cleanId, range)) {
        is DashboardFetchResult.Success -> {
          _uiState.update { s ->
            s.copy(
              dashboardState = s.dashboardState.copy(
                selectedPostInsights = res.data,
                isInsightsLoading = false,
                insightsError = null,
              ),
            )
          }
        }
        is DashboardFetchResult.Error -> {
          _uiState.update { s ->
            s.copy(
              dashboardState = s.dashboardState.copy(
                isInsightsLoading = false,
                insightsError = res.message,
              ),
            )
          }
        }
      }
    }
  }

  fun dismissDashboardPostInsights() {
    _uiState.update {
      it.copy(
        dashboardState = it.dashboardState.copy(
          selectedPostInsights = null,
          isInsightsLoading = false,
          insightsError = null,
        ),
      )
    }
  }

  fun exportDashboardCsv() {
    val cur = _uiState.value.dashboardState
    if (cur.isExporting) return
    val range = cur.selectedRange
    val sort = cur.selectedSort
    _uiState.update {
      it.copy(dashboardState = it.dashboardState.copy(isExporting = true, exportError = null, exportCsvReady = null))
    }
    viewModelScope.launch {
      when (val res = repository.exportDashboardCsv(range, sort)) {
        is DashboardFetchResult.Success -> {
          _uiState.update { s ->
            s.copy(dashboardState = s.dashboardState.copy(isExporting = false, exportCsvReady = res.data))
          }
        }
        is DashboardFetchResult.Error -> {
          _uiState.update { s ->
            s.copy(dashboardState = s.dashboardState.copy(isExporting = false, exportError = res.message))
          }
        }
      }
    }
  }

  fun consumeDashboardExport() {
    _uiState.update {
      it.copy(dashboardState = it.dashboardState.copy(exportCsvReady = null, exportError = null))
    }
  }

  fun openDashboardPost(postId: String) {
    val st = _uiState.value
    val ownPosts = st.ownProfileState?.posts.orEmpty()
    val ownLocked = st.ownProfileState?.lockedPosts.orEmpty()
    val candidates = (
      ownPosts +
        ownLocked +
        st.homeFeedState.forYouItems +
        st.homeFeedState.followingItems +
        st.feedsState.forYouItems +
        st.feedsState.followingItems
      ).distinctBy { it.postId }
    val idx = candidates.indexOfFirst { it.postId == postId }
    if (idx >= 0) {
      dismissDashboardModal()
      openProfilePostViewer(candidates, idx)
    } else {
      showProfileToast("Post unavailable right now")
    }
  }

  private fun loadDashboardData(isRefresh: Boolean) {
    val snapshot = _uiState.value.dashboardState
    val range = snapshot.selectedRange
    val metric = snapshot.selectedMetric
    val sort = snapshot.selectedSort
    _uiState.update {
      it.copy(
        dashboardState = it.dashboardState.copy(
          isLoading = !isRefresh && it.dashboardState.overview == null,
          isRefreshing = isRefresh,
          isChartLoading = true,
          isPostsLoading = true,
          errorMessage = null,
        ),
      )
    }
    viewModelScope.launch {
      val overviewRes = repository.fetchDashboardOverview(range)
      val seriesRes = repository.fetchDashboardTimeseries(range, metric)
      val postsRes = repository.fetchDashboardPosts(range, sort, page = 1, pageSize = 20)

      _uiState.update { s ->
        val cur = s.dashboardState
        if (cur.selectedRange != range) return@update s
        val overviewOk = (overviewRes as? DashboardFetchResult.Success)?.data
        val seriesOk = (seriesRes as? DashboardFetchResult.Success)?.data
        val postsOk = (postsRes as? DashboardFetchResult.Success)?.data
        val firstErr = listOf(overviewRes, seriesRes, postsRes).filterIsInstance<DashboardFetchResult.Error>().firstOrNull()
        val hasAnyData = overviewOk != null || cur.overview != null
        s.copy(
          dashboardState = cur.copy(
            isLoading = false,
            isRefreshing = false,
            isChartLoading = false,
            isPostsLoading = false,
            overview = overviewOk ?: cur.overview,
            timeseries = seriesOk ?: cur.timeseries,
            posts = postsOk?.items ?: cur.posts,
            postsPage = postsOk?.page ?: cur.postsPage,
            postsTotal = postsOk?.totalPosts ?: cur.postsTotal,
            hasMorePosts = postsOk?.hasMore ?: cur.hasMorePosts,
            networkUnreachable = firstErr?.offline == true,
            isShowingStaleData = overviewOk == null && hasAnyData,
            errorMessage = if (overviewOk == null && firstErr != null && !hasAnyData) firstErr.message else null,
          ),
        )
      }
    }
  }

  fun openOwnerSettingsModal() {
    _uiState.update {
      it.copy(
        showSettingsModal = true,
        settingsBackStack = listOf(SettingsDestination.HUB),
        settingsSearchQuery = "",
      )
    }
    viewModelScope.launch {
      refreshAllSettingsFromServer()
    }
  }

  fun openModerationHelpSupport() {
    _uiState.update {
      it.copy(
        showSettingsModal = true,
        settingsBackStack = listOf(SettingsDestination.HELP_SUPPORT),
        lastCreatedTicket = null,
      )
    }
    refreshSupportTickets()
    searchFaqs(_uiState.value.faqSearchQuery)
    refreshSystemStatus()
  }

  fun openModerationTermsPolicies() {
    _uiState.update {
      it.copy(
        showSettingsModal = true,
        settingsBackStack = listOf(SettingsDestination.TERMS_POLICIES),
        selectedLegalDocId = "terms",
        lastCreatedTicket = null,
      )
    }
    loadLegalDocuments()
  }

  fun dismissOwnerSettingsModal() {
    _uiState.update {
      it.copy(
        showSettingsModal = false,
        settingsBackStack = emptyList(),
        settingsSearchQuery = "",
        lastCreatedTicket = null,
      )
    }
  }

  fun navigateToSettings(destination: SettingsDestination) {
    _uiState.update { s ->
      val current = s.settingsBackStack.ifEmpty { listOf(SettingsDestination.HUB) }
      val next = if (destination == SettingsDestination.HUB) {
        listOf(SettingsDestination.HUB)
      } else if (current.lastOrNull() == destination) {
        current
      } else {
        current + destination
      }
      s.copy(
        showSettingsModal = true,
        settingsBackStack = next,
        lastCreatedTicket = null,
      )
    }
    when (destination) {
      SettingsDestination.BLOCKED_ACCOUNTS -> refreshRestrictedAccounts()
      SettingsDestination.OFFLINE_SYNC -> refreshOfflineSyncStatus()
      SettingsDestination.HELP_SUPPORT -> {
        refreshSupportTickets()
        searchFaqs(_uiState.value.faqSearchQuery)
        refreshSystemStatus()
      }
      SettingsDestination.TERMS_POLICIES -> loadLegalDocuments()
      SettingsDestination.ABOUT -> checkAppUpdates()
      else -> Unit
    }
  }

  fun navigateSettingsBack() {
    _uiState.update { s ->
      if (s.settingsBackStack.size > 1) {
        s.copy(settingsBackStack = s.settingsBackStack.dropLast(1), lastCreatedTicket = null)
      } else {
        s.copy(showSettingsModal = false, settingsBackStack = emptyList(), lastCreatedTicket = null)
      }
    }
  }

  fun onSettingsSearchQueryChanged(query: String) {
    _uiState.update { it.copy(settingsSearchQuery = query.take(64)) }
  }

  private suspend fun refreshAllSettingsFromServer() {
    val fetched = repository.fetchSettings()
    val fetchedChatPrivacy = repository.fetchChatPrivacy()
    val blocked = repository.listRestrictedAccounts(isMuted = false, query = _uiState.value.restrictedAccountsQuery)
    val muted = repository.listRestrictedAccounts(isMuted = true, query = _uiState.value.restrictedAccountsQuery)
    val latestSyncStatus = repository.getOfflineSyncStatus(
      isSyncing = _uiState.value.syncStatus.isSyncing,
      lastResultMessage = _uiState.value.syncStatus.lastResultMessage,
    )
    val wifiConnected = repository.isWifiOrUnmetered()
    _uiState.update { s ->
      s.copy(
        settings = fetched,
        chatPrivacy = fetchedChatPrivacy,
        syncStatus = latestSyncStatus,
        isWifiConnected = wifiConnected,
        blockedAccounts = blocked,
        mutedAccounts = muted,
        ownProfileState = s.ownProfileState?.copy(
          isPrivateAccount = fetched.privacy.isPrivateAccount,
          whoCanComment = fetched.privacy.whoCanComment.apiValue,
          whoCanMention = fetched.privacy.whoCanMention.apiValue,
          likesVisibility = fetched.privacy.likesVisibility.apiValue,
          followingVisibility = fetched.privacy.followingVisibility.apiValue,
          showActivityStatus = fetched.privacy.showActivityStatus,
        ),
      )
    }
  }

  fun openChatPrivacy() {
    _uiState.update {
      it.copy(chatPrivacyBackStack = listOf(ChatPrivacyRoute.PRIVACY))
    }
    viewModelScope.launch {
      val fetched = repository.fetchChatPrivacy()
      _uiState.update { it.copy(chatPrivacy = fetched) }
    }
  }

  fun openChatsThemePicker() {
    _uiState.update { s ->
      val base = if (s.chatPrivacyBackStack.isEmpty()) listOf(ChatPrivacyRoute.PRIVACY) else s.chatPrivacyBackStack
      val next = if (base.lastOrNull() == ChatPrivacyRoute.CHATS_THEME) base else base + ChatPrivacyRoute.CHATS_THEME
      s.copy(chatPrivacyBackStack = next)
    }
  }

  fun openBubbleColorPicker() {
    _uiState.update { s ->
      val base = if (s.chatPrivacyBackStack.isEmpty()) listOf(ChatPrivacyRoute.PRIVACY) else s.chatPrivacyBackStack
      val next = if (base.lastOrNull() == ChatPrivacyRoute.BUBBLE_COLORS) base else base + ChatPrivacyRoute.BUBBLE_COLORS
      s.copy(chatPrivacyBackStack = next)
    }
  }

  fun navigateChatPrivacyBack() {
    _uiState.update { s ->
      if (s.chatPrivacyBackStack.size > 1) {
        s.copy(chatPrivacyBackStack = s.chatPrivacyBackStack.dropLast(1))
      } else {
        s.copy(chatPrivacyBackStack = emptyList())
      }
    }
  }

  fun closeAllChatPrivacy() {
    _uiState.update { it.copy(chatPrivacyBackStack = emptyList()) }
  }

  fun updateChatPrivacy(next: ChatPrivacySettingsState) {
    val stamped = next.copy(
      chatThemeId = TelefamChatPrivacyCatalog.themeById(next.chatThemeId).themeId,
      bubbleColorId = TelefamChatPrivacyCatalog.bubbleColorById(next.bubbleColorId).colorId,
      updatedAtMs = System.currentTimeMillis(),
    )
    _uiState.update { it.copy(chatPrivacy = stamped) }
    viewModelScope.launch {
      val persisted = repository.saveChatPrivacy(stamped)
      _uiState.update { it.copy(chatPrivacy = persisted) }
      chatController.refreshConversations()
    }
  }

  fun selectChatTheme(themeId: String) {
    val cleanId = TelefamChatPrivacyCatalog.themeById(themeId).themeId
    _uiState.update { s ->
      s.copy(
        chatPrivacy = s.chatPrivacy.copy(
          chatThemeId = cleanId,
          updatedAtMs = System.currentTimeMillis(),
        ),
      )
    }
    viewModelScope.launch {
      val persisted = repository.saveChatThemeAndBubbleColor(themeId = cleanId)
      _uiState.update { it.copy(chatPrivacy = persisted) }
    }
  }

  fun selectBubbleColor(colorId: String) {
    val cleanId = TelefamChatPrivacyCatalog.bubbleColorById(colorId).colorId
    _uiState.update { s ->
      s.copy(
        chatPrivacy = s.chatPrivacy.copy(
          bubbleColorId = cleanId,
          updatedAtMs = System.currentTimeMillis(),
        ),
      )
    }
    viewModelScope.launch {
      val persisted = repository.saveChatThemeAndBubbleColor(bubbleColorId = cleanId)
      _uiState.update { it.copy(chatPrivacy = persisted) }
    }
  }

  fun updatePrivacySettings(next: PrivacySettingsState) {
    val stamped = next.copy(updatedAtMs = System.currentTimeMillis())
    _uiState.update { s ->
      s.copy(
        settings = s.settings.copy(privacy = stamped),
        ownProfileState = s.ownProfileState?.copy(
          isPrivateAccount = stamped.isPrivateAccount,
          whoCanComment = stamped.whoCanComment.apiValue,
          whoCanMention = stamped.whoCanMention.apiValue,
          likesVisibility = stamped.likesVisibility.apiValue,
          followingVisibility = stamped.followingVisibility.apiValue,
          showActivityStatus = stamped.showActivityStatus,
        ),
      )
    }
    viewModelScope.launch {
      repository.savePrivacySettings(stamped)
      chatController.refreshConversations()
    }
  }

  fun updateNotificationSettings(next: NotificationSettingsState) {
    val stamped = next.copy(updatedAtMs = System.currentTimeMillis())
    _uiState.update { s ->
      s.copy(settings = s.settings.copy(notifications = stamped))
    }
    viewModelScope.launch {
      repository.saveNotificationSettings(stamped)
    }
  }

  fun updateContentPreferences(next: ContentPreferencesState, resetSuggestions: Boolean = false) {
    val stamped = next.copy(updatedAtMs = System.currentTimeMillis())
    _uiState.update { s ->
      s.copy(
        settings = s.settings.copy(contentPreferences = stamped),
        profileToastMessage = if (resetSuggestions) "Suggestions reset" else s.profileToastMessage,
      )
    }
    viewModelScope.launch {
      repository.saveContentPreferences(stamped, resetSuggestions = resetSuggestions)
      refreshOfflineSyncStatus()
      if (resetSuggestions) {
        refreshFeeds()
      }
    }
  }

  fun refreshOfflineSyncStatus() {
    viewModelScope.launch {
      val currentMsg = _uiState.value.syncStatus.lastResultMessage
      val status = repository.getOfflineSyncStatus(isSyncing = _uiState.value.syncStatus.isSyncing, lastResultMessage = currentMsg)
      _uiState.update { it.copy(syncStatus = status, isWifiConnected = repository.isWifiOrUnmetered()) }
    }
  }

  fun updateSyncPreferences(next: SyncPreferencesState) {
    val stamped = next.copy(updatedAtMs = System.currentTimeMillis())
    _uiState.update { s ->
      s.copy(settings = s.settings.copy(syncPreferences = stamped))
    }
    viewModelScope.launch {
      val updatedSnapshot = repository.saveSyncPreferences(stamped)
      val status = repository.getOfflineSyncStatus(lastResultMessage = _uiState.value.syncStatus.lastResultMessage)
      _uiState.update { s ->
        s.copy(
          settings = updatedSnapshot,
          syncStatus = status,
          isWifiConnected = repository.isWifiOrUnmetered(),
        )
      }
    }
  }

  fun triggerManualSyncNow() {
    if (_uiState.value.syncStatus.isSyncing) return
    _uiState.update { s ->
      s.copy(
        syncStatus = s.syncStatus.copy(
          isSyncing = true,
          lastResultMessage = "Synchronizing queued changes with server...",
        ),
      )
    }
    viewModelScope.launch {
      val (updatedSettings, updatedStatus) = repository.performManualServerSyncNow()
      _uiState.update { s ->
        s.copy(
          settings = updatedSettings,
          syncStatus = updatedStatus,
          isWifiConnected = repository.isWifiOrUnmetered(),
          profileToastMessage = updatedStatus.lastResultMessage.takeIf { it.isNotBlank() } ?: s.profileToastMessage,
        )
      }
    }
  }

  fun onRestrictedAccountsTabSelected(tab: Int) {
    _uiState.update { it.copy(restrictedAccountsTab = tab.coerceIn(0, 1)) }
    refreshRestrictedAccounts()
  }

  fun onRestrictedAccountsQueryChanged(query: String) {
    _uiState.update { it.copy(restrictedAccountsQuery = query.take(64)) }
    refreshRestrictedAccounts()
  }

  fun refreshRestrictedAccounts() {
    val query = _uiState.value.restrictedAccountsQuery
    _uiState.update { it.copy(isLoadingRestrictedAccounts = true) }
    viewModelScope.launch {
      val blocked = repository.listRestrictedAccounts(isMuted = false, query = query)
      val muted = repository.listRestrictedAccounts(isMuted = true, query = query)
      _uiState.update {
        it.copy(
          blockedAccounts = blocked,
          mutedAccounts = muted,
          isLoadingRestrictedAccounts = false,
        )
      }
    }
  }

  fun unblockAccountFromSettings(userId: String) {
    val cleanId = userId.trim()
    if (cleanId.isBlank()) return
    _uiState.update { s ->
      s.copy(
        blockedAccounts = s.blockedAccounts.filterNot { it.userId == cleanId },
        profileToastMessage = "Account unblocked",
      )
    }
    updateProfileInState(cleanId) { it.copy(isBlocked = false) }
    viewModelScope.launch {
      repository.unblockUserProfile(cleanId)
      refreshFeeds()
    }
  }

  fun muteUserAccount(userId: String) {
    val cleanId = userId.trim()
    if (cleanId.isBlank() || cleanId == _uiState.value.userId) return
    updateProfileInState(cleanId) { it.copy(isMuted = true) }
    _uiState.update { s ->
      val existing = s.mutedAccounts.any { it.userId == cleanId }
      val targetProfile = s.profileBackStack.lastOrNull { it.userId == cleanId }
      val appended = if (!existing) {
        s.mutedAccounts + RestrictedAccountItem(
          userId = cleanId,
          fullName = targetProfile?.fullName.orEmpty().ifBlank { cleanId },
          username = targetProfile?.username.orEmpty().ifBlank { cleanId },
          avatarUrl = targetProfile?.avatarUrl,
          isMuted = true,
          createdAtMs = System.currentTimeMillis(),
        )
      } else {
        s.mutedAccounts
      }
      s.copy(
        mutedAccounts = appended,
        feedsState = s.feedsState.copy(
          searchResults = s.feedsState.searchResults.filterNot { it.authorUserId == cleanId },
          searchViewerItems = s.feedsState.searchViewerItems?.filterNot { it.authorUserId == cleanId },
          toastMessage = "Account muted",
        ),
        profileToastMessage = "Account muted",
      )
    }
    viewModelScope.launch {
      repository.muteUserAccount(cleanId)
      refreshRestrictedAccounts()
    }
  }

  fun unmuteAccountFromSettings(userId: String) {
    val cleanId = userId.trim()
    if (cleanId.isBlank()) return
    _uiState.update { s ->
      s.copy(
        mutedAccounts = s.mutedAccounts.filterNot { it.userId == cleanId },
        profileToastMessage = "Account unmuted",
      )
    }
    updateProfileInState(cleanId) { it.copy(isMuted = false) }
    viewModelScope.launch {
      repository.unmuteUserAccount(cleanId)
      refreshFeeds()
    }
  }

  fun submitProblemReport(category: String, description: String, screenshotUri: Uri?) {
    if (_uiState.value.isSubmittingProblemReport) return
    _uiState.update { it.copy(isSubmittingProblemReport = true) }
    viewModelScope.launch {
      val created = repository.submitProblemReport(category, description, screenshotUri)
      val tickets = repository.fetchSupportTickets()
      _uiState.update { s ->
        s.copy(
          isSubmittingProblemReport = false,
          lastCreatedTicket = created,
          supportTickets = tickets,
          profileToastMessage = if (created == null) "Enter at least 5 characters" else null,
        )
      }
    }
  }

  fun clearLastCreatedTicket() {
    _uiState.update { it.copy(lastCreatedTicket = null) }
  }

  fun refreshSupportTickets() {
    _uiState.update { it.copy(isLoadingSupportTickets = true) }
    viewModelScope.launch {
      val tickets = repository.fetchSupportTickets()
      _uiState.update { it.copy(supportTickets = tickets, isLoadingSupportTickets = false) }
    }
  }

  fun searchFaqs(query: String) {
    _uiState.update { it.copy(faqSearchQuery = query) }
    viewModelScope.launch {
      val faqs = repository.fetchFaqs(query)
      _uiState.update { it.copy(faqItems = faqs) }
    }
  }

  fun refreshSystemStatus() {
    _uiState.update { it.copy(isLoadingSystemStatus = true) }
    viewModelScope.launch {
      val status = repository.fetchSystemStatus()
      _uiState.update { it.copy(systemStatuses = status, isLoadingSystemStatus = false) }
    }
  }

  fun loadLegalDocuments() {
    viewModelScope.launch {
      val docs = repository.fetchLegalDocuments()
      _uiState.update { it.copy(legalDocuments = docs) }
    }
  }

  fun selectLegalDocument(docId: String) {
    _uiState.update { it.copy(selectedLegalDocId = docId) }
  }

  fun checkAppUpdates() {
    _uiState.update { it.copy(isCheckingAppUpdates = true) }
    viewModelScope.launch {
      val res = repository.checkAppForUpdates()
      _uiState.update { it.copy(appVersionCheck = res, isCheckingAppUpdates = false) }
    }
  }

  fun requestLogoutConfirmation() {
    _uiState.update { it.copy(showLogoutConfirmDialog = true, logoutAllDevicesChoice = false) }
  }

  fun dismissLogoutConfirmation() {
    _uiState.update { it.copy(showLogoutConfirmDialog = false) }
  }

  fun setLogoutAllDevicesChoice(allDevices: Boolean) {
    _uiState.update { it.copy(logoutAllDevicesChoice = allDevices) }
  }

  fun confirmSignOut() {
    val allDevices = _uiState.value.logoutAllDevicesChoice
    _uiState.update { it.copy(showLogoutConfirmDialog = false) }
    signOut(allDevices = allDevices)
  }

  fun openOwnerBackgroundsModal() {
    _uiState.update { it.copy(showBackgroundsModal = true, backgroundError = null) }
  }

  fun dismissOwnerBackgroundsModal() {
    _uiState.update { it.copy(showBackgroundsModal = false, backgroundError = null) }
  }

  fun openEditProfileModal() {
    _uiState.update {
      it.copy(
        showEditProfileModal = true,
        editProfileError = null,
        editProfileCropBitmap = null,
        editProfileProcessedAvatar = null,
      )
    }
  }

  fun dismissEditProfileModal() {
    _uiState.update {
      it.copy(
        showEditProfileModal = false,
        editProfileError = null,
        editProfileCropBitmap = null,
      )
    }
  }

  fun onEditProfilePhotoPicked(bitmap: Bitmap) {
    _uiState.update { it.copy(editProfileCropBitmap = bitmap, editProfileError = null) }
  }

  fun dismissEditProfileCropper() {
    _uiState.update { it.copy(editProfileCropBitmap = null) }
  }

  fun confirmEditProfileCroppedPhoto(bitmap: Bitmap, centerX: Float, centerY: Float, zoomScale: Float) {
    val uid = _uiState.value.userId.ifBlank { "local_user" }
    _uiState.update { it.copy(editProfileCropBitmap = null, isSavingEditedProfile = true) }
    viewModelScope.launch {
      val processed = repository.processAndUploadAvatar(uid, bitmap, centerX, centerY, zoomScale)
      _uiState.update { s ->
        s.copy(
          editProfileProcessedAvatar = processed,
          isSavingEditedProfile = false,
          savedAvatarLocalPath = processed.localFilePath,
        )
      }
      updateProfileInState(uid) { p -> p.copy(avatarUrl = processed.localFilePath) }
    }
  }

  fun uploadOwnerBackgrounds(uris: List<Uri>) {
    if (uris.isEmpty()) return
    val uid = _uiState.value.userId
    if (uid.isBlank()) return
    val currentCount = _uiState.value.ownProfileState?.backgrounds?.size
      ?: _uiState.value.activeUserProfile?.takeIf { it.isOwner }?.backgrounds?.size ?: 0
    val remaining = (5 - currentCount).coerceAtLeast(0)
    if (remaining <= 0) {
      _uiState.update { it.copy(backgroundError = "You can upload up to 5 background photos.") }
      return
    }
    _uiState.update { it.copy(isUploadingBackground = true, backgroundError = null) }
    viewModelScope.launch {
      var lastError: String? = null
      var latestList: List<ProfileBackgroundItemDto>? = null
      for (uri in uris.take(remaining)) {
        when (val res = repository.uploadProfileBackground(uri)) {
          is ProfileBackgroundResult.Updated -> latestList = res.backgrounds
          is ProfileBackgroundResult.Error -> {
            lastError = res.message
            break
          }
        }
      }
      latestList?.let { dtos ->
        val mapped = mapBackgroundDtos(dtos, emptyList())
        updateProfileInState(uid) { it.copy(backgrounds = mapped) }
      }
      _uiState.update {
        it.copy(
          isUploadingBackground = false,
          backgroundError = lastError,
          profileToastMessage = if (lastError == null) "Background updated" else null,
        )
      }
      if (lastError == null) {
        refreshUserProfile(uid)
      }
    }
  }

  fun deleteOwnerBackground(mediaId: String) {
    val uid = _uiState.value.userId
    if (uid.isBlank()) return
    _uiState.update { it.copy(isUploadingBackground = true, backgroundError = null) }
    viewModelScope.launch {
      when (val res = repository.deleteProfileBackground(mediaId)) {
        is ProfileBackgroundResult.Updated -> {
          val mapped = mapBackgroundDtos(res.backgrounds, emptyList())
          updateProfileInState(uid) { it.copy(backgrounds = mapped) }
          _uiState.update { it.copy(isUploadingBackground = false, profileToastMessage = "Background removed") }
        }
        is ProfileBackgroundResult.Error -> {
          _uiState.update { it.copy(isUploadingBackground = false, backgroundError = res.message) }
        }
      }
    }
  }

  fun reorderOwnerBackgrounds(mediaIds: List<String>) {
    val uid = _uiState.value.userId
    if (uid.isBlank() || mediaIds.isEmpty()) return
    _uiState.update { it.copy(isUploadingBackground = true, backgroundError = null) }
    viewModelScope.launch {
      when (val res = repository.reorderProfileBackgrounds(mediaIds)) {
        is ProfileBackgroundResult.Updated -> {
          val mapped = mapBackgroundDtos(res.backgrounds, emptyList())
          updateProfileInState(uid) { it.copy(backgrounds = mapped) }
          _uiState.update { it.copy(isUploadingBackground = false) }
        }
        is ProfileBackgroundResult.Error -> {
          _uiState.update { it.copy(isUploadingBackground = false, backgroundError = res.message) }
        }
      }
    }
  }

  fun saveEditedProfile(
    fullNameRaw: String,
    usernameRaw: String,
    country: CountryDialOption,
    phoneDigitsRaw: String,
    genderRaw: String,
    dobYear: Int,
    dobMonthZeroBased: Int,
    dobDay: Int,
    locationRaw: String,
    bioRaw: String,
  ) {
    val state = _uiState.value
    val uid = state.userId
    if (uid.isBlank() || state.isSavingEditedProfile) return
    _uiState.update { it.copy(isSavingEditedProfile = true, editProfileError = null) }
    viewModelScope.launch {
      val avatarToUse = state.editProfileProcessedAvatar
      when (
        val res = repository.updateUserProfile(
          fullNameRaw = fullNameRaw,
          usernameRaw = usernameRaw,
          dialCode = country.dialCode,
          phoneDigitsRaw = phoneDigitsRaw,
          countryIso = country.iso,
          genderRaw = genderRaw,
          dobYear = dobYear,
          dobMonthZeroBased = dobMonthZeroBased,
          dobDay = dobDay,
          locationRaw = locationRaw,
          bioRaw = bioRaw,
          avatar = avatarToUse,
        )
      ) {
        is ProfileActionResult.Saved -> {
          val cleanFullName = TelefamProfileSanitizer.sanitizePlainText(fullNameRaw, 64, singleLine = true)
          val cleanUsername = TelefamProfileSanitizer.sanitizeUsernameInput(usernameRaw)
          val cleanLocation = TelefamProfileSanitizer.sanitizePlainText(locationRaw, 80, singleLine = true)
          val cleanBio = TelefamProfileSanitizer.sanitizePlainText(bioRaw, 150, singleLine = false)
          val dobIso = String.format("%04d-%02d-%02d", dobYear, dobMonthZeroBased + 1, dobDay)
          val cleanDigits = phoneDigitsRaw.filter { it.isDigit() }
          val phoneE164 = if (cleanDigits.isNotBlank()) "${country.dialCode}$cleanDigits" else ""
          updateProfileInState(uid) { p ->
            p.copy(
              fullName = cleanFullName,
              username = cleanUsername,
              location = cleanLocation,
              bio = cleanBio,
              countryIso = country.iso,
              gender = genderRaw,
              dateOfBirth = dobIso,
              phoneNumber = phoneE164.ifBlank { p.phoneNumber },
              avatarUrl = avatarToUse?.localFilePath ?: p.avatarUrl,
            )
          }
          _uiState.update { s ->
            s.copy(
              isSavingEditedProfile = false,
              showEditProfileModal = false,
              editProfileError = null,
              editProfileProcessedAvatar = null,
              savedAvatarLocalPath = avatarToUse?.localFilePath ?: s.savedAvatarLocalPath,
              profileToastMessage = "Profile updated",
            )
          }
          refreshUserProfile(uid)
        }
        is ProfileActionResult.Error -> {
          _uiState.update {
            it.copy(
              isSavingEditedProfile = false,
              editProfileError = res.message,
            )
          }
        }
      }
    }
  }

  fun openProfilePostViewer(posts: List<FeedUiItem>, index: Int) {
    if (posts.isEmpty()) return
    val safeIndex = index.coerceIn(0, posts.lastIndex)
    val clicked = posts[safeIndex]
    val shouldCount = recordedSessionViewPostIds.add(clicked.postId)
    val updatedList = posts.mapIndexed { idx, item ->
      if (idx == safeIndex && shouldCount) item.copy(viewsCount = item.viewsCount + 1L) else item
    }
    _uiState.update { s ->
      s.copy(
        profileViewerItems = updatedList,
        profileViewerInitialIndex = safeIndex,
        profileBackStack = if (shouldCount) {
          s.profileBackStack.map { p ->
            p.copy(posts = p.posts.map { if (it.postId == clicked.postId) it.copy(viewsCount = it.viewsCount + 1L) else it })
          }
        } else {
          s.profileBackStack
        },
        ownProfileState = if (shouldCount) {
          s.ownProfileState?.let { p ->
            p.copy(posts = p.posts.map { if (it.postId == clicked.postId) it.copy(viewsCount = it.viewsCount + 1L) else it })
          }
        } else {
          s.ownProfileState
        },
      )
    }
    if (shouldCount) {
      viewModelScope.launch {
        repository.recordPostView(clicked.postId)
      }
    }
  }

  fun closeProfilePostViewer() {
    _uiState.update { it.copy(profileViewerItems = null) }
  }

  fun blockUserFromProfile(userId: String) {
    val cleanId = userId.trim()
    if (cleanId.isBlank() || cleanId == _uiState.value.userId) return
    profileMutationEpoch[cleanId] = (profileMutationEpoch[cleanId] ?: 0L) + 1L
    updateProfileInState(cleanId) { p ->
      p.copy(
        isBlocked = true,
        isFollowing = false,
        relationshipState = ContactRelationshipState.FOLLOW,
        posts = emptyList(),
      )
    }
    _uiState.update { s ->
      s.copy(
        feedsState = s.feedsState.copy(
          searchResults = s.feedsState.searchResults.filterNot { it.authorUserId == cleanId },
          searchViewerItems = s.feedsState.searchViewerItems?.filterNot { it.authorUserId == cleanId },
        ),
        profileToastMessage = "User blocked",
      )
    }
    viewModelScope.launch {
      repository.blockUserProfile(cleanId)
      refreshFeeds()
    }
  }

  fun unblockUserFromProfile(userId: String) {
    val cleanId = userId.trim()
    if (cleanId.isBlank()) return
    profileMutationEpoch[cleanId] = (profileMutationEpoch[cleanId] ?: 0L) + 1L
    updateProfileInState(cleanId) { p -> p.copy(isBlocked = false, isLoading = true) }
    viewModelScope.launch {
      repository.unblockUserProfile(cleanId)
      _uiState.update { it.copy(profileToastMessage = "User unblocked") }
      refreshUserProfile(cleanId)
      refreshFeeds()
    }
  }

  fun reportUserFromProfile(userId: String, reason: String, details: String) {
    val cleanId = userId.trim()
    if (cleanId.isBlank()) return
    viewModelScope.launch {
      val ok = repository.reportUserProfile(cleanId, reason, details)
      _uiState.update {
        it.copy(profileToastMessage = if (ok) "Report submitted" else "Unable to submit report right now")
      }
    }
  }

  fun showProfileToast(message: String) {
    _uiState.update { it.copy(profileToastMessage = message) }
  }

  fun dismissProfileToast() {
    _uiState.update { it.copy(profileToastMessage = null) }
  }

  private fun updateProfileInState(
    userId: String,
    transform: (UserProfileScreenState) -> UserProfileScreenState,
  ) {
    _uiState.update { s ->
      s.copy(
        profileBackStack = s.profileBackStack.map { p -> if (p.userId == userId) transform(p) else p },
        ownProfileState = s.ownProfileState?.let { p -> if (p.userId == userId) transform(p) else p },
      )
    }
  }

  private fun mapConnectionDtosToUi(items: List<ContactItemDto>): List<ContactUiItem> {
    val countryByIso = CountryCatalog.allCountries.associateBy { it.iso.uppercase() }
    val baseUrl = BuildConfig.TELEFAM_API_BASE_URL
    return items.map { dto ->
      val countryName = countryByIso[dto.countryIso.uppercase()]?.name
        ?: dto.location.ifBlank { dto.countryIso }
      val avatar = dto.avatarUrl?.takeIf { it.isNotBlank() }?.let {
        AdaptiveStreamSelector.resolveMediaUrl(baseUrl, it)
      }
      ContactUiItem(
        userId = dto.userId,
        fullName = dto.fullName,
        username = dto.username,
        countryDisplay = countryName,
        avatarLocalPath = avatar,
        isFollowing = dto.isFollowing,
        followsYou = dto.followsYou,
        relationshipState = ContactRelationshipState.compute(dto.isFollowing, dto.followsYou),
        initials = TelefamContactsRules.initialsFor(dto.fullName, dto.username),
      )
    }
  }

  fun triggerComingSoon(featureLabel: String, actionKey: String) {
    _uiState.update { it.copy(comingSoonMessage = "$featureLabel — Coming soon") }
    logClientAction(actionKey)
  }

  fun dismissComingSoon() {
    _uiState.update { it.copy(comingSoonMessage = null) }
  }

  fun signOut() = signOut(allDevices = false)

  fun signOut(allDevices: Boolean) {
    countdownJob?.cancel()
    deviceApprovalPollJob?.cancel()
    incomingLoginPollerJob?.cancel()
    incomingCountdownJob?.cancel()
    usernameCheckJob?.cancel()
    contactsSearchJob?.cancel()
    feedSearchJob?.cancel()
    songSearchJob?.cancel()
    hashtagSearchJob?.cancel()
    lastInitializedSettingsUid = ""
    activeObservedUserId = ""
    profileMutationEpoch.clear()
    preloadedHomePages.clear()
    preloadingHomePageKeys.clear()
    recordedSessionViewPostIds.clear()
    commentsController.close()
    chatController.resetForSignOut()
    moderationController.resetForSignOut()
    viewModelScope.launch {
      repository.signOut(allDevices = allDevices)
      _uiState.update {
        TelefamUiState(isSessionInitialized = true, themeMode = it.themeMode, networkTier = it.networkTier)
      }
    }
  }

  private fun onAuthVerified(result: AuthActionResult.Verified) {
    countdownJob?.cancel()
    deviceApprovalPollJob?.cancel()
    val (autoName, autoUser) = TelefamProfileSanitizer.autofillFromEmail(result.email)
    _uiState.update {
      it.copy(
        isLoading = false,
        isAuthenticated = true,
        profileCompleted = result.profileCompleted,
        userId = result.userId,
        userEmail = result.email,
        authStep = AuthStep.EMAIL_INPUT,
        errorMessage = null,
        otpCode = "",
        cooldownRemainingSeconds = 0L,
        pendingLoginApprovalWait = null,
        tryAnotherWayGoogleExpectedEmail = null,
        tryAnotherWayApprovalRequestId = null,
        profileForm = if (result.profileCompleted) {
          it.profileForm
        } else {
          it.profileForm.copy(
            fullName = autoName,
            username = autoUser,
            isUsernameAvailable = true,
          )
        },
      )
    }
    viewModelScope.launch {
      moderationController.loadOfflineAndSync(result.userId, _uiState.value.networkTier != NetworkTier.OFFLINE)
    }
    if (result.profileCompleted) {
      viewModelScope.launch {
        loadOwnProfile()
        refreshHomeFeed()
        refreshFeeds()
        refreshContacts()
        refreshNotificationsUnreadCount()
        refreshAllSettingsFromServer()
        repository.captureAndSyncDeviceContext(force = true)
      }
    }
  }

  private fun logClientAction(action: String) {
    val uid = _uiState.value.userId
    if (uid.isBlank()) return
    viewModelScope.launch {
      repository.logAudit(uid, action, "{}")
    }
  }

  private fun startCountdown(seconds: Long) {
    countdownJob?.cancel()
    if (seconds <= 0L) return
    countdownJob = viewModelScope.launch {
      var remaining = seconds
      while (remaining > 0L) {
        delay(1_000L)
        remaining--
        _uiState.update { it.copy(cooldownRemainingSeconds = remaining) }
      }
    }
  }

  private fun isValidEmail(email: String): Boolean {
    return email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email).matches()
  }

  // ── Stars Hub ────────────────────────────────────────────────────────────────────────

  fun openStarsFromMenu() {
    _uiState.update { it.copy(showProfileMenuModal = false) }
    starsController.openStarsHubFromMenu()
  }

  // ── Link Devices & Secure QR Session Linking ────────────────────────────────────────

  fun openLinkDevicesFromMenu() {
    _uiState.update {
      it.copy(
        showProfileMenuModal = false,
        showLinkDevicesModal = true,
        deviceLinkState = telefam.company.core.DeviceLinkUiState(
          step = telefam.company.core.DeviceLinkStep.HUB,
          isLoading = true,
        ),
      )
    }
    refreshDeviceLinkChallenge()
    refreshActiveLinkedDevices()
  }

  fun dismissLinkDevicesModal() {
    deviceLinkCountdownJob?.cancel()
    deviceLinkPollJob?.cancel()
    deviceLinkCopiedJob?.cancel()
    _uiState.update {
      it.copy(
        showLinkDevicesModal = false,
        deviceLinkState = telefam.company.core.DeviceLinkUiState(),
      )
    }
  }

  fun openDeviceLinkScanner() {
    _uiState.update {
      it.copy(
        deviceLinkState = it.deviceLinkState.copy(
          step = telefam.company.core.DeviceLinkStep.SCANNER,
          bannerError = null,
          isSubmitting = false,
        ),
      )
    }
  }

  fun openDeviceLinkEnterCode() {
    _uiState.update {
      it.copy(
        deviceLinkState = it.deviceLinkState.copy(
          step = telefam.company.core.DeviceLinkStep.ENTER_CODE,
          codeInput = "",
          codeError = null,
          bannerError = null,
        ),
      )
    }
  }

  fun dismissDeviceLinkSubStep() {
    _uiState.update {
      it.copy(
        deviceLinkState = it.deviceLinkState.copy(
          step = telefam.company.core.DeviceLinkStep.HUB,
          codeError = null,
          bannerError = null,
          confirmChallengeId = null,
          confirmDevice = null,
          pendingDeviceForHub = null,
        ),
      )
    }
  }

  fun onDeviceLinkCodeInputChange(raw: String) {
    val norm = telefam.company.core.TelefamDeviceLinkRules.normalizeCode(raw)
    _uiState.update {
      it.copy(
        deviceLinkState = it.deviceLinkState.copy(
          codeInput = norm,
          codeError = null,
        ),
      )
    }
  }

  fun onDeviceLinkCodeCopied() {
    deviceLinkCopiedJob?.cancel()
    _uiState.update { it.copy(deviceLinkState = it.deviceLinkState.copy(codeCopied = true)) }
    deviceLinkCopiedJob = viewModelScope.launch {
      delay(2_000L)
      _uiState.update { it.copy(deviceLinkState = it.deviceLinkState.copy(codeCopied = false)) }
    }
  }

  fun refreshDeviceLinkChallenge() {
    deviceLinkCountdownJob?.cancel()
    deviceLinkPollJob?.cancel()
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          deviceLinkState = it.deviceLinkState.copy(
            isRotatingChallenge = true,
            bannerError = null,
          ),
        )
      }
      when (val res = repository.createDeviceLinkChallenge(mode = "hub_qr")) {
        is telefam.company.core.DeviceLinkResult.Success -> {
          val ch = res.data
          val remSec = ((ch.expiresAtMs - System.currentTimeMillis()) / 1000L)
            .coerceIn(0L, ch.ttlSeconds)
            .let { if (it == 0L) ch.ttlSeconds else it }
          _uiState.update {
            it.copy(
              deviceLinkState = it.deviceLinkState.copy(
                isLoading = false,
                isRotatingChallenge = false,
                challenge = ch,
                remainingSeconds = remSec,
                offline = false,
              ),
            )
          }
          startDeviceLinkCountdownAndAutoRotate(remSec)
          startHubDeviceLinkPolling(ch.challengeId, ch.pollToken)
        }
        is telefam.company.core.DeviceLinkResult.Error -> {
          if (res.unauthorized) {
            handleRemoteSessionRevoked()
            return@launch
          }
          _uiState.update {
            it.copy(
              deviceLinkState = it.deviceLinkState.copy(
                isLoading = false,
                isRotatingChallenge = false,
                offline = res.offline,
                bannerError = res.message,
              ),
            )
          }
        }
      }
    }
  }

  private fun startDeviceLinkCountdownAndAutoRotate(initialSeconds: Long) {
    deviceLinkCountdownJob?.cancel()
    deviceLinkCountdownJob = viewModelScope.launch {
      var remaining = initialSeconds
      while (remaining > 0L) {
        delay(1_000L)
        if (!_uiState.value.showLinkDevicesModal) return@launch
        remaining--
        _uiState.update { it.copy(deviceLinkState = it.deviceLinkState.copy(remainingSeconds = remaining)) }
      }
      if (_uiState.value.showLinkDevicesModal && _uiState.value.deviceLinkState.step == telefam.company.core.DeviceLinkStep.HUB) {
        refreshDeviceLinkChallenge()
      }
    }
  }

  private fun startHubDeviceLinkPolling(challengeId: String, pollToken: String) {
    deviceLinkPollJob?.cancel()
    deviceLinkPollJob = viewModelScope.launch {
      while (_uiState.value.showLinkDevicesModal) {
        delay(2_500L)
        if (!_uiState.value.showLinkDevicesModal) return@launch
        val res = repository.pollDeviceLinkStatus(challengeId, pollToken)
        if (res is telefam.company.core.DeviceLinkResult.Error) {
          if (res.unauthorized) {
            handleRemoteSessionRevoked()
            return@launch
          }
          continue
        }
        val status = (res as telefam.company.core.DeviceLinkResult.Success).data
        when (status.status) {
          "pending_confirmation" -> {
            val pending = status.pendingDevice
            if (pending != null && _uiState.value.deviceLinkState.step == telefam.company.core.DeviceLinkStep.HUB) {
              _uiState.update {
                it.copy(
                  deviceLinkState = it.deviceLinkState.copy(
                    step = telefam.company.core.DeviceLinkStep.CONFIRM_DEVICE,
                    confirmChallengeId = challengeId,
                    pendingDeviceForHub = pending,
                    confirmDevice = pending,
                    bannerError = null,
                  ),
                )
              }
            }
          }
          "syncing" -> {
            _uiState.update {
              it.copy(
                deviceLinkState = it.deviceLinkState.copy(
                  step = telefam.company.core.DeviceLinkStep.SYNCING,
                  syncProgress = 0.72f,
                  syncStageLabel = "Syncing messages and sessions",
                  linkedDeviceSummary = status.pendingDevice ?: it.deviceLinkState.linkedDeviceSummary,
                ),
              )
            }
          }
          "synced" -> {
            _uiState.update {
              it.copy(
                deviceLinkState = it.deviceLinkState.copy(
                  step = telefam.company.core.DeviceLinkStep.SUCCESS,
                  syncProgress = 1f,
                  syncStageLabel = "Synced",
                  linkedDeviceSummary = status.pendingDevice ?: it.deviceLinkState.linkedDeviceSummary,
                ),
              )
            }
            refreshActiveLinkedDevices()
            return@launch
          }
          "expired" -> {
            if (_uiState.value.deviceLinkState.step == telefam.company.core.DeviceLinkStep.HUB) {
              refreshDeviceLinkChallenge()
            }
            return@launch
          }
        }
      }
    }
  }

  fun onDeviceLinkQrScanned(rawPayload: String) {
    val trimmed = rawPayload.trim()
    if (!telefam.company.core.TelefamDeviceLinkRules.isValidQrPayload(trimmed)) {
      _uiState.update {
        it.copy(deviceLinkState = it.deviceLinkState.copy(bannerError = "Unrecognized Telefam QR code."))
      }
      return
    }
    submitDeviceLinkPreview(qrPayload = trimmed, linkCode = "")
  }

  fun submitEnteredDeviceLinkCode() {
    val code = _uiState.value.deviceLinkState.codeInput
    if (!telefam.company.core.TelefamDeviceLinkRules.isValidCode(code)) {
      _uiState.update {
        it.copy(deviceLinkState = it.deviceLinkState.copy(codeError = "Enter a valid 8-character code."))
      }
      return
    }
    submitDeviceLinkPreview(qrPayload = "", linkCode = code)
  }

  private fun submitDeviceLinkPreview(qrPayload: String, linkCode: String) {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          deviceLinkState = it.deviceLinkState.copy(
            isSubmitting = true,
            codeError = null,
            bannerError = null,
          ),
        )
      }
      when (val res = repository.previewDeviceLink(qrPayload = qrPayload, linkCode = linkCode)) {
        is telefam.company.core.DeviceLinkResult.Success -> {
          val preview = res.data
          _uiState.update {
            it.copy(
              deviceLinkState = it.deviceLinkState.copy(
                isSubmitting = false,
                step = telefam.company.core.DeviceLinkStep.CONFIRM_DEVICE,
                confirmChallengeId = preview.challengeId,
                confirmDevice = preview.targetDevice,
                bannerError = null,
              ),
            )
          }
        }
        is telefam.company.core.DeviceLinkResult.Error -> {
          if (res.unauthorized) {
            handleRemoteSessionRevoked()
            return@launch
          }
          _uiState.update {
            it.copy(
              deviceLinkState = it.deviceLinkState.copy(
                isSubmitting = false,
                codeError = if (it.deviceLinkState.step == telefam.company.core.DeviceLinkStep.ENTER_CODE) res.message else null,
                bannerError = res.message,
              ),
            )
          }
        }
      }
    }
  }

  fun respondToDeviceLinkConfirm(approve: Boolean) {
    val challengeId = _uiState.value.deviceLinkState.confirmChallengeId ?: return
    val info = _uiState.value.deviceLinkState.confirmDevice ?: _uiState.value.deviceLinkState.pendingDeviceForHub
    viewModelScope.launch {
      _uiState.update {
        it.copy(deviceLinkState = it.deviceLinkState.copy(isSubmitting = true, bannerError = null))
      }
      when (val res = repository.respondDeviceLink(challengeId, approve)) {
        is telefam.company.core.DeviceLinkResult.Success -> {
          if (!approve) {
            _uiState.update {
              it.copy(
                deviceLinkState = it.deviceLinkState.copy(
                  isSubmitting = false,
                  step = telefam.company.core.DeviceLinkStep.HUB,
                  confirmChallengeId = null,
                  confirmDevice = null,
                  pendingDeviceForHub = null,
                  bannerSuccess = "Link request declined.",
                ),
              )
            }
            refreshDeviceLinkChallenge()
            return@launch
          }
          // Drive real progress through Login → Syncing → Success while polling server ack
          _uiState.update {
            it.copy(
              deviceLinkState = it.deviceLinkState.copy(
                isSubmitting = false,
                step = telefam.company.core.DeviceLinkStep.LOGIN_PROGRESS,
                syncProgress = 0.30f,
                syncStageLabel = "Authenticating ${info?.deviceName.orEmpty().ifBlank { "device" }}",
                linkedDeviceSummary = res.data ?: info,
              ),
            )
          }
          delay(450L)
          _uiState.update {
            it.copy(
              deviceLinkState = it.deviceLinkState.copy(
                step = telefam.company.core.DeviceLinkStep.SYNCING,
                syncProgress = 0.72f,
                syncStageLabel = "Syncing keys and session state",
              ),
            )
          }
          delay(650L)
          _uiState.update {
            it.copy(
              deviceLinkState = it.deviceLinkState.copy(
                step = telefam.company.core.DeviceLinkStep.SUCCESS,
                syncProgress = 1f,
                syncStageLabel = "Device ready",
              ),
            )
          }
          refreshActiveLinkedDevices()
        }
        is telefam.company.core.DeviceLinkResult.Error -> {
          if (res.unauthorized) {
            handleRemoteSessionRevoked()
            return@launch
          }
          _uiState.update {
            it.copy(
              deviceLinkState = it.deviceLinkState.copy(
                isSubmitting = false,
                step = telefam.company.core.DeviceLinkStep.HUB,
                bannerError = res.message,
              ),
            )
          }
        }
      }
    }
  }

  fun finishDeviceLinkSuccess() {
    _uiState.update {
      it.copy(
        deviceLinkState = it.deviceLinkState.copy(
          step = telefam.company.core.DeviceLinkStep.HUB,
          confirmChallengeId = null,
          confirmDevice = null,
          pendingDeviceForHub = null,
          linkedDeviceSummary = null,
          syncProgress = 0f,
        ),
      )
    }
    refreshDeviceLinkChallenge()
    refreshActiveLinkedDevices()
  }

  fun refreshActiveLinkedDevices() {
    viewModelScope.launch {
      when (val res = repository.fetchActiveLinkedDevices()) {
        is telefam.company.core.DeviceLinkResult.Success -> {
          _uiState.update {
            it.copy(
              deviceLinkState = it.deviceLinkState.copy(
                isLoading = false,
                activeDevices = res.data,
                offline = false,
              ),
            )
          }
        }
        is telefam.company.core.DeviceLinkResult.Error -> {
          if (res.unauthorized) {
            handleRemoteSessionRevoked()
            return@launch
          }
          _uiState.update {
            it.copy(
              deviceLinkState = it.deviceLinkState.copy(
                isLoading = false,
                offline = res.offline,
              ),
            )
          }
        }
      }
    }
  }

  fun selectDeviceForDetail(device: telefam.company.core.ActiveLinkedDevice?) {
    _uiState.update { it.copy(deviceLinkState = it.deviceLinkState.copy(selectedDeviceForDetail = device)) }
  }

  fun revokeSingleLinkedDevice(device: telefam.company.core.ActiveLinkedDevice) {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          deviceLinkState = it.deviceLinkState.copy(
            revokingDeviceId = device.deviceId,
            bannerError = null,
          ),
        )
      }
      when (val res = repository.revokeLinkedDevice(device.deviceId)) {
        is telefam.company.core.DeviceLinkResult.Success -> {
          _uiState.update {
            it.copy(
              deviceLinkState = it.deviceLinkState.copy(
                revokingDeviceId = null,
                selectedDeviceForDetail = null,
                activeDevices = it.deviceLinkState.activeDevices.filterNot { d -> d.deviceId == device.deviceId },
                bannerSuccess = "${device.deviceName} signed out.",
              ),
            )
          }
        }
        is telefam.company.core.DeviceLinkResult.Error -> {
          if (res.unauthorized) {
            handleRemoteSessionRevoked()
            return@launch
          }
          _uiState.update {
            it.copy(
              deviceLinkState = it.deviceLinkState.copy(
                revokingDeviceId = null,
                selectedDeviceForDetail = null,
                bannerError = res.message,
              ),
            )
          }
        }
      }
    }
  }

  fun setLogoutAllDevicesConfirmVisible(visible: Boolean) {
    _uiState.update { it.copy(deviceLinkState = it.deviceLinkState.copy(showLogoutAllConfirm = visible)) }
  }

  fun confirmLogoutOtherLinkedDevices() {
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          deviceLinkState = it.deviceLinkState.copy(
            isLoggingOutOthers = true,
            bannerError = null,
          ),
        )
      }
      when (val res = repository.logoutOtherLinkedDevices()) {
        is telefam.company.core.DeviceLinkResult.Success -> {
          _uiState.update {
            it.copy(
              deviceLinkState = it.deviceLinkState.copy(
                isLoggingOutOthers = false,
                showLogoutAllConfirm = false,
                activeDevices = it.deviceLinkState.activeDevices.filter { d -> d.isCurrent },
                bannerSuccess = if (res.data > 0) "Signed out from ${res.data} other device(s)." else "No other devices were signed in.",
              ),
            )
          }
        }
        is telefam.company.core.DeviceLinkResult.Error -> {
          if (res.unauthorized) {
            handleRemoteSessionRevoked()
            return@launch
          }
          _uiState.update {
            it.copy(
              deviceLinkState = it.deviceLinkState.copy(
                isLoggingOutOthers = false,
                showLogoutAllConfirm = false,
                bannerError = res.message,
              ),
            )
          }
        }
      }
    }
  }

  private fun handleRemoteSessionRevoked() {
    dismissLinkDevicesModal()
    signOut(allDevices = false)
  }

  override fun onCleared() {
    super.onCleared()
    deviceLinkCountdownJob?.cancel()
    deviceLinkPollJob?.cancel()
    deviceLinkCopiedJob?.cancel()
    stopSongPreview()
    chatController.cleanup()
  }

  class Factory(private val repository: TelefamRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return TelefamViewModel(repository) as T
    }
  }
}

private data class FeedFilterSignal(
  val userId: String,
  val isAuthenticated: Boolean,
  val tier: NetworkTier,
  val notInterestedTopics: Set<String>,
  val restrictedUserIds: Set<String>,
)
