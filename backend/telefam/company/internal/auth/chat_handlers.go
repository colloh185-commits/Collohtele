package auth

import (
	"encoding/json"
	"errors"
	"io"
	"net/http"
	"net/url"
	"strconv"
	"strings"
	"time"

	"telefam.company/backend/internal/chat"
	"telefam.company/backend/internal/contacts"
	sanitizer "telefam.company/backend/internal/errors"
	"telefam.company/backend/internal/security"
)

func (h *Handler) ensureChatService() *chat.Service {
	h.mu.Lock()
	if h.chat == nil {
		h.chat = chat.NewService(chat.HostHooks{
			ResolveUser: func(userID string) (chat.UserInfo, bool) {
				h.mu.Lock()
				prof, hasProf := h.profiles[userID]
				h.mu.Unlock()
				if hasProf {
					avatar := ""
					if prof.AvatarMediaID != "" {
						avatar = "/v1/media/avatar/" + prof.AvatarMediaID
					}
					return chat.UserInfo{
						UserID:    prof.UserID,
						FullName:  prof.FullName,
						Username:  prof.Username,
						AvatarURL: avatar,
						Location:  prof.Location,
					}, true
				}
				du, ok := h.contacts.GetUserByID(userID)
				if ok {
					avatar := ""
					if du.AvatarMediaID != "" {
						avatar = "/v1/media/avatar/" + du.AvatarMediaID
					}
					return chat.UserInfo{
						UserID:    du.UserID,
						FullName:  du.FullName,
						Username:  du.Username,
						AvatarURL: avatar,
						Location:  du.Country,
					}, true
				}
				return chat.UserInfo{}, false
			},
			ListAllUsers: func(query string) []chat.UserInfo {
				resp := h.contacts.ListContacts("", contacts.FilterAll, query, 1, 40)
				out := make([]chat.UserInfo, 0, len(resp.Items)+4)
				seen := make(map[string]struct{})
				for _, item := range resp.Items {
					seen[item.UserID] = struct{}{}
					out = append(out, chat.UserInfo{
						UserID:    item.UserID,
						FullName:  item.FullName,
						Username:  item.Username,
						AvatarURL: item.AvatarURL,
						Location:  item.Location,
					})
				}
				clean := strings.ToLower(strings.TrimSpace(query))
				h.mu.Lock()
				for _, p := range h.profiles {
					if _, ok := seen[p.UserID]; ok {
						continue
					}
					if clean == "" ||
						strings.Contains(strings.ToLower(p.FullName), clean) ||
						strings.Contains(strings.ToLower(p.Username), clean) {
						avatar := ""
						if p.AvatarMediaID != "" {
							avatar = "/v1/media/avatar/" + p.AvatarMediaID
						}
						out = append(out, chat.UserInfo{
							UserID:    p.UserID,
							FullName:  p.FullName,
							Username:  p.Username,
							AvatarURL: avatar,
							Location:  p.Location,
						})
					}
				}
				h.mu.Unlock()
				return out
			},
			GetPrivacy: func(userID string) chat.PrivacyView {
				h.mu.Lock()
				cp := h.getUserChatPrivacyLocked(userID)
				pv := h.getUserPrivacyLocked(userID)
				h.mu.Unlock()
				onlineRule := cp.OnlineIndicators
				if !pv.ShowActivityStatus {
					onlineRule = "nobody"
				}
				return chat.PrivacyView{
					MessageRequests:     cp.MessageRequests,
					WhoCanCall:          cp.WhoCanCall,
					WhoCanScreenshot:    cp.WhoCanScreenshot,
					WhoCanShareChats:    cp.WhoCanShareChats,
					WhoCanCopyMessages:  cp.WhoCanCopyMessages,
					WhoCanDownloadMedia: cp.WhoCanDownloadMedia,
					ReadReceipts:        cp.ReadReceipts,
					TypingIndicators:    cp.TypingIndicators,
					OnlineIndicators:    onlineRule,
					LastSeen:            cp.LastSeen,
				}
			},
			IsBlocked: func(a, b string) bool {
				return h.feeds.IsBlocked(a, b) || h.feeds.IsBlocked(b, a)
			},
			BlockUser: func(caller, target string) {
				h.feeds.BlockUser(caller, target)
			},
			IsFriendOrFollow: func(owner, viewer string) (bool, bool) {
				_, isFollowing, followsYou, ok := h.contacts.GetUserRelationshipForViewer(viewer, owner)
				if !ok {
					return false, false
				}
				return isFollowing, followsYou
			},
			IsUserDeleted: func(userID string) bool {
				h.mu.Lock()
				_, del := h.deletedUsers[userID]
				h.mu.Unlock()
				return del
			},
			GetVerificationTier: func(userID string) string {
				h.mu.Lock()
				tier := h.verifiedTiers[userID]
				h.mu.Unlock()
				return tier
			},
		})
	}
	svc := h.chat
	h.mu.Unlock()
	return svc
}

