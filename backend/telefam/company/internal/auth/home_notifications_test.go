package auth

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"

	"telefam.company/backend/internal/feeds"
	"telefam.company/backend/internal/posts"
)

func TestHomeFeedReelsSplitPlainPostTranslateAndNotifications(t *testing.T) {
	h, mux := newTestHandler(t)
	defer h.Close()

	ownerSess, _ := createSignedInSession(t, h, mux, "homeowner@telefam.test", "dev_home_owner")
	viewerSess, viewerID := createSignedInSession(t, h, mux, "homeviewer@telefam.test", "dev_home_viewer")

	reqFor := func(tok, dev, method, path string, body any) *http.Request {
		var rdr *bytes.Reader
		if body != nil {
			b, _ := json.Marshal(body)
			rdr = bytes.NewReader(b)
		} else {
			rdr = bytes.NewReader(nil)
		}
		req := httptest.NewRequest(method, path, rdr)
		req.Header.Set("Authorization", "Bearer "+tok)
		req.Header.Set("X-Telefam-Device-FP", dev)
		req.Header.Set("Content-Type", "application/json")
		return req
	}

	// 1. Long plain-text post (> 280 chars) succeeds with theme_id="plain"
	longPlain := strings.Repeat("Telefam Home timeline supports rich plain text posts. ", 8)
	plainRec := httptest.NewRecorder()
	mux.ServeHTTP(plainRec, reqFor(ownerSess, "dev_home_owner", "POST", "/v1/posts", posts.CreatePostRequest{
		ClientOpID:  "op_plain_home_1",
		Mode:        posts.ModeText,
		Privacy:     posts.PrivacyPublic,
		ThemeID:     "plain",
		TextContent: longPlain,
	}))
	if plainRec.Code != http.StatusOK {
		t.Fatalf("plain text post failed=%d body=%s", plainRec.Code, plainRec.Body.String())
	}
	var plainOut struct {
		Post posts.StoredPost `json:"post"`
	}
	_ = json.Unmarshal(plainRec.Body.Bytes(), &plainOut)
	if len(plainOut.Post.TextContent) <= 280 {
		t.Fatalf("expected >280 chars for plain text post, got %d", len(plainOut.Post.TextContent))
	}

	// 2. Video post should appear in mode_group=reels and NOT in mode_group=home
	vidRec := httptest.NewRecorder()
	mux.ServeHTTP(vidRec, reqFor(ownerSess, "dev_home_owner", "POST", "/v1/posts", posts.CreatePostRequest{
		ClientOpID:   "op_vid_reel_1",
		Mode:         posts.ModeVideo,
		Privacy:      posts.PrivacyPublic,
		Caption:      "Mountain drone flight",
		VideoMediaID: "vid_media_home_test",
	}))
	if vidRec.Code != http.StatusOK {
		t.Fatalf("video post failed=%d body=%s", vidRec.Code, vidRec.Body.String())
	}
	var vidOut struct {
		Post posts.StoredPost `json:"post"`
	}
	_ = json.Unmarshal(vidRec.Body.Bytes(), &vidOut)

	homeRec := httptest.NewRecorder()
	mux.ServeHTTP(homeRec, reqFor(viewerSess, "dev_home_viewer", "GET", "/v1/feeds?tab=for_you&mode_group=home&page=1&page_size=20", nil))
	if homeRec.Code != http.StatusOK {
		t.Fatalf("home feeds failed=%d body=%s", homeRec.Code, homeRec.Body.String())
	}
	var homeResp feeds.FeedPageResponse
	_ = json.Unmarshal(homeRec.Body.Bytes(), &homeResp)
	for _, it := range homeResp.Items {
		if it.Mode == posts.ModeVideo {
			t.Fatalf("mode_group=home leaked video item %s", it.PostID)
		}
	}
	if len(homeResp.Items) == 0 {
		t.Fatalf("expected plain text post in mode_group=home")
	}

	reelsRec := httptest.NewRecorder()
	mux.ServeHTTP(reelsRec, reqFor(viewerSess, "dev_home_viewer", "GET", "/v1/feeds?tab=for_you&mode_group=reels&page=1&page_size=20", nil))
	if reelsRec.Code != http.StatusOK {
		t.Fatalf("reels feeds failed=%d body=%s", reelsRec.Code, reelsRec.Body.String())
	}
	var reelsResp feeds.FeedPageResponse
	_ = json.Unmarshal(reelsRec.Body.Bytes(), &reelsResp)
	if len(reelsResp.Items) == 0 {
		t.Fatalf("expected video post in mode_group=reels")
	}
	for _, it := range reelsResp.Items {
		if it.Mode != posts.ModeVideo {
			t.Fatalf("mode_group=reels leaked non-video item %s (%s)", it.PostID, it.Mode)
		}
	}

	// 3. Post translation endpoint caches and respects privacy rules
	transSrv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		_, _ = w.Write([]byte(`[[["Bienvenido a Telefam","Welcome to Telefam"]],null,"en"]`))
	}))
	defer transSrv.Close()
	h.ensurePostTranslateEngine().SetTranslationEndpoint(transSrv.URL)

	trRec := httptest.NewRecorder()
	mux.ServeHTTP(trRec, reqFor(viewerSess, "dev_home_viewer", "POST", "/v1/posts/"+plainOut.Post.PostID+"/translate", feeds.TranslatePostRequest{
		TargetLang: "es",
	}))
	if trRec.Code != http.StatusOK {
		t.Fatalf("post translate failed=%d body=%s", trRec.Code, trRec.Body.String())
	}
	var trResp feeds.PostTranslateResponse
	_ = json.Unmarshal(trRec.Body.Bytes(), &trResp)
	if !trResp.Success || trResp.TranslatedText != "Bienvenido a Telefam" {
		t.Fatalf("unexpected post translate response: %+v", trResp)
	}

	// Private post translation denied to non-owner
	privRec := httptest.NewRecorder()
	mux.ServeHTTP(privRec, reqFor(ownerSess, "dev_home_owner", "POST", "/v1/posts", posts.CreatePostRequest{
		ClientOpID:  "op_priv_home_1",
		Mode:        posts.ModeText,
		Privacy:     posts.PrivacyPrivate,
		ThemeID:     "plain",
		TextContent: "Owner private secret",
	}))
	var privOut struct {
		Post posts.StoredPost `json:"post"`
	}
	_ = json.Unmarshal(privRec.Body.Bytes(), &privOut)

	denyTrRec := httptest.NewRecorder()
	mux.ServeHTTP(denyTrRec, reqFor(viewerSess, "dev_home_viewer", "POST", "/v1/posts/"+privOut.Post.PostID+"/translate", feeds.TranslatePostRequest{
		TargetLang: "es",
	}))
	if denyTrRec.Code != http.StatusForbidden {
		t.Fatalf("expected 403 for translating private post, got %d", denyTrRec.Code)
	}

	// 4. Real notification generated when viewer likes owner's post, and owner marks read
	likeRec := httptest.NewRecorder()
	mux.ServeHTTP(likeRec, reqFor(viewerSess, "dev_home_viewer", "POST", "/v1/feeds/interact", feeds.InteractionRequest{
		ClientOpID: "op_like_notif_1",
		PostID:     plainOut.Post.PostID,
		Action:     "like",
	}))
	if likeRec.Code != http.StatusOK {
		t.Fatalf("like failed=%d", likeRec.Code)
	}

	notifListRec := httptest.NewRecorder()
	mux.ServeHTTP(notifListRec, reqFor(ownerSess, "dev_home_owner", "GET", "/v1/notifications?page=1&page_size=25", nil))
	if notifListRec.Code != http.StatusOK {
		t.Fatalf("notifications list failed=%d", notifListRec.Code)
	}
	var nResp feeds.NotificationsPageResponse
	_ = json.Unmarshal(notifListRec.Body.Bytes(), &nResp)
	if nResp.UnreadCount == 0 || len(nResp.Items) == 0 {
		t.Fatalf("expected unread notification for post owner, got %+v", nResp)
	}
	if nResp.Items[0].ActorUserID != viewerID || nResp.Items[0].PostID != plainOut.Post.PostID {
		t.Fatalf("unexpected notification payload: %+v", nResp.Items[0])
	}

	// Viewer cannot see owner's notifications
	viewerNotifRec := httptest.NewRecorder()
	mux.ServeHTTP(viewerNotifRec, reqFor(viewerSess, "dev_home_viewer", "GET", "/v1/notifications?page=1&page_size=25", nil))
	var vnResp feeds.NotificationsPageResponse
	_ = json.Unmarshal(viewerNotifRec.Body.Bytes(), &vnResp)
	if len(vnResp.Items) != 0 {
		t.Fatalf("expected viewer to have 0 notifications, got %+v", vnResp.Items)
	}

	// Mark all read
	readRec := httptest.NewRecorder()
	mux.ServeHTTP(readRec, reqFor(ownerSess, "dev_home_owner", "POST", "/v1/notifications/read", feeds.MarkNotificationsReadRequest{
		MarkAll: true,
	}))
	if readRec.Code != http.StatusOK {
		t.Fatalf("mark read failed=%d", readRec.Code)
	}
	var readOut struct {
		Success     bool `json:"success"`
		UnreadCount int  `json:"unread_count"`
	}
	_ = json.Unmarshal(readRec.Body.Bytes(), &readOut)
	if !readOut.Success || readOut.UnreadCount != 0 {
		t.Fatalf("expected unread_count=0 after mark_all, got %+v", readOut)
	}
}
