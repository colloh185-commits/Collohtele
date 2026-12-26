package feeds

import (
	"context"
	"crypto/rand"
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"os"
	"sort"
	"strings"
	"sync"
	"time"

	"telefam.company/backend/internal/posts"
	"telefam.company/backend/internal/security"
)

var (
	ErrCommentNotFound          = errors.New("comment not found")
	ErrCommentForbidden         = errors.New("comment action forbidden")
	ErrCommentPrivacyRestricted = errors.New("author privacy restricts commenting")
	ErrCommentInvalid           = errors.New("invalid comment payload")
	ErrCommentPinTopLevelOnly   = errors.New("only top-level comments can be pinned")
	ErrTranslationUnavailable   = errors.New("translation service unreachable")
)

type CommentAuthorDTO struct {
	UserID      string `json:"user_id"`
	Username    string `json:"username"`
	FullName    string `json:"full_name"`
	AvatarURL   string `json:"avatar_url,omitempty"`
	IsVerified  bool   `json:"is_verified"`
	IsFollowing bool   `json:"is_following"`
	FollowsYou  bool   `json:"follows_you"`
}

type CommentItemDTO struct {
	CommentID      string           `json:"comment_id"`
	PostID         string           `json:"post_id"`
	ParentCommentID string          `json:"parent_comment_id,omitempty"`
	RootCommentID  string           `json:"root_comment_id,omitempty"`
	Depth          int              `json:"depth"`
	ClientOpID     string           `json:"client_op_id,omitempty"`
	Author         CommentAuthorDTO `json:"author"`
	Text           string           `json:"text"`
	MediaType      string           `json:"media_type,omitempty"` // "", "photo", "sticker", "gif", "clip", "star_gift"
	MediaID        string           `json:"media_id,omitempty"`
	MediaURL       string           `json:"media_url,omitempty"`
	PreviewURL     string           `json:"preview_url,omitempty"`
	TransparentBg  bool             `json:"transparent_bg"`
	StarAmount     int64            `json:"star_amount,omitempty"`
	StarTxID       string           `json:"star_tx_id,omitempty"`
	StarVerified   bool             `json:"star_verified,omitempty"`
	IsPinned       bool             `json:"is_pinned"`
	PinnedByUserID string           `json:"pinned_by_user_id,omitempty"`
	LikesCount     int64            `json:"likes_count"`
	RepliesCount   int64            `json:"replies_count"`
	IsLiked        bool             `json:"is_liked"`
	IsOwner        bool             `json:"is_owner"`
	IsPostOwner    bool             `json:"is_post_owner"`
	CanEdit        bool             `json:"can_edit"`
	CanDelete      bool             `json:"can_delete"`
	CanPin         bool             `json:"can_pin"`
	IsEdited       bool             `json:"is_edited"`
	CreatedAtMs    int64            `json:"created_at_ms"`
	UpdatedAtMs    int64            `json:"updated_at_ms"`
	PreviewReplies []CommentItemDTO `json:"preview_replies,omitempty"`
	HasMoreReplies bool             `json:"has_more_replies"`
}

type CommentsPageResponse struct {
	Success       bool             `json:"success"`
	PostID        string           `json:"post_id"`
	TotalComments int64            `json:"total_comments"`
	CanComment    bool             `json:"can_comment"`
	WhoCanComment string           `json:"who_can_comment"`
	Items         []CommentItemDTO `json:"items"`
	Page          int              `json:"page"`
	PageSize      int              `json:"page_size"`
	HasMore       bool             `json:"has_more"`
	ServerEpochMs int64            `json:"server_epoch_ms"`
}

type CommentRepliesResponse struct {
	Success         bool             `json:"success"`
	ParentCommentID string           `json:"parent_comment_id"`
	PostID          string           `json:"post_id"`
	Items           []CommentItemDTO `json:"items"`
	Page            int              `json:"page"`
	PageSize        int              `json:"page_size"`
	HasMore         bool             `json:"has_more"`
	ServerEpochMs   int64            `json:"server_epoch_ms"`
}

type CommentMutationResponse struct {
	Success       bool            `json:"success"`
	Replayed      bool            `json:"replayed"`
	PostID        string          `json:"post_id"`
	TotalComments int64           `json:"total_comments"`
	Comment       *CommentItemDTO `json:"comment,omitempty"`
	ServerEpochMs int64           `json:"server_epoch_ms"`
}

type CommentTranslateResponse struct {
	Success        bool   `json:"success"`
	CommentID      string `json:"comment_id"`
	TargetLang     string `json:"target_lang"`
	DetectedLang   string `json:"detected_lang,omitempty"`
	OriginalText   string `json:"original_text"`
	TranslatedText string `json:"translated_text"`
	Cached         bool   `json:"cached"`
	ServerEpochMs  int64  `json:"server_epoch_ms"`
}

type CreateCommentRequest struct {
	ClientOpID      string `json:"client_op_id,omitempty"`
	ParentCommentID string `json:"parent_comment_id,omitempty"`
	Text            string `json:"text,omitempty"`
	MediaType       string `json:"media_type,omitempty"` // "", "photo", "sticker", "gif", "clip"
	MediaID         string `json:"media_id,omitempty"`
	MediaURL        string `json:"media_url,omitempty"`
	PreviewURL      string `json:"preview_url,omitempty"`
	TransparentBg   bool   `json:"transparent_bg,omitempty"`
}

