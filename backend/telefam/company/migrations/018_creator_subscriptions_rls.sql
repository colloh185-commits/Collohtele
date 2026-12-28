-- Telefam Migration 018: Creator Subscriptions, Webhook-Only Payments & Earnings Ledger with Forced RLS
-- Security invariants:
--   1. All monetary amounts stored in authoritative integer minor units (KES minor = KES * 100).
--   2. Base plan pricing bounded strictly to KES 50–50,000 (5000–5000000 minor units) for both monthly & annual.
--   3. Subscription entitlements & earnings ledger entries are written EXCLUSIVELY by verified server webhooks.
--   4. Every table uses ENABLE + FORCE ROW LEVEL SECURITY keyed to telefam.current_user_id / telefam.is_server_role.

CREATE TABLE IF NOT EXISTS creator_subscription_plans (
    creator_id                TEXT    PRIMARY KEY,
    monthly_amount_kes_minor  BIGINT  NOT NULL DEFAULT 9900
                              CHECK (monthly_amount_kes_minor >= 5000 AND monthly_amount_kes_minor <= 5000000),
    annual_amount_kes_minor   BIGINT  NOT NULL DEFAULT 99900
                              CHECK (annual_amount_kes_minor >= 5000 AND annual_amount_kes_minor <= 5000000),
    subscriber_goal           BIGINT  NOT NULL DEFAULT 0
                              CHECK (subscriber_goal >= 0 AND subscriber_goal <= 10000000),
    is_custom_goal            BOOLEAN NOT NULL DEFAULT FALSE,
    is_active                 BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at_ms             BIGINT  NOT NULL
);

CREATE TABLE IF NOT EXISTS creator_subscriptions (
    subscription_id   TEXT    PRIMARY KEY,
    creator_id        TEXT    NOT NULL,
    subscriber_id     TEXT    NOT NULL,
    CHECK (creator_id <> subscriber_id),
    plan_cycle        TEXT    NOT NULL CHECK (plan_cycle IN ('monthly', 'annual')),
    status            TEXT    NOT NULL CHECK (status IN ('active', 'cancelling', 'expired', 'refunded')),
    price_kes_minor   BIGINT  NOT NULL CHECK (price_kes_minor >= 5000 AND price_kes_minor <= 5000000),
    paid_minor        BIGINT  NOT NULL CHECK (paid_minor > 0),
    paid_currency     TEXT    NOT NULL,
    started_at_ms     BIGINT  NOT NULL,
    expires_at_ms     BIGINT  NOT NULL,
    auto_renew        BOOLEAN NOT NULL DEFAULT TRUE,
    last_intent_id    TEXT    NOT NULL,
    updated_at_ms     BIGINT  NOT NULL,
    UNIQUE (creator_id, subscriber_id)
);

CREATE INDEX IF NOT EXISTS idx_creator_subs_creator_status
    ON creator_subscriptions (creator_id, status, updated_at_ms DESC);
CREATE INDEX IF NOT EXISTS idx_creator_subs_subscriber_status
    ON creator_subscriptions (subscriber_id, status, expires_at_ms DESC);

