package chat

import (
	"crypto/rand"
	"crypto/sha256"
	"encoding/hex"
	"errors"
	"fmt"
	"sort"
	"strings"
	"sync"
	"time"
)

var (
	ErrForbidden     = errors.New("forbidden")
	ErrNotFound      = errors.New("not found")
	ErrBadRequest    = errors.New("bad request")
	ErrViewOnceGuard = errors.New("only recipient can open view once voice note")
)

type UserInfo struct {
	UserID    string
	FullName  string
	Username  string
	AvatarURL string
	Location  string
}

type PrivacyView struct {
	MessageRequests     string
	WhoCanCall          string
	WhoCanScreenshot    string
	WhoCanShareChats    string
	WhoCanCopyMessages  string
	WhoCanDownloadMedia string
	ReadReceipts        string
	TypingIndicators    string
	OnlineIndicators    string
	LastSeen            string
}

// HostHooks decouples chat from auth/contacts/feeds internals cleanly.
type HostHooks struct {
	ResolveUser         func(userID string) (UserInfo, bool)
	ListAllUsers        func(query string) []UserInfo
	GetPrivacy          func(userID string) PrivacyView
	IsBlocked           func(a, b string) bool
	BlockUser           func(caller, target string)
	IsFriendOrFollow    func(owner, viewer string) (isFollowing, followsYou bool)
	UpdateAvatarURL     func(mediaID string) string
	IsUserDeleted       func(userID string) bool
	GetVerificationTier func(userID string) string
}

type storedKeyBundle struct {
	UserID             string
	DeviceID           int
	RegistrationID     int
	IdentityPubB64     string
	SignedPreKeyID     int
	SignedPreKeyPubB64 string
	SignedPreKeySigB64 string
	KyberPreKeyID      int
	KyberPreKeyPubB64  string
	KyberPreKeySigB64  string
	OneTimePreKeys     []OneTimePreKeyDTO
	UpdatedAtMs        int64
}

type storedConversation struct {
	ConversationID       string
	UserA                string
	UserB                string
	LastMessageID        string
	LastMessageType      string
	LastSenderID         string
	LastCompressionCodec string
	LastEncryptionScheme string
	LastCiphertext       string
	LastSenderCipher     string
	LastSignalMsgType    int
	LastDelivery         string
	LastMessageAtMs      int64
	ArchivedA            bool
	ArchivedB            bool
	MutedA               bool
	MutedB               bool
	UnreadA              int
	UnreadB              int
	RequestStatusA       string // "" / "none" | "pending_in" | "accepted" | "declined" | "blocked"
	RequestStatusB       string
	DeletedBeforeAMs     int64
	DeletedBeforeBMs     int64
	CreatedAtMs          int64
	UpdatedAtMs          int64
}

type storedMessage struct {
	DTO         MessageDTO
	DeletedForA bool
	DeletedForB bool
}

type storedVoiceMedia struct {
	MediaID         string
	ConversationID  string
	UploaderUserID  string
	RecipientUserID string
	MimeType        string
	SHA256          string
	DurationMs      int64
	IsViewOnce      bool
	Bytes           []byte
	CreatedAtMs     int64
}

type Service struct {
	hooks          HostHooks
	Gifly          *GiflyClient
	mu             sync.Mutex
	keyBundles     map[string]*storedKeyBundle
	conversations  map[string]*storedConversation
	pairIndex      map[string]string // sorted "a|b" -> conversation_id
	messages       map[string][]*storedMessage
	messageIndex   map[string]*storedMessage
	clientOpIndex  map[string]*storedMessage
	voiceMedia     map[string]*storedVoiceMedia
	flags          map[string][]SecurityFlagDTO
	wsClients      map[string]map[*wsClient]struct{}
	lastSeenMs     map[string]int64
	calls          map[string]*storedCall
	userActiveCall map[string]string
	nowFunc        func() time.Time
}

func NewService(hooks HostHooks) *Service {
	return &Service{
		hooks:          hooks,
		Gifly:          NewGiflyClient(""),
		keyBundles:     make(map[string]*storedKeyBundle),
		conversations:  make(map[string]*storedConversation),
		pairIndex:      make(map[string]string),
		messages:       make(map[string][]*storedMessage),
		messageIndex:   make(map[string]*storedMessage),
		clientOpIndex:  make(map[string]*storedMessage),
		voiceMedia:     make(map[string]*storedVoiceMedia),
		flags:          make(map[string][]SecurityFlagDTO),
		wsClients:      make(map[string]map[*wsClient]struct{}),
		lastSeenMs:     make(map[string]int64),
		calls:          make(map[string]*storedCall),
		userActiveCall: make(map[string]string),
		nowFunc:        time.Now,
	}
}

func (s *Service) nowMs() int64 {
	return s.nowFunc().UTC().UnixMilli()
}

func canonicalPair(a, b string) (string, string) {
	if a < b {
		return a, b
	}
	return b, a
}

func newRandomID(prefix string) string {
	var b [12]byte
	_, _ = rand.Read(b[:])
	return prefix + "_" + hex.EncodeToString(b[:])
}

func (s *Service) allowsRule(owner, viewer, rule string) bool {
	if owner == viewer {
		return true
	}
	if s.hooks.IsBlocked != nil && s.hooks.IsBlocked(owner, viewer) {
		return false
	}
	switch strings.ToLower(strings.TrimSpace(rule)) {
	case "anyone", "everyone", "":
		return true
	case "nobody", "no_one", "only_me":
		return false
	case "friends":
		if s.hooks.IsFriendOrFollow == nil {
			return false
		}
		a, b := s.hooks.IsFriendOrFollow(owner, viewer)
		return a && b
	case "contacts", "contacts_only":
		if s.hooks.IsFriendOrFollow == nil {
			return false
		}
		a, b := s.hooks.IsFriendOrFollow(owner, viewer)
		return a || b
	default:
		return false
	}
}

func (s *Service) UploadKeyBundle(userID string, payload E2eeKeyBundleUploadPayload) error {
	if strings.TrimSpace(payload.IdentityPubB64) == "" || strings.TrimSpace(payload.SignedPreKeyPubB64) == "" {
		return ErrBadRequest
	}
	otks := make([]OneTimePreKeyDTO, 0, len(payload.OneTimePreKeys))
	for _, k := range payload.OneTimePreKeys {
		if strings.TrimSpace(k.PublicKeyB64) != "" {
			otks = append(otks, k)
		}
	}
	s.mu.Lock()
	s.keyBundles[userID] = &storedKeyBundle{
		UserID:             userID,
		DeviceID:           1,
		RegistrationID:     payload.RegistrationID,
		IdentityPubB64:     payload.IdentityPubB64,
		SignedPreKeyID:     payload.SignedPreKeyID,
		SignedPreKeyPubB64: payload.SignedPreKeyPubB64,
		SignedPreKeySigB64: payload.SignedPreKeySigB64,
		KyberPreKeyID:      payload.KyberPreKeyID,
		KyberPreKeyPubB64:  payload.KyberPreKeyPubB64,
		KyberPreKeySigB64:  payload.KyberPreKeySigB64,
		OneTimePreKeys:     otks,
		UpdatedAtMs:        s.nowMs(),
	}
	s.mu.Unlock()
	return nil
}

func (s *Service) FetchPeerKeyBundle(callerID, peerID string) (E2eeKeyBundleResponse, error) {
	if s.hooks.IsBlocked != nil && s.hooks.IsBlocked(callerID, peerID) {
		return E2eeKeyBundleResponse{}, ErrForbidden
	}
	s.mu.Lock()
	defer s.mu.Unlock()
	b, ok := s.keyBundles[peerID]
	if !ok {
		return E2eeKeyBundleResponse{}, ErrNotFound
	}
	resp := E2eeKeyBundleResponse{
		Success:            true,
		UserID:             b.UserID,
		DeviceID:           b.DeviceID,
		RegistrationID:     b.RegistrationID,
		IdentityPubB64:     b.IdentityPubB64,
		SignedPreKeyID:     b.SignedPreKeyID,
		SignedPreKeyPubB64: b.SignedPreKeyPubB64,
		SignedPreKeySigB64: b.SignedPreKeySigB64,
		KyberPreKeyID:      b.KyberPreKeyID,
		KyberPreKeyPubB64:  b.KyberPreKeyPubB64,
		KyberPreKeySigB64:  b.KyberPreKeySigB64,
		ServerEpochMs:      s.nowMs(),
	}
	if len(b.OneTimePreKeys) > 0 {
		consumed := b.OneTimePreKeys[0]
		b.OneTimePreKeys = b.OneTimePreKeys[1:]
		resp.PreKeyID = consumed.KeyID
		resp.PreKeyPubB64 = consumed.PublicKeyB64
	}
	return resp, nil
}