func (h *Handler) handleUploadE2eeKeys(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	var payload chat.E2eeKeyBundleUploadPayload
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 128*1024)).Decode(&payload); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_e2ee_keys", err, sanitizer.GenericErrorMessage)
		return
	}
	if err := h.ensureChatService().UploadKeyBundle(claims.UserID, payload); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "upload_e2ee_keys", err, "Invalid encryption key bundle.")
		return
	}
	h.audit.Record(claims.UserID, "chat_e2ee_keys_uploaded", deviceFP, ipFP, map[string]string{
		"otk_count": strconv.Itoa(len(payload.OneTimePreKeys)),
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":         true,
		"server_epoch_ms": time.Now().UnixMilli(),
	})
}

func (h *Handler) handleFetchPeerE2eeKeys(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	targetID := security.SanitizeText(r.PathValue("userId"), 64, false)
	bundle, err := h.ensureChatService().FetchPeerKeyBundle(claims.UserID, targetID)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, bundle)
}

func (h *Handler) handleListChatConversations(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	includeArchived := strings.EqualFold(r.URL.Query().Get("archived"), "true")
	svc := h.ensureChatService()
	allItems := svc.ListConversations(claims.UserID, includeArchived)
	archivedOnly := strings.EqualFold(r.URL.Query().Get("only_archived"), "true")
	items := allItems
	if archivedOnly {
		items = make([]chat.ConversationDTO, 0)
		for _, c := range allItems {
			if c.IsArchived {
				items = append(items, c)
			}
		}
	}
	pendingCount := svc.PendingRequestCount(claims.UserID)
	writeJSON(w, http.StatusOK, map[string]any{
		"success":               true,
		"conversations":         items,
		"pending_request_count": pendingCount,
		"server_epoch_ms":       time.Now().UnixMilli(),
	})
}

func (h *Handler) handleListMessageRequests(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	items := h.ensureChatService().ListMessageRequests(claims.UserID)
	writeJSON(w, http.StatusOK, map[string]any{
		"success":               true,
		"requests":              items,
		"pending_request_count": len(items),
		"server_epoch_ms":       time.Now().UnixMilli(),
	})
}

func (h *Handler) handleAcceptMessageRequest(w http.ResponseWriter, r *http.Request) {
	h.handleMessageRequestAction(w, r, "accept")
}

func (h *Handler) handleDeclineMessageRequest(w http.ResponseWriter, r *http.Request) {
	h.handleMessageRequestAction(w, r, "decline")
}

func (h *Handler) handleBlockMessageRequest(w http.ResponseWriter, r *http.Request) {
	h.handleMessageRequestAction(w, r, "block")
}

func (h *Handler) handleMessageRequestAction(w http.ResponseWriter, r *http.Request, action string) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	convID := security.SanitizeText(r.PathValue("id"), 64, false)
	conv, pendingCount, err := h.ensureChatService().RespondToMessageRequest(claims.UserID, convID, action)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	h.audit.Record(claims.UserID, "chat_request_"+action, deviceFP, ipFP, map[string]string{
		"conversation_id": convID,
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":               true,
		"conversation":          conv,
		"pending_request_count": pendingCount,
		"server_epoch_ms":       time.Now().UnixMilli(),
	})
}