CREATE TABLE IF NOT EXISTS subscription_payment_intents (
    intent_id            TEXT    PRIMARY KEY,
    reference            TEXT    NOT NULL UNIQUE,
    idempotency_key      TEXT    NOT NULL,
    subscriber_id        TEXT    NOT NULL,
    creator_id           TEXT    NOT NULL,
    CHECK (creator_id <> subscriber_id),
    plan_cycle           TEXT    NOT NULL CHECK (plan_cycle IN ('monthly', 'annual')),
    expected_kes_minor   BIGINT  NOT NULL CHECK (expected_kes_minor >= 5000 AND expected_kes_minor <= 5000000),
    display_currency     TEXT    NOT NULL,
    display_minor        BIGINT  NOT NULL CHECK (display_minor > 0),
    settlement_currency  TEXT    NOT NULL,
    settlement_minor     BIGINT  NOT NULL CHECK (settlement_minor > 0),
    fx_rate_bps          BIGINT  NOT NULL CHECK (fx_rate_bps > 0),
    provider             TEXT    NOT NULL CHECK (provider IN ('paystack', 'paypal')),
    provider_order_id    TEXT    NOT NULL DEFAULT '',
    checkout_url         TEXT    NOT NULL DEFAULT '',
    status               TEXT    NOT NULL CHECK (status IN ('pending', 'completed', 'failed', 'expired')),
    webhook_event_id     TEXT    NOT NULL DEFAULT '',
    created_at_ms        BIGINT  NOT NULL,
    expires_at_ms        BIGINT  NOT NULL,
    settled_at_ms        BIGINT  NOT NULL DEFAULT 0,
    UNIQUE (subscriber_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_sub_intents_subscriber_created
    ON subscription_payment_intents (subscriber_id, created_at_ms DESC);
CREATE INDEX IF NOT EXISTS idx_sub_intents_provider_order
    ON subscription_payment_intents (provider, provider_order_id);

CREATE TABLE IF NOT EXISTS subscription_webhook_events (
    provider         TEXT   NOT NULL CHECK (provider IN ('paystack', 'paypal')),
    event_id         TEXT   NOT NULL,
    reference        TEXT   NOT NULL DEFAULT '',
    payload_sha256   TEXT   NOT NULL,
    status           TEXT   NOT NULL CHECK (status IN ('processed', 'ignored', 'rejected')),
    processed_at_ms  BIGINT NOT NULL,
    PRIMARY KEY (provider, event_id)
);

CREATE TABLE IF NOT EXISTS subscription_earnings_ledger (
    entry_id              TEXT   PRIMARY KEY,
    creator_id            TEXT   NOT NULL,
    subscriber_id         TEXT   NOT NULL,
    subscription_id       TEXT   NOT NULL REFERENCES creator_subscriptions(subscription_id),
    intent_id             TEXT   NOT NULL UNIQUE REFERENCES subscription_payment_intents(intent_id),
    plan_cycle            TEXT   NOT NULL CHECK (plan_cycle IN ('monthly', 'annual')),
    gross_kes_minor       BIGINT NOT NULL CHECK (gross_kes_minor >= 5000),
    platform_fee_kes_minor BIGINT NOT NULL CHECK (platform_fee_kes_minor >= 0),
    net_kes_minor         BIGINT NOT NULL CHECK (net_kes_minor >= 0),
    settlement_currency   TEXT   NOT NULL,
    settlement_minor      BIGINT NOT NULL CHECK (settlement_minor > 0),
    created_at_ms         BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_sub_ledger_creator_created
    ON subscription_earnings_ledger (creator_id, created_at_ms DESC);

-- Enable & FORCE Row Level Security across all subscription tables
ALTER TABLE creator_subscription_plans ENABLE ROW LEVEL SECURITY;
ALTER TABLE creator_subscription_plans FORCE ROW LEVEL SECURITY;
CREATE POLICY sub_plans_read_active_or_owner ON creator_subscription_plans
    FOR SELECT
    USING (
        is_active = TRUE
        OR creator_id = current_setting('telefam.current_user_id', TRUE)
        OR current_setting('telefam.is_server_role', TRUE) = 'true'
    );
CREATE POLICY sub_plans_owner_write ON creator_subscription_plans
    FOR ALL
    USING (
        creator_id = current_setting('telefam.current_user_id', TRUE)
        OR current_setting('telefam.is_server_role', TRUE) = 'true'
    )
    WITH CHECK (
        creator_id = current_setting('telefam.current_user_id', TRUE)
        OR current_setting('telefam.is_server_role', TRUE) = 'true'
    );

ALTER TABLE creator_subscriptions ENABLE ROW LEVEL SECURITY;
ALTER TABLE creator_subscriptions FORCE ROW LEVEL SECURITY;
CREATE POLICY creator_subs_participant_read ON creator_subscriptions
    FOR SELECT
    USING (
        subscriber_id = current_setting('telefam.current_user_id', TRUE)
        OR creator_id = current_setting('telefam.current_user_id', TRUE)
        OR current_setting('telefam.is_server_role', TRUE) = 'true'
    );
CREATE POLICY creator_subs_server_write ON creator_subscriptions
    FOR ALL
    USING (current_setting('telefam.is_server_role', TRUE) = 'true')
    WITH CHECK (current_setting('telefam.is_server_role', TRUE) = 'true');

ALTER TABLE subscription_payment_intents ENABLE ROW LEVEL SECURITY;
ALTER TABLE subscription_payment_intents FORCE ROW LEVEL SECURITY;
CREATE POLICY sub_intents_buyer_read ON subscription_payment_intents
    FOR SELECT
    USING (
        subscriber_id = current_setting('telefam.current_user_id', TRUE)
        OR current_setting('telefam.is_server_role', TRUE) = 'true'
    );
CREATE POLICY sub_intents_server_write ON subscription_payment_intents
    FOR ALL
    USING (current_setting('telefam.is_server_role', TRUE) = 'true')
    WITH CHECK (current_setting('telefam.is_server_role', TRUE) = 'true');

ALTER TABLE subscription_webhook_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE subscription_webhook_events FORCE ROW LEVEL SECURITY;
CREATE POLICY sub_webhooks_server_only ON subscription_webhook_events
    FOR ALL
    USING (current_setting('telefam.is_server_role', TRUE) = 'true')
    WITH CHECK (current_setting('telefam.is_server_role', TRUE) = 'true');

ALTER TABLE subscription_earnings_ledger ENABLE ROW LEVEL SECURITY;
ALTER TABLE subscription_earnings_ledger FORCE ROW LEVEL SECURITY;
CREATE POLICY sub_ledger_creator_read ON subscription_earnings_ledger
    FOR SELECT
    USING (
        creator_id = current_setting('telefam.current_user_id', TRUE)
        OR current_setting('telefam.is_server_role', TRUE) = 'true'
    );
CREATE POLICY sub_ledger_server_insert ON subscription_earnings_ledger
    FOR INSERT
    WITH CHECK (current_setting('telefam.is_server_role', TRUE) = 'true');
