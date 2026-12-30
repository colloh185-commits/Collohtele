package telefam.company

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response
import telefam.company.data.network.AppealPhoneOtpRequestDto
import telefam.company.data.network.AppealPhoneOtpResponseDto
import telefam.company.data.network.AppealPhoneVerifyDto
import telefam.company.data.network.AppealPhoneVerifyResponseDto
import telefam.company.data.network.AppealSubmitResponseDto
import telefam.company.data.network.AppVersionResponseDto
import telefam.company.data.network.DashboardOverviewResponseDto
import telefam.company.data.network.DashboardPostInsightsResponseDto
import telefam.company.data.network.DashboardPostsPageResponseDto
import telefam.company.data.network.ActiveSubscriptionDto
import telefam.company.data.network.CreateSubscriptionCheckoutRequestDto
import telefam.company.data.network.CreatorPublicPlansResponseDto
import telefam.company.data.network.DashboardTimeseriesResponseDto
import telefam.company.data.network.MySubscriptionsResponseDto
import telefam.company.data.network.SubscribersPageResponseDto
import telefam.company.data.network.SubscriptionAnalyticsResponseDto
import telefam.company.data.network.SubscriptionCheckoutIntentResponseDto
import telefam.company.data.network.SubscriptionIntentStatusResponseDto
import telefam.company.data.network.SubscriptionOwnerHubResponseDto
import telefam.company.data.network.UpdateSubscriptionGoalRequestDto
import telefam.company.data.network.CampaignAnalyticsResponseDto
import telefam.company.data.network.CampaignCheckoutRequestDto
import telefam.company.data.network.CampaignDto
import telefam.company.data.network.CampaignIntentStatusResponseDto
import telefam.company.data.network.CampaignListResponseDto
import telefam.company.data.network.CampaignPaymentIntentDto
import telefam.company.data.network.CampaignQuoteRequestDto
import telefam.company.data.network.CampaignQuoteResponseDto
import telefam.company.data.network.CampaignSubmissionsResponseDto
import telefam.company.data.network.CampaignTiersResponseDto
import telefam.company.data.network.CreateSeriesRequestDto
import telefam.company.data.network.CreatorSeriesDto
import telefam.company.data.network.SaveCampaignRequestDto
import telefam.company.data.network.SeriesListResponseDto
import telefam.company.data.network.BatchVerificationBadgesResponseDto
import telefam.company.data.network.StartVerificationRequestDto
import telefam.company.data.network.SubmitVerificationDocsRequestDto
import telefam.company.data.network.SubmitVerificationDocsResponseDto
import telefam.company.data.network.UserVerificationStateDto
import telefam.company.data.network.VerificationApplicationDto
import telefam.company.data.network.VerificationCheckoutRequestDto
import telefam.company.data.network.VerificationIntentStatusResponseDto
import telefam.company.data.network.VerificationOverviewResponseDto
import telefam.company.data.network.VerificationPaymentIntentDto
import telefam.company.data.network.LivenessChallengeResponseDto
import telefam.company.data.network.LivenessStartRequestDto
import telefam.company.data.network.LivenessStepResultDto
import telefam.company.data.network.ModerationSnapshotDto
import telefam.company.data.network.AuditEventDto
import telefam.company.data.network.AuthSessionResponseDto
import telefam.company.data.network.BatchConversationActionRequestDto
import telefam.company.data.network.CallActionRequestDto
import telefam.company.data.network.CallSignalRequestDto
import telefam.company.data.network.ChatCallResponseDto
import telefam.company.data.network.ChatConversationsResponseDto
import telefam.company.data.network.ChatGlobalSearchResponseDto
import telefam.company.data.network.ChatMessageSingleResponseDto
import telefam.company.data.network.ChatMessagesListResponseDto
import telefam.company.data.network.ChatPrivacyResponseDto
import telefam.company.data.network.ChatPrivacySettingsDto
import telefam.company.data.network.ChatReceiptRequestDto
import telefam.company.data.network.ChatTypingRequestDto
import telefam.company.data.network.CommentMediaUploadResponseDto
import telefam.company.data.network.CommentMutationResponseDto
import telefam.company.data.network.CommentRepliesResponseDto
import telefam.company.data.network.CommentTranslateResponseDto
import telefam.company.data.network.CommentsPageResponseDto
import telefam.company.data.network.ContactActionDto
import telefam.company.data.network.ContactSyncBatchRequestDto
import telefam.company.data.network.ContactsPageResponseDto
import telefam.company.data.network.ContentPreferencesDto
import telefam.company.data.network.CreateCommentRequestDto
import telefam.company.data.network.CreatePostRequestDto
import telefam.company.data.network.CreatePostResponseDto
import telefam.company.data.network.CreateStarCheckoutRequestDto
import telefam.company.data.network.CreateStarCheckoutResponseDto
import telefam.company.data.network.DeviceContextTelemetryDto
import telefam.company.data.network.DeviceContextTelemetryResponseDto
import telefam.company.data.network.E2eeKeyBundleResponseDto
import telefam.company.data.network.E2eeKeyBundleUploadDto
import telefam.company.data.network.EditChatMessageRequestDto
import telefam.company.data.network.EditCommentRequestDto
import telefam.company.data.network.FaqListResponseDto
import telefam.company.data.network.FeedInteractionBatchRequestDto
import telefam.company.data.network.FeedInteractionRequestDto
import telefam.company.data.network.FeedInteractionResponseDto
import telefam.company.data.network.FeedPageResponseDto
import telefam.company.data.network.FeedSearchResponseDto
import telefam.company.data.network.FollowMutationResponseDto
import telefam.company.data.network.GenericSuccessDto
import telefam.company.data.network.GiflyGreetingResponseDto
import telefam.company.data.network.GiflySearchResponseDto
import telefam.company.data.network.HashtagsSearchResponseDto
import telefam.company.data.network.LegalDocumentsResponseDto
import telefam.company.data.network.LoginApprovalStatusResponseDto
import telefam.company.data.network.LogoutRequestDto
import telefam.company.data.network.ManualSyncRequestDto
import telefam.company.data.network.ManualSyncResponseDto
import telefam.company.data.network.MarkNotificationsReadRequestDto
import telefam.company.data.network.MarkNotificationsReadResponseDto
import telefam.company.data.network.MediaUploadResponseDto
import telefam.company.data.network.NotificationSettingsDto
import telefam.company.data.network.NotificationsPageResponseDto
import telefam.company.data.network.OAuthDto
import telefam.company.data.network.OpenDirectConversationResponseDto
import telefam.company.data.network.PendingLoginRequestsResponseDto
import telefam.company.data.network.PostTranslateRequestDto
import telefam.company.data.network.PostTranslateResponseDto
import telefam.company.data.network.PrivacySettingsDto
import telefam.company.data.network.ProblemReportRequestDto
import telefam.company.data.network.ProblemReportResponseDto
import telefam.company.data.network.ProfileBackgroundAttachDto
import telefam.company.data.network.ProfileBackgroundListResponseDto
import telefam.company.data.network.ProfileBackgroundReorderDto
import telefam.company.data.network.ProfileBackgroundUploadResponseDto
import telefam.company.data.network.ProfileSetupDto
import telefam.company.data.network.ProfileUpdateRequestDto
import telefam.company.data.network.ProfileUpdateResponseDto
import telefam.company.data.network.RecordSecurityFlagRequestDto
import telefam.company.data.network.RefreshTokenDto
import telefam.company.data.network.ReportCommentRequestDto
import telefam.company.data.network.RequestOtpDto
import telefam.company.data.network.RequestOtpResponseDto
import telefam.company.data.network.RespondLoginRequestDto
import telefam.company.data.network.RespondLoginRequestResponseDto
import telefam.company.data.network.RestrictedAccountsResponseDto
import telefam.company.data.network.SecurityFlagResponseDto
import telefam.company.data.network.SecurityFlagsListResponseDto
import telefam.company.data.network.SendChatMessageRequestDto
import telefam.company.data.network.SendStarGiftRequestDto
import telefam.company.data.network.SendStarGiftResponseDto
import telefam.company.data.network.SettingsBundleResponseDto
import telefam.company.data.network.SongsSearchResponseDto
import telefam.company.data.network.StarSummaryResponseDto
import telefam.company.data.network.StartChatCallRequestDto
import telefam.company.data.network.SupportTicketsResponseDto
import telefam.company.data.network.SyncBatchRequestDto
import telefam.company.data.network.SyncBatchResponseDto
import telefam.company.data.network.SyncPreferencesDto
import telefam.company.data.network.SyncSettingsResponseDto
import telefam.company.data.network.SystemStatusResponseDto
import telefam.company.data.network.TelefamApiService
import telefam.company.data.network.ToggleCommentBoolDto
import telefam.company.data.network.TranslateCommentRequestDto
import telefam.company.data.network.UpdateChatThemeRequestDto
import telefam.company.data.network.UpdatePostRequestDto
import telefam.company.data.network.UserBlockResponseDto
import telefam.company.data.network.UserConnectionsResponseDto
import telefam.company.data.network.UserMuteResponseDto
import telefam.company.data.network.UserProfileResponseDto
import telefam.company.data.network.UserReportRequestDto
import telefam.company.data.network.UserReportResponseDto
import telefam.company.data.network.UsernameCheckResponseDto
import telefam.company.data.network.VerifyLinkDto
import telefam.company.data.network.VerifyOtpDto
import telefam.company.data.network.VerifyStarPaymentRequestDto
import telefam.company.data.network.VerifyStarPaymentResponseDto
import telefam.company.data.network.ActiveLinkedDevicesResponseDto
import telefam.company.data.network.CreateDeviceLinkChallengeRequestDto
import telefam.company.data.network.CreateDeviceLinkChallengeResponseDto
import telefam.company.data.network.DeviceLinkDeviceInfoDto
import telefam.company.data.network.DeviceLinkPreviewRequestDto
import telefam.company.data.network.DeviceLinkPreviewResponseDto
import telefam.company.data.network.DeviceLinkRespondRequestDto
import telefam.company.data.network.DeviceLinkRespondResponseDto
import telefam.company.data.network.DeviceLinkStatusResponseDto
import telefam.company.data.network.DeviceLinkSyncAckRequestDto
import telefam.company.data.network.DeviceLinkSyncAckResponseDto
import telefam.company.data.network.RevokeDeviceResponseDto
import telefam.company.data.network.ViewOnceOpenResponseDto
import telefam.company.data.network.VoiceMediaUploadResponseDto