type EditCommentRequest struct {
	Text string `json:"text"`
}

type ReportCommentRequest struct {
	Reason  string `json:"reason"`
	Details string `json:"details,omitempty"`
}

type TranslateCommentRequest struct {
	TargetLang     string `json:"target_lang"`
	TargetLanguage string `json:"target_language,omitempty"`
}

type CommentContext struct {
	Post                    *posts.StoredPost
	PostAuthor              AuthorSummary
	PostAuthorWhoCanComment string // "everyone" | "friends" | "nobody"
	IsBlocked               func(a, b string) bool
	ResolveAuthor           func(viewerID, authorID string) CommentAuthorDTO
	UpdateFeedCommentCount  func(postID string, delta int64) int64
}

type storedComment struct {
	CommentID       string
	PostID          string
	ParentCommentID string
	RootCommentID   string
	Depth           int
	AuthorUserID    string
	ClientOpID      string
	Text            string
	MediaType       string
	MediaID         string
	MediaURL        string
	PreviewURL      string
	TransparentBg   bool
	StarAmount      int64
	StarTxID        string
	StarVerified    bool
	IsPinned        bool
	PinnedByUserID  string
	CreatedAtMs     int64
	UpdatedAtMs     int64
	IsEdited        bool
	IsDeleted       bool
}

type commentReport struct {
	ReportID       string
	CommentID      string
	PostID         string
	ReporterUserID string
	Reason         string
	Details        string
	CreatedAtMs    int64
}

type cachedTranslation struct {
	TranslatedText string
	DetectedLang   string
	UpdatedAtMs    int64
}

type CommentEngine struct {
	mu              sync.RWMutex
	commentsByID    map[string]*storedComment
	postCommentIDs  map[string][]string          // postID -> commentIDs
	repliesByParent map[string][]string          // parentCommentID -> direct child commentIDs
	likesByComment  map[string]map[string]bool   // commentID -> userID -> true
	clientOpIndex   map[string]string            // "userID|postID|clientOpID" -> commentID
	translations    map[string]cachedTranslation // "commentID|targetLang|sha256"
	reports         []commentReport
	httpClient      *http.Client
	translateURL    string
	nowFunc         func() time.Time
}

func NewCommentEngine() *CommentEngine {
	tURL := strings.TrimSpace(os.Getenv("TELEFAM_TRANSLATE_URL"))
	if tURL == "" {
		tURL = "https://translate.googleapis.com/translate_a/single"
	}
	return &CommentEngine{
		commentsByID:    make(map[string]*storedComment),
		postCommentIDs:  make(map[string][]string),
		repliesByParent: make(map[string][]string),
		likesByComment:  make(map[string]map[string]bool),
		clientOpIndex:   make(map[string]string),
		translations:    make(map[string]cachedTranslation),
		httpClient:      &http.Client{Timeout: 5 * time.Second},
		translateURL:    tURL,
		nowFunc:         time.Now,
	}
}

func (c *CommentEngine) SetTranslationEndpoint(rawURL string) {
	c.mu.Lock()
	defer c.mu.Unlock()
	if strings.TrimSpace(rawURL) != "" {
		c.translateURL = strings.TrimSpace(rawURL)
	}
}

func (c *CommentEngine) nowMs() int64 {
	return c.nowFunc().UTC().UnixMilli()
}

func newCommentID() string {
	var b [12]byte
	_, _ = rand.Read(b[:])
	return "cmt_" + hex.EncodeToString(b[:])
}

func (c *CommentEngine) CanUserViewPostComments(viewerID string, ctx CommentContext) bool {
	if ctx.Post == nil {
		return false
	}
	if ctx.IsBlocked != nil && (ctx.IsBlocked(viewerID, ctx.Post.AuthorUserID) || ctx.IsBlocked(ctx.Post.AuthorUserID, viewerID)) {
		return false
	}
	return CanViewPost(viewerID, ctx.Post, ctx.PostAuthor)
}

func (c *CommentEngine) CanUserWriteComment(callerID string, ctx CommentContext) bool {
	if !c.CanUserViewPostComments(callerID, ctx) {
		return false
	}
	if ctx.Post.AuthorUserID == callerID {
		return true
	}
	switch strings.ToLower(strings.TrimSpace(ctx.PostAuthorWhoCanComment)) {
	case "nobody":
		return false
	case "friends":
		return ctx.PostAuthor.IsFollowing && ctx.PostAuthor.FollowsYou
	default:
		return true
	}
}

