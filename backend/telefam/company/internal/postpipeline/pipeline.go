package postpipeline

import (
	"bytes"
	"context"
	"crypto/rand"
	"crypto/sha256"
	"encoding/base64"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"math/bits"
	"mime/multipart"
	"net/http"
	"os"
	"os/exec"
	"path/filepath"
	"regexp"
	"sort"
	"strconv"
	"strings"
	"sync"
	"time"
)

const (
	MaxUploadBytes        int64 = 200 * 1024 * 1024 // 200 MB
	MinChunkBytes         int   = 64 * 1024         // 64 KB
	MaxChunkBytes         int   = 8 * 1024 * 1024   // 8 MB
	MaxChunksPerUpload    int   = 512
	DefaultJobTimeout           = 180 * time.Second
	DefaultMaxJobAttempts       = 3
	NearMatchHammingLimit       = 6
)

const (
	ModerationApproved      = "approved"
	ModerationPending       = "pending"
	ModerationReviewFlagged = "review_flagged"
	ModerationBlocked       = "blocked"
)

var (
	ErrInvalidUpload     = errors.New("invalid upload session")
	ErrUploadNotFound    = errors.New("upload session not found")
	ErrUploadForbidden   = errors.New("forbidden upload access")
	ErrChunkMismatch     = errors.New("chunk integrity check failed")
	ErrClaimNotFound     = errors.New("duplicate claim not found")
	ErrBlockedIllegal    = errors.New("content violates safety policy")
	ErrMissingOpenAIKey  = errors.New("openai api key not configured")
	nonWordTokenRegexp   = regexp.MustCompile(`[^\p{L}\p{N}_]+`)
	profanityTokenRegexp = regexp.MustCompile(`(?i)\b(fuck|shit|bitch|cunt|nigger|faggot|kike|rape|kill\s+yourself|cp|csam)\b`)
)

// UploadSession tracks resumable chunked uploads for photos, videos, and thumbnails.
type UploadSession struct {
	UploadID           string
	OwnerUserID        string
	ClientOpID         string
	Mode               string
	MediaKind          string
	ExpectedTotalBytes int64
	ChunkSizeBytes     int
	TotalChunks        int
	ReceivedChunks     map[int]chunkRecord
	MimeType           string
	Sha256Expected     string
	Stage              string // uploading, processing, publishing, ready, duplicate_found, blocked, failed, cancelled
	ResultMediaID      string
	ResultPostID       string
	DuplicateClaimID   string
	ErrorMessage       string
	ExpiresAtMs        int64
	CreatedAtMs        int64
	UpdatedAtMs        int64
}

type chunkRecord struct {
	Index       int
	ByteSize    int
	Sha256Hex   string
	StoragePath string
	CreatedAtMs int64
}

// FingerprintRecord represents one photo or sampled video frame perceptual fingerprint.
type FingerprintRecord struct {
	FingerprintID string
	MediaID       string
	PostID        string
	OwnerUserID   string
	MediaKind     string // photo | video_frame
	FrameIndex    int
	TimestampMs   int64
	DHashHex      string
	Sha256Hex     string
	ContentID     string
	PreviewURL    string
	OwnerName     string
	OwnerAvatar   string
	CreatedAtMs   int64
}

// DuplicateClaim stores a verified cross-user exact or near-match fingerprint claim.
type DuplicateClaim struct {
	ClaimID            string  `json:"claim_id"`
	UploadID           string  `json:"upload_id"`
	UploaderUserID     string  `json:"-"`
	OriginalPostID     string  `json:"original_post_id"`
	OriginalMediaID    string  `json:"original_media_id"`
	OriginalOwnerID    string  `json:"original_owner_id"`
	OriginalOwnerName  string  `json:"original_owner_name"`
	OriginalOwnerAvatar string `json:"original_owner_avatar"`
	OriginalPreviewURL string  `json:"original_preview_url"`
	OriginalMediaKind  string  `json:"original_media_kind"`
	MatchKind          string  `json:"match_kind"` // exact | near_match
	SimilarityPct      float64 `json:"similarity_pct"`
	MatchedFrameIndex  int     `json:"matched_frame_index"`
	MinHammingDistance int     `json:"min_hamming_distance"`
	UserAction         string  `json:"user_action"` // pending | removed | appealed | posted_anyway
	CreatedAtMs        int64   `json:"created_at_ms"`
	UpdatedAtMs        int64   `json:"updated_at_ms"`
}

