package feeds

import (
	"context"
	"crypto/rand"
	"crypto/sha256"
	"encoding/hex"
	"errors"
	"fmt"
	"net/http"
	"os"
	"sort"
	"strings"
	"sync"
	"time"

	"telefam.company/backend/internal/posts"
	"telefam.company/backend/internal/security"
)

var (
	ErrPostTranslateForbidden = errors.New("post translation forbidden")
	ErrPostTranslateInvalid   = errors.New("invalid post translation request")
)

type TranslatePostRequest struct {
	TargetLang     string `json:"target_lang"`
	TargetLanguage string `json:"target_language,omitempty"`
}

type PostTranslateResponse struct {
	Success        bool   `json:"success"`
	PostID         string `json:"post_id"`
	TargetLang     string `json:"target_lang"`
	SourceLang     string `json:"source_lang"`
	DetectedLang   string `json:"detected_lang"`
	OriginalText   string `json:"original_text"`
	TranslatedText string `json:"translated_text"`
	Cached         bool   `json:"cached"`
	ServerEpochMs  int64  `json:"server_epoch_ms"`
}

type PostTranslationEngine struct {
	mu           sync.RWMutex
	translations map[string]cachedTranslation
	httpClient   *http.Client
	translateURL string
}

func NewPostTranslationEngine() *PostTranslationEngine {
	tURL := strings.TrimSpace(os.Getenv("TELEFAM_TRANSLATE_URL"))
	if tURL == "" {
		tURL = "https://translate.googleapis.com/translate_a/single"
	}
	return &PostTranslationEngine{
		translations: make(map[string]cachedTranslation),
		httpClient:   &http.Client{Timeout: 5 * time.Second},
		translateURL: tURL,
	}
}

func (e *PostTranslationEngine) SetTranslationEndpoint(rawURL string) {
	e.mu.Lock()
	defer e.mu.Unlock()
	if strings.TrimSpace(rawURL) != "" {
		e.translateURL = strings.TrimSpace(rawURL)
	}
}

func (e *PostTranslationEngine) TranslatePost(
	ctx context.Context,
	callerID string,
	post *posts.StoredPost,
	postAuthor AuthorSummary,
	isBlocked func(a, b string) bool,
	targetLangRaw string,
) (PostTranslateResponse, error) {
	targetLang := sanitizeLangCode(targetLangRaw)
	if targetLang == "" {
		return PostTranslateResponse{}, ErrPostTranslateInvalid
	}
	if post == nil {
		return PostTranslateResponse{}, posts.ErrPostNotFound
	}
	if isBlocked != nil && (isBlocked(callerID, post.AuthorUserID) || isBlocked(post.AuthorUserID, callerID)) {
		return PostTranslateResponse{}, ErrPostTranslateForbidden
	}
	if !CanViewPost(callerID, post, postAuthor) {
		return PostTranslateResponse{}, ErrPostTranslateForbidden
	}

	originalText := strings.TrimSpace(post.TextContent)
	if post.Mode != posts.ModeText || originalText == "" {
		if strings.TrimSpace(post.Caption) != "" {
			originalText = strings.TrimSpace(post.Caption)
		}
	}
	if originalText == "" {
		return PostTranslateResponse{}, ErrPostTranslateInvalid
	}

	sum := sha256.Sum256([]byte(originalText))
	cacheKey := fmt.Sprintf("%s|%s|%s", post.PostID, targetLang, hex.EncodeToString(sum[:]))

	e.mu.RLock()
	cached, hit := e.translations[cacheKey]
	endpoint := e.translateURL
	client := e.httpClient
	e.mu.RUnlock()

	nowMs := time.Now().UTC().UnixMilli()
	if hit {
		return PostTranslateResponse{
			Success:        true,
			PostID:         post.PostID,
			TargetLang:     targetLang,
			SourceLang:     cached.DetectedLang,
			DetectedLang:   cached.DetectedLang,
			OriginalText:   originalText,
			TranslatedText: cached.TranslatedText,
			Cached:         true,
			ServerEpochMs:  nowMs,
		}, nil
	}

	translated, detected, err := fetchTranslation(ctx, client, endpoint, originalText, targetLang)
	if err != nil {
		return PostTranslateResponse{}, fmt.Errorf("%w: %v", ErrTranslationUnavailable, err)
	}

	e.mu.Lock()
	e.translations[cacheKey] = cachedTranslation{
		TranslatedText: translated,
		DetectedLang:   detected,
		UpdatedAtMs:    nowMs,
	}
	e.mu.Unlock()

	return PostTranslateResponse{
		Success:        true,
		PostID:         post.PostID,
		TargetLang:     targetLang,
		SourceLang:     detected,
		DetectedLang:   detected,
		OriginalText:   originalText,
		TranslatedText: translated,
		Cached:         false,
		ServerEpochMs:  nowMs,
	}, nil
}

