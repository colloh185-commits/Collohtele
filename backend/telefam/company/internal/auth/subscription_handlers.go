package auth

import (
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"os"
	"strconv"
	"strings"

	sanitizer "telefam.company/backend/internal/errors"
	"telefam.company/backend/internal/security"
	"telefam.company/backend/internal/subscriptions"
)

func (h *Handler) ensureSubscriptionsService() *subscriptions.Service {
	h.mu.Lock()
	if h.subscriptions == nil {
		h.subscriptions = subscriptions.NewService(subscriptions.HostHooks{
			ResolveUser: func(userID string) (subscriptions.UserView, bool) {
				h.mu.Lock()
				prof, hasProf := h.profiles[userID]
				email := h.userEmails[userID]
				h.mu.Unlock()
				if hasProf {
					avatar := ""
					if prof.AvatarMediaID != "" {
						avatar = "/v1/media/avatar/" + prof.AvatarMediaID
					}
					return subscriptions.UserView{
						UserID:     prof.UserID,
						Email:      email,
						FullName:   prof.FullName,
						Username:   prof.Username,
						Bio:        prof.Bio,
						AvatarURL:  avatar,
						CountryISO: prof.CountryISO,
						IsVerified: false,
					}, true
				}
				du, ok, _ := h.contacts.GetUserForViewer("", userID)
				if ok {
					avatar := ""
					if du.AvatarMediaID != "" {
						avatar = "/v1/media/avatar/" + du.AvatarMediaID
					}
					return subscriptions.UserView{
						UserID:     du.UserID,
						Email:      email,
						FullName:   du.FullName,
						Username:   du.Username,
						Bio:        du.Bio,
						AvatarURL:  avatar,
						CountryISO: du.CountryISO,
						IsVerified: false,
					}, true
				}
				return subscriptions.UserView{}, false
			},
			IsBlocked: func(a, b string) bool {
				return h.feeds.IsBlocked(a, b) || h.feeds.IsBlocked(b, a)
			},
			IsFollowing: func(viewerID, creatorID string) bool {
				_, _, isFollowing := h.contacts.GetUserForViewer(viewerID, creatorID)
				return isFollowing
			},
			StarsEarnedFor: func(userID string) int64 {
				sum := h.ensureStarsService().GetSummary(userID, "")
				return sum.Wallet.TotalReceived
			},
			AuditRecord: func(userID, event, deviceFP, ipFP string, meta map[string]string) {
				h.audit.Record(userID, event, deviceFP, ipFP, meta)
			},
			OnSubscriptionWS: func(creatorID, subscriberID, eventType string, payload map[string]any) {
				title := "New subscriber"
				body := "subscribed to you"
				if eventType == "subscription.updated" {
					title = "Subscription updated"
					body = "changed subscription renewal"
				}
				h.emitUserNotification(creatorID, subscriberID, "subscription", title, body, "", "", "")
				_ = payload
			},
			PublicBaseURL: strings.TrimSpace(os.Getenv("TELEFAM_PUBLIC_BASE_URL")),
			Gateways:      h.ensureStarsService().Gateways,
		})
	}
	svc := h.subscriptions
	h.mu.Unlock()
	return svc
}

