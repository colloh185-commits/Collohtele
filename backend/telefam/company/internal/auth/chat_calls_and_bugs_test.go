package auth

import (
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"strconv"
	"strings"
	"testing"

	"telefam.company/backend/internal/chat"
	"telefam.company/backend/internal/contacts"
)

func TestCallsStateTransitionsPrivacyAndMarkUnreadRevert(t *testing.T) {
	h, mux, tokens := newTestMuxAndTokens()
	dfpAlice := "device-call-alice"
	dfpBob := "device-call-bobby"
	alicePair, _, _ := tokens.IssueInitialPair("u_call_alice", "alicecall@telefam.company", dfpAlice)
	bobPair, _, _ := tokens.IssueInitialPair("u_call_bob", "bobcall@telefam.company", dfpBob)

	h.contacts.RegisterOrUpdateUser(contacts.DirectoryUser{
		UserID: "u_call_alice", FullName: "Alice Call", Username: "alicecall",
	}, dfpAlice)
	h.contacts.RegisterOrUpdateUser(contacts.DirectoryUser{
		UserID: "u_call_bob", FullName: "Bob Call", Username: "bobcall",
	}, dfpBob)

	// Open direct chat Alice -> Bob
	openRec := httptest.NewRecorder()
	mux.ServeHTTP(openRec, authReq("POST", "/v1/chat/conversations/direct/u_call_bob", nil, alicePair.AccessToken, dfpAlice))
	if openRec.Code != http.StatusOK {
		t.Fatalf("open direct chat failed: %d %s", openRec.Code, openRec.Body.String())
	}
	var openResp struct {
		Conversation chat.ConversationDTO `json:"conversation"`
	}
	_ = json.Unmarshal(openRec.Body.Bytes(), &openResp)
	convID := openResp.Conversation.ConversationID

	// 1. Alice updates chat privacy -> online_indicators=anyone & typing_indicators=anyone
	privRec := httptest.NewRecorder()
	mux.ServeHTTP(privRec, authReq("PUT", "/v1/chat/privacy", ChatPrivacySettingsDTO{
		MessageRequests:     "anyone",
		WhoCanCall:          "anyone",
		WhoCanScreenshot:    "nobody",
		WhoCanShareChats:    "nobody",
		WhoCanCopyMessages:  "nobody",
		WhoCanDownloadMedia: "anyone",
		ChatThemeID:         "none",
		BubbleColorID:       "cyan",
		ReadReceipts:        "anyone",
		TypingIndicators:    "anyone",
		OnlineIndicators:    "anyone",
	}, alicePair.AccessToken, dfpAlice))
	if privRec.Code != http.StatusOK {
		t.Fatalf("update chat privacy failed: %d %s", privRec.Code, privRec.Body.String())
	}

	// Bob lists conversations and sees Alice's live online + typing permissions
	listRec := httptest.NewRecorder()
	mux.ServeHTTP(listRec, authReq("GET", "/v1/chat/conversations", nil, bobPair.AccessToken, dfpBob))
	if listRec.Code != http.StatusOK {
		t.Fatalf("list conversations failed: %d", listRec.Code)
	}
	var listResp struct {
		Conversations []chat.ConversationDTO `json:"conversations"`
	}
	_ = json.Unmarshal(listRec.Body.Bytes(), &listResp)
	if len(listResp.Conversations) != 1 || !listResp.Conversations[0].Permissions.ShowOnlineIndicator || !listResp.Conversations[0].Permissions.ShowTypingIndicator {
		t.Fatalf("expected Bob to see Alice's updated online & typing indicators live, got %+v", listResp.Conversations)
	}

	// HTTP typing endpoint succeeds cleanly
	typRec := httptest.NewRecorder()
	mux.ServeHTTP(typRec, authReq("POST", "/v1/chat/conversations/"+convID+"/typing", chat.TypingSignalPayload{
		TypingMode: "typing",
	}, alicePair.AccessToken, dfpAlice))
	if typRec.Code != http.StatusOK {
		t.Fatalf("typing endpoint failed: %d %s", typRec.Code, typRec.Body.String())
	}

	// 2. Alice sends a message to Bob, Bob marks seen, then Bob marks conversation unread -> must revert to delivered!
	sendRec := httptest.NewRecorder()
	mux.ServeHTTP(sendRec, authReq("POST", "/v1/chat/conversations/"+convID+"/messages", chat.SendMessagePayload{
		ClientOpID:       "op_mark_unread_1",
		MessageType:      "text",
		CompressionCodec: "zlib",
		CiphertextB64:    "c_cipher",
	}, alicePair.AccessToken, dfpAlice))
	if sendRec.Code != http.StatusOK {
		t.Fatalf("send msg failed: %d %s", sendRec.Code, sendRec.Body.String())
	}
	var sendResp struct {
		Message chat.MessageDTO `json:"message"`
	}
	_ = json.Unmarshal(sendRec.Body.Bytes(), &sendResp)

	seenRec := httptest.NewRecorder()
	mux.ServeHTTP(seenRec, authReq("POST", "/v1/chat/messages/"+sendResp.Message.MessageID+"/receipt", chat.ReceiptPayload{
		Status: "seen",
	}, bobPair.AccessToken, dfpBob))
	if seenRec.Code != http.StatusOK {
		t.Fatalf("seen receipt failed: %d", seenRec.Code)
	}

	unreadRec := httptest.NewRecorder()
	mux.ServeHTTP(unreadRec, authReq("POST", "/v1/chat/conversations/batch-action", chat.BatchConversationActionPayload{
		ConversationIDs: []string{convID},
		Action:          "mark_unread",
	}, bobPair.AccessToken, dfpBob))
	if unreadRec.Code != http.StatusOK {
		t.Fatalf("mark_unread failed: %d %s", unreadRec.Code, unreadRec.Body.String())
	}

	aliceMsgsRec := httptest.NewRecorder()
	mux.ServeHTTP(aliceMsgsRec, authReq("GET", "/v1/chat/conversations/"+convID+"/messages", nil, alicePair.AccessToken, dfpAlice))
	var msgsResp struct {
		Conversation chat.ConversationDTO `json:"conversation"`
		Messages     []chat.MessageDTO    `json:"messages"`
	}
	_ = json.Unmarshal(aliceMsgsRec.Body.Bytes(), &msgsResp)
	if len(msgsResp.Messages) != 1 || msgsResp.Messages[0].DeliveryStatus != "delivered" || msgsResp.Conversation.LastDeliveryStatus != "delivered" {
		t.Fatalf("expected peer mark_unread to revert sender message delivery_status to delivered, got msg=%+v conv=%+v", msgsResp.Messages, msgsResp.Conversation)
	}

	// 3. Video Call full lifecycle: Start (ringing) -> Accept (connected for BOTH) -> Signal -> End
	startCallRec := httptest.NewRecorder()
	mux.ServeHTTP(startCallRec, authReq("POST", "/v1/chat/calls/start", chat.StartCallPayload{
		ConversationID: convID,
		PeerUserID:     "u_call_bob",
		CallType:       "video",
	}, alicePair.AccessToken, dfpAlice))
	if startCallRec.Code != http.StatusOK {
		t.Fatalf("start call failed: %d %s", startCallRec.Code, startCallRec.Body.String())
	}
	var callResp struct {
		Call chat.CallSessionDTO `json:"call"`
	}
	_ = json.Unmarshal(startCallRec.Body.Bytes(), &callResp)
	if callResp.Call.CallID == "" || callResp.Call.State != "ringing" || callResp.Call.CallType != "video" {
		t.Fatalf("unexpected started call dto: %+v", callResp.Call)
	}
	callID := callResp.Call.CallID

	// Bob sees active ringing call via REST active endpoint
	activeBobRec := httptest.NewRecorder()
	mux.ServeHTTP(activeBobRec, authReq("GET", "/v1/chat/calls/active", nil, bobPair.AccessToken, dfpBob))
	var activeResp struct {
		Call *chat.CallSessionDTO `json:"call"`
	}
	_ = json.Unmarshal(activeBobRec.Body.Bytes(), &activeResp)
	if activeResp.Call == nil || activeResp.Call.CallID != callID || activeResp.Call.State != "ringing" {
		t.Fatalf("expected Bob active call ringing, got %+v", activeResp.Call)
	}

	// Bob accepts call -> BOTH caller & callee see state == connected!
	accRec := httptest.NewRecorder()
	mux.ServeHTTP(accRec, authReq("POST", "/v1/chat/calls/"+callID+"/accept", chat.CallActionPayload{}, bobPair.AccessToken, dfpBob))
	if accRec.Code != http.StatusOK {
		t.Fatalf("accept call failed: %d %s", accRec.Code, accRec.Body.String())
	}
	_ = json.Unmarshal(accRec.Body.Bytes(), &callResp)
	if callResp.Call.State != "connected" || callResp.Call.ConnectedAtMs == 0 {
		t.Fatalf("expected call state connected after accept, got %+v", callResp.Call)
	}

	activeAliceRec := httptest.NewRecorder()
	mux.ServeHTTP(activeAliceRec, authReq("GET", "/v1/chat/calls/active", nil, alicePair.AccessToken, dfpAlice))
	_ = json.Unmarshal(activeAliceRec.Body.Bytes(), &activeResp)
	if activeResp.Call == nil || activeResp.Call.State != "connected" {
		t.Fatalf("caller still stuck out of connected state: %+v", activeResp.Call)
	}

	// Relay audio frame & video frame signals
	sigRec := httptest.NewRecorder()
	mux.ServeHTTP(sigRec, authReq("POST", "/v1/chat/calls/"+callID+"/signal", chat.CallSignalPayload{
		Kind:     "audio_frame",
		MediaB64: "AAAA",
	}, alicePair.AccessToken, dfpAlice))
	if sigRec.Code != http.StatusOK {
		t.Fatalf("signal relay failed: %d %s", sigRec.Code, sigRec.Body.String())
	}

	// Alice ends call
	endRec := httptest.NewRecorder()
	mux.ServeHTTP(endRec, authReq("POST", "/v1/chat/calls/"+callID+"/end", chat.CallActionPayload{Reason: "hangup"}, alicePair.AccessToken, dfpAlice))
	if endRec.Code != http.StatusOK {
		t.Fatalf("end call failed: %d %s", endRec.Code, endRec.Body.String())
	}

	// 4. WhoCanCall privacy enforcement
	mux.ServeHTTP(httptest.NewRecorder(), authReq("PUT", "/v1/chat/privacy", ChatPrivacySettingsDTO{
		MessageRequests: "anyone",
		WhoCanCall:      "nobody",
	}, bobPair.AccessToken, dfpBob))
	blockedCallRec := httptest.NewRecorder()
	mux.ServeHTTP(blockedCallRec, authReq("POST", "/v1/chat/calls/start", chat.StartCallPayload{
		ConversationID: convID,
		PeerUserID:     "u_call_bob",
		CallType:       "audio",
	}, alicePair.AccessToken, dfpAlice))
	if blockedCallRec.Code != http.StatusForbidden {
		t.Fatalf("expected 403 when WhoCanCall=nobody, got %d", blockedCallRec.Code)
	}
}