func (c *CommentEngine) ListComments(
	viewerID string,
	ctx CommentContext,
	page, pageSize int,
) (CommentsPageResponse, error) {
	if !c.CanUserViewPostComments(viewerID, ctx) {
		return CommentsPageResponse{}, ErrCommentForbidden
	}
	if page < 1 {
		page = 1
	}
	if pageSize <= 0 || pageSize > 40 {
		pageSize = 20
	}

	c.mu.RLock()
	defer c.mu.RUnlock()

	allIDs := c.postCommentIDs[ctx.Post.PostID]
	topLevel := make([]*storedComment, 0, len(allIDs))
	var totalVisible int64
	for _, id := range allIDs {
		sc := c.commentsByID[id]
		if sc == nil || sc.IsDeleted {
			continue
		}
		if ctx.IsBlocked != nil && (ctx.IsBlocked(viewerID, sc.AuthorUserID) || ctx.IsBlocked(sc.AuthorUserID, viewerID)) {
			continue
		}
		totalVisible++
		if sc.ParentCommentID == "" {
			topLevel = append(topLevel, sc)
		}
	}

	// Arrange strictly: Pinned first -> Most Likes -> Latest
	sort.SliceStable(topLevel, func(i, j int) bool {
		a, b := topLevel[i], topLevel[j]
		if a.IsPinned != b.IsPinned {
			return a.IsPinned
		}
		la := int64(len(c.likesByComment[a.CommentID]))
		lb := int64(len(c.likesByComment[b.CommentID]))
		if la != lb {
			return la > lb
		}
		if a.CreatedAtMs != b.CreatedAtMs {
			return a.CreatedAtMs > b.CreatedAtMs
		}
		return a.CommentID < b.CommentID
	})

	start := (page - 1) * pageSize
	if start >= len(topLevel) {
		return CommentsPageResponse{
			Success:       true,
			PostID:        ctx.Post.PostID,
			TotalComments: totalVisible,
			CanComment:    c.CanUserWriteComment(viewerID, ctx),
			WhoCanComment: normalizeWhoCanComment(ctx.PostAuthorWhoCanComment),
			Items:         []CommentItemDTO{},
			Page:          page,
			PageSize:      pageSize,
			HasMore:       false,
			ServerEpochMs: c.nowMs(),
		}, nil
	}
	end := min(len(topLevel), start+pageSize)
	items := make([]CommentItemDTO, 0, end-start)
	for _, sc := range topLevel[start:end] {
		dto := c.buildCommentDTOLocked(viewerID, sc, ctx, true)
		items = append(items, dto)
	}

	return CommentsPageResponse{
		Success:       true,
		PostID:        ctx.Post.PostID,
		TotalComments: totalVisible,
		CanComment:    c.CanUserWriteComment(viewerID, ctx),
		WhoCanComment: normalizeWhoCanComment(ctx.PostAuthorWhoCanComment),
		Items:         items,
		Page:          page,
		PageSize:      pageSize,
		HasMore:       end < len(topLevel),
		ServerEpochMs: c.nowMs(),
	}, nil
}

func (c *CommentEngine) ListReplies(
	viewerID string,
	parentCommentID string,
	ctx CommentContext,
	page, pageSize int,
) (CommentRepliesResponse, error) {
	if !c.CanUserViewPostComments(viewerID, ctx) {
		return CommentRepliesResponse{}, ErrCommentForbidden
	}
	if page < 1 {
		page = 1
	}
	if pageSize <= 0 || pageSize > 40 {
		pageSize = 20
	}

	c.mu.RLock()
	defer c.mu.RUnlock()

	parent := c.commentsByID[parentCommentID]
	if parent == nil || parent.IsDeleted || parent.PostID != ctx.Post.PostID {
		return CommentRepliesResponse{}, ErrCommentNotFound
	}

	descendants := make([]*storedComment, 0)
	c.collectVisibleDescendantsLocked(viewerID, parentCommentID, ctx.IsBlocked, &descendants)

	start := (page - 1) * pageSize
	if start >= len(descendants) {
		return CommentRepliesResponse{
			Success:         true,
			ParentCommentID: parentCommentID,
			PostID:          ctx.Post.PostID,
			Items:           []CommentItemDTO{},
			Page:            page,
			PageSize:        pageSize,
			HasMore:         false,
			ServerEpochMs:   c.nowMs(),
		}, nil
	}
	end := min(len(descendants), start+pageSize)
	items := make([]CommentItemDTO, 0, end-start)
	for _, r := range descendants[start:end] {
		items = append(items, c.buildCommentDTOLocked(viewerID, r, ctx, false))
	}

	return CommentRepliesResponse{
		Success:         true,
		ParentCommentID: parentCommentID,
		PostID:          ctx.Post.PostID,
		Items:           items,
		Page:            page,
		PageSize:        pageSize,
		HasMore:         end < len(descendants),
		ServerEpochMs:   c.nowMs(),
	}, nil
}