// ContentAppeal tracks user disputes for duplicate ownership claims or blocked illegal content.
type ContentAppeal struct {
	AppealID    string `json:"appeal_id"`
	UserID      string `json:"user_id"`
	ClaimID     string `json:"claim_id,omitempty"`
	PostID      string `json:"post_id,omitempty"`
	MediaID     string `json:"media_id,omitempty"`
	AppealKind  string `json:"appeal_kind"` // duplicate_ownership | moderation_block
	Explanation string `json:"explanation"`
	Status      string `json:"status"`
	CreatedAtMs int64  `json:"created_at_ms"`
}

// OmniModerationResult captures internal-only moderation output (never sent raw to clients).
type OmniModerationResult struct {
	InternalStatus     string
	Flagged            bool
	IllegalContent     bool
	Reason             string
	Categories         map[string]bool
	CategoryScores     map[string]float64
	ProfanityFiltered  bool
	SampledFramesCount int
	ErrorMessage       string
}

// MediaProcessingResult is produced by the isolated sandboxed worker pipeline.
type MediaProcessingResult struct {
	MediaID           string
	ExtractedAudioKey string
	TranscriptText    string
	Topics            []string
	RenditionPaths    map[string]string
	FrameHashes       []string
	Moderation        OmniModerationResult
	DuplicateClaim    *DuplicateClaim
}

// Service coordinates chunked uploads, sandboxed media processing, fingerprinting,
// Whisper transcripts, topic extraction, and cost-efficient OpenAI Omni Moderation.
type Service struct {
	mu           sync.RWMutex
	baseDir      string
	uploads      map[string]*UploadSession
	opToUploadID map[string]string
	fingerprints []FingerprintRecord
	claims       map[string]*DuplicateClaim
	appeals      map[string]*ContentAppeal
	httpClient   *http.Client
	openAIKey    string
	openAIBase   string
	workerSem    chan struct{}
}

func NewService(baseDir string) *Service {
	if strings.TrimSpace(baseDir) == "" {
		baseDir = filepath.Join(os.TempDir(), "telefam_pipeline")
	}
	_ = os.MkdirAll(baseDir, 0o700)
	apiBase := strings.TrimRight(strings.TrimSpace(os.Getenv("OPENAI_BASE_URL")), "/")
	if apiBase == "" {
		apiBase = "https://api.openai.com"
	}
	return &Service{
		baseDir:      baseDir,
		uploads:      make(map[string]*UploadSession),
		opToUploadID: make(map[string]string),
		fingerprints: make([]FingerprintRecord, 0, 256),
		claims:       make(map[string]*DuplicateClaim),
		appeals:      make(map[string]*ContentAppeal),
		httpClient:   &http.Client{Timeout: 25 * time.Second},
		openAIKey:    strings.TrimSpace(os.Getenv("OPENAI_API_KEY")),
		openAIBase:   apiBase,
		workerSem:    make(chan struct{}, 4),
	}
}

func (s *Service) InitUpload(
	ownerUserID, clientOpID, mode, mediaKind, mimeType, sha256Expected string,
	expectedTotalBytes int64,
	chunkSizeBytes int,
) (*UploadSession, error) {
	if strings.TrimSpace(ownerUserID) == "" || strings.TrimSpace(clientOpID) == "" {
		return nil, ErrInvalidUpload
	}
	if mode != "text" && mode != "photos" && mode != "video" {
		return nil, ErrInvalidUpload
	}
	if mediaKind != "photo" && mediaKind != "video" && mediaKind != "thumbnail" {
		return nil, ErrInvalidUpload
	}
	if expectedTotalBytes <= 0 || expectedTotalBytes > MaxUploadBytes {
		return nil, ErrInvalidUpload
	}
	if chunkSizeBytes < MinChunkBytes || chunkSizeBytes > MaxChunkBytes {
		chunkSizeBytes = 2 * 1024 * 1024 // 2 MB default
	}
	totalChunks := int((expectedTotalBytes + int64(chunkSizeBytes) - 1) / int64(chunkSizeBytes))
	if totalChunks < 1 || totalChunks > MaxChunksPerUpload {
		return nil, ErrInvalidUpload
	}

	opKey := ownerUserID + "|" + clientOpID + "|" + mediaKind
	now := time.Now().UnixMilli()

	s.mu.Lock()
	defer s.mu.Unlock()
	if existingID, ok := s.opToUploadID[opKey]; ok {
		if existing, found := s.uploads[existingID]; found && existing.Stage != "cancelled" {
			return existing, nil
		}
	}
	uploadID := "upl_" + randomHex(12)
	sess := &UploadSession{
		UploadID:           uploadID,
		OwnerUserID:        ownerUserID,
		ClientOpID:         clientOpID,
		Mode:               mode,
		MediaKind:          mediaKind,
		ExpectedTotalBytes: expectedTotalBytes,
		ChunkSizeBytes:     chunkSizeBytes,
		TotalChunks:        totalChunks,
		ReceivedChunks:     make(map[int]chunkRecord, totalChunks),
		MimeType:           strings.TrimSpace(mimeType),
		Sha256Expected:     strings.ToLower(strings.TrimSpace(sha256Expected)),
		Stage:              "uploading",
		ExpiresAtMs:        now + int64(24*time.Hour/time.Millisecond),
		CreatedAtMs:        now,
		UpdatedAtMs:        now,
	}
	s.uploads[uploadID] = sess
	s.opToUploadID[opKey] = uploadID
	return sess, nil
}