type NotificationDTO struct {
	NotificationID    string `json:"notification_id"`
	ActorUserID       string `json:"actor_user_id"`
	ActorUsername     string `json:"actor_username"`
	ActorFullName     string `json:"actor_full_name"`
	ActorAvatarURL    string `json:"actor_avatar_url,omitempty"`
	ActorVerified     bool   `json:"actor_verified"`
	ActorIsFollowing  bool   `json:"actor_is_following"`
	Kind              string `json:"kind"`
	Title             string `json:"title"`
	Body              string `json:"body"`
	PostID            string `json:"post_id,omitempty"`
	CommentID         string `json:"comment_id,omitempty"`
	ConversationID    string `json:"conversation_id,omitempty"`
	MediaThumbnailURL string `json:"media_thumbnail_url,omitempty"`
	TargetMode        string `json:"target_mode,omitempty"`
	DeepLink          string `json:"deep_link,omitempty"`
	GroupKey          string `json:"group_key,omitempty"`
	GroupCount        int    `json:"group_count"`
	MatchClaimID      string `json:"match_claim_id,omitempty"`
	ViolationCaseID   string `json:"violation_case_id,omitempty"`
	ReasonCode        string `json:"reason_code,omitempty"`
	IsRead            bool   `json:"is_read"`
	CreatedAtMs       int64  `json:"created_at_ms"`
}

type NotificationEmitOptions struct {
	Kind              string
	Title             string
	Body              string
	PostID            string
	CommentID         string
	ConversationID    string
	MediaThumbnailURL string
	TargetMode        string
	DeepLink          string
	GroupKey          string
	DedupeKey         string
	MatchClaimID      string
	ViolationCaseID   string
	ReasonCode        string
	AllowSelf         bool
}

type storedNotification struct {
	RecipientUserID string
	DedupeKey       string
	IsCleared       bool
	DTO             NotificationDTO
}

type NotificationsPageResponse struct {
	Success       bool              `json:"success"`
	Items         []NotificationDTO `json:"items"`
	Filter        string            `json:"filter"`
	Page          int               `json:"page"`
	PageSize      int               `json:"page_size"`
	HasMore       bool              `json:"has_more"`
	UnreadCount   int               `json:"unread_count"`
	ServerEpochMs int64             `json:"server_epoch_ms"`
}

type MarkNotificationsReadRequest struct {
	NotificationIDs []string `json:"notification_ids,omitempty"`
	MarkAll         bool     `json:"mark_all,omitempty"`
}

type NotificationEngine struct {
	mu          sync.RWMutex
	byRecipient map[string][]*storedNotification
}

func NewNotificationEngine() *NotificationEngine {
	return &NotificationEngine{
		byRecipient: make(map[string][]*storedNotification),
	}
}

func newNotificationID() string {
	var b [12]byte
	_, _ = rand.Read(b[:])
	return "ntf_" + hex.EncodeToString(b[:])
}

func (n *NotificationEngine) Emit(
	recipientUserID string,
	actor AuthorSummary,
	kind, title, body, postID, commentID, conversationID string,
) {
	_, _ = n.EmitRich(recipientUserID, actor, NotificationEmitOptions{
		Kind:           kind,
		Title:          title,
		Body:           body,
		PostID:         postID,
		CommentID:      commentID,
		ConversationID: conversationID,
	})
}