func (s *Service) OpenOrCreateDirectConversation(callerID, targetUserID string) (ConversationDTO, error) {
	targetUserID = strings.TrimSpace(targetUserID)
	if targetUserID == "" || targetUserID == callerID {
		return ConversationDTO{}, ErrBadRequest
	}
	userA, userB := canonicalPair(callerID, targetUserID)
	pairKey := userA + "|" + userB

	s.mu.Lock()
	if convID, exists := s.pairIndex[pairKey]; exists {
		if existingConv := s.conversations[convID]; existingConv != nil {
			dto := s.toConversationDTOLocked(callerID, existingConv)
			s.mu.Unlock()
			return dto, nil
		}
	}
	s.mu.Unlock()

	if s.hooks.IsBlocked != nil && s.hooks.IsBlocked(callerID, targetUserID) {
		return ConversationDTO{}, ErrForbidden
	}
	if s.hooks.ResolveUser != nil {
		if _, ok := s.hooks.ResolveUser(targetUserID); !ok {
			return ConversationDTO{}, ErrNotFound
		}
	}
	if s.hooks.GetPrivacy != nil {
		pv := s.hooks.GetPrivacy(targetUserID)
		if !s.allowsRule(targetUserID, callerID, pv.MessageRequests) {
			return ConversationDTO{}, ErrForbidden
		}
	}

	now := s.nowMs()
	s.mu.Lock()
	convID, exists := s.pairIndex[pairKey]
	var c *storedConversation
	if exists {
		c = s.conversations[convID]
	} else {
		convID = newRandomID("conv")
		c = &storedConversation{
			ConversationID: convID,
			UserA:          userA,
			UserB:          userB,
			CreatedAtMs:    now,
			UpdatedAtMs:    now,
		}
		s.pairIndex[pairKey] = convID
		s.conversations[convID] = c
	}
	dto := s.toConversationDTOLocked(callerID, c)
	s.mu.Unlock()
	return dto, nil
}

func (s *Service) ListConversations(callerID string, includeArchived bool) []ConversationDTO {
	now := s.nowMs()
	type receiptPush struct {
		senderID string
		convID   string
		msgID    string
	}
	pushes := make([]receiptPush, 0)

	s.mu.Lock()
	s.lastSeenMs[callerID] = now

	out := make([]ConversationDTO, 0)
	for _, c := range s.conversations {
		if c.UserA != callerID && c.UserB != callerID {
			continue
		}
		// Passive delivery confirmation: since caller's authenticated client is online fetching chats,
		// any incoming 'sent' messages to caller have arrived on device as 'delivered'.
		for _, m := range s.messages[c.ConversationID] {
			if m.DTO.RecipientUserID == callerID && m.DTO.DeliveryStatus == "sent" {
				m.DTO.DeliveryStatus = "delivered"
				m.DTO.ReceiptUpdatedAtMs = now
				if c.LastMessageID == m.DTO.MessageID {
					c.LastDelivery = "delivered"
				}
				c.UpdatedAtMs = now
				pushes = append(pushes, receiptPush{
					senderID: m.DTO.SenderUserID,
					convID:   c.ConversationID,
					msgID:    m.DTO.MessageID,
				})
			}
		}

		dto := s.toConversationDTOLocked(callerID, c)
		if dto.RequestStatus == "pending_in" || dto.RequestStatus == "declined" {
			continue
		}
		if dto.IsArchived && !includeArchived {
			continue
		}
		delBefore := c.DeletedBeforeAMs
		if callerID == c.UserB {
			delBefore = c.DeletedBeforeBMs
		}
		if delBefore > 0 && c.LastMessageAtMs <= delBefore {
			continue
		}
		out = append(out, dto)
	}
	sort.Slice(out, func(i, j int) bool {
		ti := out[i].LastMessageAtMs
		if ti == 0 {
			ti = out[i].UpdatedAtMs
		}
		tj := out[j].LastMessageAtMs
		if tj == 0 {
			tj = out[j].UpdatedAtMs
		}
		return ti > tj
	})
	s.mu.Unlock()

	for _, p := range pushes {
		s.pushWSEvent(p.senderID, WebSocketEvent{
			Event:              "message_receipt",
			ConversationID:     p.convID,
			UserID:             callerID,
			MessageID:          p.msgID,
			Status:             "delivered",
			ReceiptUpdatedAtMs: now,
			TimestampMs:        now,
		})
	}
	return out
}

func (s *Service) ListMessages(callerID, convID string) ([]MessageDTO, ConversationDTO, error) {
	return s.ListMessagesDelta(callerID, convID, 0)
}

func (s *Service) ListMessagesDelta(callerID, convID string, sinceMs int64) ([]MessageDTO, ConversationDTO, error) {
	now := s.nowMs()
	type receiptPush struct {
		senderID string
		msgID    string
	}
	pushes := make([]receiptPush, 0)

	s.mu.Lock()
	c, ok := s.conversations[convID]
	if !ok {
		s.mu.Unlock()
		return nil, ConversationDTO{}, ErrNotFound
	}
	if c.UserA != callerID && c.UserB != callerID {
		s.mu.Unlock()
		return nil, ConversationDTO{}, ErrForbidden
	}

	s.purgeExpiredViewOnceLocked(convID)

	delBefore := c.DeletedBeforeAMs
	isA := callerID == c.UserA
	if !isA {
		delBefore = c.DeletedBeforeBMs
	}

	raw := s.messages[convID]
	items := make([]MessageDTO, 0, len(raw))
	for _, m := range raw {
		if m.DTO.CreatedAtMs <= delBefore {
			continue
		}
		if (isA && m.DeletedForA) || (!isA && m.DeletedForB) {
			continue
		}
		if m.DTO.RecipientUserID == callerID && m.DTO.DeliveryStatus == "sent" {
			m.DTO.DeliveryStatus = "delivered"
			m.DTO.ReceiptUpdatedAtMs = now
			if c.LastMessageID == m.DTO.MessageID {
				c.LastDelivery = "delivered"
			}
			c.UpdatedAtMs = now
			pushes = append(pushes, receiptPush{
				senderID: m.DTO.SenderUserID,
				msgID:    m.DTO.MessageID,
			})
		}
		if sinceMs > 0 && m.DTO.CreatedAtMs <= sinceMs && m.DTO.EditedAtMs <= sinceMs && m.DTO.ReceiptUpdatedAtMs <= sinceMs {
			continue
		}
		items = append(items, m.DTO)
	}
	convDTO := s.toConversationDTOLocked(callerID, c)
	s.mu.Unlock()

	for _, p := range pushes {
		s.pushWSEvent(p.senderID, WebSocketEvent{
			Event:              "message_receipt",
			ConversationID:     convID,
			UserID:             callerID,
			MessageID:          p.msgID,
			Status:             "delivered",
			ReceiptUpdatedAtMs: now,
			TimestampMs:        now,
		})
	}
	return items, convDTO, nil
}