// handleConversationPost dispatches the two POST routes below the conversations prefix.
// They are handled together because Go 1.22's ServeMux considers
// /conversations/{id}/messages and /conversations/direct/{userId} ambiguous for the
// literal path /conversations/direct/messages.
func (h *Handler) handleConversationPost(w http.ResponseWriter, r *http.Request) {
	const prefix = "/v1/chat/conversations/"
	rest := strings.TrimPrefix(r.URL.Path, prefix)
	if strings.HasPrefix(rest, "direct/") {
		userID, err := url.PathUnescape(strings.TrimPrefix(rest, "direct/"))
		if err != nil || userID == "" || strings.Contains(userID, "/") {
			http.NotFound(w, r)
			return
		}
		r.SetPathValue("userId", userID)
		h.handleOpenDirectConversation(w, r)
		return
	}
	parts := strings.Split(strings.Trim(rest, "/"), "/")
	if len(parts) != 2 || parts[1] != "messages" {
		http.NotFound(w, r)
		return
	}
	conversationID, err := url.PathUnescape(parts[0])
	if err != nil || conversationID == "" {
		http.NotFound(w, r)
		return
	}
	r.SetPathValue("id", conversationID)
	h.handleSendChatMessage(w, r)
}

func (h *Handler) handleOpenDirectConversation(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	targetID := security.SanitizeText(r.PathValue("userId"), 64, false)
	conv, err := h.ensureChatService().OpenOrCreateDirectConversation(claims.UserID, targetID)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	h.audit.Record(claims.UserID, "chat_conversation_open", deviceFP, ipFP, map[string]string{
		"conversation_id": conv.ConversationID,
		"peer_user_id":    targetID,
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":         true,
		"conversation":    conv,
		"server_epoch_ms": time.Now().UnixMilli(),
	})
}

func (h *Handler) handleBatchConversationAction(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	var payload chat.BatchConversationActionPayload
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 16384)).Decode(&payload); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_batch_conv", err, sanitizer.GenericErrorMessage)
		return
	}
	convs, err := h.ensureChatService().BatchConversationAction(claims.UserID, payload)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	h.audit.Record(claims.UserID, "chat_conversations_batch_"+payload.Action, deviceFP, ipFP, map[string]string{
		"count": strconv.Itoa(len(payload.ConversationIDs)),
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":         true,
		"conversations":   convs,
		"server_epoch_ms": time.Now().UnixMilli(),
	})
}

func (h *Handler) handleListChatMessages(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	convID := security.SanitizeText(r.PathValue("id"), 64, false)
	sinceMs, _ := strconv.ParseInt(strings.TrimSpace(r.URL.Query().Get("since_ms")), 10, 64)
	msgs, conv, err := h.ensureChatService().ListMessagesDelta(claims.UserID, convID, sinceMs)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	flags, _ := h.ensureChatService().ListSecurityFlags(claims.UserID, convID)
	writeJSON(w, http.StatusOK, map[string]any{
		"success":         true,
		"conversation":    conv,
		"messages":        msgs,
		"security_flags":  flags,
		"is_delta":        sinceMs > 0,
		"server_epoch_ms": time.Now().UnixMilli(),
	})
}

func (h *Handler) handleSendChatMessage(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	convID := security.SanitizeText(r.PathValue("id"), 64, false)
	var payload chat.SendMessagePayload
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 512*1024)).Decode(&payload); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_send_chat", err, sanitizer.GenericErrorMessage)
		return
	}
	msg, err := h.ensureChatService().SendMessage(claims.UserID, convID, payload)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	h.audit.Record(claims.UserID, "chat_message_sent", deviceFP, ipFP, map[string]string{
		"conversation_id": convID,
		"type":            msg.MessageType,
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":         true,
		"message":         msg,
		"server_epoch_ms": time.Now().UnixMilli(),
	})
}