func (s *Service) StoreChunk(ownerUserID, uploadID string, index int, body []byte, expectedChunkSha string) (*UploadSession, error) {
	if index < 0 || len(body) == 0 || len(body) > MaxChunkBytes {
		return nil, ErrInvalidUpload
	}
	sum := sha256.Sum256(body)
	actualHex := hex.EncodeToString(sum[:])
	if clean := strings.ToLower(strings.TrimSpace(expectedChunkSha)); clean != "" && clean != actualHex {
		return nil, ErrChunkMismatch
	}

	s.mu.Lock()
	sess, ok := s.uploads[uploadID]
	if !ok {
		s.mu.Unlock()
		return nil, ErrUploadNotFound
	}
	if sess.OwnerUserID != ownerUserID {
		s.mu.Unlock()
		return nil, ErrUploadForbidden
	}
	if index >= sess.TotalChunks || sess.Stage == "cancelled" {
		s.mu.Unlock()
		return nil, ErrInvalidUpload
	}
	s.mu.Unlock()

	chunkDir := filepath.Join(s.baseDir, "chunks", sanitizePathSegment(uploadID))
	if err := os.MkdirAll(chunkDir, 0o700); err != nil {
		return nil, err
	}
	chunkPath := filepath.Join(chunkDir, fmt.Sprintf("part_%05d.bin", index))
	if !isWithinDir(chunkDir, chunkPath) {
		return nil, ErrInvalidUpload
	}
	if err := os.WriteFile(chunkPath, body, 0o600); err != nil {
		return nil, err
	}

	s.mu.Lock()
	defer s.mu.Unlock()
	sess.ReceivedChunks[index] = chunkRecord{
		Index:       index,
		ByteSize:    len(body),
		Sha256Hex:   actualHex,
		StoragePath: chunkPath,
		CreatedAtMs: time.Now().UnixMilli(),
	}
	sess.UpdatedAtMs = time.Now().UnixMilli()
	return sess, nil
}

func (s *Service) GetUpload(ownerUserID, uploadID string) (*UploadSession, error) {
	s.mu.RLock()
	defer s.mu.RUnlock()
	sess, ok := s.uploads[uploadID]
	if !ok {
		return nil, ErrUploadNotFound
	}
	if sess.OwnerUserID != ownerUserID {
		return nil, ErrUploadForbidden
	}
	return sess, nil
}

func (s *Service) CancelUpload(ownerUserID, uploadID string) error {
	s.mu.Lock()
	sess, ok := s.uploads[uploadID]
	if !ok {
		s.mu.Unlock()
		return ErrUploadNotFound
	}
	if sess.OwnerUserID != ownerUserID {
		s.mu.Unlock()
		return ErrUploadForbidden
	}
	sess.Stage = "cancelled"
	sess.UpdatedAtMs = time.Now().UnixMilli()
	s.mu.Unlock()
	_ = os.RemoveAll(filepath.Join(s.baseDir, "chunks", sanitizePathSegment(uploadID)))
	return nil
}

