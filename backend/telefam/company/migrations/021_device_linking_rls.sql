-- Telefam Secure Device Linking (10-minute rotating QR & 8-char code challenges),
-- Per-Device Session Families, and Security Audit Logs with Strict PostgreSQL RLS.

-- 1. Ephemeral Device Link Challenges (QR token & 8-char code stored ONLY as salted SHA-256 hashes)
CREATE TABLE IF NOT EXISTS telefam_device_link_challenges (
    challenge_id            TEXT PRIMARY KEY,
    owner_user_id           TEXT NOT NULL DEFAULT '',
    mode                    TEXT NOT NULL CHECK (mode IN ('hub_qr', 'new_device_qr')),
    creator_device_fp       TEXT NOT NULL,
    creator_device_name     TEXT NOT NULL DEFAULT '',
    creator_platform        TEXT NOT NULL DEFAULT 'unknown',
    creator_ip_masked       TEXT NOT NULL DEFAULT '',
    creator_location        TEXT NOT NULL DEFAULT '',
    qr_token_hash           TEXT NOT NULL UNIQUE,
    link_code_hash          TEXT NOT NULL UNIQUE,
    poll_token_hash         TEXT NOT NULL,
    requesting_device_fp    TEXT NOT NULL DEFAULT '',
    requesting_device_name  TEXT NOT NULL DEFAULT '',
    requesting_platform     TEXT NOT NULL DEFAULT '',
    requesting_ip_masked    TEXT NOT NULL DEFAULT '',
    requesting_location     TEXT NOT NULL DEFAULT '',
    request_poll_token_hash TEXT NOT NULL DEFAULT '',
    status                  TEXT NOT NULL DEFAULT 'pending'
                            CHECK (status IN (
                                'pending',
                                'pending_confirmation',
                                'approved',
                                'syncing',
                                'synced',
                                'denied',
                                'expired',
                                'consumed'
                            )),
    issued_family_id        TEXT NOT NULL DEFAULT '',
    expires_at              TIMESTAMPTZ NOT NULL,
    responded_at            TIMESTAMPTZ,
    responded_by_device_fp  TEXT NOT NULL DEFAULT '',
    synced_at               TIMESTAMPTZ,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_link_challenge_ttl CHECK (expires_at <= created_at + INTERVAL '11 minutes')
);

CREATE INDEX IF NOT EXISTS idx_device_link_challenges_owner
    ON telefam_device_link_challenges (owner_user_id, created_at DESC)
    WHERE owner_user_id <> '';

CREATE INDEX IF NOT EXISTS idx_device_link_challenges_active_exp
    ON telefam_device_link_challenges (expires_at)
    WHERE status IN ('pending', 'pending_confirmation', 'approved', 'syncing');

-- 2. Linked Device Token Families (maps each opaque device_id strictly to its refresh token families)
CREATE TABLE IF NOT EXISTS telefam_linked_device_sessions (
    family_id       TEXT PRIMARY KEY,
    user_id         TEXT NOT NULL,
    device_id       TEXT NOT NULL,
    device_fp       TEXT NOT NULL,
    device_name     TEXT NOT NULL DEFAULT '',
    platform        TEXT NOT NULL DEFAULT 'unknown',
    ip_masked       TEXT NOT NULL DEFAULT '',
    location        TEXT NOT NULL DEFAULT '',
    country_iso     TEXT NOT NULL DEFAULT '',
    linked_via      TEXT NOT NULL DEFAULT 'login'
                    CHECK (linked_via IN ('login', 'qr_link', 'code_link', 'approval')),
    last_active_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    revoked_at      TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_linked_device_sessions_user_active
    ON telefam_linked_device_sessions (user_id, last_active_at DESC)
    WHERE revoked_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_linked_device_sessions_device
    ON telefam_linked_device_sessions (user_id, device_id)
    WHERE revoked_at IS NULL;

-- 3. Immutable Device Security Audit Log (append-only via service role)
CREATE TABLE IF NOT EXISTS telefam_device_security_audit_logs (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         TEXT NOT NULL,
    event_type      TEXT NOT NULL,
    device_id       TEXT NOT NULL DEFAULT '',
    challenge_id    TEXT NOT NULL DEFAULT '',
    ip_masked       TEXT NOT NULL DEFAULT '',
    location        TEXT NOT NULL DEFAULT '',
    details_json    JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_device_sec_audit_user_created
    ON telefam_device_security_audit_logs (user_id, created_at DESC);

-- Enable & Force RLS on all three tables
ALTER TABLE telefam_device_link_challenges ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_device_link_challenges FORCE ROW LEVEL SECURITY;

ALTER TABLE telefam_linked_device_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_linked_device_sessions FORCE ROW LEVEL SECURITY;

ALTER TABLE telefam_device_security_audit_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_device_security_audit_logs FORCE ROW LEVEL SECURITY;

-- Link Challenges: strictly server-mediated writes; owners may view their own non-secret status
DROP POLICY IF EXISTS link_challenges_owner_select ON telefam_device_link_challenges;
CREATE POLICY link_challenges_owner_select
    ON telefam_device_link_challenges
    FOR SELECT
    USING (
        owner_user_id = current_setting('app.current_user_id', true)
        OR current_setting('app.is_service_role', true) = 'true'
    );

DROP POLICY IF EXISTS link_challenges_service_write ON telefam_device_link_challenges;
CREATE POLICY link_challenges_service_write
    ON telefam_device_link_challenges
    FOR ALL
    USING (current_setting('app.is_service_role', true) = 'true')
    WITH CHECK (current_setting('app.is_service_role', true) = 'true');

-- Linked Device Sessions: users can list and revoke only their own sessions
DROP POLICY IF EXISTS linked_device_sessions_owner_select ON telefam_linked_device_sessions;
CREATE POLICY linked_device_sessions_owner_select
    ON telefam_linked_device_sessions
    FOR SELECT
    USING (
        user_id = current_setting('app.current_user_id', true)
        OR current_setting('app.is_service_role', true) = 'true'
    );

DROP POLICY IF EXISTS linked_device_sessions_owner_revoke ON telefam_linked_device_sessions;
CREATE POLICY linked_device_sessions_owner_revoke
    ON telefam_linked_device_sessions
    FOR UPDATE
    USING (
        user_id = current_setting('app.current_user_id', true)
        OR current_setting('app.is_service_role', true) = 'true'
    )
    WITH CHECK (
        (user_id = current_setting('app.current_user_id', true) AND revoked_at IS NOT NULL)
        OR current_setting('app.is_service_role', true) = 'true'
    );

DROP POLICY IF EXISTS linked_device_sessions_service_insert ON telefam_linked_device_sessions;
CREATE POLICY linked_device_sessions_service_insert
    ON telefam_linked_device_sessions
    FOR INSERT
    WITH CHECK (current_setting('app.is_service_role', true) = 'true');

-- Security Audit Logs: owner can read own logs; only service role can append
DROP POLICY IF EXISTS device_sec_audit_owner_select ON telefam_device_security_audit_logs;
CREATE POLICY device_sec_audit_owner_select
    ON telefam_device_security_audit_logs
    FOR SELECT
    USING (
        user_id = current_setting('app.current_user_id', true)
        OR current_setting('app.is_service_role', true) = 'true'
    );

DROP POLICY IF EXISTS device_sec_audit_service_insert ON telefam_device_security_audit_logs;
CREATE POLICY device_sec_audit_service_insert
    ON telefam_device_security_audit_logs
    FOR INSERT
    WITH CHECK (current_setting('app.is_service_role', true) = 'true');