func (h *Handler) handleGetSubscriptionOwnerHub(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	resp := h.ensureSubscriptionsService().GetOwnerHub(claims.UserID, country)
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleUpdateSubscriptionGoal(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	var req subscriptions.UpdateGoalRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8*1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_sub_goal", err, sanitizer.GenericErrorMessage)
		return
	}
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	resp, err := h.ensureSubscriptionsService().UpdateGoal(claims.UserID, deviceFP, ipFP, country, req)
	if err != nil {
		writeSubErr(w, err)
		return
	}
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleListMySubscribers(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	cursor := security.SanitizeText(r.URL.Query().Get("cursor"), 24, false)
	limit, _ := strconv.Atoi(r.URL.Query().Get("limit"))
	resp := h.ensureSubscriptionsService().ListSubscribers(claims.UserID, country, cursor, limit)
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleGetSubscriptionAnalytics(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	rangeKey := security.SanitizeText(r.URL.Query().Get("range"), 8, false)
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	resp := h.ensureSubscriptionsService().GetAnalytics(claims.UserID, rangeKey, country)
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleListMySubscriptions(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	resp := h.ensureSubscriptionsService().ListMySubscriptions(claims.UserID, country)
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleGetCreatorSubscriptionPlans(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	creatorID := security.SanitizeText(r.PathValue("creatorId"), 128, false)
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	resp, err := h.ensureSubscriptionsService().GetCreatorPlans(claims.UserID, creatorID, country)
	if err != nil {
		writeSubErr(w, err)
		return
	}
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleCreateSubscriptionCheckout(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	var req subscriptions.CreateCheckoutRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8*1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_sub_checkout", err, sanitizer.GenericErrorMessage)
		return
	}
	if headerKey := strings.TrimSpace(r.Header.Get("Idempotency-Key")); headerKey != "" && strings.TrimSpace(req.IdempotencyKey) == "" {
		req.IdempotencyKey = headerKey
	}
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	resp, err := h.ensureSubscriptionsService().CreateCheckout(claims.UserID, deviceFP, ipFP, country, req)
	if err != nil {
		writeSubErr(w, err)
		return
	}
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleGetSubscriptionIntentStatus(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	intentID := security.SanitizeText(r.PathValue("intentId"), 128, false)
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	resp, err := h.ensureSubscriptionsService().GetIntentStatus(claims.UserID, intentID, country)
	if err != nil {
		writeSubErr(w, err)
		return
	}
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleUnsubscribe(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	subID := security.SanitizeText(r.PathValue("subscriptionId"), 128, false)
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	resp, err := h.ensureSubscriptionsService().Unsubscribe(claims.UserID, subID, deviceFP, ipFP, country)
	if err != nil {
		writeSubErr(w, err)
		return
	}
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

// handleSubscriptionStatusWindow returns an HTTPS status page with zero hardcoded client deeplinks.
func (h *Handler) handleSubscriptionStatusWindow(w http.ResponseWriter, r *http.Request) {
	state := strings.ToLower(strings.TrimSpace(r.URL.Query().Get("state")))
	title := "Awaiting confirmation"
	body := "You can close this window and return to Telefam. Your subscription activates automatically once payment is confirmed."
	if state == "cancelled" {
		title = "Checkout cancelled"
		body = "No charge was completed. You can close this window and return to Telefam."
	}
	w.Header().Set("Content-Type", "text/html; charset=utf-8")
	w.Header().Set("Cache-Control", "no-store")
	w.Header().Set("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'")
	_, _ = io.WriteString(w, `<!doctype html><html><head><meta charset="utf-8"><title>Telefam</title></head><body style="font-family:Inter,sans-serif;text-align:center;padding:48px;background:#070709;color:#FFFFFF;"><h2 style="color:#E50924;">`+title+`</h2><p style="color:#9AA1AE;">`+body+`</p></body></html>`)
}

func writeSubErr(w http.ResponseWriter, err error) {
	switch {
	case errors.Is(err, subscriptions.ErrInvalidAmount):
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "sub_invalid_amount", err, "Price must be between KES 50 and KES 50,000.")
	case errors.Is(err, subscriptions.ErrSelfSubscribe):
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "sub_self_forbidden", err, "You cannot subscribe to your own profile.")
	case errors.Is(err, subscriptions.ErrIdempotencyConflict):
		sanitizer.WriteSanitizedError(w, http.StatusConflict, "sub_idempotency_conflict", err, "Idempotency key was already used with different subscription parameters.")
	case errors.Is(err, subscriptions.ErrInvalidSignature):
		sanitizer.WriteSanitizedError(w, http.StatusUnauthorized, "sub_invalid_signature", err, "Webhook signature verification failed.")
	case errors.Is(err, subscriptions.ErrAmountMismatch):
		sanitizer.WriteSanitizedError(w, http.StatusUnprocessableEntity, "sub_amount_mismatch", err, "Verified payment amount or currency does not match the subscription order.")
	case errors.Is(err, subscriptions.ErrGatewayUnconfigured):
		sanitizer.WriteSanitizedError(w, http.StatusServiceUnavailable, "sub_gateway_unconfigured", err, "Payment gateway credentials are not configured on the server.")
	case errors.Is(err, subscriptions.ErrGatewayRejected):
		sanitizer.WriteSanitizedError(w, http.StatusBadGateway, "sub_gateway_rejected", err, "Payment provider rejected the request.")
	case errors.Is(err, subscriptions.ErrForbidden):
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "sub_forbidden", err, "Action not permitted.")
	case errors.Is(err, subscriptions.ErrNotFound):
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "sub_not_found", err, "Subscription resource not found.")
	default:
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "sub_bad_request", err, "Invalid subscription request.")
	}
}
