package campaigns

import (
	"fmt"
	"net"
	"net/url"
	"regexp"
	"strings"

	"telefam.company/backend/internal/security"
)

var e164Pattern = regexp.MustCompile(`^\+[1-9][0-9]{6,14}$`)

// validateSafeHTTPSURL enforces strict https:// scheme and blocks loopback, private, and link-local hosts.
func validateSafeHTTPSURL(raw string, allowedHosts []string) (string, error) {
	trimmed := strings.TrimSpace(raw)
	if trimmed == "" || len(trimmed) > 512 {
		return "", fmt.Errorf("%w: invalid url", ErrInvalidInput)
	}
	u, err := url.Parse(trimmed)
	if err != nil || !strings.EqualFold(u.Scheme, "https") || u.Host == "" {
		return "", fmt.Errorf("%w: url must use https", ErrInvalidInput)
	}
	host := strings.ToLower(u.Hostname())
	if host == "" || host == "localhost" || strings.HasSuffix(host, ".local") || strings.HasSuffix(host, ".internal") {
		return "", fmt.Errorf("%w: disallowed host", ErrInvalidInput)
	}
	if ip := net.ParseIP(host); ip != nil {
		if ip.IsLoopback() || ip.IsPrivate() || ip.IsLinkLocalUnicast() || ip.IsLinkLocalMulticast() || ip.IsUnspecified() {
			return "", fmt.Errorf("%w: disallowed ip host", ErrInvalidInput)
		}
	}
	if len(allowedHosts) > 0 {
		matched := false
		for _, allowed := range allowedHosts {
			a := strings.ToLower(strings.TrimSpace(allowed))
			if host == a || strings.HasSuffix(host, "."+a) {
				matched = true
				break
			}
		}
		if !matched {
			return "", fmt.Errorf("%w: url host must match allowed store domain", ErrInvalidInput)
		}
	}
	return u.String(), nil
}