func (c *CommentEngine) CreateComment(
	callerID string,
	ctx CommentContext,
	req CreateCommentRequest,
) (CommentMutationResponse, error) {
	if !c.CanUserViewPostComments(callerID, ctx) {
		return CommentMutationResponse{}, ErrCommentForbidden
	}
	if !c.CanUserWriteComment(callerID, ctx) {
		return CommentMutationResponse{}, ErrCommentPrivacyRestricted
	}

	cleanText := security.SanitizeText(req.Text, 800, true)
	mediaType, cleanMediaURL, cleanPreviewURL, cleanMediaID, transparentBg, err := sanitizeCommentMedia(
		req.MediaType, req.MediaURL, req.PreviewURL, req.MediaID, req.TransparentBg,
	)
	if err != nil {
		return CommentMutationResponse{}, err
	}
	if cleanText == "" && cleanMediaURL == "" {
		return CommentMutationResponse{}, ErrCommentInvalid
	}

	clientOpID := security.SanitizeText(req.ClientOpID, 80, false)
	parentID := security.SanitizeText(req.ParentCommentID, 80, false)

	c.mu.Lock()
	defer c.mu.Unlock()

	if clientOpID != "" {
		opKey := callerID + "|" + ctx.Post.PostID + "|" + clientOpID
		if existingID, seen := c.clientOpIndex[opKey]; seen {
			if existing := c.commentsByID[existingID]; existing != nil && !existing.IsDeleted {
				dto := c.buildCommentDTOLocked(callerID, existing, ctx, existing.ParentCommentID == "")
				return CommentMutationResponse{
					Success:       true,
					Replayed:      true,
					PostID:        ctx.Post.PostID,
					TotalComments: c.countActivePostCommentsLocked(ctx.Post.PostID),
					Comment:       &dto,
					ServerEpochMs: c.nowMs(),
				}, nil
			}
		}
	}

	depth := 0
	rootID := ""
	if parentID != "" {
		parent := c.commentsByID[parentID]
		if parent == nil || parent.IsDeleted || parent.PostID != ctx.Post.PostID {
			return CommentMutationResponse{}, ErrCommentNotFound
		}
		if ctx.IsBlocked != nil && (ctx.IsBlocked(callerID, parent.AuthorUserID) || ctx.IsBlocked(parent.AuthorUserID, callerID)) {
			return CommentMutationResponse{}, ErrCommentForbidden
		}
		depth = parent.Depth + 1
		if depth > 4 {
			depth = 4
		}
		if parent.RootCommentID != "" {
			rootID = parent.RootCommentID
		} else {
			rootID = parent.CommentID
		}
	}

	now := c.nowMs()
	id := newCommentID()
	if rootID == "" {
		rootID = id
	}
	sc := &storedComment{
		CommentID:       id,
		PostID:          ctx.Post.PostID,
		ParentCommentID: parentID,
		RootCommentID:   rootID,
		Depth:           depth,
		AuthorUserID:    callerID,
		ClientOpID:      clientOpID,
		Text:            cleanText,
		MediaType:       mediaType,
		MediaID:         cleanMediaID,
		MediaURL:        cleanMediaURL,
		PreviewURL:      cleanPreviewURL,
		TransparentBg:   transparentBg,
		CreatedAtMs:     now,
		UpdatedAtMs:     now,
	}
	c.commentsByID[id] = sc
	c.postCommentIDs[ctx.Post.PostID] = append(c.postCommentIDs[ctx.Post.PostID], id)
	if parentID != "" {
		c.repliesByParent[parentID] = append(c.repliesByParent[parentID], id)
	}
	if clientOpID != "" {
		c.clientOpIndex[callerID+"|"+ctx.Post.PostID+"|"+clientOpID] = id
	}

	if ctx.UpdateFeedCommentCount != nil {
		ctx.UpdateFeedCommentCount(ctx.Post.PostID, 1)
	}

	dto := c.buildCommentDTOLocked(callerID, sc, ctx, sc.ParentCommentID == "")
	return CommentMutationResponse{
		Success:       true,
		Replayed:      false,
		PostID:        ctx.Post.PostID,
		TotalComments: c.countActivePostCommentsLocked(ctx.Post.PostID),
		Comment:       &dto,
		ServerEpochMs: now,
	}, nil
}

// CreateVerifiedStarComment is called exclusively by stars.Service after balance deduction and AML verification.
func (c *CommentEngine) CreateVerifiedStarComment(
	senderID string,
	ctx CommentContext,
	parentCommentID string,
	commentText string,
	txID string,
	starAmount int64,
	idempKey string,
) (CommentItemDTO, error) {
	if !c.CanUserViewPostComments(senderID, ctx) {
		return CommentItemDTO{}, ErrCommentForbidden
	}
	if !c.CanUserWriteComment(senderID, ctx) {
		return CommentItemDTO{}, ErrCommentPrivacyRestricted
	}
	if starAmount <= 0 || strings.TrimSpace(txID) == "" {
		return CommentItemDTO{}, ErrCommentInvalid
	}

	cleanText := security.SanitizeText(commentText, 400, true)
	parentID := security.SanitizeText(parentCommentID, 80, false)
	opKey := senderID + "|" + ctx.Post.PostID + "|star:" + idempKey

	c.mu.Lock()
	defer c.mu.Unlock()

	if existingID, seen := c.clientOpIndex[opKey]; seen {
		if existing := c.commentsByID[existingID]; existing != nil && !existing.IsDeleted {
			return c.buildCommentDTOLocked(senderID, existing, ctx, existing.ParentCommentID == ""), nil
		}
	}

	depth := 0
	rootID := ""
	if parentID != "" {
		parent := c.commentsByID[parentID]
		if parent == nil || parent.IsDeleted || parent.PostID != ctx.Post.PostID {
			return CommentItemDTO{}, ErrCommentNotFound
		}
		if ctx.IsBlocked != nil && (ctx.IsBlocked(senderID, parent.AuthorUserID) || ctx.IsBlocked(parent.AuthorUserID, senderID)) {
			return CommentItemDTO{}, ErrCommentForbidden
		}
		depth = parent.Depth + 1
		if depth > 4 {
			depth = 4
		}
		if parent.RootCommentID != "" {
			rootID = parent.RootCommentID
		} else {
			rootID = parent.CommentID
		}
	}

	now := c.nowMs()
	id := newCommentID()
	if rootID == "" {
		rootID = id
	}
	sc := &storedComment{
		CommentID:       id,
		PostID:          ctx.Post.PostID,
		ParentCommentID: parentID,
		RootCommentID:   rootID,
		Depth:           depth,
		AuthorUserID:    senderID,
		ClientOpID:      "star:" + idempKey,
		Text:            cleanText,
		MediaType:       "star_gift",
		StarAmount:      starAmount,
		StarTxID:        strings.TrimSpace(txID),
		StarVerified:    true,
		CreatedAtMs:     now,
		UpdatedAtMs:     now,
	}
	c.commentsByID[id] = sc
	c.postCommentIDs[ctx.Post.PostID] = append(c.postCommentIDs[ctx.Post.PostID], id)
	if parentID != "" {
		c.repliesByParent[parentID] = append(c.repliesByParent[parentID], id)
	}
	c.clientOpIndex[opKey] = id

	if ctx.UpdateFeedCommentCount != nil {
		ctx.UpdateFeedCommentCount(ctx.Post.PostID, 1)
	}

	return c.buildCommentDTOLocked(senderID, sc, ctx, sc.ParentCommentID == ""), nil
}

