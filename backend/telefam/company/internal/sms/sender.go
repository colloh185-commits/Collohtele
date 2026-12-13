package sms

import (
	"bytes"
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"os"
	"strings"
	"time"
)

var (
	ErrProviderNotConfigured = errors.New("sms provider not configured")
	ErrInvalidRecipient      = errors.New("invalid sms recipient")
)

type Sender struct {
	gatewayURL       string
	gatewayAPIKey    string
	senderID         string
	twilioAccountSID string
	twilioAuthToken  string
	twilioFromNumber string
	httpClient       *http.Client
}

func NewSenderFromEnv() *Sender {
	senderID := strings.TrimSpace(os.Getenv("TELEFAM_SMS_SENDER_ID"))
	if senderID == "" {
		senderID = "Telefam"
	}
	return &Sender{
		gatewayURL:       strings.TrimSpace(os.Getenv("TELEFAM_SMS_GATEWAY_URL")),
		gatewayAPIKey:    strings.TrimSpace(os.Getenv("TELEFAM_SMS_GATEWAY_API_KEY")),
		senderID:         senderID,
		twilioAccountSID: strings.TrimSpace(os.Getenv("TWILIO_ACCOUNT_SID")),
		twilioAuthToken:  strings.TrimSpace(os.Getenv("TWILIO_AUTH_TOKEN")),
		twilioFromNumber: strings.TrimSpace(os.Getenv("TWILIO_FROM_NUMBER")),
		httpClient: &http.Client{
			Timeout: 10 * time.Second,
		},
	}
}

func NewGatewayTestSender(gatewayURL, apiKey, senderID string) *Sender {
	cleanID := strings.TrimSpace(senderID)
	if cleanID == "" {
		cleanID = "Telefam"
	}
	return &Sender{
		gatewayURL:    strings.TrimSpace(gatewayURL),
		gatewayAPIKey: strings.TrimSpace(apiKey),
		senderID:      cleanID,
		httpClient: &http.Client{
			Timeout: 10 * time.Second,
		},
	}
}

func (s *Sender) IsConfigured() bool {
	if s == nil {
		return false
	}
	hasGateway := s.gatewayURL != "" && s.gatewayAPIKey != ""
	hasTwilio := s.twilioAccountSID != "" && s.twilioAuthToken != "" && s.twilioFromNumber != ""
	return hasGateway || hasTwilio
}

func (s *Sender) SendSMS(ctx context.Context, toE164, message string) error {
	if !s.IsConfigured() {
		return ErrProviderNotConfigured
	}
	cleanTo := strings.TrimSpace(toE164)
	if !strings.HasPrefix(cleanTo, "+") || len(cleanTo) < 7 {
		return ErrInvalidRecipient
	}
	cleanMsg := strings.TrimSpace(message)
	if cleanMsg == "" {
		return errors.New("sms message empty")
	}

	if s.gatewayURL != "" && s.gatewayAPIKey != "" {
		return s.sendViaGateway(ctx, cleanTo, cleanMsg)
	}
	return s.sendViaTwilio(ctx, cleanTo, cleanMsg)
}

func (s *Sender) sendViaGateway(ctx context.Context, toE164, message string) error {
	parsed, err := url.Parse(s.gatewayURL)
	if err != nil {
		return err
	}
	scheme := strings.ToLower(parsed.Scheme)
	host := strings.ToLower(parsed.Hostname())
	isLoopback := host == "127.0.0.1" || host == "localhost" || host == "::1"
	if scheme != "https" && !(scheme == "http" && isLoopback) {
		return errors.New("sms gateway must use https")
	}

	payload, err := json.Marshal(map[string]string{
		"to":        toE164,
		"message":   message,
		"sender_id": s.senderID,
	})
	if err != nil {
		return err
	}
	req, err := http.NewRequestWithContext(ctx, http.MethodPost, s.gatewayURL, bytes.NewReader(payload))
	if err != nil {
		return err
	}
	req.Header.Set("Content-Type", "application/json")
	req.Header.Set("Authorization", "Bearer "+s.gatewayAPIKey)

	resp, err := s.httpClient.Do(req)
	if err != nil {
		return err
	}
	defer resp.Body.Close()
	_, _ = io.Copy(io.Discard, io.LimitReader(resp.Body, 4096))
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		return fmt.Errorf("sms gateway returned status %d", resp.StatusCode)
	}
	return nil
}

func (s *Sender) sendViaTwilio(ctx context.Context, toE164, message string) error {
	endpoint := fmt.Sprintf("https://api.twilio.com/2010-04-01/Accounts/%s/Messages.json", url.PathEscape(s.twilioAccountSID))
	form := url.Values{}
	form.Set("To", toE164)
	form.Set("From", s.twilioFromNumber)
	form.Set("Body", message)

	req, err := http.NewRequestWithContext(ctx, http.MethodPost, endpoint, strings.NewReader(form.Encode()))
	if err != nil {
		return err
	}
	req.Header.Set("Content-Type", "application/x-www-form-urlencoded")
	req.SetBasicAuth(s.twilioAccountSID, s.twilioAuthToken)

	resp, err := s.httpClient.Do(req)
	if err != nil {
		return err
	}
	defer resp.Body.Close()
	_, _ = io.Copy(io.Discard, io.LimitReader(resp.Body, 4096))
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		return fmt.Errorf("twilio returned status %d", resp.StatusCode)
	}
	return nil
}