func (h *Handler) handleEditChatMessage(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	msgID := security.SanitizeText(r.PathValue("id"), 64, false)
	var payload chat.EditMessagePayload
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 512*1024)).Decode(&payload); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_edit_chat", err, sanitizer.GenericErrorMessage)
		return
	}
	msg, err := h.ensureChatService().EditMessage(claims.UserID, msgID, payload)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"success": true,
		"message": msg,
	})
}

func (h *Handler) handleDeleteChatMessage(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	msgID := security.SanitizeText(r.PathValue("id"), 64, false)
	mode := r.URL.Query().Get("mode")
	convID, err := h.ensureChatService().DeleteMessage(claims.UserID, msgID, mode)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"success":         true,
		"conversation_id": convID,
		"message_id":      msgID,
	})
}

func (h *Handler) handleChatMessageReceipt(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	msgID := security.SanitizeText(r.PathValue("id"), 64, false)
	var payload chat.ReceiptPayload
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&payload); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_receipt", err, sanitizer.GenericErrorMessage)
		return
	}
	msg, err := h.ensureChatService().UpdateMessageReceipt(claims.UserID, msgID, payload.Status)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"success": true,
		"message": msg,
	})
}

func (h *Handler) handleOpenViewOnceVoice(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	msgID := security.SanitizeText(r.PathValue("id"), 64, false)
	msg, flag, err := h.ensureChatService().OpenViewOnceMessage(claims.UserID, msgID)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	h.audit.Record(claims.UserID, "chat_view_once_opened", deviceFP, ipFP, map[string]string{
		"message_id": msgID,
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":       true,
		"message":       msg,
		"security_flag": flag,
	})
}

func (h *Handler) handleConsumeViewOnceVoice(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	msgID := security.SanitizeText(r.PathValue("id"), 64, false)
	convID, err := h.ensureChatService().ConsumeViewOnceMessage(claims.UserID, msgID)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	h.audit.Record(claims.UserID, "chat_view_once_consumed", deviceFP, ipFP, map[string]string{
		"message_id": msgID,
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":         true,
		"conversation_id": convID,
		"message_id":      msgID,
	})
}

func (h *Handler) handleUploadVoiceMedia(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	if err := r.ParseMultipartForm(12 << 20); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "parse_voice_multipart", err, "Invalid voice upload.")
		return
	}
	convID := security.SanitizeText(r.FormValue("conversation_id"), 64, false)
	durMs, _ := strconv.ParseInt(r.FormValue("duration_ms"), 10, 64)
	viewOnce := strings.EqualFold(r.FormValue("view_once"), "true")
	file, header, err := r.FormFile("file")
	if err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "missing_voice_file", err, "Voice recording required.")
		return
	}
	defer file.Close()
	raw, err := io.ReadAll(io.LimitReader(file, 10<<20))
	if err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "read_voice_file", err, "Unable to read voice recording.")
		return
	}
	mimeType := "audio/mp4"
	if header != nil && strings.HasPrefix(header.Header.Get("Content-Type"), "audio/") {
		mimeType = header.Header.Get("Content-Type")
	}
	mediaID, fp, err := h.ensureChatService().StoreVoiceMedia(claims.UserID, convID, mimeType, raw, durMs, viewOnce)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"success":            true,
		"media_id":           mediaID,
		"media_url":          "/v1/chat/media/voice/" + mediaID,
		"sha256_fingerprint": fp,
		"byte_size":          len(raw),
	})
}

func (h *Handler) handleDownloadVoiceMedia(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	mediaID := security.SanitizeText(r.PathValue("mediaId"), 64, false)
	mimeType, raw, err := h.ensureChatService().GetVoiceMedia(claims.UserID, mediaID)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	w.Header().Set("Content-Type", mimeType)
	w.Header().Set("Cache-Control", "no-store")
	w.Header().Set("X-Content-Type-Options", "nosniff")
	w.WriteHeader(http.StatusOK)
	_, _ = w.Write(raw)
}