// AssembleUpload merges verified chunks into a single sandboxed file path.
func (s *Service) AssembleUpload(ownerUserID, uploadID string) (string, *UploadSession, error) {
	s.mu.Lock()
	sess, ok := s.uploads[uploadID]
	if !ok {
		s.mu.Unlock()
		return "", nil, ErrUploadNotFound
	}
	if sess.OwnerUserID != ownerUserID {
		s.mu.Unlock()
		return "", nil, ErrUploadForbidden
	}
	if len(sess.ReceivedChunks) < sess.TotalChunks {
		s.mu.Unlock()
		return "", nil, fmt.Errorf("%w: received %d of %d chunks", ErrInvalidUpload, len(sess.ReceivedChunks), sess.TotalChunks)
	}
	sess.Stage = "processing"
	sess.UpdatedAtMs = time.Now().UnixMilli()
	s.mu.Unlock()

	sandboxDir, err := os.MkdirTemp(s.baseDir, "sandbox_"+sanitizePathSegment(uploadID)+"_")
	if err != nil {
		return "", nil, err
	}
	outPath := filepath.Join(sandboxDir, "source.bin")
	outFile, err := os.OpenFile(outPath, os.O_CREATE|os.O_WRONLY|os.O_TRUNC, 0o600)
	if err != nil {
		_ = os.RemoveAll(sandboxDir)
		return "", nil, err
	}
	hasher := sha256.New()
	for i := 0; i < sess.TotalChunks; i++ {
		rec := sess.ReceivedChunks[i]
		in, err := os.Open(rec.StoragePath)
		if err != nil {
			_ = outFile.Close()
			_ = os.RemoveAll(sandboxDir)
			return "", nil, err
		}
		_, copyErr := io.Copy(io.MultiWriter(outFile, hasher), in)
		_ = in.Close()
		if copyErr != nil {
			_ = outFile.Close()
			_ = os.RemoveAll(sandboxDir)
			return "", nil, copyErr
		}
	}
	_ = outFile.Close()
	if sess.Sha256Expected != "" && hex.EncodeToString(hasher.Sum(nil)) != sess.Sha256Expected {
		_ = os.RemoveAll(sandboxDir)
		return "", nil, ErrChunkMismatch
	}
	_ = os.RemoveAll(filepath.Join(s.baseDir, "chunks", sanitizePathSegment(uploadID)))
	return sandboxDir, sess, nil
}