func (n *NotificationEngine) EmitRich(
	recipientUserID string,
	actor AuthorSummary,
	opts NotificationEmitOptions,
) (NotificationDTO, bool) {
	recipient := strings.TrimSpace(recipientUserID)
	if recipient == "" || (!opts.AllowSelf && recipient == actor.UserID) {
		return NotificationDTO{}, false
	}
	cleanKind := strings.ToLower(security.SanitizeText(opts.Kind, 32, false))
	if cleanKind == "" {
		cleanKind = "system"
	}
	cleanTitle := security.SanitizeText(opts.Title, 120, false)
	cleanBody := security.SanitizeText(opts.Body, 280, true)
	cleanPostID := security.SanitizeText(opts.PostID, 80, false)
	cleanCommentID := security.SanitizeText(opts.CommentID, 80, false)
	cleanConvID := security.SanitizeText(opts.ConversationID, 120, false)
	cleanGroupKey := security.SanitizeText(opts.GroupKey, 160, false)
	cleanDedupeKey := security.SanitizeText(opts.DedupeKey, 160, false)
	cleanThumb := security.SanitizeText(opts.MediaThumbnailURL, 512, false)
	cleanTargetMode := strings.ToLower(security.SanitizeText(opts.TargetMode, 32, false))
	cleanDeepLink := security.SanitizeText(opts.DeepLink, 240, false)
	cleanClaimID := security.SanitizeText(opts.MatchClaimID, 80, false)
	cleanCaseID := security.SanitizeText(opts.ViolationCaseID, 80, false)
	cleanReason := security.SanitizeText(opts.ReasonCode, 80, false)
	nowMs := time.Now().UTC().UnixMilli()

	n.mu.Lock()
	defer n.mu.Unlock()
	list := n.byRecipient[recipient]

	// Idempotent dedupe (e.g., first-time welcome message)
	if cleanDedupeKey != "" {
		for _, existing := range list {
			if existing != nil && existing.DedupeKey == cleanDedupeKey {
				return existing.DTO, false
			}
		}
	}

	// Smart grouping for likes, comments, replies, and reposts on the same post/video
	if cleanGroupKey != "" {
		for _, existing := range list {
			if existing != nil && !existing.IsCleared && existing.DTO.GroupKey == cleanGroupKey {
				existing.DTO.GroupCount++
				if existing.DTO.GroupCount < 2 {
					existing.DTO.GroupCount = 2
				}
				existing.DTO.ActorUserID = actor.UserID
				existing.DTO.ActorUsername = actor.Username
				existing.DTO.ActorFullName = actor.FullName
				existing.DTO.ActorAvatarURL = actor.AvatarURL
				existing.DTO.ActorVerified = actor.IsVerified
				existing.DTO.Title = cleanTitle
				existing.DTO.Body = cleanBody
				if cleanCommentID != "" {
					existing.DTO.CommentID = cleanCommentID
				}
				if cleanThumb != "" {
					existing.DTO.MediaThumbnailURL = cleanThumb
				}
				if cleanDeepLink != "" {
					existing.DTO.DeepLink = cleanDeepLink
				}
				existing.DTO.IsRead = false
				existing.DTO.CreatedAtMs = nowMs
				return existing.DTO, true
			}
		}
	}

	item := &storedNotification{
		RecipientUserID: recipient,
		DedupeKey:       cleanDedupeKey,
		IsCleared:       false,
		DTO: NotificationDTO{
			NotificationID:    newNotificationID(),
			ActorUserID:       actor.UserID,
			ActorUsername:     actor.Username,
			ActorFullName:     actor.FullName,
			ActorAvatarURL:    actor.AvatarURL,
			ActorVerified:     actor.IsVerified,
			Kind:              cleanKind,
			Title:             cleanTitle,
			Body:              cleanBody,
			PostID:            cleanPostID,
			CommentID:         cleanCommentID,
			ConversationID:    cleanConvID,
			MediaThumbnailURL: cleanThumb,
			TargetMode:        cleanTargetMode,
			DeepLink:          cleanDeepLink,
			GroupKey:          cleanGroupKey,
			GroupCount:        1,
			MatchClaimID:      cleanClaimID,
			ViolationCaseID:   cleanCaseID,
			ReasonCode:        cleanReason,
			IsRead:            false,
			CreatedAtMs:       nowMs,
		},
	}

	list = append(list, item)
	if len(list) > 500 {
		list = list[len(list)-500:]
	}
	n.byRecipient[recipient] = list
	return item.DTO, true
}