func (s *Service) SendMessage(callerID, convID string, req SendMessagePayload) (MessageDTO, error) {
	if strings.EqualFold(strings.TrimSpace(req.MessageType), "star_gift") {
		return MessageDTO{}, ErrForbidden
	}
	msgType := normalizeMsgType(req.MessageType)
	if strings.TrimSpace(req.CiphertextB64) == "" && strings.TrimSpace(req.MediaURL) == "" {
		return MessageDTO{}, ErrBadRequest
	}
	s.mu.Lock()
	c, ok := s.conversations[convID]
	if !ok {
		s.mu.Unlock()
		return MessageDTO{}, ErrNotFound
	}
	if c.UserA != callerID && c.UserB != callerID {
		s.mu.Unlock()
		return MessageDTO{}, ErrForbidden
	}
	peerID := c.UserB
	if callerID == c.UserB {
		peerID = c.UserA
	}
	if s.hooks.IsBlocked != nil && s.hooks.IsBlocked(callerID, peerID) {
		s.mu.Unlock()
		return MessageDTO{}, ErrForbidden
	}
	opID := strings.TrimSpace(req.ClientOpID)
	if opID != "" {
		if prev, exists := s.clientOpIndex[opID]; exists {
			dto := prev.DTO
			s.mu.Unlock()
			return dto, nil
		}
	}

	now := s.nowMs()
	codec := strings.TrimSpace(req.CompressionCodec)
	if codec == "" {
		codec = "zlib"
	}
	scheme := strings.TrimSpace(req.EncryptionScheme)
	if scheme == "" {
		scheme = "libsignal_v1"
	}
	sigType := req.SignalMsgType
	if sigType == 0 {
		sigType = 3
	}
	ttl := req.ViewOnceTTLSec
	if msgType == "voice_once" && ttl <= 0 {
		ttl = 10
	}
	initialStatus := "sent"
	if s.isOnlineLocked(peerID) {
		initialStatus = "delivered"
	}

	dto := MessageDTO{
		MessageID:           newRandomID("msg"),
		ConversationID:      convID,
		SenderUserID:        callerID,
		RecipientUserID:     peerID,
		ClientOpID:          opID,
		MessageType:         msgType,
		CompressionCodec:    codec,
		EncryptionScheme:    scheme,
		CiphertextB64:       req.CiphertextB64,
		SenderCiphertextB64: req.SenderCiphertextB64,
		SignalMsgType:       sigType,
		MediaURL:            strings.TrimSpace(req.MediaURL),
		MediaID:             strings.TrimSpace(req.MediaID),
		VoiceDurationMs:     req.VoiceDurationMs,
		ViewOnceTTLSec:      ttl,
		ForwardedFromUserID: strings.TrimSpace(req.ForwardedFromUserID),
		DeliveryStatus:      initialStatus,
		CreatedAtMs:         now,
	}
	rec := &storedMessage{DTO: dto}
	s.messages[convID] = append(s.messages[convID], rec)
	s.messageIndex[dto.MessageID] = rec
	if opID != "" {
		s.clientOpIndex[opID] = rec
	}

	c.LastMessageID = dto.MessageID
	c.LastMessageType = dto.MessageType
	c.LastSenderID = callerID
	c.LastCompressionCodec = dto.CompressionCodec
	c.LastEncryptionScheme = dto.EncryptionScheme
	c.LastCiphertext = dto.CiphertextB64
	c.LastSenderCipher = dto.SenderCiphertextB64
	c.LastSignalMsgType = dto.SignalMsgType
	c.LastDelivery = dto.DeliveryStatus
	c.LastMessageAtMs = now
	c.UpdatedAtMs = now
	if peerID == c.UserA {
		c.UnreadA++
		c.ArchivedA = false
		if c.RequestStatusA == "" && c.RequestStatusB == "" {
			if !s.areMutualFriends(callerID, peerID) && len(s.messages[convID]) == 1 {
				c.RequestStatusA = "pending_in"
				c.RequestStatusB = "accepted"
			}
		} else if c.RequestStatusA == "declined" {
			c.RequestStatusA = "pending_in"
		}
	} else {
		c.UnreadB++
		c.ArchivedB = false
		if c.RequestStatusB == "" && c.RequestStatusA == "" {
			if !s.areMutualFriends(callerID, peerID) && len(s.messages[convID]) == 1 {
				c.RequestStatusB = "pending_in"
				c.RequestStatusA = "accepted"
			}
		} else if c.RequestStatusB == "declined" {
			c.RequestStatusB = "pending_in"
		}
	}
	peerReqStatus := c.RequestStatusB
	if peerID == c.UserA {
		peerReqStatus = c.RequestStatusA
	}
	s.lastSeenMs[callerID] = now
	s.mu.Unlock()

	eventKind := "message_new"
	if peerReqStatus == "pending_in" {
		eventKind = "message_request_updated"
	}
	s.pushWSEvent(peerID, WebSocketEvent{
		Event:          eventKind,
		ConversationID: convID,
		UserID:         callerID,
		MessageID:      dto.MessageID,
		ClientOpID:     dto.ClientOpID,
		Message:        &dto,
		TimestampMs:    now,
	})
	return dto, nil
}

func (s *Service) areMutualFriends(a, b string) bool {
	if s.hooks.IsFriendOrFollow == nil {
		return false
	}
	f1, f2 := s.hooks.IsFriendOrFollow(a, b)
	return f1 && f2
}

func (s *Service) ListMessageRequests(callerID string) []ConversationDTO {
	s.mu.Lock()
	out := make([]ConversationDTO, 0)
	for _, c := range s.conversations {
		if c.UserA != callerID && c.UserB != callerID {
			continue
		}
		dto := s.toConversationDTOLocked(callerID, c)
		if dto.RequestStatus != "pending_in" {
			continue
		}
		if s.hooks.IsBlocked != nil && s.hooks.IsBlocked(callerID, dto.PeerUserID) {
			continue
		}
		out = append(out, dto)
	}
	sort.Slice(out, func(i, j int) bool {
		ti := out[i].LastMessageAtMs
		if ti == 0 {
			ti = out[i].UpdatedAtMs
		}
		tj := out[j].LastMessageAtMs
		if tj == 0 {
			tj = out[j].UpdatedAtMs
		}
		return ti > tj
	})
	s.mu.Unlock()
	return out
}

func (s *Service) PendingRequestCount(callerID string) int {
	return len(s.ListMessageRequests(callerID))
}

func (s *Service) RespondToMessageRequest(callerID, convID, action string) (ConversationDTO, int, error) {
	clean := strings.ToLower(strings.TrimSpace(action))
	if clean != "accept" && clean != "decline" && clean != "block" {
		return ConversationDTO{}, 0, ErrBadRequest
	}
	now := s.nowMs()
	s.mu.Lock()
	c, ok := s.conversations[convID]
	if !ok {
		s.mu.Unlock()
		return ConversationDTO{}, 0, ErrNotFound
	}
	if c.UserA != callerID && c.UserB != callerID {
		s.mu.Unlock()
		return ConversationDTO{}, 0, ErrForbidden
	}
	isA := callerID == c.UserA
	peerID := c.UserB
	if !isA {
		peerID = c.UserA
	}
	switch clean {
	case "accept":
		if isA {
			c.RequestStatusA = "accepted"
		} else {
			c.RequestStatusB = "accepted"
		}
	case "decline":
		if isA {
			c.RequestStatusA = "declined"
			c.UnreadA = 0
		} else {
			c.RequestStatusB = "declined"
			c.UnreadB = 0
		}
	case "block":
		if isA {
			c.RequestStatusA = "blocked"
			c.UnreadA = 0
		} else {
			c.RequestStatusB = "blocked"
			c.UnreadB = 0
		}
		if s.hooks.BlockUser != nil {
			s.hooks.BlockUser(callerID, peerID)
		}
	}
	c.UpdatedAtMs = now
	dto := s.toConversationDTOLocked(callerID, c)
	s.mu.Unlock()

	s.pushWSEvent(callerID, WebSocketEvent{
		Event:          "message_request_updated",
		ConversationID: convID,
		UserID:         peerID,
		Status:         clean,
		TimestampMs:    now,
	})
	if clean == "accept" || clean == "block" {
		s.pushWSEvent(peerID, WebSocketEvent{
			Event:          "conversation_updated",
			ConversationID: convID,
			UserID:         callerID,
			TimestampMs:    now,
		})
	}
	return dto, s.PendingRequestCount(callerID), nil
}