abstract class AbstractTestChatApiStub : TelefamApiService {
  override suspend fun requestOtp(
    deviceFingerprint: String,
    ipFingerprint: String,
    body: RequestOtpDto,
  ): Response<RequestOtpResponseDto> = Response.success(RequestOtpResponseDto(success = true))

  override suspend fun verifyOtp(
    deviceFingerprint: String,
    ipFingerprint: String,
    body: VerifyOtpDto,
  ): Response<AuthSessionResponseDto> = Response.success(AuthSessionResponseDto(success = true))

  override suspend fun verifyLink(
    deviceFingerprint: String,
    ipFingerprint: String,
    body: VerifyLinkDto,
  ): Response<AuthSessionResponseDto> = Response.success(AuthSessionResponseDto(success = true))

  override suspend fun refreshToken(
    deviceFingerprint: String,
    body: RefreshTokenDto,
  ): Response<AuthSessionResponseDto> = Response.success(AuthSessionResponseDto(success = true))

  override suspend fun verifyGoogleOAuth(
    deviceFingerprint: String,
    ipFingerprint: String,
    body: OAuthDto,
  ): Response<AuthSessionResponseDto> = Response.success(AuthSessionResponseDto(success = true))

  override suspend fun getPendingLoginRequests(
    bearer: String,
    deviceFingerprint: String,
  ): Response<PendingLoginRequestsResponseDto> = Response.success(PendingLoginRequestsResponseDto(success = true))

  override suspend fun getLoginRequestStatus(
    deviceFingerprint: String,
    pollToken: String,
    requestId: String,
  ): Response<LoginApprovalStatusResponseDto> = Response.success(LoginApprovalStatusResponseDto(success = true))

  override suspend fun respondToLoginRequest(
    bearer: String,
    deviceFingerprint: String,
    requestId: String,
    body: RespondLoginRequestDto,
  ): Response<RespondLoginRequestResponseDto> = Response.success(RespondLoginRequestResponseDto(success = true))

  override suspend fun syncDeviceContext(
    bearer: String,
    deviceFingerprint: String,
    body: DeviceContextTelemetryDto,
  ): Response<DeviceContextTelemetryResponseDto> = Response.success(DeviceContextTelemetryResponseDto(success = true))

  override suspend fun checkUsername(username: String): Response<UsernameCheckResponseDto> =
    Response.success(UsernameCheckResponseDto(available = true))

  override suspend fun uploadAvatar(
    bearer: String,
    deviceFingerprint: String,
    cropCenterX: Float,
    cropCenterY: Float,
    cropScale: Float,
    imageBody: RequestBody,
  ): Response<MediaUploadResponseDto> = Response.success(MediaUploadResponseDto(success = true))

  override suspend fun uploadProfileBackground(
    bearer: String,
    deviceFingerprint: String,
    imageBody: RequestBody,
  ): Response<ProfileBackgroundUploadResponseDto> = Response.success(ProfileBackgroundUploadResponseDto(success = true))

  override suspend fun uploadPostPhoto(
    bearer: String,
    deviceFingerprint: String,
    imageBody: RequestBody,
  ): Response<MediaUploadResponseDto> = Response.success(MediaUploadResponseDto(success = true))

