package auth

import (
	"encoding/json"
	"errors"
	"net/http"
	"strconv"
	"strings"

	sanitizer "telefam.company/backend/internal/errors"
	"telefam.company/backend/internal/feeds"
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
	if strings.TrimSpace(recipientUserID) == "" || recipientUserID == actorUserID {
		return
	}
	if h.feeds.IsBlocked(recipientUserID, actorUserID) || h.feeds.IsBlocked(actorUserID, recipientUserID) {
		return
	}
	if h.feeds.IsMuted(recipientUserID, actorUserID) {
		return
	}
	h.mu.Lock()
	notifPrefs := h.notifSettings[recipientUserID]
	h.mu.Unlock()
	if notifPrefs.MasterPause {
		return
	}

	actor := h.resolveAuthorSummary(recipientUserID, actorUserID)
	h.ensureNotificationsEngine().Emit(
		recipientUserID,
		actor,
		kind,
		title,
		body,
		postID,
		commentID,
		conversationID,
	)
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
	resp := h.ensureNotificationsEngine().List(claims.UserID, page, pageSize)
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