// CreateVerifiedStarGiftMessage appends an authoritative server-verified star_gift bubble
// into the 1-on-1 conversation (never callable directly by untrusted clients).
func (s *Service) CreateVerifiedStarGiftMessage(
	senderID, recipientID, convID, txID string,
	starAmount int64,
	cipherB64, senderCipherB64, clientOpID string,
) (MessageDTO, ConversationDTO, error) {
	if starAmount <= 0 || txID == "" || senderID == "" || recipientID == "" || senderID == recipientID {
		return MessageDTO{}, ConversationDTO{}, ErrBadRequest
	}
	if s.hooks.IsBlocked != nil && s.hooks.IsBlocked(senderID, recipientID) {
		return MessageDTO{}, ConversationDTO{}, ErrForbidden
	}

	// Ensure conversation exists (create direct conversation cleanly if needed)
	var conv DTOConvResult
	if convID == "" {
		c, err := s.OpenOrCreateDirectConversation(senderID, recipientID)
		if err != nil {
			return MessageDTO{}, ConversationDTO{}, err
		}
		convID = c.ConversationID
		conv.conv = c
	}

	s.mu.Lock()
	c, ok := s.conversations[convID]
	if !ok {
		s.mu.Unlock()
		return MessageDTO{}, ConversationDTO{}, ErrNotFound
	}
	if (c.UserA != senderID && c.UserB != senderID) || (c.UserA != recipientID && c.UserB != recipientID) {
		s.mu.Unlock()
		return MessageDTO{}, ConversationDTO{}, ErrForbidden
	}
	opID := strings.TrimSpace(clientOpID)
	if opID != "" {
		if prev, exists := s.clientOpIndex[opID]; exists {
			dto := prev.DTO
			convDTO := s.toConversationDTOLocked(senderID, c)
			s.mu.Unlock()
			return dto, convDTO, nil
		}
	}

	now := s.nowMs()
	initialStatus := "sent"
	if s.isOnlineLocked(recipientID) {
		initialStatus = "delivered"
	}
	cipher := strings.TrimSpace(cipherB64)
	if cipher == "" {
		cipher = "TELEFAM_STAR_GIFT"
	}
	dto := MessageDTO{
		MessageID:           newRandomID("msg"),
		ConversationID:      convID,
		SenderUserID:        senderID,
		RecipientUserID:     recipientID,
		ClientOpID:          opID,
		MessageType:         "star_gift",
		CompressionCodec:    "plain",
		EncryptionScheme:    "server_star_v1",
		CiphertextB64:       cipher,
		SenderCiphertextB64: strings.TrimSpace(senderCipherB64),
		SignalMsgType:       3,
		StarGiftAmount:      starAmount,
		StarGiftTxID:        txID,
		StarGiftVerified:    true,
		DeliveryStatus:      initialStatus,
		CreatedAtMs:         now,
	}
	rec := &storedMessage{DTO: dto}
	s.messages[convID] = append(s.messages[convID], rec)
	s.messageIndex[dto.MessageID] = rec
	if opID != "" {
		s.clientOpIndex[opID] = rec
	}

	c.LastMessageID = dto.MessageID
	c.LastMessageType = dto.MessageType
	c.LastSenderID = senderID
	c.LastCompressionCodec = dto.CompressionCodec
	c.LastEncryptionScheme = dto.EncryptionScheme
	c.LastCiphertext = dto.CiphertextB64
	c.LastSenderCipher = dto.SenderCiphertextB64
	c.LastSignalMsgType = dto.SignalMsgType
	c.LastDelivery = dto.DeliveryStatus
	c.LastMessageAtMs = now
	c.UpdatedAtMs = now
	if recipientID == c.UserA {
		c.UnreadA++
		c.ArchivedA = false
	} else {
		c.UnreadB++
		c.ArchivedB = false
	}
	s.lastSeenMs[senderID] = now
	conv.conv = s.toConversationDTOLocked(senderID, c)
	s.mu.Unlock()

	s.pushWSEvent(recipientID, WebSocketEvent{
		Event:          "message_new",
		ConversationID: convID,
		UserID:         senderID,
		MessageID:      dto.MessageID,
		StarGiftAmount: starAmount,
		Message:        &dto,
		TimestampMs:    now,
	})
	s.pushWSEvent(senderID, WebSocketEvent{
		Event:          "message_new",
		ConversationID: convID,
		UserID:         senderID,
		MessageID:      dto.MessageID,
		StarGiftAmount: starAmount,
		Message:        &dto,
		TimestampMs:    now,
	})
	return dto, conv.conv, nil
}

type DTOConvResult struct {
	conv ConversationDTO
}

func (s *Service) EditMessage(callerID, messageID string, req EditMessagePayload) (MessageDTO, error) {
	if strings.TrimSpace(req.CiphertextB64) == "" {
		return MessageDTO{}, ErrBadRequest
	}
	s.mu.Lock()
	m, ok := s.messageIndex[messageID]
	if !ok {
		s.mu.Unlock()
		return MessageDTO{}, ErrNotFound
	}
	if m.DTO.SenderUserID != callerID {
		s.mu.Unlock()
		return MessageDTO{}, ErrForbidden
	}
	now := s.nowMs()
	m.DTO.CiphertextB64 = req.CiphertextB64
	if strings.TrimSpace(req.SenderCiphertextB64) != "" {
		m.DTO.SenderCiphertextB64 = req.SenderCiphertextB64
	}
	if req.SignalMsgType > 0 {
		m.DTO.SignalMsgType = req.SignalMsgType
	}
	m.DTO.EditedAtMs = now
	if c := s.conversations[m.DTO.ConversationID]; c != nil && c.LastMessageID == m.DTO.MessageID {
		c.LastCiphertext = m.DTO.CiphertextB64
		c.LastSenderCipher = m.DTO.SenderCiphertextB64
	}
	dto := m.DTO
	peerID := m.DTO.RecipientUserID
	s.mu.Unlock()

	s.pushWSEvent(peerID, WebSocketEvent{
		Event:          "message_edited",
		ConversationID: dto.ConversationID,
		UserID:         callerID,
		MessageID:      dto.MessageID,
		Message:        &dto,
		TimestampMs:    now,
	})
	return dto, nil
}

// DeleteMessage handles both "unsend" (erases all traces for both participants + media) and "self" delete.
func (s *Service) DeleteMessage(callerID, messageID, mode string) (string, error) {
	unsend := strings.EqualFold(strings.TrimSpace(mode), "unsend") || strings.TrimSpace(mode) == ""
	s.mu.Lock()
	m, ok := s.messageIndex[messageID]
	if !ok {
		s.mu.Unlock()
		return "", ErrNotFound
	}
	c := s.conversations[m.DTO.ConversationID]
	if c == nil || (c.UserA != callerID && c.UserB != callerID) {
		s.mu.Unlock()
		return "", ErrForbidden
	}
	if unsend && m.DTO.SenderUserID != callerID {
		s.mu.Unlock()
		return "", ErrForbidden
	}

	convID := m.DTO.ConversationID
	peerID := m.DTO.RecipientUserID
	if peerID == callerID {
		peerID = m.DTO.SenderUserID
	}

	if unsend {
		s.purgeMessageEverywhereLocked(m)
	} else {
		if callerID == c.UserA {
			m.DeletedForA = true
		} else {
			m.DeletedForB = true
		}
	}
	s.mu.Unlock()

	if unsend {
		s.pushWSEvent(peerID, WebSocketEvent{
			Event:          "message_unsent",
			ConversationID: convID,
			UserID:         callerID,
			MessageID:      messageID,
			TimestampMs:    s.nowMs(),
		})
	}
	return convID, nil
}

func (s *Service) purgeMessageEverywhereLocked(m *storedMessage) {
	convID := m.DTO.ConversationID
	msgID := m.DTO.MessageID
	if m.DTO.MediaID != "" {
		delete(s.voiceMedia, m.DTO.MediaID)
	}
	delete(s.messageIndex, msgID)
	if m.DTO.ClientOpID != "" {
		delete(s.clientOpIndex, m.DTO.ClientOpID)
	}
	list := s.messages[convID]
	filtered := make([]*storedMessage, 0, len(list))
	for _, item := range list {
		if item.DTO.MessageID != msgID {
			filtered = append(filtered, item)
		}
	}
	s.messages[convID] = filtered

	if c := s.conversations[convID]; c != nil && c.LastMessageID == msgID {
		if len(filtered) > 0 {
			last := filtered[len(filtered)-1].DTO
			c.LastMessageID = last.MessageID
			c.LastMessageType = last.MessageType
			c.LastSenderID = last.SenderUserID
			c.LastCompressionCodec = last.CompressionCodec
			c.LastEncryptionScheme = last.EncryptionScheme
			c.LastCiphertext = last.CiphertextB64
			c.LastSenderCipher = last.SenderCiphertextB64
			c.LastSignalMsgType = last.SignalMsgType
			c.LastDelivery = last.DeliveryStatus
			c.LastMessageAtMs = last.CreatedAtMs
		} else {
			c.LastMessageID = ""
			c.LastMessageType = ""
			c.LastSenderID = ""
			c.LastCompressionCodec = ""
			c.LastEncryptionScheme = ""
			c.LastCiphertext = ""
			c.LastSenderCipher = ""
			c.LastSignalMsgType = 0
			c.LastDelivery = ""
			c.LastMessageAtMs = 0
		}
	}
}

