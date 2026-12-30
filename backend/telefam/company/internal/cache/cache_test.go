package cache

import (
	"bufio"
	"context"
	"net"
	"strconv"
	"strings"
	"sync"
	"testing"
	"time"
)

func TestMemoryStoreTTLAndSetNX(t *testing.T) {
	m := NewMemoryStore(16)
	ctx := context.Background()
	if err := m.Set(ctx, "k1", "v1", 40*time.Millisecond); err != nil {
		t.Fatalf("set failed: %v", err)
	}
	if v, ok, _ := m.Get(ctx, "k1"); !ok || v != "v1" {
		t.Fatalf("expected v1, got %q (%v)", v, ok)
	}
	if claimed, _ := m.SetNX(ctx, "k1", "v2", time.Second); claimed {
		t.Fatalf("expected SetNX to fail on existing key")
	}
	time.Sleep(60 * time.Millisecond)
	if _, ok, _ := m.Get(ctx, "k1"); ok {
		t.Fatalf("expected k1 to expire")
	}
	if claimed, _ := m.SetNX(ctx, "k1", "v3", time.Second); !claimed {
		t.Fatalf("expected SetNX to succeed after expiry")
	}
}

func TestRedisClientAndHybridFailover(t *testing.T) {
	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		t.Fatalf("listen failed: %v", err)
	}
	defer ln.Close()

	var mu sync.Mutex
	kv := map[string]string{}
	go func() {
		for {
			nc, err := ln.Accept()
			if err != nil {
				return
			}
			go func(c net.Conn) {
				defer c.Close()
				br := bufio.NewReader(c)
				for {
					hdr, err := br.ReadString('\n')
					if err != nil {
						return
					}
					hdr = strings.TrimSpace(hdr)
					if !strings.HasPrefix(hdr, "*") {
						return
					}
					count, _ := strconv.Atoi(hdr[1:])
					args := make([]string, 0, count)
					for i := 0; i < count; i++ {
						szLine, err := br.ReadString('\n')
						if err != nil {
							return
						}
						sz, _ := strconv.Atoi(strings.TrimSpace(szLine)[1:])
						buf := make([]byte, sz+2)
						_, _ = br.Read(buf)
						args = append(args, string(buf[:sz]))
					}
					if len(args) == 0 {
						continue
					}
					cmd := strings.ToUpper(args[0])
					mu.Lock()
					switch cmd {
					case "PING":
						_, _ = c.Write([]byte("+PONG\r\n"))
					case "SET":
						kv[args[1]] = args[2]
						_, _ = c.Write([]byte("+OK\r\n"))
					case "GET":
						v, ok := kv[args[1]]
						if !ok {
							_, _ = c.Write([]byte("$-1\r\n"))
						} else {
							_, _ = c.Write([]byte("$" + strconv.Itoa(len(v)) + "\r\n" + v + "\r\n"))
						}
					case "DEL":
						for _, k := range args[1:] {
							delete(kv, k)
						}
						_, _ = c.Write([]byte(":1\r\n"))
					default:
						_, _ = c.Write([]byte("+OK\r\n"))
					}
					mu.Unlock()
				}
			}(nc)
		}
	}()

	rc, err := NewRedisClient("redis://" + ln.Addr().String() + "/0")
	if err != nil {
		t.Fatalf("NewRedisClient failed: %v", err)
	}
	hs := NewHybridStore(rc, NewMemoryStore(32))
	ctx := context.Background()
	if err := hs.Ping(ctx); err != nil {
		t.Fatalf("ping failed: %v", err)
	}
	_ = hs.Set(ctx, "presence:u1", "1", time.Minute)
	if v, ok, _ := hs.Get(ctx, "presence:u1"); !ok || v != "1" {
		t.Fatalf("expected redis get 1, got %q (%v)", v, ok)
	}
	_ = ln.Close()
	_ = hs.Set(ctx, "presence:u2", "1", time.Minute)
	if v, ok, _ := hs.Get(ctx, "presence:u2"); !ok || v != "1" {
		t.Fatalf("expected memory fallback get 1, got %q (%v)", v, ok)
	}
}