func sanitizeGoalConfig(goal GoalType, cfg GoalConfig) (GoalConfig, error) {
	out := GoalConfig{
		CTALabel: security.SanitizeText(cfg.CTALabel, 32, false),
	}
	for i, interest := range cfg.TargetInterests {
		if i >= 8 {
			break
		}
		clean := security.SanitizeText(interest, 32, false)
		if clean != "" {
			out.TargetInterests = append(out.TargetInterests, clean)
		}
	}

	switch goal {
	case GoalVideoViews:
		pacing := strings.ToLower(strings.TrimSpace(cfg.DeliveryPacing))
		if pacing != "boost" {
			pacing = "standard"
		}
		out.DeliveryPacing = pacing
		out.SkipIfWatched = cfg.SkipIfWatched

	case GoalLikesComments:
		focus := strings.ToLower(strings.TrimSpace(cfg.EngagementFocus))
		if focus != "likes" && focus != "comments" {
			focus = "balanced"
		}
		out.EngagementFocus = focus
		out.PinnedPrompt = security.SanitizeText(cfg.PinnedPrompt, 120, false)
		out.CommentFilter = cfg.CommentFilter

	case GoalFollowers:
		out.HighlightLine = security.SanitizeText(cfg.HighlightLine, 80, false)
		if out.CTALabel == "" {
			out.CTALabel = "Follow"
		}

	case GoalSeriesFollowers:
		sid := strings.TrimSpace(cfg.TargetSeriesID)
		if sid == "" {
			return out, fmt.Errorf("%w: target series is required", ErrInvalidInput)
		}
		out.TargetSeriesID = security.SanitizeText(sid, 64, false)
		out.StartFromEpisode1 = cfg.StartFromEpisode1
		if out.CTALabel == "" {
			out.CTALabel = "Follow Series"
		}

	case GoalGetSales:
		dest, err := validateSafeHTTPSURL(cfg.DestinationURL, nil)
		if err != nil {
			return out, fmt.Errorf("%w: valid https product URL is required", ErrInvalidInput)
		}
		out.DestinationURL = dest
		out.ProductName = security.SanitizeText(cfg.ProductName, 80, false)
		out.ProductPrice = security.SanitizeText(cfg.ProductPrice, 32, false)
		out.PromoCode = security.SanitizeText(cfg.PromoCode, 32, false)
		out.EnableUTM = cfg.EnableUTM
		if out.CTALabel == "" {
			out.CTALabel = "Shop Now"
		}

	case GoalAppInstalls:
		appName := security.SanitizeText(cfg.AppName, 60, false)
		if appName == "" {
			return out, fmt.Errorf("%w: app name is required", ErrInvalidInput)
		}
		out.AppName = appName
		if strings.TrimSpace(cfg.PlayStoreURL) != "" {
			u, err := validateSafeHTTPSURL(cfg.PlayStoreURL, []string{"play.google.com"})
			if err != nil {
				return out, fmt.Errorf("%w: Play Store URL must be play.google.com https", ErrInvalidInput)
			}
			out.PlayStoreURL = u
		}
		if strings.TrimSpace(cfg.AppStoreURL) != "" {
			u, err := validateSafeHTTPSURL(cfg.AppStoreURL, []string{"apps.apple.com"})
			if err != nil {
				return out, fmt.Errorf("%w: App Store URL must be apps.apple.com https", ErrInvalidInput)
			}
			out.AppStoreURL = u
		}
		if out.PlayStoreURL == "" && out.AppStoreURL == "" {
			return out, fmt.Errorf("%w: provide at least one Play Store or App Store URL", ErrInvalidInput)
		}
		if out.CTALabel == "" {
			out.CTALabel = "Install"
		}

	case GoalWebsiteTraffic:
		dest, err := validateSafeHTTPSURL(cfg.DestinationURL, nil)
		if err != nil {
			return out, fmt.Errorf("%w: valid https website URL is required", ErrInvalidInput)
		}
		out.DestinationURL = dest
		out.EnableUTM = cfg.EnableUTM
		if out.CTALabel == "" {
			out.CTALabel = "Learn More"
		}

	case GoalBookings:
		mode := strings.ToLower(strings.TrimSpace(cfg.ResponseMode))
		if mode != "in_app_form" {
			mode = "external_link"
		}
		out.ResponseMode = mode
		out.ServiceTitle = security.SanitizeText(cfg.ServiceTitle, 80, false)
		out.AvailableSlots = security.SanitizeText(cfg.AvailableSlots, 160, false)
		if mode == "external_link" {
			dest, err := validateSafeHTTPSURL(cfg.DestinationURL, nil)
			if err != nil {
				return out, fmt.Errorf("%w: valid https booking URL is required", ErrInvalidInput)
			}
			out.DestinationURL = dest
		} else {
			if out.ServiceTitle == "" {
				return out, fmt.Errorf("%w: service title is required for in-app booking", ErrInvalidInput)
			}
			out.RequireConsent = true
			out.FormFields = sanitizeFormFields(cfg.FormFields)
		}
		if out.CTALabel == "" {
			out.CTALabel = "Book Now"
		}

	case GoalApplicationsForms:
		mode := strings.ToLower(strings.TrimSpace(cfg.ResponseMode))
		if mode != "in_app_form" {
			mode = "external_link"
		}
		out.ResponseMode = mode
		out.FormHeadline = security.SanitizeText(cfg.FormHeadline, 80, false)
		out.RequireConsent = cfg.RequireConsent
		if mode == "external_link" {
			dest, err := validateSafeHTTPSURL(cfg.DestinationURL, nil)
			if err != nil {
				return out, fmt.Errorf("%w: valid https form URL is required", ErrInvalidInput)
			}
			out.DestinationURL = dest
		} else {
			if out.FormHeadline == "" {
				return out, fmt.Errorf("%w: form headline is required for in-app form", ErrInvalidInput)
			}
			fields := sanitizeFormFields(cfg.FormFields)
			if len(fields) == 0 {
				return out, fmt.Errorf("%w: at least one form field is required", ErrInvalidInput)
			}
			out.FormFields = fields
		}
		if out.CTALabel == "" {
			out.CTALabel = "Apply Now"
		}

	case GoalWhatsAppCall:
		mode := strings.ToLower(strings.TrimSpace(cfg.ContactMode))
		if mode != "call" && mode != "both" {
			mode = "whatsapp"
		}
		phone := strings.ReplaceAll(strings.TrimSpace(cfg.PhoneE164), " ", "")
		if !e164Pattern.MatchString(phone) {
			return out, fmt.Errorf("%w: phone number must use E.164 format (e.g. +254712345678)", ErrInvalidInput)
		}
		out.ContactMode = mode
		out.PhoneE164 = phone
		out.WhatsAppMessage = security.SanitizeText(cfg.WhatsAppMessage, 160, false)
		out.BusinessHours = security.SanitizeText(cfg.BusinessHours, 80, false)
		if out.CTALabel == "" {
			if mode == "call" {
				out.CTALabel = "Call Now"
			} else {
				out.CTALabel = "WhatsApp"
			}
		}

	default:
		return out, fmt.Errorf("%w: unsupported goal type", ErrInvalidInput)
	}

	return out, nil
}

func sanitizeFormFields(raw []FormFieldDef) []FormFieldDef {
	out := make([]FormFieldDef, 0, len(raw))
	seen := make(map[string]struct{})
	for i, f := range raw {
		if i >= 6 {
			break
		}
		label := security.SanitizeText(f.Label, 48, false)
		if label == "" {
			continue
		}
		key := strings.ToLower(security.SanitizeText(f.Key, 32, false))
		key = strings.ReplaceAll(key, " ", "_")
		if key == "" {
			key = fmt.Sprintf("field_%d", i+1)
		}
		if _, dup := seen[key]; dup {
			continue
		}
		seen[key] = struct{}{}
		ftype := strings.ToLower(strings.TrimSpace(f.Type))
		switch ftype {
		case "email", "phone", "select":
		default:
			ftype = "text"
		}
		var opts []string
		if ftype == "select" {
			for j, opt := range f.Options {
				if j >= 8 {
					break
				}
				c := security.SanitizeText(opt, 40, false)
				if c != "" {
					opts = append(opts, c)
				}
			}
		}
		out = append(out, FormFieldDef{
			Key:      key,
			Label:    label,
			Type:     ftype,
			Required: f.Required,
			Options:  opts,
		})
	}
	return out
}
