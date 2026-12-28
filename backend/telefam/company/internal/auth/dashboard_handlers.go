package auth

import (
	"fmt"
	"net/http"
	"strconv"
	"strings"
	"time"

	"telefam.company/backend/internal/analytics"
	"telefam.company/backend/internal/errors"
	"telefam.company/backend/internal/feeds"
	"telefam.company/backend/internal/security"
)

func (h *Handler) ensureAnalyticsService() *analytics.Service {
	h.mu.Lock()
	defer h.mu.Unlock()
	if h.analytics == nil {
		h.analytics = analytics.NewService()
	}
	return h.analytics
}

func (h *Handler) buildOwnerPostSnapshots(ownerUserID string) []analytics.PostSnapshot {
	rawPosts := h.posts.ListAuthorPosts(ownerUserID)
	author := feeds.AuthorSummary{UserID: ownerUserID}
	pub, priv, _ := h.feeds.BuildAuthorFeedItems(ownerUserID, rawPosts, author)
	all := append(pub, priv...)
	out := make([]analytics.PostSnapshot, 0, len(all))
	for _, it := range all {
		if it.AuthorUserID != ownerUserID {
			continue
		}
		snippet := strings.TrimSpace(it.Caption)
		if snippet == "" {
			snippet = strings.TrimSpace(it.TextContent)
		}
		if len(snippet) > 96 {
			snippet = snippet[:96]
		}
		out = append(out, analytics.PostSnapshot{
			PostID:       it.PostID,
			AuthorUserID: it.AuthorUserID,
			Mode:         string(it.Mode),
			TitleSnippet: snippet,
			ThumbnailURL: it.ThumbnailURL,
			ThemeID:      it.ThemeID,
			Views:        it.ViewsCount,
			Likes:        it.LikesCount,
			Comments:     it.CommentsCount,
			Shares:       it.SharesCount,
			Saves:        it.FavouritesCount,
			Reposts:      it.RepostsCount,
			CreatedAtMs:  it.CreatedAtMs,
		})
	}
	return out
}

func (h *Handler) handleDashboardOverview(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	rangeKey, valid := analytics.NormalizeRange(r.URL.Query().Get("range"))
	if !valid {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "invalid_dashboard_range", nil, "Invalid range.")
		return
	}
	_, followers := h.contacts.GetUserCounts(claims.UserID)
	snapshots := h.buildOwnerPostSnapshots(claims.UserID)
	resp := h.ensureAnalyticsService().BuildOverview(claims.UserID, rangeKey, followers, snapshots)
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleDashboardTimeseries(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	rangeKey, validRange := analytics.NormalizeRange(r.URL.Query().Get("range"))
	if !validRange {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "invalid_dashboard_range", nil, "Invalid range.")
		return
	}
	metricKey, validMetric := analytics.NormalizeMetric(r.URL.Query().Get("metric"))
	if !validMetric {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "invalid_dashboard_metric", nil, "Invalid metric.")
		return
	}
	resp := h.ensureAnalyticsService().BuildTimeseries(claims.UserID, rangeKey, metricKey)
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleDashboardPosts(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	rangeKey, validRange := analytics.NormalizeRange(r.URL.Query().Get("range"))
	if !validRange {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "invalid_dashboard_range", nil, "Invalid range.")
		return
	}
	sortKey, validSort := analytics.NormalizeSort(r.URL.Query().Get("sort"))
	if !validSort {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "invalid_dashboard_sort", nil, "Invalid sort.")
		return
	}
	page, _ := strconv.Atoi(r.URL.Query().Get("page"))
	pageSize, _ := strconv.Atoi(r.URL.Query().Get("page_size"))
	snapshots := h.buildOwnerPostSnapshots(claims.UserID)
	resp := h.ensureAnalyticsService().BuildPostsPage(claims.UserID, rangeKey, sortKey, page, pageSize, snapshots)
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleDashboardPostInsights(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	rangeKey, validRange := analytics.NormalizeRange(r.URL.Query().Get("range"))
	if !validRange {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "invalid_dashboard_range", nil, "Invalid range.")
		return
	}
	postID := security.SanitizeText(r.PathValue("postId"), 80, false)
	post, exists := h.posts.GetPost(postID)
	if !exists || post == nil {
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "dashboard_post_not_found", nil, "Post not found.")
		return
	}
	if post.AuthorUserID != claims.UserID {
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "dashboard_post_forbidden", nil, "Access denied.")
		return
	}
	var snap analytics.PostSnapshot
	found := false
	for _, s := range h.buildOwnerPostSnapshots(claims.UserID) {
		if s.PostID == postID {
			snap = s
			found = true
			break
		}
	}
	if !found {
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "dashboard_post_not_found", nil, "Post not found.")
		return
	}
	resp, allowed := h.ensureAnalyticsService().BuildPostInsights(claims.UserID, rangeKey, snap)
	if !allowed {
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "dashboard_post_forbidden", nil, "Access denied.")
		return
	}
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleDashboardExport(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	rangeKey, validRange := analytics.NormalizeRange(r.URL.Query().Get("range"))
	if !validRange {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "invalid_dashboard_range", nil, "Invalid range.")
		return
	}
	format := strings.ToLower(strings.TrimSpace(r.URL.Query().Get("format")))
	if format != "" && format != "csv" {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "invalid_dashboard_format", nil, "Unsupported format.")
		return
	}
	svc := h.ensureAnalyticsService()
	if !svc.CheckExportAllowed(claims.UserID) {
		sanitizer.WriteSanitizedError(w, http.StatusTooManyRequests, "dashboard_export_rate_limited", nil, "Try again shortly.")
		return
	}
	snapshots := h.buildOwnerPostSnapshots(claims.UserID)
	csvBytes, err := svc.BuildSafeCSV(claims.UserID, rangeKey, snapshots)
	if err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusInternalServerError, "dashboard_export_failed", err, sanitizer.GenericErrorMessage)
		return
	}
	h.audit.Record(claims.UserID, "dashboard_csv_exported", deviceFP, ipFP, map[string]string{
		"range": rangeKey,
		"rows":  strconv.Itoa(len(snapshots)),
	})
	filename := fmt.Sprintf("telefam-dashboard-%s-%s.csv", rangeKey, time.Now().UTC().Format("20060102"))
	w.Header().Set("Content-Type", "text/csv; charset=utf-8")
	w.Header().Set("Content-Disposition", fmt.Sprintf("attachment; filename=\"%s\"", filename))
	w.Header().Set("X-Content-Type-Options", "nosniff")
	w.Header().Set("Cache-Control", "no-store")
	w.WriteHeader(http.StatusOK)
	_, _ = w.Write(csvBytes)
}