func matchesNotificationFilter(kind, filter string) bool {
	switch filter {
	case "", "all":
		return true
	case "likes":
		return kind == "like" || kind == "likes_removed"
	case "comments":
		return kind == "comment" || kind == "reply"
	case "follows":
		return kind == "follow"
	case "alerts":
		return kind == "video_removed" || kind == "likes_removed" || kind == "violation" ||
			kind == "matched_video" || kind == "appeal_update" || kind == "system" || kind == "welcome"
	default:
		return true
	}
}

func (n *NotificationEngine) List(recipientUserID string, page, pageSize int) NotificationsPageResponse {
	return n.ListFiltered(recipientUserID, "all", page, pageSize, nil)
}

func (n *NotificationEngine) ListFiltered(
	recipientUserID string,
	filter string,
	page, pageSize int,
	enrichFollow func(actorUserID string) bool,
) NotificationsPageResponse {
	if page < 1 {
		page = 1
	}
	if pageSize <= 0 || pageSize > 50 {
		pageSize = 25
	}
	normFilter := strings.ToLower(strings.TrimSpace(filter))
	if normFilter == "" {
		normFilter = "all"
	}
	nowMs := time.Now().UTC().UnixMilli()

	n.mu.RLock()
	raw := n.byRecipient[recipientUserID]
	snapshot := make([]NotificationDTO, 0, len(raw))
	unread := 0
	for _, entry := range raw {
		if entry == nil || entry.RecipientUserID != recipientUserID || entry.IsCleared {
			continue
		}
		if !entry.DTO.IsRead {
			unread++
		}
		if !matchesNotificationFilter(entry.DTO.Kind, normFilter) {
			continue
		}
		snapshot = append(snapshot, entry.DTO)
	}
	n.mu.RUnlock()

	if enrichFollow != nil {
		for i := range snapshot {
			if snapshot[i].Kind == "follow" && snapshot[i].ActorUserID != "" {
				snapshot[i].ActorIsFollowing = enrichFollow(snapshot[i].ActorUserID)
			}
		}
	}

	sort.SliceStable(snapshot, func(i, j int) bool {
		return snapshot[i].CreatedAtMs > snapshot[j].CreatedAtMs
	})

	start := (page - 1) * pageSize
	if start >= len(snapshot) {
		return NotificationsPageResponse{
			Success:       true,
			Items:         []NotificationDTO{},
			Filter:        normFilter,
			Page:          page,
			PageSize:      pageSize,
			HasMore:       false,
			UnreadCount:   unread,
			ServerEpochMs: nowMs,
		}
	}
	end := min(len(snapshot), start+pageSize)
	return NotificationsPageResponse{
		Success:       true,
		Items:         snapshot[start:end],
		Filter:        normFilter,
		Page:          page,
		PageSize:      pageSize,
		HasMore:       end < len(snapshot),
		UnreadCount:   unread,
		ServerEpochMs: nowMs,
	}
}

func (n *NotificationEngine) MarkRead(recipientUserID string, ids []string, markAll bool) int {
	idSet := make(map[string]struct{}, len(ids))
	for _, rawID := range ids {
		clean := security.SanitizeText(rawID, 80, false)
		if clean != "" {
			idSet[clean] = struct{}{}
		}
	}

	n.mu.Lock()
	defer n.mu.Unlock()
	unread := 0
	for _, entry := range n.byRecipient[recipientUserID] {
		if entry == nil || entry.RecipientUserID != recipientUserID || entry.IsCleared {
			continue
		}
		if markAll {
			entry.DTO.IsRead = true
		} else if _, ok := idSet[entry.DTO.NotificationID]; ok {
			entry.DTO.IsRead = true
		}
		if !entry.DTO.IsRead {
			unread++
		}
	}
	return unread
}

// ClearAll soft-clears a user's visible notifications without removing server audit trails.
func (n *NotificationEngine) ClearAll(recipientUserID string) int {
	n.mu.Lock()
	defer n.mu.Unlock()
	cleared := 0
	for _, entry := range n.byRecipient[recipientUserID] {
		if entry == nil || entry.RecipientUserID != recipientUserID || entry.IsCleared {
			continue
		}
		entry.IsCleared = true
		entry.DTO.IsRead = true
		cleared++
	}
	return cleared
}
