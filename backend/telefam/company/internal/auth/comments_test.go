package auth

import (
	"bytes"
	"encoding/json"
	"image"
	"image/color"
	"image/png"
	"net/http"
	"net/http/httptest"
	"testing"

	"telefam.company/backend/internal/feeds"
	"telefam.company/backend/internal/posts"
	"telefam.company/backend/internal/stars"
)

func TestFeedCommentsEndToEndSortingNestedPrivacyStickerStarsTranslate(t *testing.T) {
	h, mux := newTestHandler(t)
	defer h.Close()

	// Create 3 users: postOwner, commenter, thirdViewer
	ownerSess, ownerID := createSignedInSession(t, h, mux, "owner@telefam.test", "dev_owner")
	userSess, userID := createSignedInSession(t, h, mux, "commenter@telefam.test", "dev_user")
	otherSess, _ := createSignedInSession(t, h, mux, "other@telefam.test", "dev_other")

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
		req.Header.Set("X-Device-Fingerprint", dev)
		req.Header.Set("Content-Type", "application/json")
		return req
	}

	// Owner creates a public post
	postRec := httptest.NewRecorder()
	mux.ServeHTTP(postRec, reqFor(ownerSess, "dev_owner", "POST", "/v1/posts", posts.CreatePostRequest{
		ClientOpID:  "op_post_1",
		Mode:        posts.ModeText,
		Privacy:     posts.PrivacyPublic,
		TextContent: "Night city vibes",
	}))
	if postRec.Code != http.StatusOK {
		t.Fatalf("create post status=%d body=%s", postRec.Code, postRec.Body.String())
	}
	var postResp struct {
		Post posts.StoredPost `json:"post"`
	}
	_ = json.Unmarshal(postRec.Body.Bytes(), &postResp)
	postID := postResp.Post.PostID

	// Upload a comment photo WITH as_sticker=true (solid white border -> transparent PNG)
	img := image.NewNRGBA(image.Rect(0, 0, 64, 64))
	for y := 0; y < 64; y++ {
		for x := 0; x < 64; x++ {
			if x >= 20 && x <= 44 && y >= 20 && y <= 44 {
				img.SetNRGBA(x, y, color.NRGBA{R: 200, G: 10, B: 15, A: 255})
			} else {
				img.SetNRGBA(x, y, color.NRGBA{R: 255, G: 255, B: 255, A: 255})
			}
		}
	}
	var pngBuf bytes.Buffer
	_ = png.Encode(&pngBuf, img)
	upReq := httptest.NewRequest("POST", "/v1/media/comment-photo?as_sticker=true", bytes.NewReader(pngBuf.Bytes()))
	upReq.Header.Set("Authorization", "Bearer "+userSess)
	upReq.Header.Set("X-Device-Fingerprint", "dev_user")
	upRec := httptest.NewRecorder()
	mux.ServeHTTP(upRec, upReq)
	if upRec.Code != http.StatusOK {
		t.Fatalf("comment sticker upload failed=%d %s", upRec.Code, upRec.Body.String())
	}
	var upOut struct {
		MediaID       string `json:"media_id"`
		MediaType     string `json:"media_type"`
		MediaURL      string `json:"media_url"`
		TransparentBg bool   `json:"transparent_bg"`
	}
	_ = json.Unmarshal(upRec.Body.Bytes(), &upOut)
	if upOut.MediaType != "sticker" || !upOut.TransparentBg {
		t.Fatalf("expected transparent sticker output, got %+v", upOut)
	}
	dlReq := httptest.NewRequest("GET", upOut.MediaURL, nil)
	dlRec := httptest.NewRecorder()
	mux.ServeHTTP(dlRec, dlReq)
	decodedSticker, err := png.Decode(bytes.NewReader(dlRec.Body.Bytes()))
	if err != nil {
		t.Fatalf("failed to decode processed sticker PNG: %v", err)
	}
	if _, _, _, a := decodedSticker.At(0, 0).RGBA(); a != 0 {
		t.Fatalf("expected corner background pixel to be transparent alpha=0, got %d", a)
	}

	// Create 2 top-level comments: A (with sticker + caption), B (older/liked later)
	cARec := httptest.NewRecorder()
	mux.ServeHTTP(cARec, reqFor(userSess, "dev_user", "POST", "/v1/feeds/"+postID+"/comments", feeds.CreateCommentRequest{
		ClientOpID: "op_c_a",
		Text:       "Hola amigos!",
		MediaType:  "sticker",
		MediaID:    upOut.MediaID,
		MediaURL:   upOut.MediaURL,
	}))
	if cARec.Code != http.StatusOK {
		t.Fatalf("create comment A status=%d", cARec.Code)
	}
	var cAResp feeds.CommentMutationResponse
	_ = json.Unmarshal(cARec.Body.Bytes(), &cAResp)

	cBRec := httptest.NewRecorder()
	mux.ServeHTTP(cBRec, reqFor(otherSess, "dev_other", "POST", "/v1/feeds/"+postID+"/comments", feeds.CreateCommentRequest{
		ClientOpID: "op_c_b",
		Text:       "Most liked comment",
	}))
	var cBResp feeds.CommentMutationResponse
	_ = json.Unmarshal(cBRec.Body.Bytes(), &cBResp)

	// Like B so B ranks above A, then Owner pins A so A ranks first despite fewer likes
	likeRec := httptest.NewRecorder()
	mux.ServeHTTP(likeRec, reqFor(userSess, "dev_user", "POST", "/v1/feeds/comments/"+cBResp.Comment.CommentID+"/like", map[string]any{}))
	if likeRec.Code != http.StatusOK {
		t.Fatalf("like failed=%d", likeRec.Code)
	}

	// Non-owner cannot pin (403)
	badPin := httptest.NewRecorder()
	mux.ServeHTTP(badPin, reqFor(userSess, "dev_user", "POST", "/v1/feeds/comments/"+cAResp.Comment.CommentID+"/pin", map[string]any{}))
	if badPin.Code != http.StatusForbidden {
		t.Fatalf("expected non-owner pin 403, got %d", badPin.Code)
	}

	// Owner pins A (200)
	goodPin := httptest.NewRecorder()
	mux.ServeHTTP(goodPin, reqFor(ownerSess, "dev_owner", "POST", "/v1/feeds/comments/"+cAResp.Comment.CommentID+"/pin", map[string]any{}))
	if goodPin.Code != http.StatusOK {
		t.Fatalf("expected owner pin 200, got %d", goodPin.Code)
	}

	// Nested reply under A (reply + sub-reply)
	r1Rec := httptest.NewRecorder()
	mux.ServeHTTP(r1Rec, reqFor(ownerSess, "dev_owner", "POST", "/v1/feeds/"+postID+"/comments", feeds.CreateCommentRequest{
		ParentCommentID: cAResp.Comment.CommentID,
		Text:            "Reply level 1",
	}))
	var r1Resp feeds.CommentMutationResponse
	_ = json.Unmarshal(r1Rec.Body.Bytes(), &r1Resp)

	r2Rec := httptest.NewRecorder()
	mux.ServeHTTP(r2Rec, reqFor(otherSess, "dev_other", "POST", "/v1/feeds/"+postID+"/comments", feeds.CreateCommentRequest{
		ParentCommentID: r1Resp.Comment.CommentID,
		Text:            "Nested reply level 2",
	}))
	if r2Rec.Code != http.StatusOK {
		t.Fatalf("nested reply failed=%d", r2Rec.Code)
	}

	// List comments: expect [Pinned A, Liked B] + preview replies attached to A
	listRec := httptest.NewRecorder()
	mux.ServeHTTP(listRec, reqFor(otherSess, "dev_other", "GET", "/v1/feeds/"+postID+"/comments?page=1&page_size=20", nil))
	var listResp feeds.CommentsPageResponse
	_ = json.Unmarshal(listRec.Body.Bytes(), &listResp)
	if len(listResp.Items) != 2 || listResp.Items[0].CommentID != cAResp.Comment.CommentID || !listResp.Items[0].IsPinned {
		t.Fatalf("expected pinned comment first, got %+v", listResp.Items)
	}
	if listResp.Items[0].RepliesCount != 2 || len(listResp.Items[0].PreviewReplies) != 1 || !listResp.Items[0].HasMoreReplies {
		t.Fatalf("expected 1 preview reply under A with has_more_replies=true, got %+v", listResp.Items[0])
	}

	// Pinning B must automatically unpin A so only 1 comment is pinned per post
	pinB := httptest.NewRecorder()
	mux.ServeHTTP(pinB, reqFor(ownerSess, "dev_owner", "POST", "/v1/feeds/comments/"+cBResp.Comment.CommentID+"/pin", map[string]any{}))
	if pinB.Code != http.StatusOK {
		t.Fatalf("expected pin B 200, got %d", pinB.Code)
	}
	afterPinBRec := httptest.NewRecorder()
	mux.ServeHTTP(afterPinBRec, reqFor(otherSess, "dev_other", "GET", "/v1/feeds/"+postID+"/comments?page=1&page_size=20", nil))
	var afterPinBResp feeds.CommentsPageResponse
	_ = json.Unmarshal(afterPinBRec.Body.Bytes(), &afterPinBResp)
	pinnedCount := 0
	for _, it := range afterPinBResp.Items {
		if it.IsPinned {
			pinnedCount++
			if it.CommentID != cBResp.Comment.CommentID {
				t.Fatalf("expected only comment B pinned, got %s", it.CommentID)
			}
		}
	}
	if pinnedCount != 1 {
		t.Fatalf("expected exactly 1 pinned comment, got %d", pinnedCount)
	}
	// Re-pin A so subsequent assertions stay aligned
	rePinA := httptest.NewRecorder()
	mux.ServeHTTP(rePinA, reqFor(ownerSess, "dev_owner", "POST", "/v1/feeds/comments/"+cAResp.Comment.CommentID+"/pin", map[string]any{}))
	if rePinA.Code != http.StatusOK {
		t.Fatalf("expected re-pin A 200, got %d", rePinA.Code)
	}

	// Non-owner edit forbidden
	badEdit := httptest.NewRecorder()
	mux.ServeHTTP(badEdit, reqFor(otherSess, "dev_other", "PATCH", "/v1/feeds/comments/"+cAResp.Comment.CommentID, feeds.EditCommentRequest{Text: "hijack"}))
	if badEdit.Code != http.StatusForbidden {
		t.Fatalf("expected non-owner edit 403, got %d", badEdit.Code)
	}

	// Owner of comment can edit
	goodEdit := httptest.NewRecorder()
	mux.ServeHTTP(goodEdit, reqFor(userSess, "dev_user", "PATCH", "/v1/feeds/comments/"+cAResp.Comment.CommentID, feeds.EditCommentRequest{Text: "Hola mis amigos!"}))
	if goodEdit.Code != http.StatusOK {
		t.Fatalf("owner edit failed=%d", goodEdit.Code)
	}

	// Translation with local test server
	transSrv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		_, _ = w.Write([]byte(`[[["Hello my friends!","Hola mis amigos!"]],null,"es"]`))
	}))
	defer transSrv.Close()
	h.ensureCommentsEngine().SetTranslationEndpoint(transSrv.URL)

	trRec := httptest.NewRecorder()
	mux.ServeHTTP(trRec, reqFor(otherSess, "dev_other", "POST", "/v1/feeds/comments/"+cAResp.Comment.CommentID+"/translate", feeds.TranslateCommentRequest{
		TargetLang: "en",
	}))
	if trRec.Code != http.StatusOK {
		t.Fatalf("translate failed=%d %s", trRec.Code, trRec.Body.String())
	}
	var trResp feeds.CommentTranslateResponse
	_ = json.Unmarshal(trRec.Body.Bytes(), &trResp)
	if trResp.TranslatedText != "Hello my friends!" {
		t.Fatalf("unexpected translation: %+v", trResp)
	}

	// Verified Star comment via Stars pipeline (credit wallet, send stars targeting post_id)
	starsSvc := h.ensureStarsService()
	_ = starsSvc.GetSummary(userID, "US")
	starsRec := httptest.NewRecorder()
	mux.ServeHTTP(starsRec, reqFor(userSess, "dev_user", "POST", "/v1/stars/send", stars.SendStarGiftRequest{
		IdempotencyKey:  "star_cmt_test_1",
		RecipientUserID: ownerID,
		PostID:          postID,
		StarAmount:      50,
		CommentText:     "Amazing post!",
	}))
	var starsResp stars.SendStarGiftResponse
	_ = json.Unmarshal(starsRec.Body.Bytes(), &starsResp)
	if !starsResp.InsufficientBalance {
		t.Fatalf("expected insufficient_balance=true when balance is 0, got %+v", starsResp)
	}

	// Enforce who_can_comment="nobody"
	privRec := httptest.NewRecorder()
	mux.ServeHTTP(privRec, reqFor(ownerSess, "dev_owner", "PUT", "/v1/settings/privacy", PrivacySettingsDTO{
		WhoCanComment: "nobody",
	}))
	if privRec.Code != http.StatusOK {
		t.Fatalf("privacy update failed=%d", privRec.Code)
	}
	blockedComment := httptest.NewRecorder()
	mux.ServeHTTP(blockedComment, reqFor(userSess, "dev_user", "POST", "/v1/feeds/"+postID+"/comments", feeds.CreateCommentRequest{
		Text: "Should be blocked",
	}))
	if blockedComment.Code != http.StatusForbidden {
		t.Fatalf("expected 403 when who_can_comment=nobody, got %d", blockedComment.Code)
	}
}