func (c *CommentEngine) EditComment(
	callerID, commentID string,
	ctxResolver func(postID string) (CommentContext, bool),
	newText string,
) (CommentMutationResponse, error) {
	clean := security.SanitizeText(newText, 800, true)

	c.mu.Lock()
	defer c.mu.Unlock()

	sc := c.commentsByID[commentID]
	if sc == nil || sc.IsDeleted {
		return CommentMutationResponse{}, ErrCommentNotFound
	}
	if sc.AuthorUserID != callerID {
		return CommentMutationResponse{}, ErrCommentForbidden
	}
	if clean == "" && sc.MediaURL == "" && sc.StarAmount == 0 {
		return CommentMutationResponse{}, ErrCommentInvalid
	}

	ctx, ok := ctxResolver(sc.PostID)
	if !ok || !c.CanUserViewPostComments(callerID, ctx) {
		return CommentMutationResponse{}, ErrCommentForbidden
	}

	sc.Text = clean
	sc.IsEdited = true
	sc.UpdatedAtMs = c.nowMs()

	dto := c.buildCommentDTOLocked(callerID, sc, ctx, sc.ParentCommentID == "")
	return CommentMutationResponse{
		Success:       true,
		PostID:        sc.PostID,
		TotalComments: c.countActivePostCommentsLocked(sc.PostID),
		Comment:       &dto,
		ServerEpochMs: sc.UpdatedAtMs,
	}, nil
}

func (c *CommentEngine) DeleteComment(
	callerID, commentID string,
	ctxResolver func(postID string) (CommentContext, bool),
) (CommentMutationResponse, error) {
	c.mu.Lock()
	defer c.mu.Unlock()

	sc := c.commentsByID[commentID]
	if sc == nil || sc.IsDeleted {
		return CommentMutationResponse{}, ErrCommentNotFound
	}
	ctx, ok := ctxResolver(sc.PostID)
	if !ok {
		return CommentMutationResponse{}, ErrCommentNotFound
	}
	isPostOwner := ctx.Post != nil && ctx.Post.AuthorUserID == callerID
	if sc.AuthorUserID != callerID && !isPostOwner {
		return CommentMutationResponse{}, ErrCommentForbidden
	}

	deletedCount := c.cascadeDeleteLocked(commentID, c.nowMs())
	if ctx.UpdateFeedCommentCount != nil && deletedCount > 0 {
		ctx.UpdateFeedCommentCount(sc.PostID, -deletedCount)
	}

	return CommentMutationResponse{
		Success:       true,
		PostID:        sc.PostID,
		TotalComments: c.countActivePostCommentsLocked(sc.PostID),
		ServerEpochMs: c.nowMs(),
	}, nil
}

func (c *CommentEngine) TogglePinComment(
	callerID, commentID string,
	ctxResolver func(postID string) (CommentContext, bool),
	wantPinned *bool,
) (CommentMutationResponse, error) {
	c.mu.Lock()
	defer c.mu.Unlock()

	sc := c.commentsByID[commentID]
	if sc == nil || sc.IsDeleted {
		return CommentMutationResponse{}, ErrCommentNotFound
	}
	if sc.ParentCommentID != "" {
		return CommentMutationResponse{}, ErrCommentPinTopLevelOnly
	}
	ctx, ok := ctxResolver(sc.PostID)
	if !ok || ctx.Post == nil {
		return CommentMutationResponse{}, ErrCommentNotFound
	}
	if ctx.Post.AuthorUserID != callerID {
		return CommentMutationResponse{}, ErrCommentForbidden
	}

	now := c.nowMs()
	nextPin := !sc.IsPinned
	if wantPinned != nil {
		nextPin = *wantPinned
	}
	if nextPin {
		for _, cid := range c.postCommentIDs[sc.PostID] {
			other := c.commentsByID[cid]
			if other != nil && other.CommentID != sc.CommentID && other.IsPinned {
				other.IsPinned = false
				other.PinnedByUserID = ""
				other.UpdatedAtMs = now
			}
		}
	}
	sc.IsPinned = nextPin
	if nextPin {
		sc.PinnedByUserID = callerID
	} else {
		sc.PinnedByUserID = ""
	}
	sc.UpdatedAtMs = now

	dto := c.buildCommentDTOLocked(callerID, sc, ctx, true)
	return CommentMutationResponse{
		Success:       true,
		PostID:        sc.PostID,
		TotalComments: c.countActivePostCommentsLocked(sc.PostID),
		Comment:       &dto,
		ServerEpochMs: sc.UpdatedAtMs,
	}, nil
}

