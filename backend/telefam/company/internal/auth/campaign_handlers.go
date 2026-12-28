package auth

import (
	"encoding/json"
	"errors"
	"net/http"
	"os"
	"strings"

	"telefam.company/backend/internal/campaigns"
	sanitizer "telefam.company/backend/internal/errors"
	"telefam.company/backend/internal/security"
)

func (h *Handler) ensureCampaignsService() *campaigns.Service {
	h.mu.Lock()
	if h.campaigns == nil {
		h.campaigns = campaigns.NewService(campaigns.HostHooks{
			ResolvePost: func(postID string) (campaigns.PostInfo, bool) {
				if h.posts == nil {
					return campaigns.PostInfo{}, false
				}
				p, ok := h.posts.GetPost(postID)
				if !ok || p == nil {
					return campaigns.PostInfo{}, false
				}
				thumb := ""
				if p.ThumbnailMediaID != "" {
					thumb = "/v1/media/photo/" + p.ThumbnailMediaID
				} else if len(p.PhotoMediaIDs) > 0 {
					thumb = "/v1/media/photo/" + p.PhotoMediaIDs[0]
				}
				title := p.Caption
				if title == "" {
					title = p.TextContent
				}
				if len(title) > 60 {
					title = title[:60]
				}
				return campaigns.PostInfo{
					PostID:       p.PostID,
					AuthorUserID: p.AuthorUserID,
					Title:        title,
					ThumbnailURL: thumb,
					IsVideo:      p.VideoMediaID != "",
				}, true
			},
			ResolveEmail: func(userID string) string {
				h.mu.Lock()
				defer h.mu.Unlock()
				return h.userEmails[userID]
			},
			AuditRecord: func(userID, event, deviceFP, ipFP string, meta map[string]string) {
				h.audit.Record(userID, event, deviceFP, ipFP, meta)
			},
			NotifyUser: func(userID, title, body, refID string) {
				h.emitUserNotification(userID, userID, "campaign", title, body, refID, "", "")
			},
			PublicBase: strings.TrimSpace(os.Getenv("TELEFAM_PUBLIC_BASE_URL")),
			Gateways:   h.ensureStarsService().Gateways,
		})
	}
	svc := h.campaigns
	h.mu.Unlock()
	return svc
}

// ---------- Series ----------

func (h *Handler) handleListMySeries(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	items := h.ensureCampaignsService().ListCreatorSeries(claims.UserID)
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, map[string]any{"items": items})
}

func (h *Handler) handleCreateSeries(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	var req campaigns.CreateSeriesRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16*1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_series", err, sanitizer.GenericErrorMessage)
		return
	}
	ser, err := h.ensureCampaignsService().CreateSeries(claims.UserID, req)
	if err != nil {
		writeCampaignErr(w, err)
		return
	}
	writeJSON(w, http.StatusCreated, ser)
}

func (h *Handler) handleAddSeriesItems(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	seriesID := strings.TrimSpace(r.PathValue("seriesId"))
	var req campaigns.AddSeriesItemsRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16*1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_series_items", err, sanitizer.GenericErrorMessage)
		return
	}
	ser, err := h.ensureCampaignsService().AddSeriesItems(claims.UserID, seriesID, req)
	if err != nil {
		writeCampaignErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, ser)
}

// ---------- Tiers & Quote ----------

func (h *Handler) handleListCampaignTiers(w http.ResponseWriter, r *http.Request) {
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	items := h.ensureCampaignsService().ListTiers(country, false)
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, map[string]any{"tiers": items})
}

func (h *Handler) handleQuoteCampaign(w http.ResponseWriter, r *http.Request) {
	_, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	var req campaigns.QuoteRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4*1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_campaign_quote", err, sanitizer.GenericErrorMessage)
		return
	}
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	quote, err := h.ensureCampaignsService().BuildQuote(country, req)
	if err != nil {
		writeCampaignErr(w, err)
		return
	}
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, quote)
}

// ---------- Campaigns CRUD ----------

