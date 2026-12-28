package auth

import (
	"context"
	"encoding/json"
	"errors"
	"net/http"
	"strconv"
	"strings"
	"time"

	sanitizer "telefam.company/backend/internal/errors"
	"telefam.company/backend/internal/feeds"
	"telefam.company/backend/internal/notifications"
	"telefam.company/backend/internal/posts"
	"telefam.company/backend/internal/security"
)

func (h *Handler) ensurePostTranslateEngine() *feeds.PostTranslationEngine {
	h.mu.Lock()
	if h.postTransl == nil {
		h.postTransl = feeds.NewPostTranslationEngine()
	}
	eng := h.postTransl
	h.mu.Unlock()
	return eng
}

func (h *Handler) ensureNotificationsEngine() *feeds.NotificationEngine {
	h.mu.Lock()
	if h.notifications == nil {
		h.notifications = feeds.NewNotificationEngine()
	}
	eng := h.notifications
	h.mu.Unlock()
	return eng
}

func (h *Handler) ensurePushService() *notifications.PushService {
	h.mu.Lock()
	if h.push == nil {
		h.push = notifications.NewPushService()
	}
	svc := h.push
	h.mu.Unlock()
	return svc
}

func (h *Handler) resolvePostThumbnailAndMode(postID string) (thumbURL string, mode string) {
	cleanID := strings.TrimSpace(postID)
	if cleanID == "" || h.posts == nil {
		return "", "post"
	}
	post, ok := h.posts.GetPost(cleanID)
	if !ok || post == nil {
		return "", "post"
	}
	mode = string(post.Mode)
	if mode == "" {
		mode = "post"
	}
	if post.ThumbnailMediaID != "" {
		return "/v1/media/asset/" + post.ThumbnailMediaID, mode
	}
	if len(post.PhotoMediaIDs) > 0 && post.PhotoMediaIDs[0] != "" {
		return "/v1/media/asset/" + post.PhotoMediaIDs[0], mode
	}
	if post.Song != nil && post.Song.ArtworkURL != "" {
		return post.Song.ArtworkURL, mode
	}
	return "", mode
}

func buildDeepLink(kind, postID, commentID, conversationID, actorUserID, matchClaimID, violationCaseID, targetMode string) string {
	switch kind {
	case "matched_video":
		if matchClaimID != "" {
			return "telefam://match/" + matchClaimID
		}
	case "violation", "video_removed", "appeal_update":
		if violationCaseID != "" {
			return "telefam://moderation/appeal/" + violationCaseID
		}
	case "welcome":
		return "telefam://notifications"
	}
	if conversationID != "" {
		return "telefam://chat/" + conversationID
	}
	if postID != "" {
		prefix := "telefam://post/"
		if targetMode == "video" {
			prefix = "telefam://reel/"
		}
		if commentID != "" {
			return prefix + postID + "?commentId=" + commentID
		}
		return prefix + postID
	}
	if actorUserID != "" {
		return "telefam://user/" + actorUserID
	}
	return "telefam://notifications"
}

func (h *Handler) emitUserNotification(
	recipientUserID string,
	actorUserID string,
	kind string,
	title string,
	body string,
	postID string,
	commentID string,
	conversationID string,
) {
	groupKey := ""
	switch strings.ToLower(strings.TrimSpace(kind)) {
	case "like", "comment", "reply", "repost":
		if strings.TrimSpace(postID) != "" {
			groupKey = strings.ToLower(strings.TrimSpace(kind)) + ":" + strings.TrimSpace(postID)
		}
	}
	thumbURL, mode := h.resolvePostThumbnailAndMode(postID)
	h.emitRichNotification(recipientUserID, actorUserID, feeds.NotificationEmitOptions{
		Kind:              kind,
		Title:             title,
		Body:              body,
		PostID:            postID,
		CommentID:         commentID,
		ConversationID:    conversationID,
		MediaThumbnailURL: thumbURL,
		TargetMode:        mode,
		GroupKey:          groupKey,
		DeepLink:          buildDeepLink(kind, postID, commentID, conversationID, actorUserID, "", "", mode),
	})
}

