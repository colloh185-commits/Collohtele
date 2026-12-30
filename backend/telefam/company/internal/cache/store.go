package cache

import (
	"context"
	"os"
	"strings"
	"sync"
	"time"
)

// Store abstracts ephemeral realtime cache entries (presence, typing, unread,
// conversation snapshots, and idempotency keys).
type Store interface {
	Name() string
	Get(ctx context.Context, key string) (string, bool, error)
	Set(ctx context.Context, key, value string, ttl time.Duration) error
	SetNX(ctx context.Context, key, value string, ttl time.Duration) (bool, error)
	Del(ctx context.Context, keys ...string) error
	Ping(ctx context.Context) error
	Close() error
}

type memEntry struct {
	value     string
	expiresAt time.Time
}

// MemoryStore is a bounded, concurrency-safe in-memory TTL cache used as both
// a standalone fallback and a circuit-breaker tier when Redis is unavailable.
type MemoryStore struct {
	mu      sync.RWMutex
	entries map[string]memEntry
	maxSize int
	now     func() time.Time
}

func NewMemoryStore(maxSize int) *MemoryStore {
	if maxSize <= 0 {
		maxSize = 50_000
	}
	return &MemoryStore{
		entries: make(map[string]memEntry, 256),
		maxSize: maxSize,
		now:     time.Now,
	}
}

func (m *MemoryStore) Name() string { return "memory" }

func (m *MemoryStore) Get(_ context.Context, key string) (string, bool, error) {
	now := m.now()
	m.mu.RLock()
	e, ok := m.entries[key]
	m.mu.RUnlock()
	if !ok {
		return "", false, nil
	}
	if !e.expiresAt.IsZero() && now.After(e.expiresAt) {
		m.mu.Lock()
		if cur, still := m.entries[key]; still && !cur.expiresAt.IsZero() && now.After(cur.expiresAt) {
			delete(m.entries, key)
		}
		m.mu.Unlock()
		return "", false, nil
	}
	return e.value, true, nil
}

func (m *MemoryStore) Set(_ context.Context, key, value string, ttl time.Duration) error {
	var exp time.Time
	if ttl > 0 {
		exp = m.now().Add(ttl)
	}
	m.mu.Lock()
	defer m.mu.Unlock()
	if len(m.entries) >= m.maxSize {
		m.evictExpiredLocked(m.now())
	}
	if len(m.entries) >= m.maxSize {
		for k := range m.entries {
			delete(m.entries, k)
			if len(m.entries) < m.maxSize {
				break
			}
		}
	}
	m.entries[key] = memEntry{value: value, expiresAt: exp}
	return nil
}

func (m *MemoryStore) SetNX(_ context.Context, key, value string, ttl time.Duration) (bool, error) {
	now := m.now()
	var exp time.Time
	if ttl > 0 {
		exp = now.Add(ttl)
	}
	m.mu.Lock()
	defer m.mu.Unlock()
	if e, ok := m.entries[key]; ok {
		if e.expiresAt.IsZero() || !now.After(e.expiresAt) {
			return false, nil
		}
	}
	if len(m.entries) >= m.maxSize {
		m.evictExpiredLocked(now)
	}
	m.entries[key] = memEntry{value: value, expiresAt: exp}
	return true, nil
}

func (m *MemoryStore) Del(_ context.Context, keys ...string) error {
	m.mu.Lock()
	defer m.mu.Unlock()
	for _, k := range keys {
		delete(m.entries, k)
	}
	return nil
}

func (m *MemoryStore) Ping(_ context.Context) error { return nil }
func (m *MemoryStore) Close() error                 { return nil }

func (m *MemoryStore) evictExpiredLocked(now time.Time) {
	for k, e := range m.entries {
		if !e.expiresAt.IsZero() && now.After(e.expiresAt) {
			delete(m.entries, k)
		}
	}
}

// HybridStore uses Redis when reachable and falls back seamlessly to MemoryStore
// with a short cooldown circuit breaker so transient Redis hiccups never stall chat.
type HybridStore struct {
	redis    Store
	fallback *MemoryStore

	mu           sync.Mutex
	openUntil    time.Time
	cooldown     time.Duration
}

func NewHybridStore(redis Store, fallback *MemoryStore) *HybridStore {
	if fallback == nil {
		fallback = NewMemoryStore(50_000)
	}
	return &HybridStore{
		redis:    redis,
		fallback: fallback,
		cooldown: 15 * time.Second,
	}
}

func (h *HybridStore) Name() string {
	h.mu.Lock()
	defer h.mu.Unlock()
	if h.redis != nil && time.Now().After(h.openUntil) {
		return "redis"
	}
	return "memory_fallback"
}

func (h *HybridStore) useRedis() bool {
	if h.redis == nil {
		return false
	}
	h.mu.Lock()
	defer h.mu.Unlock()
	return time.Now().After(h.openUntil)
}

func (h *HybridStore) tripBreaker() {
	h.mu.Lock()
	h.openUntil = time.Now().Add(h.cooldown)
	h.mu.Unlock()
}

func (h *HybridStore) Get(ctx context.Context, key string) (string, bool, error) {
	if h.useRedis() {
		v, ok, err := h.redis.Get(ctx, key)
		if err == nil {
			return v, ok, nil
		}
		h.tripBreaker()
	}
	return h.fallback.Get(ctx, key)
}

func (h *HybridStore) Set(ctx context.Context, key, value string, ttl time.Duration) error {
	_ = h.fallback.Set(ctx, key, value, ttl)
	if h.useRedis() {
		if err := h.redis.Set(ctx, key, value, ttl); err != nil {
			h.tripBreaker()
		}
	}
	return nil
}

func (h *HybridStore) SetNX(ctx context.Context, key, value string, ttl time.Duration) (bool, error) {
	if h.useRedis() {
		claimed, err := h.redis.SetNX(ctx, key, value, ttl)
		if err == nil {
			if claimed {
				_ = h.fallback.Set(ctx, key, value, ttl)
			}
			return claimed, nil
		}
		h.tripBreaker()
	}
	return h.fallback.SetNX(ctx, key, value, ttl)
}

func (h *HybridStore) Del(ctx context.Context, keys ...string) error {
	_ = h.fallback.Del(ctx, keys...)
	if h.useRedis() {
		if err := h.redis.Del(ctx, keys...); err != nil {
			h.tripBreaker()
		}
	}
	return nil
}

func (h *HybridStore) Ping(ctx context.Context) error {
	if h.useRedis() {
		if err := h.redis.Ping(ctx); err != nil {
			h.tripBreaker()
			return err
		}
		return nil
	}
	return h.fallback.Ping(ctx)
}

func (h *HybridStore) Close() error {
	if h.redis != nil {
		return h.redis.Close()
	}
	return nil
}

// NewStoreFromEnv builds a Redis-backed HybridStore when REDIS_URL is set,
// otherwise a bounded in-memory TTL store.
func NewStoreFromEnv() Store {
	mem := NewMemoryStore(50_000)
	rawURL := strings.TrimSpace(os.Getenv("REDIS_URL"))
	if rawURL == "" {
		return mem
	}
	client, err := NewRedisClient(rawURL)
	if err != nil {
		return NewHybridStore(nil, mem)
	}
	ctx, cancel := context.WithTimeout(context.Background(), 2*time.Second)
	defer cancel()
	_ = client.Ping(ctx)
	return NewHybridStore(client, mem)
}
