-- Telefam Migration 019: Creator Series, 5-Tier Campaigns, Goal Configs, Webhook-Only Payments,
-- Moderation Lifecycle (Under Review -> Approved/Rejected), Expiry/Renew, and Form Submissions with Forced RLS.
--
-- Security invariants:
--   1. All monetary amounts stored strictly as integer minor units (KES minor = KES * 100).
--   2. Tier unit prices and target ranges are admin-controlled and versioned with immutable audit logs.
--   3. Campaigns store immutable snapshots of tier price, version, item_count, and total at checkout.
--   4. Payments transition campaigns ONLY via verified Paystack/PayPal webhooks into 'under_review'.
--   5. Expiry timer starts ONLY when an admin approves ('approved'), preventing lost runtime while in review.
--   6. Every table enforces ENABLE + FORCE ROW LEVEL SECURITY keyed to telefam.current_user_id / telefam.is_server_role.

CREATE TABLE IF NOT EXISTS creator_series (
    series_id       TEXT    PRIMARY KEY,
    creator_id      TEXT    NOT NULL,
    title           TEXT    NOT NULL CHECK (char_length(title) BETWEEN 1 AND 80),
    description     TEXT    NOT NULL DEFAULT '' CHECK (char_length(description) <= 400),
    cover_media_id  TEXT    NOT NULL DEFAULT '',
    follower_count  BIGINT  NOT NULL DEFAULT 0 CHECK (follower_count >= 0),
    is_active       BOOLEAN NOT NULL DEFAULT TRUE,
    created_at_ms   BIGINT  NOT NULL,
    updated_at_ms   BIGINT  NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_creator_series_owner
    ON creator_series (creator_id, is_active, updated_at_ms DESC);

CREATE TABLE IF NOT EXISTS creator_series_items (
    series_id      TEXT    NOT NULL REFERENCES creator_series (series_id) ON DELETE CASCADE,
    post_id        TEXT    NOT NULL,
    creator_id     TEXT    NOT NULL,
    position       INTEGER NOT NULL DEFAULT 0 CHECK (position >= 0),
    added_at_ms    BIGINT  NOT NULL,
    PRIMARY KEY (series_id, post_id)
);

CREATE INDEX IF NOT EXISTS idx_creator_series_items_pos
    ON creator_series_items (series_id, position ASC);

CREATE TABLE IF NOT EXISTS campaign_tiers (
    code                        TEXT    PRIMARY KEY CHECK (code IN ('A', 'B', 'C', 'D', 'E')),
    label                       TEXT    NOT NULL,
    sort_order                  INTEGER NOT NULL,
    unit_amount_kes_minor       BIGINT  NOT NULL CHECK (unit_amount_kes_minor >= 1000 AND unit_amount_kes_minor <= 100000000),
    target_views_min            BIGINT  NOT NULL CHECK (target_views_min >= 0),
    target_views_max            BIGINT  NOT NULL CHECK (target_views_max >= target_views_min),
    target_impressions_min      BIGINT  NOT NULL CHECK (target_impressions_min >= 0),
    target_impressions_max      BIGINT  NOT NULL CHECK (target_impressions_max >= target_impressions_min),
    target_engagement_min       BIGINT  NOT NULL CHECK (target_engagement_min >= 0),
    target_engagement_max       BIGINT  NOT NULL CHECK (target_engagement_max >= target_engagement_min),
    default_duration_days       INTEGER NOT NULL CHECK (default_duration_days >= 1 AND default_duration_days <= 90),
    is_active                   BOOLEAN NOT NULL DEFAULT TRUE,
    version                     BIGINT  NOT NULL DEFAULT 1,
    updated_by_admin_id         TEXT    NOT NULL DEFAULT 'system_seed',
    updated_at_ms               BIGINT  NOT NULL
);

INSERT INTO campaign_tiers (
    code, label, sort_order, unit_amount_kes_minor,
    target_views_min, target_views_max,
    target_impressions_min, target_impressions_max,
    target_engagement_min, target_engagement_max,
    default_duration_days, is_active, version, updated_by_admin_id, updated_at_ms
) VALUES
    ('A', 'Starter',  1,  10000,  1500,  2500,  2200,  3800,  120,  240,  3, TRUE, 1, 'system_seed', 0),
    ('B', 'Growth',   2,  25000,  3000,  4500,  4800,  7200,  300,  520,  5, TRUE, 1, 'system_seed', 0),
    ('C', 'Boost',    3,  50000,  6000,  9500,  9500, 15000,  650, 1100,  7, TRUE, 1, 'system_seed', 0),
    ('D', 'Pro',      4, 100000, 13000, 20000, 20000, 32000, 1400, 2400, 10, TRUE, 1, 'system_seed', 0),
    ('E', 'Max',      5, 200000, 28000, 45000, 42000, 68000, 3000, 5200, 14, TRUE, 1, 'system_seed', 0)
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS campaign_tier_audit_logs (
    audit_id          TEXT    PRIMARY KEY,
    tier_code         TEXT    NOT NULL REFERENCES campaign_tiers (code),
    admin_id          TEXT    NOT NULL,
    old_version       BIGINT  NOT NULL,
    new_version       BIGINT  NOT NULL,
    old_payload_json  JSONB   NOT NULL,
    new_payload_json  JSONB   NOT NULL,
    reason            TEXT    NOT NULL DEFAULT '',
    created_at_ms     BIGINT  NOT NULL
);

CREATE TABLE IF NOT EXISTS campaigns (
    campaign_id                  TEXT    PRIMARY KEY,
    owner_user_id                TEXT    NOT NULL,
    goal_type                    TEXT    NOT NULL CHECK (goal_type IN (
        'video_views', 'likes_comments', 'followers', 'series_followers',
        'get_sales', 'app_installs', 'website_traffic', 'bookings',
        'applications_forms', 'whatsapp_call'
    )),
    content_source               TEXT    NOT NULL CHECK (content_source IN ('posts', 'series', 'paste_link')),
    status                       TEXT    NOT NULL CHECK (status IN (
        'draft', 'awaiting_payment', 'under_review', 'approved', 'paused', 'rejected', 'expired'
    )),
    tier_code                    TEXT    NOT NULL CHECK (tier_code IN ('A', 'B', 'C', 'D', 'E')),
    tier_version_snapshot        BIGINT  NOT NULL DEFAULT 1,
    unit_amount_kes_minor_snap   BIGINT  NOT NULL CHECK (unit_amount_kes_minor_snap >= 1000),
    item_count                   INTEGER NOT NULL CHECK (item_count >= 1 AND item_count <= 50),
    total_kes_minor_snapshot     BIGINT  NOT NULL CHECK (total_kes_minor_snapshot = unit_amount_kes_minor_snap * item_count),
    target_views_min_snap        BIGINT  NOT NULL DEFAULT 0,
    target_views_max_snap        BIGINT  NOT NULL DEFAULT 0,
    target_impressions_min_snap  BIGINT  NOT NULL DEFAULT 0,
    target_impressions_max_snap  BIGINT  NOT NULL DEFAULT 0,
    target_engagement_min_snap   BIGINT  NOT NULL DEFAULT 0,
    target_engagement_max_snap   BIGINT  NOT NULL DEFAULT 0,
    duration_days                INTEGER NOT NULL CHECK (duration_days >= 1 AND duration_days <= 90),
    display_currency             TEXT    NOT NULL DEFAULT 'KES',
    display_minor_snapshot       BIGINT  NOT NULL DEFAULT 0,
    goal_config_json             JSONB   NOT NULL DEFAULT '{}'::jsonb,
    target_region                TEXT    NOT NULL DEFAULT '',
    rejection_reason             TEXT    NOT NULL DEFAULT '',
    submitted_for_review_at_ms   BIGINT  NOT NULL DEFAULT 0,
    approved_at_ms               BIGINT  NOT NULL DEFAULT 0,
    expires_at_ms                BIGINT  NOT NULL DEFAULT 0,
    renewal_count                INTEGER NOT NULL DEFAULT 0,
    created_at_ms                BIGINT  NOT NULL,
    updated_at_ms                BIGINT  NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_campaigns_owner_status
    ON campaigns (owner_user_id, status, updated_at_ms DESC);
CREATE INDEX IF NOT EXISTS idx_campaigns_review_queue
    ON campaigns (status, submitted_for_review_at_ms ASC)
    WHERE status = 'under_review';

CREATE TABLE IF NOT EXISTS campaign_items (
    campaign_id    TEXT    NOT NULL REFERENCES campaigns (campaign_id) ON DELETE CASCADE,
    item_key       TEXT    NOT NULL,
    item_kind      TEXT    NOT NULL CHECK (item_kind IN ('post', 'series', 'external_url')),
    post_id        TEXT    NOT NULL DEFAULT '',
    series_id      TEXT    NOT NULL DEFAULT '',
    external_url   TEXT    NOT NULL DEFAULT '',
    thumbnail_url  TEXT    NOT NULL DEFAULT '',
    title          TEXT    NOT NULL DEFAULT '',
    position       INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (campaign_id, item_key)
);

CREATE TABLE IF NOT EXISTS campaign_payment_intents (
    intent_id             TEXT    PRIMARY KEY,
    campaign_id           TEXT    NOT NULL REFERENCES campaigns (campaign_id) ON DELETE CASCADE,
    owner_user_id         TEXT    NOT NULL,
    intent_kind           TEXT    NOT NULL CHECK (intent_kind IN ('initial', 'renew')),
    reference             TEXT    NOT NULL UNIQUE,
    idempotency_key       TEXT    NOT NULL,
    tier_code             TEXT    NOT NULL,
    tier_version          BIGINT  NOT NULL,
    item_count            INTEGER NOT NULL CHECK (item_count >= 1 AND item_count <= 50),
    duration_days         INTEGER NOT NULL CHECK (duration_days >= 1 AND duration_days <= 90),
    expected_kes_minor    BIGINT  NOT NULL CHECK (expected_kes_minor >= 1000),
    display_currency      TEXT    NOT NULL,
    display_minor         BIGINT  NOT NULL CHECK (display_minor > 0),
    settlement_currency   TEXT    NOT NULL,
    settlement_minor      BIGINT  NOT NULL CHECK (settlement_minor > 0),
    fx_rate_bps           BIGINT  NOT NULL CHECK (fx_rate_bps > 0),
    provider              TEXT    NOT NULL CHECK (provider IN ('paystack', 'paypal')),
    provider_order_id     TEXT    NOT NULL DEFAULT '',
    checkout_url          TEXT    NOT NULL DEFAULT '',
    status                TEXT    NOT NULL CHECK (status IN ('pending', 'completed', 'failed', 'expired')),
    created_at_ms         BIGINT  NOT NULL,
    updated_at_ms         BIGINT  NOT NULL,
    expires_at_ms         BIGINT  NOT NULL,
    UNIQUE (owner_user_id, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_campaign_intents_campaign
    ON campaign_payment_intents (campaign_id, created_at_ms DESC);

CREATE TABLE IF NOT EXISTS campaign_webhook_events (
    event_id        TEXT    PRIMARY KEY,
    provider        TEXT    NOT NULL CHECK (provider IN ('paystack', 'paypal')),
    reference       TEXT    NOT NULL,
    payload_sha256  TEXT    NOT NULL,
    status          TEXT    NOT NULL,
    received_at_ms  BIGINT  NOT NULL
);

CREATE TABLE IF NOT EXISTS campaign_daily_metrics (
    campaign_id        TEXT    NOT NULL REFERENCES campaigns (campaign_id) ON DELETE CASCADE,
    owner_user_id      TEXT    NOT NULL,
    day_key            TEXT    NOT NULL,
    impressions        BIGINT  NOT NULL DEFAULT 0 CHECK (impressions >= 0),
    views              BIGINT  NOT NULL DEFAULT 0 CHECK (views >= 0),
    reach              BIGINT  NOT NULL DEFAULT 0 CHECK (reach >= 0),
    likes              BIGINT  NOT NULL DEFAULT 0 CHECK (likes >= 0),
    comments           BIGINT  NOT NULL DEFAULT 0 CHECK (comments >= 0),
    follows            BIGINT  NOT NULL DEFAULT 0 CHECK (follows >= 0),
    link_clicks        BIGINT  NOT NULL DEFAULT 0 CHECK (link_clicks >= 0),
    store_clicks       BIGINT  NOT NULL DEFAULT 0 CHECK (store_clicks >= 0),
    form_submissions   BIGINT  NOT NULL DEFAULT 0 CHECK (form_submissions >= 0),
    whatsapp_taps      BIGINT  NOT NULL DEFAULT 0 CHECK (whatsapp_taps >= 0),
    call_taps          BIGINT  NOT NULL DEFAULT 0 CHECK (call_taps >= 0),
    PRIMARY KEY (campaign_id, day_key)
);

CREATE TABLE IF NOT EXISTS campaign_form_submissions (
    submission_id    TEXT    PRIMARY KEY,
    campaign_id      TEXT    NOT NULL REFERENCES campaigns (campaign_id) ON DELETE CASCADE,
    owner_user_id    TEXT    NOT NULL,
    submitter_id     TEXT    NOT NULL DEFAULT '',
    submission_kind  TEXT    NOT NULL CHECK (submission_kind IN ('booking', 'application')),
    answers_json     JSONB   NOT NULL DEFAULT '{}'::jsonb,
    consent_given    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at_ms    BIGINT  NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_campaign_submissions_owner
    ON campaign_form_submissions (campaign_id, owner_user_id, created_at_ms DESC);

CREATE TABLE IF NOT EXISTS campaign_review_logs (
    review_id      TEXT    PRIMARY KEY,
    campaign_id    TEXT    NOT NULL REFERENCES campaigns (campaign_id) ON DELETE CASCADE,
    admin_id       TEXT    NOT NULL,
    verdict        TEXT    NOT NULL CHECK (verdict IN ('approved', 'rejected', 'paused')),
    reason         TEXT    NOT NULL DEFAULT '',
    created_at_ms  BIGINT  NOT NULL
);

-- Enable and FORCE Row Level Security across all tables
DO $$
DECLARE
    tbl TEXT;
BEGIN
    FOREACH tbl IN ARRAY ARRAY[
        'creator_series',
        'creator_series_items',
        'campaign_tiers',
        'campaign_tier_audit_logs',
        'campaigns',
        'campaign_items',
        'campaign_payment_intents',
        'campaign_webhook_events',
        'campaign_daily_metrics',
        'campaign_form_submissions',
        'campaign_review_logs'
    ] LOOP
        EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY;', tbl);
        EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY;', tbl);
    END LOOP;
END $$;

-- Series policies: anyone authenticated can read active series; only owner mutates
CREATE POLICY creator_series_read ON creator_series
    FOR SELECT USING (
        is_active = TRUE
        OR creator_id = current_setting('telefam.current_user_id', true)
        OR current_setting('telefam.is_server_role', true) = 'true'
    );
CREATE POLICY creator_series_owner_write ON creator_series
    FOR ALL USING (
        creator_id = current_setting('telefam.current_user_id', true)
        OR current_setting('telefam.is_server_role', true) = 'true'
    ) WITH CHECK (
        creator_id = current_setting('telefam.current_user_id', true)
        OR current_setting('telefam.is_server_role', true) = 'true'
    );

CREATE POLICY creator_series_items_read ON creator_series_items
    FOR SELECT USING (TRUE);
CREATE POLICY creator_series_items_owner_write ON creator_series_items
    FOR ALL USING (
        creator_id = current_setting('telefam.current_user_id', true)
        OR current_setting('telefam.is_server_role', true) = 'true'
    ) WITH CHECK (
        creator_id = current_setting('telefam.current_user_id', true)
        OR current_setting('telefam.is_server_role', true) = 'true'
    );

-- Tiers: public read, server/admin-only write
CREATE POLICY campaign_tiers_read ON campaign_tiers
    FOR SELECT USING (TRUE);
CREATE POLICY campaign_tiers_server_write ON campaign_tiers
    FOR ALL USING (current_setting('telefam.is_server_role', true) = 'true')
    WITH CHECK (current_setting('telefam.is_server_role', true) = 'true');

CREATE POLICY campaign_tier_audit_server_only ON campaign_tier_audit_logs
    FOR ALL USING (current_setting('telefam.is_server_role', true) = 'true')
    WITH CHECK (current_setting('telefam.is_server_role', true) = 'true');

-- Campaigns & child rows: owner-read; server-role writes for status/payment/approval integrity
CREATE POLICY campaigns_owner_read ON campaigns
    FOR SELECT USING (
        owner_user_id = current_setting('telefam.current_user_id', true)
        OR current_setting('telefam.is_server_role', true) = 'true'
    );
CREATE POLICY campaigns_server_write ON campaigns
    FOR ALL USING (current_setting('telefam.is_server_role', true) = 'true')
    WITH CHECK (current_setting('telefam.is_server_role', true) = 'true');

CREATE POLICY campaign_items_owner_read ON campaign_items
    FOR SELECT USING (
        EXISTS (
            SELECT 1 FROM campaigns c
            WHERE c.campaign_id = campaign_items.campaign_id
              AND c.owner_user_id = current_setting('telefam.current_user_id', true)
        )
        OR current_setting('telefam.is_server_role', true) = 'true'
    );
CREATE POLICY campaign_items_server_write ON campaign_items
    FOR ALL USING (current_setting('telefam.is_server_role', true) = 'true')
    WITH CHECK (current_setting('telefam.is_server_role', true) = 'true');

CREATE POLICY campaign_intents_owner_read ON campaign_payment_intents
    FOR SELECT USING (
        owner_user_id = current_setting('telefam.current_user_id', true)
        OR current_setting('telefam.is_server_role', true) = 'true'
    );
CREATE POLICY campaign_intents_server_write ON campaign_payment_intents
    FOR ALL USING (current_setting('telefam.is_server_role', true) = 'true')
    WITH CHECK (current_setting('telefam.is_server_role', true) = 'true');

CREATE POLICY campaign_webhooks_server_only ON campaign_webhook_events
    FOR ALL USING (current_setting('telefam.is_server_role', true) = 'true')
    WITH CHECK (current_setting('telefam.is_server_role', true) = 'true');

CREATE POLICY campaign_metrics_owner_read ON campaign_daily_metrics
    FOR SELECT USING (
        owner_user_id = current_setting('telefam.current_user_id', true)
        OR current_setting('telefam.is_server_role', true) = 'true'
    );
CREATE POLICY campaign_metrics_server_write ON campaign_daily_metrics
    FOR ALL USING (current_setting('telefam.is_server_role', true) = 'true')
    WITH CHECK (current_setting('telefam.is_server_role', true) = 'true');

CREATE POLICY campaign_submissions_owner_read ON campaign_form_submissions
    FOR SELECT USING (
        owner_user_id = current_setting('telefam.current_user_id', true)
        OR current_setting('telefam.is_server_role', true) = 'true'
    );
CREATE POLICY campaign_submissions_server_write ON campaign_form_submissions
    FOR ALL USING (current_setting('telefam.is_server_role', true) = 'true')
    WITH CHECK (current_setting('telefam.is_server_role', true) = 'true');

CREATE POLICY campaign_review_logs_owner_read ON campaign_review_logs
    FOR SELECT USING (
        EXISTS (
            SELECT 1 FROM campaigns c
            WHERE c.campaign_id = campaign_review_logs.campaign_id
              AND c.owner_user_id = current_setting('telefam.current_user_id', true)
        )
        OR current_setting('telefam.is_server_role', true) = 'true'
    );
CREATE POLICY campaign_review_logs_server_write ON campaign_review_logs
    FOR ALL USING (current_setting('telefam.is_server_role', true) = 'true')
    WITH CHECK (current_setting('telefam.is_server_role', true) = 'true');