func (h *Handler) emitRichNotification(
	recipientUserID string,
	actorUserID string,
	opts feeds.NotificationEmitOptions,
) {
	if strings.TrimSpace(recipientUserID) == "" || (!opts.AllowSelf && recipientUserID == actorUserID) {
		return
	}
	isSafetyAlert := opts.Kind == "violation" || opts.Kind == "video_removed" ||
		opts.Kind == "likes_removed" || opts.Kind == "matched_video" || opts.Kind == "welcome"
	if !isSafetyAlert && actorUserID != "" {
		if h.feeds.IsBlocked(recipientUserID, actorUserID) || h.feeds.IsBlocked(actorUserID, recipientUserID) {
			return
		}
		if h.feeds.IsMuted(recipientUserID, actorUserID) {
			return
		}
	}

	h.mu.Lock()
	notifPrefs := h.notifSettings[recipientUserID]
	h.mu.Unlock()
	if !isSafetyAlert && notifPrefs.MasterPause {
		return
	}

	var actor feeds.AuthorSummary
	if actorUserID == "telefam_official" || opts.Kind == "welcome" || opts.Kind == "system" {
		actor = feeds.AuthorSummary{
			UserID:     "telefam_official",
			Username:   "Telefam",
			FullName:   "Telefam",
			IsVerified: true,
		}
	} else {
		actor = h.resolveAuthorSummary(recipientUserID, actorUserID)
	}
	if opts.DeepLink == "" {
		opts.DeepLink = buildDeepLink(
			opts.Kind, opts.PostID, opts.CommentID, opts.ConversationID,
			actor.UserID, opts.MatchClaimID, opts.ViolationCaseID, opts.TargetMode,
		)
	}
	dto, emitted := h.ensureNotificationsEngine().EmitRich(recipientUserID, actor, opts)
	if !emitted {
		return
	}

	// Dispatch OS push asynchronously when channel allows and not paused
	if notifPrefs.ChannelPush || !hasExplicitNotifPrefs(notifPrefs) {
		pushSvc := h.ensurePushService()
		go func(uid string, item feeds.NotificationDTO) {
			ctx, cancel := context.WithTimeout(context.Background(), 6*time.Second)
			defer cancel()
			_ = pushSvc.Dispatch(ctx, uid, notifications.PushPayload{
				NotificationID: item.NotificationID,
				Kind:           item.Kind,
				Title:          item.Title,
				Body:           item.Body,
				DeepLink:       item.DeepLink,
				ImageURL:       item.MediaThumbnailURL,
				Data: map[string]string{
					"post_id":        item.PostID,
					"comment_id":     item.CommentID,
					"match_claim_id": item.MatchClaimID,
				},
			})
		}(recipientUserID, dto)
	}
}

func hasExplicitNotifPrefs(p NotificationSettingsDTO) bool {
	return p.UpdatedAtMs > 0
}

func (h *Handler) emitWelcomeNotification(userID string) {
	h.emitRichNotification(userID, "telefam_official", feeds.NotificationEmitOptions{
		Kind:       "welcome",
		Title:      "Telefam",
		Body:       "Welcome to Telefam!",
		TargetMode: "system",
		DedupeKey:  "welcome:" + strings.TrimSpace(userID),
		DeepLink:   "telefam://notifications",
		AllowSelf:  true,
	})
}

func (h *Handler) emitMatchedVideoNotification(
	ownerUserID string,
	uploaderUserID string,
	claimID string,
	postID string,
	matchKind string,
	previewURL string,
) {
	reason := "near_match"
	body := "posted a video similar to yours"
	if matchKind == "exact" {
		reason = "exact_match"
		body = "posted a video matching yours"
	}
	h.emitRichNotification(ownerUserID, uploaderUserID, feeds.NotificationEmitOptions{
		Kind:              "matched_video",
		Title:             "Video match detected",
		Body:              body,
		PostID:            postID,
		MediaThumbnailURL: previewURL,
		TargetMode:        "match",
		MatchClaimID:      claimID,
		ReasonCode:        reason,
		DeepLink:          "telefam://match/" + claimID,
	})
}

func (h *Handler) emitVideoRemovedNotification(userID, postID, reasonCode, detail string) {
	thumbURL, _ := h.resolvePostThumbnailAndMode(postID)
	body := strings.TrimSpace(detail)
	if body == "" {
		body = "Video removed"
	}
	h.emitRichNotification(userID, "telefam_official", feeds.NotificationEmitOptions{
		Kind:              "video_removed",
		Title:             "Video removed",
		Body:              body,
		PostID:            postID,
		MediaThumbnailURL: thumbURL,
		TargetMode:        "violation",
		ReasonCode:        reasonCode,
		ViolationCaseID:   postID,
		DeepLink:          "telefam://moderation/appeal/" + postID,
		AllowSelf:         true,
	})
}

func (h *Handler) emitLikesRemovedNotification(userID, postID string, count int) {
	thumbURL, mode := h.resolvePostThumbnailAndMode(postID)
	body := "Removed invalid likes"
	if count > 0 {
		body = "Removed " + strconv.Itoa(count) + " invalid likes"
	}
	h.emitRichNotification(userID, "telefam_official", feeds.NotificationEmitOptions{
		Kind:              "likes_removed",
		Title:             "Likes adjusted",
		Body:              body,
		PostID:            postID,
		MediaThumbnailURL: thumbURL,
		TargetMode:        mode,
		ReasonCode:        "spam_likes_cleanup",
		DeepLink:          buildDeepLink("likes_removed", postID, "", "", "", "", "", mode),
		AllowSelf:         true,
	})
}

