package chat

import (
	"context"
	"encoding/json"
	"fmt"
	"time"

	"telefam.company/backend/internal/cache"
)

const (
	ttlPresence      = 90 * time.Second
	ttlTyping        = 8 * time.Second
	ttlUnread        = 5 * time.Minute
	ttlConversations = 30 * time.Second
	ttlOpDedupe      = 24 * time.Hour
)

func (s *Service) SetCacheStore(store cache.Store) {
	s.mu.Lock()
	defer s.mu.Unlock()
	if store == nil {
		s.cache = cache.NewMemoryStore(50_000)
		return
	}
	s.cache = store
}

func (s *Service) CacheBackendName() string {
	s.mu.Lock()
	st := s.cache
	s.mu.Unlock()
	if st == nil {
		return "none"
	}
	return st.Name()
}

func (s *Service) cacheStore() cache.Store {
	s.mu.Lock()
	st := s.cache
	s.mu.Unlock()
	return st
}

func (s *Service) cacheSetPresence(userID string, online bool) {
	st := s.cacheStore()
	if st == nil || userID == "" {
		return
	}
	ctx, cancel := context.WithTimeout(context.Background(), 200*time.Millisecond)
	defer cancel()
	if online {
		_ = st.Set(ctx, "presence:"+userID, "1", ttlPresence)
	} else {
		_ = st.Del(ctx, "presence:"+userID)
	}
}

func (s *Service) cacheIsOnline(userID string) (bool, bool) {
	st := s.cacheStore()
	if st == nil || userID == "" {
		return false, false
	}
	ctx, cancel := context.WithTimeout(context.Background(), 150*time.Millisecond)
	defer cancel()
	v, ok, err := st.Get(ctx, "presence:"+userID)
	if err != nil {
		return false, false
	}
	return ok && v == "1", ok
}

func (s *Service) cacheSetTyping(convID, userID, mode string) {
	st := s.cacheStore()
	if st == nil || convID == "" || userID == "" {
		return
	}
	ctx, cancel := context.WithTimeout(context.Background(), 150*time.Millisecond)
	defer cancel()
	key := "typing:" + convID + ":" + userID
	if mode == "" || mode == "idle" {
		_ = st.Del(ctx, key)
	} else {
		_ = st.Set(ctx, key, mode, ttlTyping)
	}
}

func (s *Service) cacheGetConversations(userID string, archived bool) ([]ConversationDTO, bool) {
	st := s.cacheStore()
	if st == nil || userID == "" {
		return nil, false
	}
	ctx, cancel := context.WithTimeout(context.Background(), 150*time.Millisecond)
	defer cancel()
	raw, ok, err := st.Get(ctx, fmt.Sprintf("convs:%s:%t", userID, archived))
	if err != nil || !ok {
		return nil, false
	}
	var out []ConversationDTO
	if json.Unmarshal([]byte(raw), &out) != nil {
		return nil, false
	}
	return out, true
}

func (s *Service) cachePutConversations(userID string, archived bool, list []ConversationDTO) {
	st := s.cacheStore()
	if st == nil || userID == "" {
		return
	}
	buf, err := json.Marshal(list)
	if err != nil {
		return
	}
	ctx, cancel := context.WithTimeout(context.Background(), 200*time.Millisecond)
	defer cancel()
	_ = st.Set(ctx, fmt.Sprintf("convs:%s:%t", userID, archived), string(buf), ttlConversations)
}

func (s *Service) cacheInvalidateUsers(userIDs ...string) {
	st := s.cacheStore()
	if st == nil || len(userIDs) == 0 {
		return
	}
	keys := make([]string, 0, len(userIDs)*3)
	for _, uid := range userIDs {
		if uid == "" {
			continue
		}
		keys = append(keys,
			fmt.Sprintf("convs:%s:false", uid),
			fmt.Sprintf("convs:%s:true", uid),
			"unread:"+uid,
		)
	}
	if len(keys) == 0 {
		return
	}
	ctx, cancel := context.WithTimeout(context.Background(), 200*time.Millisecond)
	defer cancel()
	_ = st.Del(ctx, keys...)
}

func (s *Service) cacheClaimOpDedupe(callerID, opID string) bool {
	st := s.cacheStore()
	if st == nil || callerID == "" || opID == "" {
		return true
	}
	ctx, cancel := context.WithTimeout(context.Background(), 150*time.Millisecond)
	defer cancel()
	claimed, err := st.SetNX(ctx, "dedupe:op:"+callerID+":"+opID, "1", ttlOpDedupe)
	if err != nil {
		return true
	}
	return claimed
}