func (h *Handler) handleRecordSecurityFlag(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	convID := security.SanitizeText(r.PathValue("id"), 64, false)
	var payload chat.SecurityFlagPayload
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 8192)).Decode(&payload); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_security_flag", err, sanitizer.GenericErrorMessage)
		return
	}
	flag, err := h.ensureChatService().RecordSecurityFlag(claims.UserID, convID, payload)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	h.audit.Record(claims.UserID, "chat_security_flag_"+flag.FlagType, deviceFP, ipFP, map[string]string{
		"conversation_id": convID,
		"flag_id":         flag.FlagID,
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success": true,
		"flag":    flag,
	})
}

func (h *Handler) handleListSecurityFlags(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	convID := security.SanitizeText(r.PathValue("id"), 64, false)
	flags, err := h.ensureChatService().ListSecurityFlags(claims.UserID, convID)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"success": true,
		"flags":   flags,
	})
}

func (h *Handler) handleGiflyGreetingSticker(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	seed := r.URL.Query().Get("peer_id") + claims.UserID
	item := h.ensureChatService().Gifly.GreetingSticker(seed)
	writeJSON(w, http.StatusOK, map[string]any{
		"success": true,
		"item":    item,
	})
}

func (h *Handler) handleGiflySearch(w http.ResponseWriter, r *http.Request) {
	_, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	mediaType := r.URL.Query().Get("type")
	query := r.URL.Query().Get("q")
	page, _ := strconv.Atoi(r.URL.Query().Get("page"))
	perPage, _ := strconv.Atoi(r.URL.Query().Get("per_page"))
	resp := h.ensureChatService().Gifly.SearchMedia(mediaType, query, page, perPage)
	writeJSON(w, http.StatusOK, resp)
}

func (h *Handler) handleChatGlobalSearch(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	query := r.URL.Query().Get("q")
	tab := strings.ToLower(strings.TrimSpace(r.URL.Query().Get("tab")))
	convs, people := h.ensureChatService().SearchDirectoryAndConversations(claims.UserID, query)
	groups := make([]chat.ConversationDTO, 0)
	channels := make([]chat.ConversationDTO, 0)
	for _, c := range convs {
		if c.IsGroup {
			groups = append(groups, c)
		}
		if c.IsChannel {
			channels = append(channels, c)
		}
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"success":               true,
		"tab":                   tab,
		"conversations":         convs,
		"groups":                groups,
		"channels":              channels,
		"people":                people,
		"pending_request_count": h.ensureChatService().PendingRequestCount(claims.UserID),
	})
}

func (h *Handler) handleChatWebSocket(w http.ResponseWriter, r *http.Request) {
	deviceFP := strings.TrimSpace(r.Header.Get("X-Telefam-Device-FP"))
	if deviceFP == "" {
		deviceFP = strings.TrimSpace(r.URL.Query().Get("device_fp"))
	}
	token := strings.TrimSpace(strings.TrimPrefix(r.Header.Get("Authorization"), "Bearer "))
	if token == "" {
		token = strings.TrimSpace(r.URL.Query().Get("token"))
	}
	if deviceFP == "" || token == "" {
		sanitizer.WriteSanitizedError(w, http.StatusUnauthorized, "ws_missing_auth", nil, sanitizer.GenericErrorMessage)
		return
	}
	claims, err := h.tokens.VerifyAccessToken(token, deviceFP)
	if err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusUnauthorized, "ws_invalid_token", err, sanitizer.GenericErrorMessage)
		return
	}
	h.ensureChatService().ServeWebSocketSession(w, r, claims.UserID, deviceFP, claims.FamilyID)
}

func (h *Handler) handleChatTyping(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	convID := security.SanitizeText(r.PathValue("id"), 64, false)
	var payload chat.TypingSignalPayload
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 2048)).Decode(&payload); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_typing", err, sanitizer.GenericErrorMessage)
		return
	}
	h.ensureChatService().HandleTypingSignal(claims.UserID, convID, payload.TypingMode)
	writeJSON(w, http.StatusOK, map[string]any{"success": true})
}