func TestDeltaReceiptSyncTypingPrivacyAndLogoutWsEviction(t *testing.T) {
	h, mux, tokens := newTestMuxAndTokens()
	dfpShared := "shared-device-fp-1"
	dfpBob := "bob-device-fp-2"
	alicePair, _, _ := tokens.IssueInitialPair("u_iso_alice", "isoalice@telefam.company", dfpShared)
	bobPair, _, _ := tokens.IssueInitialPair("u_iso_bob", "isobob@telefam.company", dfpBob)
	charliePair, _, _ := tokens.IssueInitialPair("u_iso_charlie", "isocharlie@telefam.company", dfpShared)

	h.contacts.RegisterOrUpdateUser(contacts.DirectoryUser{
		UserID: "u_iso_alice", FullName: "Alice Iso", Username: "isoalice",
	}, dfpShared)
	h.contacts.RegisterOrUpdateUser(contacts.DirectoryUser{
		UserID: "u_iso_bob", FullName: "Bob Iso", Username: "isobob",
	}, dfpBob)
	h.contacts.RegisterOrUpdateUser(contacts.DirectoryUser{
		UserID: "u_iso_charlie", FullName: "Charlie Iso", Username: "isocharlie",
	}, dfpShared)

	// Open direct chat Alice <-> Bob
	openRec := httptest.NewRecorder()
	mux.ServeHTTP(openRec, authReq("POST", "/v1/chat/conversations/direct/u_iso_bob", nil, alicePair.AccessToken, dfpShared))
	if openRec.Code != http.StatusOK {
		t.Fatalf("open direct chat failed: %d", openRec.Code)
	}
	var openResp struct {
		Conversation chat.ConversationDTO `json:"conversation"`
	}
	_ = json.Unmarshal(openRec.Body.Bytes(), &openResp)
	convID := openResp.Conversation.ConversationID

	// Send message from Alice -> Bob while Bob is offline
	sendRec := httptest.NewRecorder()
	mux.ServeHTTP(sendRec, authReq("POST", "/v1/chat/conversations/"+convID+"/messages", chat.SendMessagePayload{
		ClientOpID:       "op_iso_1",
		MessageType:      "text",
		CompressionCodec: "zlib",
		CiphertextB64:    "c2lnbmFsX2NpcGhlcg==",
	}, alicePair.AccessToken, dfpShared))
	if sendRec.Code != http.StatusOK {
		t.Fatalf("send failed: %d", sendRec.Code)
	}
	var sendResp struct {
		Message chat.MessageDTO `json:"message"`
	}
	_ = json.Unmarshal(sendRec.Body.Bytes(), &sendResp)
	msgID := sendResp.Message.MessageID
	initialCreated := sendResp.Message.CreatedAtMs
	if sendResp.Message.DeliveryStatus != "sent" {
		t.Fatalf("expected initial sent status while peer offline, got %s", sendResp.Message.DeliveryStatus)
	}

	// Bob lists conversations -> passive delivery advances sent -> delivered and sets ReceiptUpdatedAtMs
	bobListRec := httptest.NewRecorder()
	mux.ServeHTTP(bobListRec, authReq("GET", "/v1/chat/conversations", nil, bobPair.AccessToken, dfpBob))
	if bobListRec.Code != http.StatusOK {
		t.Fatalf("bob list failed: %d", bobListRec.Code)
	}
	var bobListResp struct {
		Conversations []chat.ConversationDTO `json:"conversations"`
	}
	_ = json.Unmarshal(bobListRec.Body.Bytes(), &bobListResp)
	if len(bobListResp.Conversations) != 1 || bobListResp.Conversations[0].LastDeliveryStatus != "delivered" || bobListResp.Conversations[0].UnreadCount != 1 {
		t.Fatalf("expected passive delivered + unread=1 for Bob, got %+v", bobListResp.Conversations)
	}

	// Alice performs delta sync with since_ms=initialCreated -> must receive receipt update via ReceiptUpdatedAtMs
	aliceDeltaRec := httptest.NewRecorder()
	mux.ServeHTTP(aliceDeltaRec, authReq("GET", "/v1/chat/conversations/"+convID+"/messages?since_ms="+strconv.FormatInt(initialCreated, 10), nil, alicePair.AccessToken, dfpShared))
	if aliceDeltaRec.Code != http.StatusOK {
		t.Fatalf("alice delta http sync failed: %d %s", aliceDeltaRec.Code, aliceDeltaRec.Body.String())
	}
	msgs, _, err := h.ensureChatService().ListMessagesDelta("u_iso_alice", convID, initialCreated)
	if err != nil {
		t.Fatalf("ListMessagesDelta failed: %v", err)
	}
	if len(msgs) != 1 || msgs[0].MessageID != msgID || msgs[0].DeliveryStatus != "delivered" || msgs[0].ReceiptUpdatedAtMs < initialCreated {
		t.Fatalf("expected delta sync to include receipt_updated_at_ms update, got %+v", msgs)
	}

	// Bob updates typing privacy to nobody -> HandleTypingSignal respects caller privacy
	mux.ServeHTTP(httptest.NewRecorder(), authReq("PUT", "/v1/chat/privacy", ChatPrivacySettingsDTO{
		MessageRequests:  "anyone",
		TypingIndicators: "nobody",
	}, bobPair.AccessToken, dfpBob))
	aliceConvs := h.ensureChatService().ListConversations("u_iso_alice", false)
	if len(aliceConvs) != 1 || aliceConvs[0].Permissions.ShowTypingIndicator {
		t.Fatalf("expected ShowTypingIndicator=false when Bob hides typing, got %+v", aliceConvs)
	}

	// WebSocket eviction on logout & account switch on shared device
	srv := httptest.NewServer(mux)
	defer srv.Close()
	wsURL := strings.Replace(srv.URL, "http://", "", 1)

	aliceWS, err := netDialWS(wsURL, alicePair.AccessToken, dfpShared)
	if err != nil {
		t.Fatalf("alice ws dial failed: %v", err)
	}
	defer aliceWS.Close()

	// Alice logs out -> server immediately closes Alice's WS connection
	logoutRec := httptest.NewRecorder()
	mux.ServeHTTP(logoutRec, authReq("POST", "/v1/auth/logout", LogoutPayload{AllDevices: false}, alicePair.AccessToken, dfpShared))
	if logoutRec.Code != http.StatusOK {
		t.Fatalf("logout failed: %d", logoutRec.Code)
	}
	buf := make([]byte, 8)
	if _, readErr := aliceWS.(interface{ Read([]byte) (int, error) }).Read(buf); readErr == nil {
		t.Fatalf("expected logged-out WS connection to close cleanly")
	}

	// Charlie connects on same shared device -> evicts any lingering socket for another user on dfpShared
	charlieWS, err := netDialWS(wsURL, charliePair.AccessToken, dfpShared)
	if err != nil {
		t.Fatalf("charlie ws dial failed: %v", err)
	}
	_ = charlieWS.Close()
}