func (c *CommentEngine) ToggleLikeComment(
	callerID, commentID string,
	ctxResolver func(postID string) (CommentContext, bool),
	wantLike *bool,
) (CommentMutationResponse, error) {
	c.mu.Lock()
	defer c.mu.Unlock()

	sc := c.commentsByID[commentID]
	if sc == nil || sc.IsDeleted {
		return CommentMutationResponse{}, ErrCommentNotFound
	}
	ctx, ok := ctxResolver(sc.PostID)
	if !ok || !c.CanUserViewPostComments(callerID, ctx) {
		return CommentMutationResponse{}, ErrCommentForbidden
	}
	if ctx.IsBlocked != nil && (ctx.IsBlocked(callerID, sc.AuthorUserID) || ctx.IsBlocked(sc.AuthorUserID, callerID)) {
		return CommentMutationResponse{}, ErrCommentForbidden
	}

	likes := c.likesByComment[commentID]
	if likes == nil {
		likes = make(map[string]bool)
		c.likesByComment[commentID] = likes
	}
	nextLike := !likes[callerID]
	if wantLike != nil {
		nextLike = *wantLike
	}
	if nextLike {
		likes[callerID] = true
	} else {
		delete(likes, callerID)
	}

	dto := c.buildCommentDTOLocked(callerID, sc, ctx, sc.ParentCommentID == "")
	return CommentMutationResponse{
		Success:       true,
		PostID:        sc.PostID,
		TotalComments: c.countActivePostCommentsLocked(sc.PostID),
		Comment:       &dto,
		ServerEpochMs: c.nowMs(),
	}, nil
}

func (c *CommentEngine) ReportComment(
	callerID, commentID string,
	ctxResolver func(postID string) (CommentContext, bool),
	reason, details string,
) (postID string, targetUserID string, cleanReason string, err error) {
	cleanReason = security.SanitizeText(reason, 80, false)
	if cleanReason == "" {
		cleanReason = "Harassment or inappropriate content"
	}
	cleanDetails := security.SanitizeText(details, 400, true)

	c.mu.Lock()
	defer c.mu.Unlock()

	sc := c.commentsByID[commentID]
	if sc == nil || sc.IsDeleted {
		return "", "", "", ErrCommentNotFound
	}
	ctx, ok := ctxResolver(sc.PostID)
	if !ok || !c.CanUserViewPostComments(callerID, ctx) {
		return "", "", "", ErrCommentForbidden
	}
	if sc.AuthorUserID == callerID {
		return "", "", "", ErrCommentForbidden
	}

	c.reports = append(c.reports, commentReport{
		ReportID:       newCommentID(),
		CommentID:      commentID,
		PostID:         sc.PostID,
		ReporterUserID: callerID,
		Reason:         cleanReason,
		Details:        cleanDetails,
		CreatedAtMs:    c.nowMs(),
	})
	return sc.PostID, sc.AuthorUserID, cleanReason, nil
}

func (c *CommentEngine) TranslateComment(
	ctx context.Context,
	callerID, commentID, targetLangRaw string,
	ctxResolver func(postID string) (CommentContext, bool),
) (CommentTranslateResponse, error) {
	targetLang := sanitizeLangCode(targetLangRaw)
	if targetLang == "" {
		return CommentTranslateResponse{}, ErrCommentInvalid
	}

	c.mu.RLock()
	sc := c.commentsByID[commentID]
	if sc == nil || sc.IsDeleted {
		c.mu.RUnlock()
		return CommentTranslateResponse{}, ErrCommentNotFound
	}
	originalText := strings.TrimSpace(sc.Text)
	postID := sc.PostID
	c.mu.RUnlock()

	ctxAccess, ok := ctxResolver(postID)
	if !ok || !c.CanUserViewPostComments(callerID, ctxAccess) {
		return CommentTranslateResponse{}, ErrCommentForbidden
	}
	if originalText == "" {
		return CommentTranslateResponse{}, ErrCommentInvalid
	}

	sum := sha256.Sum256([]byte(originalText))
	cacheKey := fmt.Sprintf("%s|%s|%s", commentID, targetLang, hex.EncodeToString(sum[:]))

	c.mu.RLock()
	cached, hit := c.translations[cacheKey]
	endpoint := c.translateURL
	client := c.httpClient
	c.mu.RUnlock()
	if hit {
		return CommentTranslateResponse{
			Success:        true,
			CommentID:      commentID,
			TargetLang:     targetLang,
			DetectedLang:   cached.DetectedLang,
			OriginalText:   originalText,
			TranslatedText: cached.TranslatedText,
			Cached:         true,
			ServerEpochMs:  c.nowMs(),
		}, nil
	}

	translated, detected, err := fetchTranslation(ctx, client, endpoint, originalText, targetLang)
	if err != nil {
		return CommentTranslateResponse{}, fmt.Errorf("%w: %v", ErrTranslationUnavailable, err)
	}

	now := c.nowMs()
	c.mu.Lock()
	c.translations[cacheKey] = cachedTranslation{
		TranslatedText: translated,
		DetectedLang:   detected,
		UpdatedAtMs:    now,
	}
	c.mu.Unlock()

	return CommentTranslateResponse{
		Success:        true,
		CommentID:      commentID,
		TargetLang:     targetLang,
		DetectedLang:   detected,
		OriginalText:   originalText,
		TranslatedText: translated,
		Cached:         false,
		ServerEpochMs:  now,
	}, nil
}