  override suspend fun uploadPostVideo(
    bearer: String,
    deviceFingerprint: String,
    frameHashesCsv: String,
    durationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    width: Int,
    height: Int,
    videoPart: MultipartBody.Part,
    thumbnailPart: MultipartBody.Part?,
  ): Response<MediaUploadResponseDto> = Response.success(MediaUploadResponseDto(success = true))

  override suspend fun searchSongs(
    bearer: String,
    deviceFingerprint: String,
    query: String,
  ): Response<SongsSearchResponseDto> = Response.success(SongsSearchResponseDto(success = true))

  override suspend fun searchHashtags(
    bearer: String,
    deviceFingerprint: String,
    query: String,
  ): Response<HashtagsSearchResponseDto> = Response.success(HashtagsSearchResponseDto(success = true))

  override suspend fun createPost(
    bearer: String,
    deviceFingerprint: String,
    body: CreatePostRequestDto,
  ): Response<CreatePostResponseDto> = Response.success(CreatePostResponseDto(success = true))

  override suspend fun updatePost(
    bearer: String,
    deviceFingerprint: String,
    postId: String,
    body: UpdatePostRequestDto,
  ): Response<CreatePostResponseDto> = Response.success(CreatePostResponseDto(success = true))

  override suspend fun deletePost(
    bearer: String,
    deviceFingerprint: String,
    postId: String,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun initChunkedUpload(
    bearer: String,
    deviceFingerprint: String,
    body: telefam.company.data.network.InitChunkedUploadRequestDto,
  ): Response<telefam.company.data.network.InitChunkedUploadResponseDto> =
    Response.success(telefam.company.data.network.InitChunkedUploadResponseDto(success = true))

  override suspend fun uploadPostChunk(
    bearer: String,
    deviceFingerprint: String,
    chunkSha256: String,
    uploadId: String,
    chunkIndex: Int,
    chunkBody: RequestBody,
  ): Response<telefam.company.data.network.UploadChunkResponseDto> =
    Response.success(telefam.company.data.network.UploadChunkResponseDto(success = true))

  override suspend fun completeChunkedUpload(
    bearer: String,
    deviceFingerprint: String,
    uploadId: String,
    body: telefam.company.data.network.CompleteChunkedUploadRequestDto,
  ): Response<telefam.company.data.network.CompleteChunkedUploadResponseDto> =
    Response.success(telefam.company.data.network.CompleteChunkedUploadResponseDto(success = true))

  override suspend fun cancelChunkedUpload(
    bearer: String,
    deviceFingerprint: String,
    uploadId: String,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun submitDuplicateClaimAction(
    bearer: String,
    deviceFingerprint: String,
    claimId: String,
    body: telefam.company.data.network.DuplicateClaimActionRequestDto,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun submitContentAppeal(
    bearer: String,
    deviceFingerprint: String,
    body: telefam.company.data.network.ContentAppealRequestDto,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun getFeeds(
    bearer: String,
    deviceFingerprint: String,
    tab: String,
    page: Int,
    pageSize: Int,
  ): Response<FeedPageResponseDto> = Response.success(FeedPageResponseDto(success = true))

  override suspend fun getFeedsWithModeGroup(
    bearer: String,
    deviceFingerprint: String,
    tab: String,
    page: Int,
    pageSize: Int,
    modeGroup: String,
  ): Response<FeedPageResponseDto> {
    val delegated = getFeeds(bearer, deviceFingerprint, tab, page, pageSize)
    val body = delegated.body() ?: return delegated
    val filtered = when (modeGroup.lowercase()) {
      "home" -> body.items.filter { !it.mode.equals("video", ignoreCase = true) }
      "reels" -> body.items.filter { it.mode.equals("video", ignoreCase = true) }
      else -> body.items
    }
    return Response.success(body.copy(items = filtered))
  }

  override suspend fun searchFeeds(
    bearer: String,
    deviceFingerprint: String,
    query: String,
    shortcut: String,
    page: Int,
    pageSize: Int,
  ): Response<FeedSearchResponseDto> = Response.success(FeedSearchResponseDto(success = true))

  override suspend fun searchFeedsWithModeGroup(
    bearer: String,
    deviceFingerprint: String,
    query: String,
    shortcut: String,
    page: Int,
    pageSize: Int,
    modeGroup: String,
  ): Response<FeedSearchResponseDto> {
    val delegated = searchFeeds(bearer, deviceFingerprint, query, shortcut, page, pageSize)
    val body = delegated.body() ?: return delegated
    val filtered = when (modeGroup.lowercase()) {
      "home" -> body.items.filter { !it.mode.equals("video", ignoreCase = true) }
      "reels" -> body.items.filter { it.mode.equals("video", ignoreCase = true) }
      else -> body.items
    }
    return Response.success(body.copy(items = filtered))
  }

  override suspend fun translatePost(
    bearer: String,
    deviceFingerprint: String,
    postId: String,
    body: PostTranslateRequestDto,
  ): Response<PostTranslateResponseDto> = Response.success(
    PostTranslateResponseDto(
      success = true,
      postId = postId,
      targetLang = body.targetLang,
      sourceLang = "auto",
      detectedLang = "auto",
      originalText = "",
      translatedText = "",
      cached = false,
    ),
  )

  override suspend fun getNotifications(
    bearer: String,
    deviceFingerprint: String,
    page: Int,
    pageSize: Int,
    filter: String,
  ): Response<NotificationsPageResponseDto> = Response.success(NotificationsPageResponseDto(success = true))

  override suspend fun markNotificationsRead(
    bearer: String,
    deviceFingerprint: String,
    body: MarkNotificationsReadRequestDto,
  ): Response<MarkNotificationsReadResponseDto> = Response.success(MarkNotificationsReadResponseDto(success = true, unreadCount = 0))

  override suspend fun clearNotifications(
    bearer: String,
    deviceFingerprint: String,
  ): Response<telefam.company.data.network.ClearNotificationsResponseDto> =
    Response.success(telefam.company.data.network.ClearNotificationsResponseDto(success = true))

  override suspend fun registerPushToken(
    bearer: String,
    deviceFingerprint: String,
    body: telefam.company.data.network.RegisterPushTokenRequestDto,
  ): Response<telefam.company.data.network.RegisterPushTokenResponseDto> =
    Response.success(telefam.company.data.network.RegisterPushTokenResponseDto(success = true))

  override suspend fun revokePushToken(
    bearer: String,
    deviceFingerprint: String,
    deviceId: String,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun getMatchClaim(
    bearer: String,
    deviceFingerprint: String,
    claimId: String,
  ): Response<telefam.company.data.network.MatchClaimResponseDto> =
    Response.success(telefam.company.data.network.MatchClaimResponseDto(success = true))

  override suspend fun submitMatchAppeal(
    bearer: String,
    deviceFingerprint: String,
    claimId: String,
    body: telefam.company.data.network.MatchAppealRequestDto,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun interactFeed(
    bearer: String,
    deviceFingerprint: String,
    body: FeedInteractionRequestDto,
  ): Response<FeedInteractionResponseDto> = Response.success(FeedInteractionResponseDto(success = true))

  override suspend fun interactFeedBatch(
    bearer: String,
    deviceFingerprint: String,
    body: FeedInteractionBatchRequestDto,
  ): Response<SyncBatchResponseDto> = Response.success(SyncBatchResponseDto(success = true))

  override suspend fun setupProfile(
    bearer: String,
    deviceFingerprint: String,
    body: ProfileSetupDto,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun updateProfile(
    bearer: String,
    deviceFingerprint: String,
    body: ProfileUpdateRequestDto,
  ): Response<ProfileUpdateResponseDto> = Response.success(ProfileUpdateResponseDto(success = true))

  override suspend fun attachProfileBackground(
    bearer: String,
    deviceFingerprint: String,
    body: ProfileBackgroundAttachDto,
  ): Response<ProfileBackgroundListResponseDto> = Response.success(ProfileBackgroundListResponseDto(success = true))

  override suspend fun reorderProfileBackgrounds(
    bearer: String,
    deviceFingerprint: String,
    body: ProfileBackgroundReorderDto,
  ): Response<ProfileBackgroundListResponseDto> = Response.success(ProfileBackgroundListResponseDto(success = true))

  override suspend fun deleteProfileBackground(
    bearer: String,
    deviceFingerprint: String,
    mediaId: String,
  ): Response<ProfileBackgroundListResponseDto> = Response.success(ProfileBackgroundListResponseDto(success = true))

  override suspend fun recordAuditEvent(
    bearer: String,
    deviceFingerprint: String,
    body: AuditEventDto,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun syncBatch(
    bearer: String,
    deviceFingerprint: String,
    body: SyncBatchRequestDto,
  ): Response<SyncBatchResponseDto> = Response.success(SyncBatchResponseDto(success = true))

  override suspend fun listContacts(
    bearer: String,
    deviceFingerprint: String,
    filter: String,
    query: String,
    page: Int,
    pageSize: Int,
  ): Response<ContactsPageResponseDto> = Response.success(ContactsPageResponseDto(success = true))

  override suspend fun followContact(
    bearer: String,
    deviceFingerprint: String,
    body: ContactActionDto,
  ): Response<FollowMutationResponseDto> = Response.success(FollowMutationResponseDto(success = true))

  override suspend fun unfollowContact(
    bearer: String,
    deviceFingerprint: String,
    body: ContactActionDto,
  ): Response<FollowMutationResponseDto> = Response.success(FollowMutationResponseDto(success = true))

  override suspend fun syncContactActions(
    bearer: String,
    deviceFingerprint: String,
    body: ContactSyncBatchRequestDto,
  ): Response<SyncBatchResponseDto> = Response.success(SyncBatchResponseDto(success = true))

  override suspend fun getUserProfile(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
  ): Response<UserProfileResponseDto> = Response.success(UserProfileResponseDto(success = true, userId = userId))

  override suspend fun getUserConnections(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
    type: String,
    page: Int,
    pageSize: Int,
  ): Response<UserConnectionsResponseDto> = Response.success(UserConnectionsResponseDto(success = true))

  override suspend fun getUserFollowers(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
    page: Int,
    pageSize: Int,
  ): Response<UserConnectionsResponseDto> = Response.success(UserConnectionsResponseDto(success = true))

  override suspend fun getUserFollowing(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
    page: Int,
    pageSize: Int,
  ): Response<UserConnectionsResponseDto> = Response.success(UserConnectionsResponseDto(success = true))

  override suspend fun blockUser(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
  ): Response<UserBlockResponseDto> = Response.success(UserBlockResponseDto(success = true, targetUserId = userId))

  override suspend fun unblockUser(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
  ): Response<UserBlockResponseDto> = Response.success(UserBlockResponseDto(success = true, targetUserId = userId))

  override suspend fun reportUser(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
    body: UserReportRequestDto,
  ): Response<UserReportResponseDto> = Response.success(UserReportResponseDto(success = true, targetUserId = userId))

  override suspend fun muteUser(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
  ): Response<UserMuteResponseDto> = Response.success(UserMuteResponseDto(success = true, userId = userId))

  override suspend fun unmuteUser(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
  ): Response<UserMuteResponseDto> = Response.success(UserMuteResponseDto(success = true, userId = userId))

  override suspend fun getSettings(
    bearer: String,
    deviceFingerprint: String,
  ): Response<SettingsBundleResponseDto> = Response.success(SettingsBundleResponseDto(success = true))

  override suspend fun updatePrivacySettings(
    bearer: String,
    deviceFingerprint: String,
    body: PrivacySettingsDto,
  ): Response<SettingsBundleResponseDto> = Response.success(SettingsBundleResponseDto(success = true))

  override suspend fun updateNotificationSettings(
    bearer: String,
    deviceFingerprint: String,
    body: NotificationSettingsDto,
  ): Response<SettingsBundleResponseDto> = Response.success(SettingsBundleResponseDto(success = true))

  override suspend fun updateContentPreferences(
    bearer: String,
    deviceFingerprint: String,
    body: ContentPreferencesDto,
  ): Response<SettingsBundleResponseDto> = Response.success(SettingsBundleResponseDto(success = true))

  override suspend fun listBlockedAccounts(
    bearer: String,
    deviceFingerprint: String,
    query: String,
  ): Response<RestrictedAccountsResponseDto> = Response.success(RestrictedAccountsResponseDto(success = true))

  override suspend fun listMutedAccounts(
    bearer: String,
    deviceFingerprint: String,
    query: String,
  ): Response<RestrictedAccountsResponseDto> = Response.success(RestrictedAccountsResponseDto(success = true))

  override suspend fun submitProblemReport(
    bearer: String,
    deviceFingerprint: String,
    body: ProblemReportRequestDto,
  ): Response<ProblemReportResponseDto> = Response.success(ProblemReportResponseDto(success = true))

  override suspend fun listSupportTickets(
    bearer: String,
    deviceFingerprint: String,
  ): Response<SupportTicketsResponseDto> = Response.success(SupportTicketsResponseDto(success = true))

  override suspend fun searchFaqs(
    bearer: String,
    deviceFingerprint: String,
    query: String,
  ): Response<FaqListResponseDto> = Response.success(FaqListResponseDto(success = true))

  override suspend fun getSystemStatus(
    bearer: String,
    deviceFingerprint: String,
  ): Response<SystemStatusResponseDto> = Response.success(SystemStatusResponseDto(success = true))

  override suspend fun getLegalDocuments(
    bearer: String,
    deviceFingerprint: String,
  ): Response<LegalDocumentsResponseDto> = Response.success(LegalDocumentsResponseDto(success = true))

  override suspend fun checkAppVersion(
    bearer: String,
    deviceFingerprint: String,
    version: String,
  ): Response<AppVersionResponseDto> = Response.success(AppVersionResponseDto(success = true))

  override suspend fun logout(
    bearer: String,
    deviceFingerprint: String,
    body: LogoutRequestDto,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun getChatPrivacy(
    bearer: String,
    deviceFingerprint: String,
  ): Response<ChatPrivacyResponseDto> = Response.success(ChatPrivacyResponseDto(success = true))

  override suspend fun updateChatPrivacy(
    bearer: String,
    deviceFingerprint: String,
    body: ChatPrivacySettingsDto,
  ): Response<ChatPrivacyResponseDto> = Response.success(ChatPrivacyResponseDto(success = true))

  override suspend fun updateChatTheme(
    bearer: String,
    deviceFingerprint: String,
    body: UpdateChatThemeRequestDto,
  ): Response<ChatPrivacyResponseDto> = Response.success(ChatPrivacyResponseDto(success = true))

  override suspend fun getSyncSettings(
    bearer: String,
    deviceFingerprint: String,
  ): Response<SyncSettingsResponseDto> = Response.success(SyncSettingsResponseDto(success = true))

  override suspend fun updateSyncSettings(
    bearer: String,
    deviceFingerprint: String,
    body: SyncPreferencesDto,
  ): Response<SyncSettingsResponseDto> = Response.success(SyncSettingsResponseDto(success = true))

  override suspend fun syncNow(
    bearer: String,
    deviceFingerprint: String,
    body: ManualSyncRequestDto,
  ): Response<ManualSyncResponseDto> = Response.success(ManualSyncResponseDto(success = true))

  override suspend fun downloadMedia(url: String): Response<ResponseBody> =
    Response.success(ByteArray(0).toResponseBody("application/octet-stream".toMediaType()))

  override suspend fun uploadE2eeKeys(
    bearer: String,
    deviceFingerprint: String,
    body: E2eeKeyBundleUploadDto,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun fetchPeerE2eeKeys(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
  ): Response<E2eeKeyBundleResponseDto> = Response.success(E2eeKeyBundleResponseDto(success = true, userId = userId))

  override suspend fun listChatConversations(
    bearer: String,
    deviceFingerprint: String,
    archived: Boolean,
  ): Response<ChatConversationsResponseDto> = Response.success(ChatConversationsResponseDto(success = true))

  override suspend fun listMessageRequests(
    bearer: String,
    deviceFingerprint: String,
  ): Response<telefam.company.data.network.MessageRequestsResponseDto> =
    Response.success(telefam.company.data.network.MessageRequestsResponseDto(success = true))

  override suspend fun acceptMessageRequest(
    bearer: String,
    deviceFingerprint: String,
    conversationId: String,
  ): Response<telefam.company.data.network.MessageRequestActionResponseDto> =
    Response.success(telefam.company.data.network.MessageRequestActionResponseDto(success = true))

  override suspend fun declineMessageRequest(
    bearer: String,
    deviceFingerprint: String,
    conversationId: String,
  ): Response<telefam.company.data.network.MessageRequestActionResponseDto> =
    Response.success(telefam.company.data.network.MessageRequestActionResponseDto(success = true))

  override suspend fun blockMessageRequest(
    bearer: String,
    deviceFingerprint: String,
    conversationId: String,
  ): Response<telefam.company.data.network.MessageRequestActionResponseDto> =
    Response.success(telefam.company.data.network.MessageRequestActionResponseDto(success = true))

  override suspend fun openDirectConversation(
    bearer: String,
    deviceFingerprint: String,
    userId: String,
  ): Response<OpenDirectConversationResponseDto> = Response.success(OpenDirectConversationResponseDto(success = true))

  override suspend fun batchConversationAction(
    bearer: String,
    deviceFingerprint: String,
    body: BatchConversationActionRequestDto,
  ): Response<ChatConversationsResponseDto> = Response.success(ChatConversationsResponseDto(success = true))

  override suspend fun listChatMessages(
    bearer: String,
    deviceFingerprint: String,
    conversationId: String,
    sinceMs: Long?,
  ): Response<ChatMessagesListResponseDto> = Response.success(ChatMessagesListResponseDto(success = true))

  override suspend fun sendChatMessage(
    bearer: String,
    deviceFingerprint: String,
    conversationId: String,
    body: SendChatMessageRequestDto,
  ): Response<ChatMessageSingleResponseDto> = Response.success(ChatMessageSingleResponseDto(success = true))

  override suspend fun editChatMessage(
    bearer: String,
    deviceFingerprint: String,
    messageId: String,
    body: EditChatMessageRequestDto,
  ): Response<ChatMessageSingleResponseDto> = Response.success(ChatMessageSingleResponseDto(success = true))

  override suspend fun deleteChatMessage(
    bearer: String,
    deviceFingerprint: String,
    messageId: String,
    mode: String,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun sendChatReceipt(
    bearer: String,
    deviceFingerprint: String,
    messageId: String,
    body: ChatReceiptRequestDto,
  ): Response<ChatMessageSingleResponseDto> = Response.success(ChatMessageSingleResponseDto(success = true))

  override suspend fun openViewOnceVoice(
    bearer: String,
    deviceFingerprint: String,
    messageId: String,
  ): Response<ViewOnceOpenResponseDto> = Response.success(ViewOnceOpenResponseDto(success = true))

  override suspend fun consumeViewOnceVoice(
    bearer: String,
    deviceFingerprint: String,
    messageId: String,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun uploadVoiceMedia(
    bearer: String,
    deviceFingerprint: String,
    conversationId: RequestBody,
    durationMs: RequestBody,
    viewOnce: RequestBody,
    file: MultipartBody.Part,
  ): Response<VoiceMediaUploadResponseDto> = Response.success(VoiceMediaUploadResponseDto(success = true))

  override suspend fun recordSecurityFlag(
    bearer: String,
    deviceFingerprint: String,
    conversationId: String,
    body: RecordSecurityFlagRequestDto,
  ): Response<SecurityFlagResponseDto> = Response.success(SecurityFlagResponseDto(success = true))

  override suspend fun listSecurityFlags(
    bearer: String,
    deviceFingerprint: String,
    conversationId: String,
  ): Response<SecurityFlagsListResponseDto> = Response.success(SecurityFlagsListResponseDto(success = true))

  override suspend fun getGreetingSticker(
    bearer: String,
    deviceFingerprint: String,
    peerId: String,
  ): Response<GiflyGreetingResponseDto> = Response.success(GiflyGreetingResponseDto(success = true))

  override suspend fun searchGiflyMedia(
    bearer: String,
    deviceFingerprint: String,
    type: String,
    query: String,
    page: Int,
    perPage: Int,
  ): Response<GiflySearchResponseDto> = Response.success(GiflySearchResponseDto(success = true))

  override suspend fun searchChatsAndPeople(
    bearer: String,
    deviceFingerprint: String,
    query: String,
    tab: String,
  ): Response<ChatGlobalSearchResponseDto> = Response.success(ChatGlobalSearchResponseDto(success = true))

  override suspend fun getStarsSummary(
    bearer: String,
    deviceFingerprint: String,
    country: String,
  ): Response<StarSummaryResponseDto> = Response.success(StarSummaryResponseDto(success = true))

  override suspend fun createStarCheckout(
    bearer: String,
    deviceFingerprint: String,
    idempotencyKey: String,
    body: CreateStarCheckoutRequestDto,
  ): Response<CreateStarCheckoutResponseDto> = Response.success(CreateStarCheckoutResponseDto(success = true))

  override suspend fun verifyStarPayment(
    bearer: String,
    deviceFingerprint: String,
    idempotencyKey: String,
    body: VerifyStarPaymentRequestDto,
  ): Response<VerifyStarPaymentResponseDto> = Response.success(VerifyStarPaymentResponseDto(success = true))

  override suspend fun sendStars(
    bearer: String,
    deviceFingerprint: String,
    idempotencyKey: String,
    body: SendStarGiftRequestDto,
  ): Response<SendStarGiftResponseDto> = Response.success(SendStarGiftResponseDto(success = true))

  override suspend fun sendChatTyping(
    bearer: String,
    deviceFingerprint: String,
    conversationId: String,
    body: ChatTypingRequestDto,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun startChatCall(
    bearer: String,
    deviceFingerprint: String,
    body: StartChatCallRequestDto,
  ): Response<ChatCallResponseDto> = Response.success(ChatCallResponseDto(success = true))

  override suspend fun acceptChatCall(
    bearer: String,
    deviceFingerprint: String,
    callId: String,
  ): Response<ChatCallResponseDto> = Response.success(ChatCallResponseDto(success = true))

  override suspend fun rejectChatCall(
    bearer: String,
    deviceFingerprint: String,
    callId: String,
    body: CallActionRequestDto,
  ): Response<ChatCallResponseDto> = Response.success(ChatCallResponseDto(success = true))

  override suspend fun endChatCall(
    bearer: String,
    deviceFingerprint: String,
    callId: String,
    body: CallActionRequestDto,
  ): Response<ChatCallResponseDto> = Response.success(ChatCallResponseDto(success = true))

  override suspend fun relayChatCallSignal(
    bearer: String,
    deviceFingerprint: String,
    callId: String,
    body: CallSignalRequestDto,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun getActiveChatCall(
    bearer: String,
    deviceFingerprint: String,
  ): Response<ChatCallResponseDto> = Response.success(ChatCallResponseDto(success = true))

  override suspend fun uploadCommentPhoto(
    bearer: String,
    deviceFingerprint: String,
    asSticker: Boolean,
    imageBody: RequestBody,
  ): Response<CommentMediaUploadResponseDto> = Response.success(CommentMediaUploadResponseDto(success = true))

  override suspend fun listPostComments(
    bearer: String,
    deviceFingerprint: String,
    postId: String,
    page: Int,
    pageSize: Int,
  ): Response<CommentsPageResponseDto> = Response.success(CommentsPageResponseDto(success = true, postId = postId))

  override suspend fun createPostComment(
    bearer: String,
    deviceFingerprint: String,
    postId: String,
    body: CreateCommentRequestDto,
  ): Response<CommentMutationResponseDto> = Response.success(CommentMutationResponseDto(success = true, postId = postId))

  override suspend fun listCommentReplies(
    bearer: String,
    deviceFingerprint: String,
    commentId: String,
    page: Int,
    pageSize: Int,
  ): Response<CommentRepliesResponseDto> = Response.success(CommentRepliesResponseDto(success = true, parentCommentId = commentId))

  override suspend fun editPostComment(
    bearer: String,
    deviceFingerprint: String,
    commentId: String,
    body: EditCommentRequestDto,
  ): Response<CommentMutationResponseDto> = Response.success(CommentMutationResponseDto(success = true))

  override suspend fun deletePostComment(
    bearer: String,
    deviceFingerprint: String,
    commentId: String,
  ): Response<CommentMutationResponseDto> = Response.success(CommentMutationResponseDto(success = true))

  override suspend fun toggleCommentLike(
    bearer: String,
    deviceFingerprint: String,
    commentId: String,
    body: ToggleCommentBoolDto,
  ): Response<CommentMutationResponseDto> = Response.success(CommentMutationResponseDto(success = true))

  override suspend fun toggleCommentPin(
    bearer: String,
    deviceFingerprint: String,
    commentId: String,
    body: ToggleCommentBoolDto,
  ): Response<CommentMutationResponseDto> = Response.success(CommentMutationResponseDto(success = true))

  override suspend fun reportPostComment(
    bearer: String,
    deviceFingerprint: String,
    commentId: String,
    body: ReportCommentRequestDto,
  ): Response<GenericSuccessDto> = Response.success(GenericSuccessDto(success = true))

  override suspend fun translatePostComment(
    bearer: String,
    deviceFingerprint: String,
    commentId: String,
    body: TranslateCommentRequestDto,
  ): Response<CommentTranslateResponseDto> = Response.success(CommentTranslateResponseDto(success = true, commentId = commentId))

  override suspend fun getModerationStatus(
    bearer: String,
    deviceFingerprint: String,
  ): Response<ModerationSnapshotDto> = Response.success(ModerationSnapshotDto(status = "active"))

  override suspend fun acknowledgeRestoredAccount(
    bearer: String,
    deviceFingerprint: String,
  ): Response<ModerationSnapshotDto> = Response.success(ModerationSnapshotDto(status = "active", showRestoredWelcome = false))

  override suspend fun requestAppealPhoneOtp(
    bearer: String,
    deviceFingerprint: String,
    ipFingerprint: String,
    body: AppealPhoneOtpRequestDto,
  ): Response<AppealPhoneOtpResponseDto> = Response.success(AppealPhoneOtpResponseDto(success = true, cooldownSeconds = 60L))

  override suspend fun verifyAppealPhoneOtp(
    bearer: String,
    deviceFingerprint: String,
    ipFingerprint: String,
    body: AppealPhoneVerifyDto,
  ): Response<AppealPhoneVerifyResponseDto> = Response.success(AppealPhoneVerifyResponseDto(success = true, phoneToken = "stub_phone_tok"))

  override suspend fun startAppealLiveness(
    bearer: String,
    deviceFingerprint: String,
    body: LivenessStartRequestDto,
  ): Response<LivenessChallengeResponseDto> = Response.success(LivenessChallengeResponseDto(success = true, challengeId = "stub_chal"))

  override suspend fun submitAppealLivenessStep(
    bearer: String,
    deviceFingerprint: String,
    challengeId: RequestBody,
    stepIndex: RequestBody,
    pose: RequestBody,
    faceCount: RequestBody,
    yawDeg: RequestBody,
    pitchDeg: RequestBody,
    rollDeg: RequestBody,
    holdMs: RequestBody,
    motionDeltaDeg: RequestBody,
    leftEyeOpenProb: RequestBody,
    rightEyeOpenProb: RequestBody,
    brightness: RequestBody,
    clientCaptureMs: RequestBody,
    frame: MultipartBody.Part,
  ): Response<LivenessStepResultDto> = Response.success(LivenessStepResultDto(success = true))

  override suspend fun submitAppealPackage(
    bearer: String,
    deviceFingerprint: String,
    phoneToken: RequestBody,
    livenessToken: RequestBody,
    challengeId: RequestBody,
    documentType: RequestBody,
    explanation: RequestBody,
    frontDocument: MultipartBody.Part,
    backDocument: MultipartBody.Part?,
  ): Response<AppealSubmitResponseDto> = Response.success(AppealSubmitResponseDto(success = true))

  override suspend fun getDashboardOverview(
    bearer: String,
    deviceFingerprint: String,
    range: String,
  ): Response<DashboardOverviewResponseDto> = Response.success(DashboardOverviewResponseDto(success = true, range = range))

  override suspend fun getDashboardTimeseries(
    bearer: String,
    deviceFingerprint: String,
    range: String,
    metric: String,
  ): Response<DashboardTimeseriesResponseDto> = Response.success(DashboardTimeseriesResponseDto(success = true, range = range, metric = metric))

  override suspend fun getDashboardPosts(
    bearer: String,
    deviceFingerprint: String,
    range: String,
    sort: String,
    page: Int,
    pageSize: Int,
  ): Response<DashboardPostsPageResponseDto> = Response.success(DashboardPostsPageResponseDto(success = true, range = range, sort = sort, page = page, pageSize = pageSize))

  override suspend fun getDashboardPostInsights(
    bearer: String,
    deviceFingerprint: String,
    postId: String,
    range: String,
  ): Response<DashboardPostInsightsResponseDto> = Response.success(DashboardPostInsightsResponseDto(success = true, range = range))

  override suspend fun exportDashboardCsv(
    bearer: String,
    deviceFingerprint: String,
    range: String,
    sort: String,
  ): Response<okhttp3.ResponseBody> = Response.success("".toResponseBody(null))

  override suspend fun getSubscriptionOwnerHub(
    bearer: String,
    deviceFingerprint: String,
    country: String?,
  ): Response<SubscriptionOwnerHubResponseDto> = Response.success(SubscriptionOwnerHubResponseDto())

  override suspend fun updateSubscriptionGoal(
    bearer: String,
    deviceFingerprint: String,
    request: UpdateSubscriptionGoalRequestDto,
    country: String?,
  ): Response<SubscriptionOwnerHubResponseDto> = Response.success(SubscriptionOwnerHubResponseDto())

  override suspend fun getMySubscribers(
    bearer: String,
    deviceFingerprint: String,
    cursor: String,
    limit: Int,
    country: String?,
  ): Response<SubscribersPageResponseDto> = Response.success(SubscribersPageResponseDto())

  override suspend fun getSubscriptionAnalytics(
    bearer: String,
    deviceFingerprint: String,
    range: String,
    country: String?,
  ): Response<SubscriptionAnalyticsResponseDto> = Response.success(SubscriptionAnalyticsResponseDto(range = range))

  override suspend fun getMySubscriptions(
    bearer: String,
    deviceFingerprint: String,
    country: String?,
  ): Response<MySubscriptionsResponseDto> = Response.success(MySubscriptionsResponseDto())

  override suspend fun getCreatorSubscriptionPlans(
    bearer: String,
    deviceFingerprint: String,
    creatorId: String,
    country: String?,
  ): Response<CreatorPublicPlansResponseDto> = Response.success(CreatorPublicPlansResponseDto())

  override suspend fun createSubscriptionCheckout(
    bearer: String,
    deviceFingerprint: String,
    idempotencyKey: String,
    request: CreateSubscriptionCheckoutRequestDto,
    country: String?,
  ): Response<SubscriptionCheckoutIntentResponseDto> = Response.success(SubscriptionCheckoutIntentResponseDto())

  override suspend fun getSubscriptionIntentStatus(
    bearer: String,
    deviceFingerprint: String,
    intentId: String,
    country: String?,
  ): Response<SubscriptionIntentStatusResponseDto> = Response.success(SubscriptionIntentStatusResponseDto())

  override suspend fun unsubscribeFromCreator(
    bearer: String,
    deviceFingerprint: String,
    subscriptionId: String,
    country: String?,
  ): Response<ActiveSubscriptionDto> = Response.success(ActiveSubscriptionDto(subscriptionId = subscriptionId, status = "cancelling", autoRenew = false))

  override suspend fun getMySeries(
    bearer: String,
    deviceFingerprint: String,
  ): Response<SeriesListResponseDto> = Response.success(SeriesListResponseDto())

  override suspend fun createSeries(
    bearer: String,
    deviceFingerprint: String,
    request: CreateSeriesRequestDto,
  ): Response<CreatorSeriesDto> = Response.success(CreatorSeriesDto(seriesId = "ser_stub", title = request.title))

  override suspend fun getCampaignTiers(
    country: String?,
  ): Response<CampaignTiersResponseDto> = Response.success(CampaignTiersResponseDto())

  override suspend fun quoteCampaign(
    bearer: String,
    deviceFingerprint: String,
    request: CampaignQuoteRequestDto,
    country: String?,
  ): Response<CampaignQuoteResponseDto> = Response.success(CampaignQuoteResponseDto(tierCode = request.tierCode, itemCount = request.itemCount))

  override suspend fun getMyCampaigns(
    bearer: String,
    deviceFingerprint: String,
    status: String,
    country: String?,
  ): Response<CampaignListResponseDto> = Response.success(CampaignListResponseDto())

  override suspend fun createCampaign(
    bearer: String,
    deviceFingerprint: String,
    request: SaveCampaignRequestDto,
    country: String?,
  ): Response<CampaignDto> = Response.success(CampaignDto(campaignId = "cmp_stub", goalType = request.goalType, tierCode = request.tierCode))

  override suspend fun updateCampaign(
    bearer: String,
    deviceFingerprint: String,
    campaignId: String,
    request: SaveCampaignRequestDto,
    country: String?,
  ): Response<CampaignDto> = Response.success(CampaignDto(campaignId = campaignId, goalType = request.goalType, tierCode = request.tierCode))

  override suspend fun checkoutCampaign(
    bearer: String,
    deviceFingerprint: String,
    idempotencyKey: String,
    campaignId: String,
    request: CampaignCheckoutRequestDto,
    country: String?,
  ): Response<CampaignPaymentIntentDto> = Response.success(CampaignPaymentIntentDto(campaignId = campaignId, provider = request.provider))

  override suspend fun renewCampaignCheckout(
    bearer: String,
    deviceFingerprint: String,
    idempotencyKey: String,
    campaignId: String,
    request: CampaignCheckoutRequestDto,
    country: String?,
  ): Response<CampaignPaymentIntentDto> = Response.success(CampaignPaymentIntentDto(campaignId = campaignId, intentKind = "renew", provider = request.provider))

  override suspend fun getCampaignIntentStatus(
    bearer: String,
    deviceFingerprint: String,
    intentId: String,
    country: String?,
  ): Response<CampaignIntentStatusResponseDto> = Response.success(CampaignIntentStatusResponseDto())

  override suspend fun getCampaignAnalytics(
    bearer: String,
    deviceFingerprint: String,
    campaignId: String,
    range: String,
    country: String?,
  ): Response<CampaignAnalyticsResponseDto> = Response.success(CampaignAnalyticsResponseDto(range = range))

  override suspend fun getCampaignSubmissions(
    bearer: String,
    deviceFingerprint: String,
    campaignId: String,
  ): Response<CampaignSubmissionsResponseDto> = Response.success(CampaignSubmissionsResponseDto())

  override suspend fun getVerificationOverview(
    bearer: String,
    deviceFingerprint: String,
    countryIso: String?,
  ): Response<VerificationOverviewResponseDto> = Response.success(VerificationOverviewResponseDto())

  override suspend fun getVerificationBadgesBatch(
    bearer: String,
    deviceFingerprint: String,
    userIdsCsv: String,
  ): Response<BatchVerificationBadgesResponseDto> = Response.success(BatchVerificationBadgesResponseDto())

  override suspend fun startVerificationApplication(
    bearer: String,
    deviceFingerprint: String,
    request: StartVerificationRequestDto,
  ): Response<VerificationApplicationDto> = Response.success(VerificationApplicationDto(tierCode = request.tierCode, billingCycle = request.billingCycle))

  override suspend fun createVerificationCheckout(
    bearer: String,
    deviceFingerprint: String,
    idempotencyKey: String,
    applicationId: String,
    request: VerificationCheckoutRequestDto,
  ): Response<VerificationPaymentIntentDto> = Response.success(VerificationPaymentIntentDto(applicationId = applicationId, provider = request.provider))

  override suspend fun renewVerificationCheckout(
    bearer: String,
    deviceFingerprint: String,
    idempotencyKey: String,
    request: VerificationCheckoutRequestDto,
  ): Response<VerificationPaymentIntentDto> = Response.success(VerificationPaymentIntentDto(intentKind = "renew", provider = request.provider))

  override suspend fun getVerificationIntentStatus(
    bearer: String,
    deviceFingerprint: String,
    intentId: String,
    countryIso: String?,
  ): Response<VerificationIntentStatusResponseDto> = Response.success(VerificationIntentStatusResponseDto())

  override suspend fun submitVerificationDocuments(
    bearer: String,
    deviceFingerprint: String,
    applicationId: String,
    request: SubmitVerificationDocsRequestDto,
  ): Response<SubmitVerificationDocsResponseDto> = Response.success(SubmitVerificationDocsResponseDto())

  override suspend fun cancelVerification(
    bearer: String,
    deviceFingerprint: String,
  ): Response<UserVerificationStateDto> = Response.success(UserVerificationStateDto())

  override suspend fun createDeviceLinkChallenge(
    bearer: String?,
    deviceFingerprint: String,
    request: CreateDeviceLinkChallengeRequestDto,
  ): Response<CreateDeviceLinkChallengeResponseDto> = Response.success(
    CreateDeviceLinkChallengeResponseDto(
      success = true,
      challengeId = "dl_stub",
      mode = request.mode,
      qrPayload = "telefam://link?t=stub_qr_token_1234567890",
      linkCode = "7K9Q2F4B",
      pollToken = "dlpt_stub",
      ttlSeconds = 600L,
      expiresAtMs = System.currentTimeMillis() + 600_000L,
      serverTimeMs = System.currentTimeMillis(),
    ),
  )

  override suspend fun getDeviceLinkStatus(
    bearer: String?,
    deviceFingerprint: String,
    challengeId: String,
    pollToken: String,
  ): Response<DeviceLinkStatusResponseDto> = Response.success(
    DeviceLinkStatusResponseDto(
      success = true,
      challengeId = challengeId,
      status = "pending",
      remainingSeconds = 600L,
    ),
  )

  override suspend fun previewDeviceLink(
    bearer: String?,
    deviceFingerprint: String,
    request: DeviceLinkPreviewRequestDto,
  ): Response<DeviceLinkPreviewResponseDto> = Response.success(
    DeviceLinkPreviewResponseDto(
      success = true,
      challengeId = "dl_preview_stub",
      mode = "new_device_qr",
      status = "pending_confirmation",
      targetDevice = DeviceLinkDeviceInfoDto(
        deviceName = "MacBook Pro",
        platform = "macos",
        location = "Nairobi, Kenya",
        ipMasked = "102.215.XXX.XX",
      ),
      remainingSeconds = 590L,
    ),
  )

  override suspend fun respondDeviceLink(
    bearer: String,
    deviceFingerprint: String,
    request: DeviceLinkRespondRequestDto,
  ): Response<DeviceLinkRespondResponseDto> = Response.success(
    DeviceLinkRespondResponseDto(
      success = true,
      challengeId = request.challengeId,
      status = if (request.action == "approve") "approved" else "denied",
    ),
  )

  override suspend fun ackDeviceLinkSync(
    bearer: String,
    deviceFingerprint: String,
    request: DeviceLinkSyncAckRequestDto,
  ): Response<DeviceLinkSyncAckResponseDto> = Response.success(
    DeviceLinkSyncAckResponseDto(
      success = true,
      challengeId = request.challengeId,
      status = "synced",
      syncedAtMs = System.currentTimeMillis(),
    ),
  )

  override suspend fun getActiveDevices(
    bearer: String,
    deviceFingerprint: String,
  ): Response<ActiveLinkedDevicesResponseDto> = Response.success(
    ActiveLinkedDevicesResponseDto(success = true, devices = emptyList(), serverTimeMs = System.currentTimeMillis()),
  )

  override suspend fun revokeLinkedDevice(
    bearer: String,
    deviceFingerprint: String,
    deviceId: String,
  ): Response<RevokeDeviceResponseDto> = Response.success(
    RevokeDeviceResponseDto(success = true, revokedDeviceId = deviceId, revokedCount = 1, revokedFamilies = 1),
  )

  override suspend fun logoutOtherDevices(
    bearer: String,
    deviceFingerprint: String,
  ): Response<RevokeDeviceResponseDto> = Response.success(
    RevokeDeviceResponseDto(success = true, revokedCount = 0, revokedFamilies = 0),
  )
}
