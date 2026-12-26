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
	NotificationID string `json:"notification_id"`
	ActorUserID    string `json:"actor_user_id"`
	ActorUsername  string `json:"actor_username"`
	ActorFullName  string `json:"actor_full_name"`
	ActorAvatarURL string `json:"actor_avatar_url,omitempty"`
	ActorVerified  bool   `json:"actor_verified"`
	Kind           string `json:"kind"`
	Title          string `json:"title"`
	Body           string `json:"body"`
	PostID         string `json:"post_id,omitempty"`
	CommentID      string `json:"comment_id,omitempty"`
	ConversationID string `json:"conversation_id,omitempty"`
	IsRead         bool   `json:"is_read"`
	CreatedAtMs    int64  `json:"created_at_ms"`
}

type storedNotification struct {
	RecipientUserID string
	DTO             NotificationDTO
}

type NotificationsPageResponse struct {
	Success       bool              `json:"success"`
	Items         []NotificationDTO `json:"items"`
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
	recipient := strings.TrimSpace(recipientUserID)
	if recipient == "" || recipient == actor.UserID {
		return
	}
	cleanKind := strings.ToLower(security.SanitizeText(kind, 32, false))
	if cleanKind == "" {
		cleanKind = "system"
	}
	cleanTitle := security.SanitizeText(title, 120, false)
	cleanBody := security.SanitizeText(body, 280, true)

	item := &storedNotification{
		RecipientUserID: recipient,
		DTO: NotificationDTO{
			NotificationID: newNotificationID(),
			ActorUserID:    actor.UserID,
			ActorUsername:  actor.Username,
			ActorFullName:  actor.FullName,
			ActorAvatarURL: actor.AvatarURL,
			ActorVerified:  actor.IsVerified,
			Kind:           cleanKind,
			Title:          cleanTitle,
			Body:           cleanBody,
			PostID:         security.SanitizeText(postID, 80, false),
			CommentID:      security.SanitizeText(commentID, 80, false),
			ConversationID: security.SanitizeText(conversationID, 120, false),
			IsRead:         false,
			CreatedAtMs:    time.Now().UTC().UnixMilli(),
		},
	}

	n.mu.Lock()
	defer n.mu.Unlock()
	list := append(n.byRecipient[recipient], item)
	if len(list) > 500 {
		list = list[len(list)-500:]
	}
	n.byRecipient[recipient] = list
}

func (n *NotificationEngine) List(recipientUserID string, page, pageSize int) NotificationsPageResponse {
	if page < 1 {
		page = 1
	}
	if pageSize <= 0 || pageSize > 50 {
		pageSize = 25
	}
	nowMs := time.Now().UTC().UnixMilli()

	n.mu.RLock()
	raw := n.byRecipient[recipientUserID]
	snapshot := make([]NotificationDTO, 0, len(raw))
	unread := 0
	for _, entry := range raw {
		if entry == nil || entry.RecipientUserID != recipientUserID {
			continue
		}
		if !entry.DTO.IsRead {
			unread++
		}
		snapshot = append(snapshot, entry.DTO)
	}
	n.mu.RUnlock()

	sort.SliceStable(snapshot, func(i, j int) bool {
		return snapshot[i].CreatedAtMs > snapshot[j].CreatedAtMs
	})

	start := (page - 1) * pageSize
	if start >= len(snapshot) {
		return NotificationsPageResponse{
			Success:       true,
			Items:         []NotificationDTO{},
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
		if entry == nil || entry.RecipientUserID != recipientUserID {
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