func (c *CommentEngine) GetPostIDForComment(commentID string) (string, bool) {
	c.mu.RLock()
	defer c.mu.RUnlock()
	sc := c.commentsByID[commentID]
	if sc == nil || sc.IsDeleted {
		return "", false
	}
	return sc.PostID, true
}

func (c *CommentEngine) buildCommentDTOLocked(
	viewerID string,
	sc *storedComment,
	ctx CommentContext,
	includePreviewReplies bool,
) CommentItemDTO {
	var author CommentAuthorDTO
	if ctx.ResolveAuthor != nil {
		author = ctx.ResolveAuthor(viewerID, sc.AuthorUserID)
	} else {
		author = CommentAuthorDTO{UserID: sc.AuthorUserID, Username: "member", FullName: "Telefam Member"}
	}

	likes := c.likesByComment[sc.CommentID]
	likesCount := int64(len(likes))
	isLiked := likes != nil && likes[viewerID]

	isOwner := sc.AuthorUserID == viewerID
	isPostOwner := ctx.Post != nil && ctx.Post.AuthorUserID == viewerID

	var preview []CommentItemDTO
	var totalReplies int64
	if sc.ParentCommentID == "" {
		descendants := make([]*storedComment, 0)
		c.collectVisibleDescendantsLocked(viewerID, sc.CommentID, ctx.IsBlocked, &descendants)
		totalReplies = int64(len(descendants))
		if includePreviewReplies && len(descendants) > 0 {
			limit := min(1, len(descendants))
			preview = make([]CommentItemDTO, 0, limit)
			for i := 0; i < limit; i++ {
				preview = append(preview, c.buildCommentDTOLocked(viewerID, descendants[i], ctx, false))
			}
		}
	} else {
		directCount := int64(0)
		for _, cid := range c.repliesByParent[sc.CommentID] {
			child := c.commentsByID[cid]
			if child != nil && !child.IsDeleted {
				directCount++
			}
		}
		totalReplies = directCount
	}

	return CommentItemDTO{
		CommentID:       sc.CommentID,
		PostID:          sc.PostID,
		ParentCommentID: sc.ParentCommentID,
		RootCommentID:   sc.RootCommentID,
		Depth:           sc.Depth,
		ClientOpID:      sc.ClientOpID,
		Author:          author,
		Text:            sc.Text,
		MediaType:       sc.MediaType,
		MediaID:         sc.MediaID,
		MediaURL:        sc.MediaURL,
		PreviewURL:      sc.PreviewURL,
		TransparentBg:   sc.TransparentBg,
		StarAmount:      sc.StarAmount,
		StarTxID:        sc.StarTxID,
		StarVerified:    sc.StarVerified,
		IsPinned:        sc.IsPinned,
		PinnedByUserID:  sc.PinnedByUserID,
		LikesCount:      likesCount,
		RepliesCount:    totalReplies,
		IsLiked:         isLiked,
		IsOwner:         isOwner,
		IsPostOwner:     isPostOwner,
		CanEdit:         isOwner && sc.MediaType != "star_gift",
		CanDelete:       isOwner || isPostOwner,
		CanPin:          isPostOwner && sc.ParentCommentID == "",
		IsEdited:        sc.IsEdited,
		CreatedAtMs:     sc.CreatedAtMs,
		UpdatedAtMs:     sc.UpdatedAtMs,
		PreviewReplies:  preview,
		HasMoreReplies:  totalReplies > int64(len(preview)),
	}
}

func (c *CommentEngine) collectVisibleDescendantsLocked(
	viewerID, parentID string,
	isBlocked func(a, b string) bool,
	out *[]*storedComment,
) {
	childIDs := c.repliesByParent[parentID]
	for _, cid := range childIDs {
		child := c.commentsByID[cid]
		if child == nil || child.IsDeleted {
			continue
		}
		if isBlocked != nil && (isBlocked(viewerID, child.AuthorUserID) || isBlocked(child.AuthorUserID, viewerID)) {
			continue
		}
		*out = append(*out, child)
		c.collectVisibleDescendantsLocked(viewerID, child.CommentID, isBlocked, out)
	}
}