func (h *Handler) handleTranslatePost(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	postID := security.SanitizeText(r.PathValue("id"), 80, false)
	var req feeds.TranslatePostRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_translate_post", err, sanitizer.GenericErrorMessage)
		return
	}
	post, exists := h.posts.GetPost(postID)
	if !exists || post == nil {
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "translate_post_not_found", nil, "Post not found.")
		return
	}
	author := h.resolveAuthorSummary(claims.UserID, post.AuthorUserID)
	targetLang := strings.TrimSpace(req.TargetLang)
	if targetLang == "" {
		targetLang = strings.TrimSpace(req.TargetLanguage)
	}
	resp, err := h.ensurePostTranslateEngine().TranslatePost(
		r.Context(),
		claims.UserID,
		post,
		author,
		func(a, b string) bool { return h.feeds.IsBlocked(a, b) },
		targetLang,
	)
	if err != nil {
		switch {
		case errors.Is(err, feeds.ErrPostTranslateForbidden):
			sanitizer.WriteSanitizedError(w, http.StatusForbidden, "translate_post_forbidden", err, "You are not allowed to translate this post.")
		case errors.Is(err, feeds.ErrTranslationUnavailable):
			sanitizer.WriteSanitizedError(w, http.StatusServiceUnavailable, "translate_post_unavailable", err, "Translation service is currently unreachable.")
		default:
			sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "translate_post_bad_request", err, "Invalid translation request.")
		}
		return
	}
	h.audit.Record(claims.UserID, "post_translated", deviceFP, ipFP, map[string]string{
		"post_id":     postID,
		"target_lang": resp.TargetLang,
	})
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleListNotifications(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	page, _ := strconv.Atoi(r.URL.Query().Get("page"))
	pageSize, _ := strconv.Atoi(r.URL.Query().Get("page_size"))
	filter := r.URL.Query().Get("filter")
	resp := h.ensureNotificationsEngine().ListFiltered(
		claims.UserID,
		filter,
		page,
		pageSize,
		func(actorID string) bool {
			return h.resolveAuthorSummary(claims.UserID, actorID).IsFollowing
		},
	)
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleMarkNotificationsRead(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	var req feeds.MarkNotificationsReadRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16*1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_notifications_read", err, sanitizer.GenericErrorMessage)
		return
	}
	unread := h.ensureNotificationsEngine().MarkRead(claims.UserID, req.NotificationIDs, req.MarkAll)
	writeJSON(w, http.StatusOK, map[string]any{
		"success":      true,
		"unread_count": unread,
	})
}

func (h *Handler) handleClearNotifications(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	cleared := h.ensureNotificationsEngine().ClearAll(claims.UserID)
	h.audit.Record(claims.UserID, "notifications_cleared", deviceFP, ipFP, map[string]string{
		"cleared_count": strconv.Itoa(cleared),
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":       true,
		"cleared_count": cleared,
		"unread_count":  0,
	})
}

func (h *Handler) handleRegisterPushToken(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	var req struct {
		DeviceID   string `json:"device_id"`
		Platform   string `json:"platform"`
		Token      string `json:"token"`
		AppVersion string `json:"app_version"`
	}
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8192)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_push_token", err, sanitizer.GenericErrorMessage)
		return
	}
	devID := strings.TrimSpace(req.DeviceID)
	if devID == "" {
		devID = deviceFP
	}
	entry, err := h.ensurePushService().Register(claims.UserID, devID, req.Platform, req.Token, req.AppVersion)
	if err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "register_push_token", err, "Invalid push token.")
		return
	}
	h.audit.Record(claims.UserID, "push_token_registered", deviceFP, ipFP, map[string]string{
		"platform": entry.Platform,
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":        true,
		"token_id":       entry.TokenID,
		"platform":       entry.Platform,
		"fcm_configured": h.ensurePushService().IsFCMConfigured(),
	})
}

func (h *Handler) handleRevokePushToken(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	devID := strings.TrimSpace(r.URL.Query().Get("device_id"))
	if devID == "" {
		devID = deviceFP
	}
	err := h.ensurePushService().Revoke(claims.UserID, devID)
	if err != nil && !errors.Is(err, notifications.ErrTokenNotFound) {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "revoke_push_token", err, sanitizer.GenericErrorMessage)
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"success": true})
}

// Keep unused posts import safe if refactored later
var _ = posts.PostModeVideo