// RegisterFingerprints indexes photo or per-frame video hashes for duplicate ownership detection.
func (s *Service) RegisterFingerprints(records []FingerprintRecord) {
	if len(records) == 0 {
		return
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	s.fingerprints = append(s.fingerprints, records...)
}

// CheckDuplicateMatch checks SHA-256 exact match and per-frame dHash Hamming distance against
// content owned by OTHER users. Returns a stored DuplicateClaim when a verified match is found.
func (s *Service) CheckDuplicateMatch(
	uploadID, uploaderUserID string,
	frameHashes []string,
	sha256Hex string,
) *DuplicateClaim {
	cleanSha := strings.ToLower(strings.TrimSpace(sha256Hex))
	s.mu.Lock()
	defer s.mu.Unlock()

	var best *FingerprintRecord
	bestKind := ""
	bestDist := 64
	bestFrameIdx := 0

	for i := range s.fingerprints {
		rec := &s.fingerprints[i]
		if rec.OwnerUserID == uploaderUserID || rec.PostID == "" {
			continue
		}
		if cleanSha != "" && strings.EqualFold(rec.Sha256Hex, cleanSha) {
			best = rec
			bestKind = "exact"
			bestDist = 0
			bestFrameIdx = rec.FrameIndex
			break
		}
		for idx, h := range frameHashes {
			dist, ok := dHashHammingDistance(h, rec.DHashHex)
			if !ok {
				continue
			}
			if dist <= NearMatchHammingLimit && dist < bestDist {
				best = rec
				bestDist = dist
				bestFrameIdx = idx
				if dist == 0 {
					bestKind = "exact"
				} else {
					bestKind = "near_match"
				}
			}
		}
	}
	if best == nil {
		return nil
	}
	similarity := float64(64-bestDist) / 64.0 * 100.0
	now := time.Now().UnixMilli()
	claim := &DuplicateClaim{
		ClaimID:             "dup_" + randomHex(10),
		UploadID:            uploadID,
		UploaderUserID:      uploaderUserID,
		OriginalPostID:      best.PostID,
		OriginalMediaID:     best.MediaID,
		OriginalOwnerID:     best.OwnerUserID,
		OriginalOwnerName:   best.OwnerName,
		OriginalOwnerAvatar: best.OwnerAvatar,
		OriginalPreviewURL:  best.PreviewURL,
		OriginalMediaKind:   best.MediaKind,
		MatchKind:           bestKind,
		SimilarityPct:       similarity,
		MatchedFrameIndex:   bestFrameIdx,
		MinHammingDistance:  bestDist,
		UserAction:          "pending",
		CreatedAtMs:         now,
		UpdatedAtMs:         now,
	}
	s.claims[claim.ClaimID] = claim
	if uploadID != "" {
		if sess, ok := s.uploads[uploadID]; ok {
			sess.Stage = "duplicate_found"
			sess.DuplicateClaimID = claim.ClaimID
			sess.UpdatedAtMs = now
		}
	}
	return claim
}

func (s *Service) HandleDuplicateAction(userID, claimID, action, explanation string) (*DuplicateClaim, *ContentAppeal, error) {
	action = strings.ToLower(strings.TrimSpace(action))
	if action != "remove" && action != "appeal" && action != "post_anyway" {
		return nil, nil, ErrInvalidUpload
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	claim, ok := s.claims[claimID]
	if !ok {
		return nil, nil, ErrClaimNotFound
	}
	if claim.UploaderUserID != userID {
		return nil, nil, ErrUploadForbidden
	}
	now := time.Now().UnixMilli()
	var appeal *ContentAppeal
	switch action {
	case "remove":
		claim.UserAction = "removed"
		if sess, ok := s.uploads[claim.UploadID]; ok {
			sess.Stage = "cancelled"
			sess.UpdatedAtMs = now
		}
	case "appeal":
		claim.UserAction = "appealed"
		appeal = &ContentAppeal{
			AppealID:    "cap_" + randomHex(10),
			UserID:      userID,
			ClaimID:     claimID,
			PostID:      claim.OriginalPostID,
			MediaID:     claim.OriginalMediaID,
			AppealKind:  "duplicate_ownership",
			Explanation: strings.TrimSpace(explanation),
			Status:      "pending_review",
			CreatedAtMs: now,
		}
		s.appeals[appeal.AppealID] = appeal
	case "post_anyway":
		claim.UserAction = "posted_anyway"
		if sess, ok := s.uploads[claim.UploadID]; ok {
			sess.Stage = "publishing"
			sess.UpdatedAtMs = now
		}
	}
	claim.UpdatedAtMs = now
	return claim, appeal, nil
}

// SubmitModerationAppeal allows users to appeal an illegal/safety moderation block.
func (s *Service) SubmitModerationAppeal(userID, postID, mediaID, explanation string) *ContentAppeal {
	s.mu.Lock()
	defer s.mu.Unlock()
	appeal := &ContentAppeal{
		AppealID:    "cap_" + randomHex(10),
		UserID:      userID,
		PostID:      strings.TrimSpace(postID),
		MediaID:     strings.TrimSpace(mediaID),
		AppealKind:  "moderation_block",
		Explanation: strings.TrimSpace(explanation),
		Status:      "pending_review",
		CreatedAtMs: time.Now().UnixMilli(),
	}
	s.appeals[appeal.AppealID] = appeal
	return appeal
}

// GetClaimForUser returns a duplicate match claim strictly if userID is either the uploader or original owner.
func (s *Service) GetClaimForUser(userID, claimID string) (*DuplicateClaim, error) {
	s.mu.RLock()
	defer s.mu.RUnlock()
	claim, ok := s.claims[claimID]
	if !ok || claim == nil {
		return nil, ErrClaimNotFound
	}
	if claim.UploaderUserID != userID && claim.OriginalOwnerID != userID {
		return nil, ErrUploadForbidden
	}
	cp := *claim
	return &cp, nil
}

// SubmitMatchAppeal allows either party to a verified duplicate match claim to file an appeal.
func (s *Service) SubmitMatchAppeal(userID, claimID, explanation string) (*DuplicateClaim, *ContentAppeal, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	claim, ok := s.claims[claimID]
	if !ok || claim == nil {
		return nil, nil, ErrClaimNotFound
	}
	if claim.UploaderUserID != userID && claim.OriginalOwnerID != userID {
		return nil, nil, ErrUploadForbidden
	}
	now := time.Now().UnixMilli()
	claim.UserAction = "appealed"
	claim.UpdatedAtMs = now
	appeal := &ContentAppeal{
		AppealID:    "cap_" + randomHex(10),
		UserID:      userID,
		ClaimID:     claimID,
		PostID:      claim.OriginalPostID,
		MediaID:     claim.OriginalMediaID,
		AppealKind:  "duplicate_ownership",
		Explanation: strings.TrimSpace(explanation),
		Status:      "pending_review",
		CreatedAtMs: now,
	}
	s.appeals[appeal.AppealID] = appeal
	cp := *claim
	return &cp, appeal, nil
}

// FilterBadWords runs zero-cost local profanity masking before paid moderation.
func FilterBadWords(input string) (filtered string, changed bool) {
	if strings.TrimSpace(input) == "" {
		return "", false
	}
	filtered = profanityTokenRegexp.ReplaceAllStringFunc(input, func(match string) string {
		changed = true
		if len(match) <= 2 {
			return strings.Repeat("*", len(match))
		}
		return string(match[0]) + strings.Repeat("*", len(match)-2) + string(match[len(match)-1])
	})
	return filtered, changed
}

// ExtractTopics derives weighted topic labels from caption, hashtags, and transcript.
func ExtractTopics(caption string, hashtags []string, transcript string) []string {
	counts := make(map[string]int)
	addWord := func(w string, weight int) {
		w = strings.ToLower(strings.TrimSpace(w))
		if len(w) < 3 || len(w) > 32 || isStopWord(w) {
			return
		}
		counts[w] += weight
	}
	for _, tag := range hashtags {
		addWord(strings.TrimPrefix(tag, "#"), 4)
	}
	for _, tok := range nonWordTokenRegexp.Split(caption, -1) {
		addWord(tok, 2)
	}
	for _, tok := range nonWordTokenRegexp.Split(transcript, -1) {
		addWord(tok, 1)
	}
	type pair struct {
		topic string
		score int
	}
	list := make([]pair, 0, len(counts))
	for k, v := range counts {
		list = append(list, pair{topic: k, score: v})
	}
	sort.Slice(list, func(i, j int) bool {
		if list[i].score != list[j].score {
			return list[i].score > list[j].score
		}
		return list[i].topic < list[j].topic
	})
	limit := 10
	if len(list) < limit {
		limit = len(list)
	}
	out := make([]string, 0, limit)
	for i := 0; i < limit; i++ {
		out = append(out, list[i].topic)
	}
	return out
}

// ModerateOmni sends ONE batched multimodal request (text + sampled keyframes) to OpenAI
// omni-moderation-latest. If OPENAI_API_KEY is missing or the API fails/times out,
// it fails open silently with InternalStatus = "pending" so the user's post always publishes.
func (s *Service) ModerateOmni(ctx context.Context, text string, sampledFrameJPEGs [][]byte, profanityChanged bool) OmniModerationResult {
	res := OmniModerationResult{
		InternalStatus:     ModerationPending,
		Categories:         make(map[string]bool),
		CategoryScores:     make(map[string]float64),
		ProfanityFiltered:  profanityChanged,
		SampledFramesCount: len(sampledFrameJPEGs),
	}
	if s.openAIKey == "" {
		res.ErrorMessage = ErrMissingOpenAIKey.Error()
		return res
	}

	inputs := make([]map[string]any, 0, 1+len(sampledFrameJPEGs))
	if trimmed := strings.TrimSpace(text); trimmed != "" {
		if len(trimmed) > 8000 {
			trimmed = trimmed[:8000]
		}
		inputs = append(inputs, map[string]any{
			"type": "text",
			"text": trimmed,
		})
	}
	// Cap sampled frames to keep per-post moderation cost minimal.
	maxFrames := 4
	if len(sampledFrameJPEGs) < maxFrames {
		maxFrames = len(sampledFrameJPEGs)
	}
	for i := 0; i < maxFrames; i++ {
		if len(sampledFrameJPEGs[i]) == 0 || len(sampledFrameJPEGs[i]) > 2*1024*1024 {
			continue
		}
		dataURL := "data:image/jpeg;base64," + base64.StdEncoding.EncodeToString(sampledFrameJPEGs[i])
		inputs = append(inputs, map[string]any{
			"type": "image_url",
			"image_url": map[string]string{
				"url": dataURL,
			},
		})
	}
	if len(inputs) == 0 {
		res.InternalStatus = ModerationApproved
		return res
	}

	bodyBytes, err := json.Marshal(map[string]any{
		"model": "omni-moderation-latest",
		"input": inputs,
	})
	if err != nil {
		res.ErrorMessage = err.Error()
		return res
	}

	reqCtx, cancel := context.WithTimeout(ctx, 15*time.Second)
	defer cancel()

	var lastErr error
	for attempt := 0; attempt < 2; attempt++ {
		req, err := http.NewRequestWithContext(reqCtx, http.MethodPost, s.openAIBase+"/v1/moderations", bytes.NewReader(bodyBytes))
		if err != nil {
			lastErr = err
			break
		}
		req.Header.Set("Authorization", "Bearer "+s.openAIKey)
		req.Header.Set("Content-Type", "application/json")

		resp, err := s.httpClient.Do(req)
		if err != nil {
			lastErr = err
			continue
		}
		respBytes, readErr := io.ReadAll(io.LimitReader(resp.Body, 1<<20))
		_ = resp.Body.Close()
		if readErr != nil || resp.StatusCode != http.StatusOK {
			lastErr = fmt.Errorf("omni moderation status %d", resp.StatusCode)
			continue
		}

		var parsed struct {
			Results []struct {
				Flagged        bool               `json:"flagged"`
				Categories     map[string]bool    `json:"categories"`
				CategoryScores map[string]float64 `json:"category_scores"`
			} `json:"results"`
		}
		if err := json.Unmarshal(respBytes, &parsed); err != nil || len(parsed.Results) == 0 {
			lastErr = errors.New("invalid omni moderation response")
			continue
		}

		first := parsed.Results[0]
		res.Flagged = first.Flagged
		res.Categories = first.Categories
		res.CategoryScores = first.CategoryScores
		res.ErrorMessage = ""

		// Strictly block illegal items, CSAM, severe violence, and explicit nudity.
		if first.Categories["sexual/minors"] ||
			first.Categories["illicit/violent"] ||
			first.Categories["illicit"] ||
			first.Categories["violence/graphic"] ||
			first.CategoryScores["sexual"] >= 0.78 ||
			first.CategoryScores["self-harm/instructions"] >= 0.70 {
			res.IllegalContent = true
			res.InternalStatus = ModerationBlocked
			res.Reason = "safety_policy_violation"
			return res
		}
		if first.Flagged {
			res.InternalStatus = ModerationReviewFlagged
			res.Reason = "flagged_for_review"
			return res
		}
		res.InternalStatus = ModerationApproved
		return res
	}
	// Fail-open silently with hidden internal pending status so posting never breaks.
	res.InternalStatus = ModerationPending
	if lastErr != nil {
		res.ErrorMessage = lastErr.Error()
	}
	return res
}

// TranscribeAudio calls OpenAI Whisper on extracted audio inside the sandbox.
func (s *Service) TranscribeAudio(ctx context.Context, audioPath string) (string, error) {
	if s.openAIKey == "" {
		return "", ErrMissingOpenAIKey
	}
	if strings.TrimSpace(audioPath) == "" {
		return "", nil
	}
	f, err := os.Open(audioPath)
	if err != nil {
		return "", err
	}
	defer func() { _ = f.Close() }()

	var buf bytes.Buffer
	mw := multipart.NewWriter(&buf)
	_ = mw.WriteField("model", "whisper-1")
	part, err := mw.CreateFormFile("file", filepath.Base(audioPath))
	if err != nil {
		return "", err
	}
	if _, err := io.Copy(part, io.LimitReader(f, 24*1024*1024)); err != nil {
		return "", err
	}
	_ = mw.Close()

	reqCtx, cancel := context.WithTimeout(ctx, 45*time.Second)
	defer cancel()
	req, err := http.NewRequestWithContext(reqCtx, http.MethodPost, s.openAIBase+"/v1/audio/transcriptions", &buf)
	if err != nil {
		return "", err
	}
	req.Header.Set("Authorization", "Bearer "+s.openAIKey)
	req.Header.Set("Content-Type", mw.FormDataContentType())
	resp, err := s.httpClient.Do(req)
	if err != nil {
		return "", err
	}
	defer func() { _ = resp.Body.Close() }()
	if resp.StatusCode != http.StatusOK {
		return "", fmt.Errorf("whisper status %d", resp.StatusCode)
	}
	var out struct {
		Text string `json:"text"`
	}
	if err := json.NewDecoder(io.LimitReader(resp.Body, 512*1024)).Decode(&out); err != nil {
		return "", err
	}
	return strings.TrimSpace(out.Text), nil
}

// ProcessVideoInSandbox runs isolated FFmpeg audio split, quality transcoding capped at source
// resolution, safe non-shell command execution, bounded concurrency, and automatic cleanup.
func (s *Service) ProcessVideoInSandbox(ctx context.Context, sandboxDir, inputVideoPath string, sourceWidth, sourceHeight int) (audioPath string, renditions map[string]string, err error) {
	select {
	case s.workerSem <- struct{}{}:
		defer func() { <-s.workerSem }()
	case <-ctx.Done():
		return "", nil, ctx.Err()
	}

	renditions = make(map[string]string)
	if _, lookErr := exec.LookPath("ffmpeg"); lookErr != nil {
		// FFmpeg not present in minimal container: gracefully skip local transcode.
		return "", renditions, nil
	}

	jobCtx, cancel := context.WithTimeout(ctx, DefaultJobTimeout)
	defer cancel()

	// 1. Extract standalone audio track (AAC) for storage, Whisper transcription, and reuse.
	audioOut := filepath.Join(sandboxDir, "extracted_audio.m4a")
	if isWithinDir(sandboxDir, audioOut) {
		cmd := exec.CommandContext(jobCtx, "ffmpeg", "-y", "-i", inputVideoPath, "-vn", "-c:a", "aac", "-b:a", "96k", audioOut)
		if cmd.Run() == nil {
			audioPath = audioOut
		}
	}

	// 2. Transcode only tiers <= original resolution (never upscale wastefully).
	tiers := []struct {
		label   string
		maxH    int
		bitrate string
	}{
		{"360p", 360, "650k"},
		{"480p", 480, "1100k"},
		{"720p", 720, "2400k"},
		{"1080p", 1080, "4500k"},
	}
	for _, t := range tiers {
		if sourceHeight > 0 && t.maxH > sourceHeight {
			continue
		}
		out := filepath.Join(sandboxDir, fmt.Sprintf("rendition_%s.mp4", t.label))
		if !isWithinDir(sandboxDir, out) {
			continue
		}
		scaleFilter := fmt.Sprintf("scale=-2:%d", t.maxH)
		cmd := exec.CommandContext(
			jobCtx,
			"ffmpeg", "-y",
			"-i", inputVideoPath,
			"-vf", scaleFilter,
			"-c:v", "libx264",
			"-preset", "veryfast",
			"-b:v", t.bitrate,
			"-movflags", "+faststart",
			"-c:a", "aac",
			"-b:a", "96k",
			out,
		)
		if cmd.Run() == nil {
			renditions[t.label] = out
		}
	}
	return audioPath, renditions, nil
}

func dHashHammingDistance(hexA, hexB string) (int, bool) {
	a, errA := strconv.ParseUint(strings.TrimSpace(hexA), 16, 64)
	b, errB := strconv.ParseUint(strings.TrimSpace(hexB), 16, 64)
	if errA != nil || errB != nil {
		return 64, false
	}
	return bits.OnesCount64(a ^ b), true
}

func sanitizePathSegment(s string) string {
	var b strings.Builder
	for _, r := range s {
		if (r >= 'a' && r <= 'z') || (r >= 'A' && r <= 'Z') || (r >= '0' && r <= '9') || r == '_' || r == '-' {
			b.WriteRune(r)
		}
	}
	if b.Len() == 0 {
		return "unknown"
	}
	return b.String()
}

func isWithinDir(baseDir, target string) bool {
	absBase, errB := filepath.Abs(baseDir)
	absTarget, errT := filepath.Abs(target)
	if errB != nil || errT != nil {
		return false
	}
	rel, err := filepath.Rel(absBase, absTarget)
	return err == nil && !strings.HasPrefix(rel, "..")
}

func randomHex(byteLen int) string {
	b := make([]byte, byteLen)
	_, _ = rand.Read(b)
	return hex.EncodeToString(b)
}

func isStopWord(w string) bool {
	switch w {
	case "the", "and", "for", "that", "with", "this", "from", "your", "have", "are", "was", "were", "will", "just", "you", "not", "but", "all", "can", "out", "about":
		return true
	default:
		return false
	}
}