func (h *Handler) handleStartChatCall(w http.ResponseWriter, r *http.Request) {
	claims, deviceFP, ipFP, ok := h.requireActiveUser(w, r)
	if !ok {
		return
	}
	var payload chat.StartCallPayload
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 64*1024)).Decode(&payload); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_start_call", err, sanitizer.GenericErrorMessage)
		return
	}
	call, err := h.ensureChatService().StartCall(claims.UserID, payload)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	h.audit.Record(claims.UserID, "chat_call_started", deviceFP, ipFP, map[string]string{
		"call_id":   call.CallID,
		"call_type": call.CallType,
	})
	writeJSON(w, http.StatusOK, map[string]any{
		"success":         true,
		"call":            call,
		"server_epoch_ms": time.Now().UnixMilli(),
	})
}

func (h *Handler) handleAcceptChatCall(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	callID := security.SanitizeText(r.PathValue("callId"), 64, false)
	var payload chat.CallActionPayload
	if r.Body != nil {
		_ = json.NewDecoder(http.MaxBytesReader(w, r.Body, 64*1024)).Decode(&payload)
	}
	call, err := h.ensureChatService().AcceptCall(claims.UserID, callID, payload)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"success":         true,
		"call":            call,
		"server_epoch_ms": time.Now().UnixMilli(),
	})
}

func (h *Handler) handleRejectChatCall(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	callID := security.SanitizeText(r.PathValue("callId"), 64, false)
	var payload chat.CallActionPayload
	if r.Body != nil {
		_ = json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&payload)
	}
	call, err := h.ensureChatService().RejectCall(claims.UserID, callID, payload)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"success":         true,
		"call":            call,
		"server_epoch_ms": time.Now().UnixMilli(),
	})
}

func (h *Handler) handleEndChatCall(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	callID := security.SanitizeText(r.PathValue("callId"), 64, false)
	var payload chat.CallActionPayload
	if r.Body != nil {
		_ = json.NewDecoder(http.MaxBytesReader(w, r.Body, 4096)).Decode(&payload)
	}
	call, err := h.ensureChatService().EndCall(claims.UserID, callID, payload)
	if err != nil {
		writeChatErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{
		"success":         true,
		"call":            call,
		"server_epoch_ms": time.Now().UnixMilli(),
	})
}

func (h *Handler) handleRelayChatCallSignal(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	callID := security.SanitizeText(r.PathValue("callId"), 64, false)
	var payload chat.CallSignalPayload
	if err := json.NewDecoder(http.MaxBytesReader(w, r.Body, 512*1024)).Decode(&payload); err != nil {
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "decode_call_signal", err, sanitizer.GenericErrorMessage)
		return
	}
	if err := h.ensureChatService().RelayCallSignal(claims.UserID, callID, payload); err != nil {
		writeChatErr(w, err)
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"success": true})
}

func (h *Handler) handleGetActiveChatCall(w http.ResponseWriter, r *http.Request) {
	claims, _, _, ok := h.requireAuth(w, r)
	if !ok {
		return
	}
	call := h.ensureChatService().GetActiveCallForUser(claims.UserID)
	writeJSON(w, http.StatusOK, map[string]any{
		"success":         true,
		"call":            call,
		"server_epoch_ms": time.Now().UnixMilli(),
	})
}

func writeChatErr(w http.ResponseWriter, err error) {
	switch {
	case errors.Is(err, chat.ErrViewOnceGuard):
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "chat_view_once_guard", err, "Only the recipient can open a view-once voice note.")
	case errors.Is(err, chat.ErrForbidden):
		sanitizer.WriteSanitizedError(w, http.StatusForbidden, "chat_forbidden", err, "Action not permitted by user privacy or block settings.")
	case errors.Is(err, chat.ErrNotFound):
		sanitizer.WriteSanitizedError(w, http.StatusNotFound, "chat_not_found", err, "Chat item not found.")
	default:
		sanitizer.WriteSanitizedError(w, http.StatusBadRequest, "chat_bad_request", err, "Invalid chat request.")
	}
}