func (h *Handler) handleCreateCampaign(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	var req campaigns.SaveCampaignRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 64*1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_campaign", err, sanitizer.GenericErrorMessage)
		return
	}
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	c, err := h.ensureCampaignsService().CreateCampaign(claims.UserID, country, req)
	if err != nil {
		writeCampaignErr(w, err)
		return
	}
	writeJSON(w, http.StatusCreated, c)
}

func (h *Handler) handleUpdateCampaign(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	campaignID := strings.TrimSpace(r.PathValue("campaignId"))
	var req campaigns.SaveCampaignRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 64*1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_campaign_update", err, sanitizer.GenericErrorMessage)
		return
	}
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	c, err := h.ensureCampaignsService().UpdateCampaignDraft(claims.UserID, campaignID, country, req)
	if err != nil {
		writeCampaignErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, c)
}

func (h *Handler) handleListCampaigns(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	status := security.SanitizeText(r.URL.Query().Get("status"), 32, false)
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	items := h.ensureCampaignsService().ListOwnerCampaigns(claims.UserID, status, country)
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, map[string]any{"items": items})
}

func (h *Handler) handleGetCampaign(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	campaignID := strings.TrimSpace(r.PathValue("campaignId"))
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	c, err := h.ensureCampaignsService().GetOwnerCampaign(claims.UserID, campaignID, country)
	if err != nil {
		writeCampaignErr(w, err)
		return
	}
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, c)
}

// ---------- Checkout, Renew & Polling ----------

func (h *Handler) handleCheckoutCampaign(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	campaignID := strings.TrimSpace(r.PathValue("campaignId"))
	var req campaigns.CheckoutRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8*1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_campaign_checkout", err, sanitizer.GenericErrorMessage)
		return
	}
	if hk := strings.TrimSpace(r.Header.Get("Idempotency-Key")); hk != "" && strings.TrimSpace(req.IdempotencyKey) == "" {
		req.IdempotencyKey = hk
	}
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	intent, err := h.ensureCampaignsService().CreateCheckoutIntent(claims.UserID, campaignID, country, "initial", req)
	if err != nil {
		writeCampaignErr(w, err)
		return
	}
	writeJSON(w, http.StatusCreated, intent)
}

func (h *Handler) handleRenewCampaignCheckout(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	campaignID := strings.TrimSpace(r.PathValue("campaignId"))
	var req campaigns.CheckoutRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8*1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_campaign_renew", err, sanitizer.GenericErrorMessage)
		return
	}
	if hk := strings.TrimSpace(r.Header.Get("Idempotency-Key")); hk != "" && strings.TrimSpace(req.IdempotencyKey) == "" {
		req.IdempotencyKey = hk
	}
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	intent, err := h.ensureCampaignsService().CreateCheckoutIntent(claims.UserID, campaignID, country, "renew", req)
	if err != nil {
		writeCampaignErr(w, err)
		return
	}
	writeJSON(w, http.StatusCreated, intent)
}