func (c *CommentEngine) cascadeDeleteLocked(commentID string, now int64) int64 {
	sc := c.commentsByID[commentID]
	if sc == nil || sc.IsDeleted {
		return 0
	}
	sc.IsDeleted = true
	sc.IsPinned = false
	sc.UpdatedAtMs = now
	count := int64(1)
	for _, cid := range c.repliesByParent[commentID] {
		count += c.cascadeDeleteLocked(cid, now)
	}
	return count
}

func (c *CommentEngine) countActivePostCommentsLocked(postID string) int64 {
	var total int64
	for _, id := range c.postCommentIDs[postID] {
		if sc := c.commentsByID[id]; sc != nil && !sc.IsDeleted {
			total++
		}
	}
	return total
}

func sanitizeCommentMedia(
	rawType, rawURL, rawPreview, rawMediaID string,
	transparent bool,
) (mediaType, cleanURL, cleanPreview, cleanID string, transparentOut bool, err error) {
	mType := strings.ToLower(strings.TrimSpace(rawType))
	mID := security.SanitizeText(rawMediaID, 80, false)
	u := strings.TrimSpace(rawURL)
	prev := strings.TrimSpace(rawPreview)

	if mType == "" && u == "" && mID == "" {
		return "", "", "", "", false, nil
	}
	switch mType {
	case "photo", "sticker", "gif", "clip":
	default:
		return "", "", "", "", false, ErrCommentInvalid
	}

	if u == "" && mID != "" && (mType == "photo" || mType == "sticker") {
		u = "/v1/media/asset/" + mID
	}
	if !isSafeCommentMediaURL(u) {
		return "", "", "", "", false, ErrCommentInvalid
	}
	if prev != "" && !isSafeCommentMediaURL(prev) {
		prev = ""
	}
	if prev == "" {
		prev = u
	}
	if mType == "sticker" || mType == "gif" || mType == "clip" {
		transparent = true
	}
	return mType, u, prev, mID, transparent, nil
}

func isSafeCommentMediaURL(raw string) bool {
	if raw == "" || len(raw) > 1024 {
		return false
	}
	if strings.HasPrefix(raw, "/v1/media/asset/") && !strings.Contains(raw, "..") {
		return true
	}
	parsed, err := url.Parse(raw)
	if err != nil || !strings.EqualFold(parsed.Scheme, "https") {
		return false
	}
	host := strings.ToLower(parsed.Hostname())
	if host == "" || host == "localhost" || strings.HasPrefix(host, "127.") || strings.HasPrefix(host, "10.") || strings.HasPrefix(host, "192.168.") {
		return false
	}
	return true
}

func sanitizeLangCode(raw string) string {
	clean := strings.ToLower(strings.TrimSpace(raw))
	if idx := strings.IndexAny(clean, "-_"); idx > 0 {
		clean = clean[:idx]
	}
	if len(clean) < 2 || len(clean) > 8 {
		return ""
	}
	for i := 0; i < len(clean); i++ {
		c := clean[i]
		if !((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
			return ""
		}
	}
	return clean
}

func normalizeWhoCanComment(raw string) string {
	switch strings.ToLower(strings.TrimSpace(raw)) {
	case "friends":
		return "friends"
	case "nobody":
		return "nobody"
	default:
		return "everyone"
	}
}

func fetchTranslation(
	ctx context.Context,
	client *http.Client,
	endpoint string,
	text string,
	targetLang string,
) (string, string, error) {
	if client == nil {
		client = &http.Client{Timeout: 5 * time.Second}
	}
	u, err := url.Parse(endpoint)
	if err != nil {
		return "", "", err
	}
	q := u.Query()
	q.Set("client", "gtx")
	q.Set("sl", "auto")
	q.Set("tl", targetLang)
	q.Set("dt", "t")
	q.Set("q", text)
	u.RawQuery = q.Encode()

	req, err := http.NewRequestWithContext(ctx, http.MethodGet, u.String(), nil)
	if err != nil {
		return "", "", err
	}
	req.Header.Set("User-Agent", "TelefamBackend/1.0")
	resp, err := client.Do(req)
	if err != nil {
		return "", "", err
	}
	defer func() { _ = resp.Body.Close() }()
	if resp.StatusCode != http.StatusOK {
		return "", "", fmt.Errorf("upstream status %d", resp.StatusCode)
	}
	raw, err := io.ReadAll(io.LimitReader(resp.Body, 256*1024))
	if err != nil {
		return "", "", err
	}

	var parsed []any
	if err := json.Unmarshal(raw, &parsed); err != nil {
		return "", "", err
	}
	if len(parsed) == 0 {
		return "", "", errors.New("empty translation response")
	}
	segments, ok := parsed[0].([]any)
	if !ok {
		return "", "", errors.New("malformed translation segments")
	}
	var sb strings.Builder
	for _, seg := range segments {
		pair, ok := seg.([]any)
		if !ok || len(pair) == 0 {
			continue
		}
		if part, ok := pair[0].(string); ok {
			sb.WriteString(part)
		}
	}
	out := strings.TrimSpace(sb.String())
	if out == "" {
		return "", "", errors.New("blank translated text")
	}
	detected := ""
	if len(parsed) > 2 {
		if dl, ok := parsed[2].(string); ok {
			detected = sanitizeLangCode(dl)
		}
	}
	return out, detected, nil
}