func (s *Service) UpdateMessageReceipt(callerID, messageID, status string) (MessageDTO, error) {
	clean := strings.ToLower(strings.TrimSpace(status))
	if clean != "delivered" && clean != "seen" {
		return MessageDTO{}, ErrBadRequest
	}
	now := s.nowMs()
	type receiptNotify struct {
		senderID string
		convID   string
		msgID    string
		status   string
	}
	notifies := make([]receiptNotify, 0, 4)

	s.mu.Lock()
	m, ok := s.messageIndex[messageID]
	if !ok {
		s.mu.Unlock()
		return MessageDTO{}, ErrNotFound
	}
	if m.DTO.RecipientUserID != callerID {
		s.mu.Unlock()
		return MessageDTO{}, ErrForbidden
	}

	effective := clean
	if clean == "seen" && s.hooks.GetPrivacy != nil {
		callerPv := s.hooks.GetPrivacy(callerID)
		if !s.allowsRule(callerID, m.DTO.SenderUserID, callerPv.ReadReceipts) {
			effective = "delivered"
		}
	}

	if effective == "seen" || (effective == "delivered" && m.DTO.DeliveryStatus == "sent") {
		if m.DTO.DeliveryStatus != effective || m.DTO.ReceiptUpdatedAtMs == 0 {
			m.DTO.DeliveryStatus = effective
			m.DTO.ReceiptUpdatedAtMs = now
			notifies = append(notifies, receiptNotify{
				senderID: m.DTO.SenderUserID,
				convID:   m.DTO.ConversationID,
				msgID:    m.DTO.MessageID,
				status:   m.DTO.DeliveryStatus,
			})
		}
	}
	// Cascade receipt progression cleanly to any earlier messages in the conversation so none stay stranded.
	for _, earlier := range s.messages[m.DTO.ConversationID] {
		if earlier.DTO.MessageID == m.DTO.MessageID || earlier.DTO.RecipientUserID != callerID {
			continue
		}
		if earlier.DTO.CreatedAtMs > m.DTO.CreatedAtMs {
			continue
		}
		if effective == "seen" && (earlier.DTO.DeliveryStatus == "sent" || earlier.DTO.DeliveryStatus == "delivered") {
			earlier.DTO.DeliveryStatus = "seen"
			earlier.DTO.ReceiptUpdatedAtMs = now
			notifies = append(notifies, receiptNotify{
				senderID: earlier.DTO.SenderUserID,
				convID:   earlier.DTO.ConversationID,
				msgID:    earlier.DTO.MessageID,
				status:   "seen",
			})
		} else if effective == "delivered" && earlier.DTO.DeliveryStatus == "sent" {
			earlier.DTO.DeliveryStatus = "delivered"
			earlier.DTO.ReceiptUpdatedAtMs = now
			notifies = append(notifies, receiptNotify{
				senderID: earlier.DTO.SenderUserID,
				convID:   earlier.DTO.ConversationID,
				msgID:    earlier.DTO.MessageID,
				status:   "delivered",
			})
		}
	}
	if c := s.conversations[m.DTO.ConversationID]; c != nil {
		if callerID == c.UserA {
			c.UnreadA = 0
		} else {
			c.UnreadB = 0
		}
		if c.LastMessageID == m.DTO.MessageID {
			c.LastDelivery = m.DTO.DeliveryStatus
		}
		c.UpdatedAtMs = now
	}
	dto := m.DTO
	s.mu.Unlock()

	for _, n := range notifies {
		s.pushWSEvent(n.senderID, WebSocketEvent{
			Event:              "message_receipt",
			ConversationID:     n.convID,
			UserID:             callerID,
			MessageID:          n.msgID,
			Status:             n.status,
			ReceiptUpdatedAtMs: now,
			TimestampMs:        now,
		})
	}
	return dto, nil
}

func (s *Service) StoreVoiceMedia(callerID, convID, mimeType string, raw []byte, durationMs int64, isViewOnce bool) (string, string, error) {
	if len(raw) == 0 || len(raw) > 10*1024*1024 {
		return "", "", ErrBadRequest
	}
	s.mu.Lock()
	c, ok := s.conversations[convID]
	if !ok {
		s.mu.Unlock()
		return "", "", ErrNotFound
	}
	if c.UserA != callerID && c.UserB != callerID {
		s.mu.Unlock()
		return "", "", ErrForbidden
	}
	peerID := c.UserB
	if callerID == c.UserB {
		peerID = c.UserA
	}
	sum := sha256.Sum256(raw)
	fp := hex.EncodeToString(sum[:])
	mediaID := newRandomID("vm")
	if strings.TrimSpace(mimeType) == "" {
		mimeType = "audio/mp4"
	}
	cp := make([]byte, len(raw))
	copy(cp, raw)
	s.voiceMedia[mediaID] = &storedVoiceMedia{
		MediaID:         mediaID,
		ConversationID:  convID,
		UploaderUserID:  callerID,
		RecipientUserID: peerID,
		MimeType:        mimeType,
		SHA256:          fp,
		DurationMs:      durationMs,
		IsViewOnce:      isViewOnce,
		Bytes:           cp,
		CreatedAtMs:     s.nowMs(),
	}
	s.mu.Unlock()
	return mediaID, fp, nil
}

func (s *Service) GetVoiceMedia(callerID, mediaID string) (string, []byte, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	vm, ok := s.voiceMedia[mediaID]
	if !ok {
		return "", nil, ErrNotFound
	}
	if vm.UploaderUserID != callerID && vm.RecipientUserID != callerID {
		return "", nil, ErrForbidden
	}
	return vm.MimeType, vm.Bytes, nil
}

func (s *Service) OpenViewOnceMessage(callerID, messageID string) (MessageDTO, SecurityFlagDTO, error) {
	s.mu.Lock()
	m, ok := s.messageIndex[messageID]
	if !ok {
		s.mu.Unlock()
		return MessageDTO{}, SecurityFlagDTO{}, ErrNotFound
	}
	if m.DTO.RecipientUserID != callerID {
		s.mu.Unlock()
		return MessageDTO{}, SecurityFlagDTO{}, ErrViewOnceGuard
	}
	now := s.nowMs()
	if m.DTO.ViewOnceOpenedAtMs == 0 {
		m.DTO.ViewOnceOpenedAtMs = now
		ttl := int64(m.DTO.ViewOnceTTLSec)
		if ttl <= 0 {
			ttl = 10
		}
		m.DTO.ViewOnceExpiresAtMs = now + ttl*1000
	}
	m.DTO.DeliveryStatus = "seen"
	flag := SecurityFlagDTO{
		FlagID:         newRandomID("flag"),
		ConversationID: m.DTO.ConversationID,
		MessageID:      m.DTO.MessageID,
		ActorUserID:    callerID,
		TargetUserID:   m.DTO.SenderUserID,
		FlagType:       "view_once_opened",
		Details:        "View-once voice note opened under protected mode",
		CreatedAtMs:    now,
	}
	s.flags[m.DTO.ConversationID] = append(s.flags[m.DTO.ConversationID], flag)
	dto := m.DTO
	senderID := m.DTO.SenderUserID
	s.mu.Unlock()

	s.pushWSEvent(senderID, WebSocketEvent{
		Event:          "view_once_opened",
		ConversationID: dto.ConversationID,
		UserID:         callerID,
		MessageID:      dto.MessageID,
		Message:        &dto,
		Flag:           &flag,
		TimestampMs:    now,
	})
	return dto, flag, nil
}