func (h *Handler) handleGetCampaignIntentStatus(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	intentID := strings.TrimSpace(r.PathValue("intentId"))
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	resp, err := h.ensureCampaignsService().GetIntentStatus(claims.UserID, intentID, country)
	if err != nil {
		writeCampaignErr(w, err)
		return
	}
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

// ---------- Analytics & Submissions ----------

func (h *Handler) handleGetCampaignAnalytics(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	campaignID := strings.TrimSpace(r.PathValue("campaignId"))
	rangeKey := security.SanitizeText(r.URL.Query().Get("range"), 8, false)
	country := security.SanitizeText(r.URL.Query().Get("country"), 4, false)
	resp, err := h.ensureCampaignsService().GetCampaignAnalytics(claims.UserID, campaignID, rangeKey, country)
	if err != nil {
		writeCampaignErr(w, err)
		return
	}
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleSubmitCampaignForm(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	campaignID := strings.TrimSpace(r.PathValue("campaignId"))
	var req campaigns.CreateSubmissionRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16*1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_campaign_form", err, sanitizer.GenericErrorMessage)
		return
	}
	sub, err := h.ensureCampaignsService().SubmitCampaignForm(claims.UserID, campaignID, req)
	if err != nil {
		writeCampaignErr(w, err)
		return
	}
	writeJSON(w, http.StatusCreated, sub)
}

func (h *Handler) handleListCampaignSubmissions(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	campaignID := strings.TrimSpace(r.PathValue("campaignId"))
	items, err := h.ensureCampaignsService().ListCampaignSubmissions(claims.UserID, campaignID)
	if err != nil {
		writeCampaignErr(w, err)
		return
	}
	w.Header().Set("Cache-Control", "no-store")
	writeJSON(w, http.StatusOK, map[string]any{"items": items})
}

// ---------- Admin Endpoints ----------

func (h *Handler) handleAdminUpdateCampaignTier(w http.ResponseWriter, r *http.Request) {
	if !h.requireAdminKey(w, r) {
		return
	}
	code := strings.TrimSpace(r.PathValue("code"))
	var req campaigns.AdminUpdateTierRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8*1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_admin_tier", err, sanitizer.GenericErrorMessage)
		return
	}
	tier, err := h.ensureCampaignsService().AdminUpdateTier("admin_api_key", code, req)
	if err != nil {
		writeCampaignErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, tier)
}

func (h *Handler) handleAdminListPendingCampaigns(w http.ResponseWriter, r *http.Request) {
	if !h.requireAdminKey(w, r) {
		return
	}
	items := h.ensureCampaignsService().AdminListPendingReviews()
	writeJSON(w, http.StatusOK, map[string]any{"items": items})
}

func (h *Handler) handleAdminCampaignVerdict(w http.ResponseWriter, r *http.Request) {
	if !h.requireAdminKey(w, r) {
		return
	}
	campaignID := strings.TrimSpace(r.PathValue("campaignId"))
	var req campaigns.AdminVerdictRequest
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8*1024)).Decode(&req); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_admin_verdict", err, sanitizer.GenericErrorMessage)
		return
	}
	c, err := h.ensureCampaignsService().AdminApplyVerdict("admin_api_key", campaignID, req)
	if err != nil {
		writeCampaignErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, c)
}

func writeCampaignErr(w http.ResponseWriter, err error) {
	switch {
	case errors.Is(err, campaigns.ErrNotFound):
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "campaign_not_found", err, "Campaign or resource not found.")
	case errors.Is(err, campaigns.ErrForbidden):
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "campaign_forbidden", err, "Access denied.")
	case errors.Is(err, campaigns.ErrTierConflict):
		sanitizer.WriteSanitizedError(w, http.StatusConflict, "campaign_tier_conflict", err, "Tier pricing changed. Please review the updated total.")
	case errors.Is(err, campaigns.ErrInvalidStatus):
		sanitizer.WriteSanitizedError(w, http.StatusConflict, "campaign_invalid_status", err, "Campaign status does not allow this action.")
	case errors.Is(err, campaigns.ErrInvalidSignature):
		sanitizer.WriteSanitizedError(w, http.StatusUnauthorized, "campaign_bad_webhook_sig", err, "Invalid signature.")
	case errors.Is(err, campaigns.ErrAmountMismatch):
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "campaign_amount_mismatch", err, "Payment amount mismatch.")
	case errors.Is(err, campaigns.ErrGatewayUnavailable):
		sanitizer.WriteSanitizedError(w, http.StatusBadGateway, "campaign_gateway_unavailable", err, "Payment provider is temporarily unavailable.")
	case errors.Is(err, campaigns.ErrUnsupportedProvider), errors.Is(err, campaigns.ErrInvalidInput):
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "campaign_invalid_input", err, err.Error())
	default:
		sanitizer.WriteSanitizedError(w, http.StatusInternalServerError, "campaign_internal_error", err, sanitizer.GenericErrorMessage)
	}
}
