package cache

import (
	"bufio"
	"context"
	"crypto/tls"
	"errors"
	"fmt"
	"io"
	"net"
	"net/url"
	"strconv"
	"strings"
	"sync"
	"time"
)

// RedisClient is a zero-dependency RESP2 client supporting redis:// and rediss://
// URLs, AUTH (password or ACL user+password), SELECT db, and pooled connections.
type RedisClient struct {
	addr     string
	useTLS   bool
	username string
	password string
	db       int
	timeout  time.Duration

	mu   sync.Mutex
	pool []*redisConn
}

type redisConn struct {
	nc net.Conn
	br *bufio.Reader
	bw *bufio.Writer
}

func NewRedisClient(rawURL string) (*RedisClient, error) {
	u, err := url.Parse(strings.TrimSpace(rawURL))
	if err != nil {
		return nil, fmt.Errorf("invalid REDIS_URL: %w", err)
	}
	var useTLS bool
	switch strings.ToLower(u.Scheme) {
	case "redis":
		useTLS = false
	case "rediss":
		useTLS = true
	default:
		return nil, fmt.Errorf("unsupported REDIS_URL scheme %q", u.Scheme)
	}
	host := u.Host
	if host == "" {
		return nil, errors.New("missing Redis host")
	}
	if _, _, err := net.SplitHostPort(host); err != nil {
		host = net.JoinHostPort(host, "6379")
	}
	var username, password string
	if u.User != nil {
		username = u.User.Username()
		password, _ = u.User.Password()
	}
	db := 0
	if p := strings.TrimPrefix(u.Path, "/"); p != "" {
		if parsed, err := strconv.Atoi(p); err == nil && parsed >= 0 {
			db = parsed
		}
	}
	return &RedisClient{
		addr:     host,
		useTLS:   useTLS,
		username: username,
		password: password,
		db:       db,
		timeout:  3 * time.Second,
	}, nil
}

func (c *RedisClient) Name() string { return "redis" }

func (c *RedisClient) dial(ctx context.Context) (*redisConn, error) {
	d := &net.Dialer{Timeout: c.timeout}
	var nc net.Conn
	var err error
	if c.useTLS {
		host, _, _ := net.SplitHostPort(c.addr)
		td := &tls.Dialer{
			NetDialer: d,
			Config:    &tls.Config{ServerName: host, MinVersion: tls.VersionTLS12},
		}
		nc, err = td.DialContext(ctx, "tcp", c.addr)
	} else {
		nc, err = d.DialContext(ctx, "tcp", c.addr)
	}
	if err != nil {
		return nil, err
	}
	rc := &redisConn{
		nc: nc,
		br: bufio.NewReaderSize(nc, 16*1024),
		bw: bufio.NewWriterSize(nc, 16*1024),
	}
	if c.password != "" {
		var authArgs []string
		if c.username != "" {
			authArgs = []string{"AUTH", c.username, c.password}
		} else {
			authArgs = []string{"AUTH", c.password}
		}
		if _, _, err := c.roundTrip(rc, authArgs...); err != nil {
			_ = nc.Close()
			return nil, err
		}
	}
	if c.db > 0 {
		if _, _, err := c.roundTrip(rc, "SELECT", strconv.Itoa(c.db)); err != nil {
			_ = nc.Close()
			return nil, err
		}
	}
	return rc, nil
}

func (c *RedisClient) acquire(ctx context.Context) (*redisConn, error) {
	c.mu.Lock()
	if n := len(c.pool); n > 0 {
		rc := c.pool[n-1]
		c.pool = c.pool[:n-1]
		c.mu.Unlock()
		return rc, nil
	}
	c.mu.Unlock()
	return c.dial(ctx)
}

func (c *RedisClient) release(rc *redisConn, healthy bool) {
	if !healthy || rc == nil {
		if rc != nil {
			_ = rc.nc.Close()
		}
		return
	}
	c.mu.Lock()
	if len(c.pool) < 16 {
		c.pool = append(c.pool, rc)
		c.mu.Unlock()
		return
	}
	c.mu.Unlock()
	_ = rc.nc.Close()
}

func (c *RedisClient) exec(ctx context.Context, args ...string) (string, bool, error) {
	rc, err := c.acquire(ctx)
	if err != nil {
		return "", false, err
	}
	if dl, ok := ctx.Deadline(); ok {
		_ = rc.nc.SetDeadline(dl)
	} else {
		_ = rc.nc.SetDeadline(time.Now().Add(c.timeout))
	}
	val, found, err := c.roundTrip(rc, args...)
	c.release(rc, err == nil)
	return val, found, err
}

func (c *RedisClient) roundTrip(rc *redisConn, args ...string) (string, bool, error) {
	if _, err := fmt.Fprintf(rc.bw, "*%d\r\n", len(args)); err != nil {
		return "", false, err
	}
	for _, a := range args {
		if _, err := fmt.Fprintf(rc.bw, "$%d\r\n%s\r\n", len(a), a); err != nil {
			return "", false, err
		}
	}
	if err := rc.bw.Flush(); err != nil {
		return "", false, err
	}
	line, err := rc.br.ReadString('\n')
	if err != nil {
		return "", false, err
	}
	line = strings.TrimSuffix(strings.TrimSuffix(line, "\n"), "\r")
	if len(line) == 0 {
		return "", false, errors.New("empty RESP reply")
	}
	switch line[0] {
	case '+':
		return line[1:], true, nil
	case ':':
		return line[1:], true, nil
	case '-':
		return "", false, errors.New(line[1:])
	case '$':
		n, err := strconv.Atoi(line[1:])
		if err != nil {
			return "", false, err
		}
		if n < 0 {
			return "", false, nil
		}
		buf := make([]byte, n+2)
		if _, err := io.ReadFull(rc.br, buf); err != nil {
			return "", false, err
		}
		return string(buf[:n]), true, nil
	default:
		return line, true, nil
	}
}

func (c *RedisClient) Get(ctx context.Context, key string) (string, bool, error) {
	return c.exec(ctx, "GET", key)
}

func (c *RedisClient) Set(ctx context.Context, key, value string, ttl time.Duration) error {
	if ttl > 0 {
		ms := ttl.Milliseconds()
		if ms < 1 {
			ms = 1
		}
		_, _, err := c.exec(ctx, "SET", key, value, "PX", strconv.FormatInt(ms, 10))
		return err
	}
	_, _, err := c.exec(ctx, "SET", key, value)
	return err
}

func (c *RedisClient) SetNX(ctx context.Context, key, value string, ttl time.Duration) (bool, error) {
	args := []string{"SET", key, value, "NX"}
	if ttl > 0 {
		ms := ttl.Milliseconds()
		if ms < 1 {
			ms = 1
		}
		args = append(args, "PX", strconv.FormatInt(ms, 10))
	}
	val, ok, err := c.exec(ctx, args...)
	if err != nil {
		return false, err
	}
	return ok && val == "OK", nil
}

func (c *RedisClient) Del(ctx context.Context, keys ...string) error {
	if len(keys) == 0 {
		return nil
	}
	args := make([]string, 0, len(keys)+1)
	args = append(args, "DEL")
	args = append(args, keys...)
	_, _, err := c.exec(ctx, args...)
	return err
}

func (c *RedisClient) Ping(ctx context.Context) error {
	_, _, err := c.exec(ctx, "PING")
	return err
}

func (c *RedisClient) Close() error {
	c.mu.Lock()
	defer c.mu.Unlock()
	for _, rc := range c.pool {
		_ = rc.nc.Close()
	}
	c.pool = nil
	return nil
}