func (s *Service) ConsumeViewOnceMessage(callerID, messageID string) (string, error) {
	s.mu.Lock()
	m, ok := s.messageIndex[messageID]
	if !ok {
		s.mu.Unlock()
		return "", nil
	}
	if m.DTO.SenderUserID != callerID && m.DTO.RecipientUserID != callerID {
		s.mu.Unlock()
		return "", ErrForbidden
	}
	convID := m.DTO.ConversationID
	senderID := m.DTO.SenderUserID
	recipientID := m.DTO.RecipientUserID
	s.purgeMessageEverywhereLocked(m)
	s.mu.Unlock()

	ev := WebSocketEvent{
		Event:          "view_once_consumed",
		ConversationID: convID,
		UserID:         callerID,
		MessageID:      messageID,
		TimestampMs:    s.nowMs(),
	}
	s.pushWSEvent(senderID, ev)
	s.pushWSEvent(recipientID, ev)
	return convID, nil
}

func (s *Service) purgeExpiredViewOnceLocked(convID string) {
	now := s.nowMs()
	list := s.messages[convID]
	for _, m := range list {
		if m.DTO.MessageType == "voice_once" && m.DTO.ViewOnceExpiresAtMs > 0 && now >= m.DTO.ViewOnceExpiresAtMs {
			s.purgeMessageEverywhereLocked(m)
		}
	}
}

func (s *Service) BatchConversationAction(callerID string, payload BatchConversationActionPayload) ([]ConversationDTO, error) {
	action := strings.ToLower(strings.TrimSpace(payload.Action))
	if len(payload.ConversationIDs) == 0 {
		return nil, ErrBadRequest
	}
	now := s.nowMs()
	type receiptRevert struct {
		peerID    string
		convID    string
		messageID string
	}
	reverts := make([]receiptRevert, 0)
	markUnreadPeers := make([]receiptRevert, 0)
	blockNotifyPeers := make([]receiptRevert, 0)

	s.mu.Lock()
	for _, convID := range payload.ConversationIDs {
		c, ok := s.conversations[convID]
		if !ok || (c.UserA != callerID && c.UserB != callerID) {
			continue
		}
		isA := callerID == c.UserA
		peerID := c.UserB
		if !isA {
			peerID = c.UserA
		}
		switch action {
		case "archive":
			if isA {
				c.ArchivedA = true
			} else {
				c.ArchivedB = true
			}
		case "unarchive":
			if isA {
				c.ArchivedA = false
			} else {
				c.ArchivedB = false
			}
		case "mute":
			if isA {
				c.MutedA = true
			} else {
				c.MutedB = true
			}
		case "unmute":
			if isA {
				c.MutedA = false
			} else {
				c.MutedB = false
			}
		case "mark_read":
			if isA {
				c.UnreadA = 0
			} else {
				c.UnreadB = 0
			}
		case "mark_unread":
			if isA {
				if c.UnreadA == 0 {
					c.UnreadA = 1
				}
			} else {
				if c.UnreadB == 0 {
					c.UnreadB = 1
				}
			}
			// Revert trailing seen messages from peer back to delivered so sender sees unread/delivered instead of read
			msgs := s.messages[convID]
			for i := len(msgs) - 1; i >= 0; i-- {
				m := msgs[i]
				if m.DTO.SenderUserID == peerID {
					if m.DTO.DeliveryStatus == "seen" {
						m.DTO.DeliveryStatus = "delivered"
						m.DTO.ReceiptUpdatedAtMs = now
						reverts = append(reverts, receiptRevert{
							peerID:    peerID,
							convID:    convID,
							messageID: m.DTO.MessageID,
						})
					} else if len(reverts) > 0 {
						break
					}
				} else if m.DTO.SenderUserID == callerID && len(reverts) > 0 {
					break
				}
			}
			if c.LastSenderID == peerID && c.LastDelivery == "seen" {
				c.LastDelivery = "delivered"
			}
			c.UpdatedAtMs = now
			markUnreadPeers = append(markUnreadPeers, receiptRevert{peerID: peerID, convID: convID})
		case "delete":
			if isA {
				c.DeletedBeforeAMs = now
				c.UnreadA = 0
			} else {
				c.DeletedBeforeBMs = now
				c.UnreadB = 0
			}
		case "block":
			if s.hooks.BlockUser != nil {
				s.hooks.BlockUser(callerID, peerID)
			}
			blockNotifyPeers = append(blockNotifyPeers, receiptRevert{peerID: peerID, convID: convID})
		}
	}
	s.mu.Unlock()

	for _, rev := range reverts {
		s.pushWSEvent(rev.peerID, WebSocketEvent{
			Event:              "message_receipt",
			ConversationID:     rev.convID,
			UserID:             callerID,
			MessageID:          rev.messageID,
			Status:             "delivered",
			ReceiptUpdatedAtMs: now,
			TimestampMs:        now,
		})
	}
	for _, n := range markUnreadPeers {
		s.pushWSEvent(n.peerID, WebSocketEvent{
			Event:          "conversation_updated",
			ConversationID: n.convID,
			UserID:         callerID,
			TimestampMs:    now,
		})
	}
	for _, n := range blockNotifyPeers {
		s.pushWSEvent(n.peerID, WebSocketEvent{
			Event:          "conversation_updated",
			ConversationID: n.convID,
			UserID:         callerID,
			TimestampMs:    now,
		})
	}
	return s.ListConversations(callerID, false), nil
}

func (s *Service) NotifyPrivacyChanged(userID string) {
	now := s.nowMs()
	type convPeer struct {
		convID   string
		peerID   string
		isOnline bool
		lastSeen int64
	}
	s.mu.Lock()
	peers := make([]convPeer, 0)
	online := s.isOnlineLocked(userID)
	lastSeen := s.lastSeenMs[userID]
	for _, conv := range s.conversations {
		if conv.UserA == userID {
			peers = append(peers, convPeer{convID: conv.ConversationID, peerID: conv.UserB, isOnline: online, lastSeen: lastSeen})
		} else if conv.UserB == userID {
			peers = append(peers, convPeer{convID: conv.ConversationID, peerID: conv.UserA, isOnline: online, lastSeen: lastSeen})
		}
	}
	s.mu.Unlock()

	for _, p := range peers {
		canSee := s.canSeePresence(userID, p.peerID)
		label := "last seen recently"
		shownOnline := false
		shownLastSeen := int64(0)
		if canSee {
			shownOnline = p.isOnline
			shownLastSeen = p.lastSeen
			if shownOnline {
				label = "online"
			} else if shownLastSeen > 0 {
				label = "last seen just now"
			}
		}
		s.pushWSEvent(p.peerID, WebSocketEvent{
			Event:          "presence",
			ConversationID: p.convID,
			UserID:         userID,
			IsOnline:       shownOnline,
			LastSeenMs:     shownLastSeen,
			LastSeenLabel:  label,
			TimestampMs:    now,
		})
		s.pushWSEvent(p.peerID, WebSocketEvent{
			Event:          "conversation_updated",
			ConversationID: p.convID,
			UserID:         userID,
			TimestampMs:    now,
		})
		s.pushWSEvent(userID, WebSocketEvent{
			Event:          "conversation_updated",
			ConversationID: p.convID,
			UserID:         p.peerID,
			TimestampMs:    now,
		})
	}
}

func (s *Service) NotifyBlockStateChanged(callerID, targetUserID string) {
	userA, userB := canonicalPair(callerID, targetUserID)
	pairKey := userA + "|" + userB
	s.mu.Lock()
	convID := s.pairIndex[pairKey]
	s.mu.Unlock()
	if convID == "" {
		return
	}
	now := s.nowMs()
	s.pushWSEvent(targetUserID, WebSocketEvent{
		Event:          "conversation_updated",
		ConversationID: convID,
		UserID:         callerID,
		TimestampMs:    now,
	})
	s.pushWSEvent(callerID, WebSocketEvent{
		Event:          "conversation_updated",
		ConversationID: convID,
		UserID:         callerID,
		TimestampMs:    now,
	})
}

func (s *Service) RecordSecurityFlag(callerID, convID string, payload SecurityFlagPayload) (SecurityFlagDTO, error) {
	ft := strings.ToLower(strings.TrimSpace(payload.FlagType))
	if ft != "screenshot_disallowed" && ft != "view_once_opened" && ft != "view_once_capture_attempt" {
		ft = "screenshot_disallowed"
	}
	s.mu.Lock()
	c, ok := s.conversations[convID]
	if !ok {
		s.mu.Unlock()
		return SecurityFlagDTO{}, ErrNotFound
	}
	if c.UserA != callerID && c.UserB != callerID {
		s.mu.Unlock()
		return SecurityFlagDTO{}, ErrForbidden
	}
	peerID := c.UserB
	if callerID == c.UserB {
		peerID = c.UserA
	}
	now := s.nowMs()
	flag := SecurityFlagDTO{
		FlagID:         newRandomID("flag"),
		ConversationID: convID,
		MessageID:      strings.TrimSpace(payload.MessageID),
		ActorUserID:    callerID,
		TargetUserID:   peerID,
		FlagType:       ft,
		Details:        strings.TrimSpace(payload.Details),
		CreatedAtMs:    now,
	}
	s.flags[convID] = append(s.flags[convID], flag)
	s.mu.Unlock()

	s.pushWSEvent(peerID, WebSocketEvent{
		Event:          "security_flag",
		ConversationID: convID,
		UserID:         callerID,
		MessageID:      flag.MessageID,
		Flag:           &flag,
		TimestampMs:    now,
	})
	return flag, nil
}

func (s *Service) ListSecurityFlags(callerID, convID string) ([]SecurityFlagDTO, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	c, ok := s.conversations[convID]
	if !ok {
		return nil, ErrNotFound
	}
	if c.UserA != callerID && c.UserB != callerID {
		return nil, ErrForbidden
	}
	list := s.flags[convID]
	out := make([]SecurityFlagDTO, len(list))
	copy(out, list)
	return out, nil
}

func (s *Service) SearchDirectoryAndConversations(callerID, query string) ([]ConversationDTO, []ChatSearchPersonDTO) {
	clean := strings.ToLower(strings.TrimSpace(query))
	convs := s.ListConversations(callerID, true)
	matchedConvs := make([]ConversationDTO, 0)
	byUserConv := make(map[string]string)
	for _, c := range convs {
		byUserConv[c.PeerUserID] = c.ConversationID
		if clean == "" ||
			strings.Contains(strings.ToLower(c.PeerFullName), clean) ||
			strings.Contains(strings.ToLower(c.PeerUsername), clean) {
			matchedConvs = append(matchedConvs, c)
		}
	}
	people := make([]ChatSearchPersonDTO, 0)
	if s.hooks.ListAllUsers != nil {
		for _, u := range s.hooks.ListAllUsers(query) {
			if u.UserID == callerID {
				continue
			}
			if s.hooks.IsBlocked != nil && s.hooks.IsBlocked(callerID, u.UserID) {
				continue
			}
			tier := ""
			if s.hooks.GetVerificationTier != nil {
				tier = s.hooks.GetVerificationTier(u.UserID)
			}
			isDeleted := s.hooks.IsUserDeleted != nil && s.hooks.IsUserDeleted(u.UserID)
			if isDeleted {
				continue
			}
			people = append(people, ChatSearchPersonDTO{
				UserID:           u.UserID,
				FullName:         u.FullName,
				Username:         u.Username,
				AvatarURL:        u.AvatarURL,
				Location:         u.Location,
				ConversationID:   byUserConv[u.UserID],
				VerificationTier: tier,
				IsDeleted:        isDeleted,
			})
		}
	}
	return matchedConvs, people
}

func (s *Service) HandleTypingSignal(callerID, convID, mode string) {
	s.mu.Lock()
	c, ok := s.conversations[convID]
	if !ok || (c.UserA != callerID && c.UserB != callerID) {
		s.mu.Unlock()
		return
	}
	peerID := c.UserB
	if callerID == c.UserB {
		peerID = c.UserA
	}
	allowTyping := true
	if s.hooks.GetPrivacy != nil {
		callerPv := s.hooks.GetPrivacy(callerID)
		allowTyping = s.allowsRule(callerID, peerID, callerPv.TypingIndicators)
	}
	s.mu.Unlock()
	if !allowTyping {
		return
	}
	cleanMode := strings.ToLower(strings.TrimSpace(mode))
	switch cleanMode {
	case "", "idle":
		cleanMode = ""
	case "recording", "recording_voice":
		cleanMode = "recording_voice"
	default:
		cleanMode = "typing"
	}
	s.pushWSEvent(peerID, WebSocketEvent{
		Event:          "typing",
		ConversationID: convID,
		UserID:         callerID,
		TypingMode:     cleanMode,
		TimestampMs:    s.nowMs(),
	})
}

func (s *Service) registerWSClient(c *wsClient) {
	now := s.nowMs()
	type receiptPush struct {
		senderID string
		convID   string
		msgID    string
	}
	deliveredPushes := make([]receiptPush, 0)
	evictClients := make([]*wsClient, 0)

	s.mu.Lock()
	// Evict lingering WebSocket sockets bound to the same physical device belonging to any different account.
	if strings.TrimSpace(c.deviceFP) != "" {
		for uid, set := range s.wsClients {
			if uid == c.userID {
				continue
			}
			for existing := range set {
				if existing.deviceFP == c.deviceFP {
					delete(set, existing)
					evictClients = append(evictClients, existing)
				}
			}
			if len(set) == 0 {
				delete(s.wsClients, uid)
			}
		}
	}

	set := s.wsClients[c.userID]
	if set == nil {
		set = make(map[*wsClient]struct{})
		s.wsClients[c.userID] = set
	}
	set[c] = struct{}{}
	s.lastSeenMs[c.userID] = now

	peers := make([]string, 0)
	for _, conv := range s.conversations {
		if conv.UserA == c.userID {
			peers = append(peers, conv.UserB)
		} else if conv.UserB == c.userID {
			peers = append(peers, conv.UserA)
		} else {
			continue
		}
		for _, m := range s.messages[conv.ConversationID] {
			if m.DTO.RecipientUserID == c.userID && m.DTO.DeliveryStatus == "sent" {
				m.DTO.DeliveryStatus = "delivered"
				m.DTO.ReceiptUpdatedAtMs = now
				if conv.LastMessageID == m.DTO.MessageID {
					conv.LastDelivery = "delivered"
				}
				conv.UpdatedAtMs = now
				deliveredPushes = append(deliveredPushes, receiptPush{
					senderID: m.DTO.SenderUserID,
					convID:   conv.ConversationID,
					msgID:    m.DTO.MessageID,
				})
			}
		}
	}
	s.mu.Unlock()

	for _, ev := range evictClients {
		ev.close()
	}

	for _, dp := range deliveredPushes {
		s.pushWSEvent(dp.senderID, WebSocketEvent{
			Event:              "message_receipt",
			ConversationID:     dp.convID,
			UserID:             c.userID,
			MessageID:          dp.msgID,
			Status:             "delivered",
			ReceiptUpdatedAtMs: now,
			TimestampMs:        now,
		})
	}

	for _, peerID := range peers {
		if s.canSeePresence(c.userID, peerID) {
			s.pushWSEvent(peerID, WebSocketEvent{
				Event:         "presence",
				UserID:        c.userID,
				IsOnline:      true,
				LastSeenMs:    now,
				LastSeenLabel: "online",
				TimestampMs:   now,
			})
		}
	}
}

// RevokeSessionsWS closes all active WebSocket connections for the logged-out session family or all user devices.
func (s *Service) RevokeSessionsWS(userID, familyID string, allDevices bool) {
	s.mu.Lock()
	set := s.wsClients[userID]
	toClose := make([]*wsClient, 0)
	for cl := range set {
		if allDevices || familyID == "" || cl.familyID == familyID {
			delete(set, cl)
			toClose = append(toClose, cl)
		}
	}
	if set != nil && len(set) == 0 {
		delete(s.wsClients, userID)
	}
	s.mu.Unlock()

	for _, cl := range toClose {
		cl.close()
	}
}

// EvictOtherUsersOnDevice forcibly disconnects active WebSockets for previous accounts sharing the same device fingerprint.
func (s *Service) EvictOtherUsersOnDevice(activeUserID, deviceFP string) {
	cleanFP := strings.TrimSpace(deviceFP)
	if cleanFP == "" {
		return
	}
	s.mu.Lock()
	toClose := make([]*wsClient, 0)
	for uid, set := range s.wsClients {
		if uid == activeUserID {
			continue
		}
		for cl := range set {
			if cl.deviceFP == cleanFP {
				delete(set, cl)
				toClose = append(toClose, cl)
			}
		}
		if len(set) == 0 {
			delete(s.wsClients, uid)
		}
	}
	s.mu.Unlock()

	for _, cl := range toClose {
		cl.close()
	}
}

func (s *Service) unregisterWSClient(c *wsClient) {
	c.close()
	now := s.nowMs()
	s.mu.Lock()
	if set := s.wsClients[c.userID]; set != nil {
		delete(set, c)
		if len(set) == 0 {
			delete(s.wsClients, c.userID)
		}
	}
	stillOnline := len(s.wsClients[c.userID]) > 0
	if !stillOnline {
		s.lastSeenMs[c.userID] = now
	}
	peers := make([]string, 0)
	if !stillOnline {
		for _, conv := range s.conversations {
			if conv.UserA == c.userID {
				peers = append(peers, conv.UserB)
			} else if conv.UserB == c.userID {
				peers = append(peers, conv.UserA)
			}
		}
	}
	s.mu.Unlock()

	for _, peerID := range peers {
		if s.canSeePresence(c.userID, peerID) {
			s.pushWSEvent(peerID, WebSocketEvent{
				Event:         "presence",
				UserID:        c.userID,
				IsOnline:      false,
				LastSeenMs:    now,
				LastSeenLabel: "last seen just now",
				TimestampMs:   now,
			})
		}
	}
}

func (s *Service) isOnlineLocked(userID string) bool {
	return len(s.wsClients[userID]) > 0
}

func (s *Service) canSeePresence(owner, viewer string) bool {
	if s.hooks.GetPrivacy == nil {
		return false
	}
	pv := s.hooks.GetPrivacy(owner)
	return s.allowsRule(owner, viewer, pv.OnlineIndicators)
}

func (s *Service) PushUserEvent(targetUserID string, ev WebSocketEvent) {
	s.pushWSEvent(targetUserID, ev)
}

func (s *Service) pushWSEvent(targetUserID string, ev WebSocketEvent) {
	s.mu.Lock()
	set := s.wsClients[targetUserID]
	clients := make([]*wsClient, 0, len(set))
	for c := range set {
		clients = append(clients, c)
	}
	s.mu.Unlock()

	for _, c := range clients {
		if err := c.sendJSON(ev); err != nil {
			s.unregisterWSClient(c)
		}
	}
}

func (s *Service) toConversationDTOLocked(callerID string, c *storedConversation) ConversationDTO {
	isA := callerID == c.UserA
	peerID := c.UserB
	archived := c.ArchivedA
	muted := c.MutedA
	unread := c.UnreadA
	reqStatus := c.RequestStatusA
	if !isA {
		peerID = c.UserA
		archived = c.ArchivedB
		muted = c.MutedB
		unread = c.UnreadB
		reqStatus = c.RequestStatusB
	}
	if reqStatus == "" {
		reqStatus = "none"
	}

	peerDeleted := s.hooks.IsUserDeleted != nil && s.hooks.IsUserDeleted(peerID)
	var peerInfo UserInfo
	peerTier := ""
	if peerDeleted {
		peerInfo = UserInfo{
			UserID:   peerID,
			FullName: "Deleted Account",
		}
	} else {
		if s.hooks.ResolveUser != nil {
			peerInfo, _ = s.hooks.ResolveUser(peerID)
		}
		if peerInfo.FullName == "" {
			peerInfo.FullName = peerID
		}
		if s.hooks.GetVerificationTier != nil {
			peerTier = s.hooks.GetVerificationTier(peerID)
		}
	}

	caps := ChatPeerCapabilitiesDTO{
		CanCall:             true,
		CanScreenshot:       true,
		CanShareChats:       true,
		CanCopyMessages:     true,
		CanDownloadMedia:    true,
		ShowReadReceipts:    true,
		ShowTypingIndicator: true,
		ShowOnlineIndicator: true,
		ShowLastSeen:        true,
	}
	if s.hooks.IsBlocked != nil {
		caps.IsBlocked = s.hooks.IsBlocked(callerID, peerID)
	}
	caps.IsMuted = muted

	showOnline := !peerDeleted
	showLastSeen := !peerDeleted
	if !peerDeleted && s.hooks.GetPrivacy != nil {
		peerPv := s.hooks.GetPrivacy(peerID)
		callerPv := s.hooks.GetPrivacy(callerID)
		caps.CanCall = s.allowsRule(peerID, callerID, peerPv.WhoCanCall)
		caps.CanScreenshot = s.allowsRule(peerID, callerID, peerPv.WhoCanScreenshot) &&
			s.allowsRule(callerID, peerID, callerPv.WhoCanScreenshot)
		caps.CanShareChats = s.allowsRule(peerID, callerID, peerPv.WhoCanShareChats) &&
			s.allowsRule(callerID, peerID, callerPv.WhoCanShareChats)
		caps.CanCopyMessages = s.allowsRule(peerID, callerID, peerPv.WhoCanCopyMessages) &&
			s.allowsRule(callerID, peerID, callerPv.WhoCanCopyMessages)
		caps.CanDownloadMedia = s.allowsRule(peerID, callerID, peerPv.WhoCanDownloadMedia)
		caps.ShowReadReceipts = s.allowsRule(peerID, callerID, peerPv.ReadReceipts) &&
			s.allowsRule(callerID, peerID, callerPv.ReadReceipts)
		caps.ShowTypingIndicator = s.allowsRule(peerID, callerID, peerPv.TypingIndicators)
		caps.ShowOnlineIndicator = s.allowsRule(peerID, callerID, peerPv.OnlineIndicators)
		lastSeenRule := peerPv.LastSeen
		if lastSeenRule == "" {
			lastSeenRule = "anyone"
		}
		caps.ShowLastSeen = s.allowsRule(peerID, callerID, lastSeenRule)
		showOnline = caps.ShowOnlineIndicator
		showLastSeen = caps.ShowLastSeen
	}

	online := false
	lastSeen := int64(0)
	lastSeenLabel := ""
	if !peerDeleted {
		if showOnline {
			online = s.isOnlineLocked(peerID)
		}
		if showLastSeen {
			lastSeen = s.lastSeenMs[peerID]
			if online {
				lastSeenLabel = "online"
			} else if lastSeen > 0 {
				diff := time.Duration(s.nowMs()-lastSeen) * time.Millisecond
				switch {
				case diff < time.Minute:
					lastSeenLabel = "last seen just now"
				case diff < time.Hour:
					lastSeenLabel = fmt.Sprintf("last seen %dm ago", int(diff.Minutes()))
				default:
					lastSeenLabel = "last seen recently"
				}
			} else {
				lastSeenLabel = "last seen recently"
			}
		} else if online {
			lastSeenLabel = "online"
		}
	}

	return ConversationDTO{
		ConversationID:       c.ConversationID,
		PeerUserID:           peerID,
		PeerFullName:         peerInfo.FullName,
		PeerUsername:         peerInfo.Username,
		PeerAvatarURL:        peerInfo.AvatarURL,
		PeerDeleted:          peerDeleted,
		PeerVerificationTier: peerTier,
		RequestStatus:        reqStatus,
		LastMessageID:        c.LastMessageID,
		LastMessageType:      c.LastMessageType,
		LastSenderID:         c.LastSenderID,
		LastCompressionCodec: c.LastCompressionCodec,
		LastEncryptionScheme: c.LastEncryptionScheme,
		LastCiphertextB64:    c.LastCiphertext,
		LastSenderCipherB64:  c.LastSenderCipher,
		LastSignalMsgType:    c.LastSignalMsgType,
		LastDeliveryStatus:   c.LastDelivery,
		LastMessageAtMs:      c.LastMessageAtMs,
		UnreadCount:          unread,
		IsArchived:           archived,
		IsMuted:              muted,
		IsOnline:             online,
		LastSeenMs:           lastSeen,
		LastSeenLabel:        lastSeenLabel,
		Permissions:          caps,
		CreatedAtMs:          c.CreatedAtMs,
		UpdatedAtMs:          c.UpdatedAtMs,
	}
}

func normalizeMsgType(raw string) string {
	switch strings.ToLower(strings.TrimSpace(raw)) {
	case "sticker", "gif", "clip", "voice", "voice_once":
		return strings.ToLower(strings.TrimSpace(raw))
	default:
		return "text"
	}
}
