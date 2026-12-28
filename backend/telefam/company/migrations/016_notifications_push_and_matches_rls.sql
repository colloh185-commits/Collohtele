-- Telefam Notifications Redesign, Grouping, Push Tokens & Match Alert RLS Migration

ALTER TABLE notifications
    ADD COLUMN IF NOT EXISTS group_key           TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS group_count         INT  NOT NULL DEFAULT 1,
    ADD COLUMN IF NOT EXISTS media_thumbnail_url TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS target_mode         TEXT NOT NULL DEFAULT 'post',
    ADD COLUMN IF NOT EXISTS deep_link           TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS match_claim_id      TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS violation_case_id   TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS reason_code         TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS is_cleared          BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS dedupe_key          TEXT NOT NULL DEFAULT '';

CREATE INDEX IF NOT EXISTS idx_notifications_recipient_group
    ON notifications(recipient_user_id, group_key)
    WHERE group_key <> '' AND is_cleared = FALSE;

CREATE INDEX IF NOT EXISTS idx_notifications_recipient_kind_created
    ON notifications(recipient_user_id, kind, created_at_ms DESC)
    WHERE is_cleared = FALSE;

CREATE UNIQUE INDEX IF NOT EXISTS idx_notifications_dedupe_key
    ON notifications(recipient_user_id, dedupe_key)
    WHERE dedupe_key <> '';

CREATE TABLE IF NOT EXISTS device_push_tokens (
    token_id       TEXT PRIMARY KEY,
    user_id        TEXT NOT NULL,
    device_id      TEXT NOT NULL,
    platform       TEXT NOT NULL CHECK (platform IN ('android', 'ios', 'desktop')),
    token_value    TEXT NOT NULL,
    token_sha256   TEXT NOT NULL,
    app_version    TEXT NOT NULL DEFAULT '',
    is_active      BOOLEAN NOT NULL DEFAULT TRUE,
    created_at_ms  BIGINT NOT NULL,
    updated_at_ms  BIGINT NOT NULL,
    revoked_at_ms  BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_device_push_tokens_user_device
    ON device_push_tokens(user_id, device_id);

CREATE INDEX IF NOT EXISTS idx_device_push_tokens_active_user
    ON device_push_tokens(user_id)
    WHERE is_active = TRUE;

ALTER TABLE device_push_tokens ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS device_push_tokens_owner_all ON device_push_tokens;
CREATE POLICY device_push_tokens_owner_all ON device_push_tokens
    FOR ALL
    USING (user_id = current_setting('app.current_user_id', true))
    WITH CHECK (user_id = current_setting('app.current_user_id', true));

-- Allow authenticated recipients to soft-clear their notifications without deleting audit records
DROP POLICY IF EXISTS notifications_recipient_update ON notifications;
CREATE POLICY notifications_recipient_update ON notifications
    FOR UPDATE
    USING (recipient_user_id = current_setting('app.current_user_id', true))
    WITH CHECK (recipient_user_id = current_setting('app.current_user_id', true));

-- Extend duplicate_content_claims RLS so original owners can view their own match claims too
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.tables
        WHERE table_schema = 'public' AND table_name = 'duplicate_content_claims'
    ) THEN
        DROP POLICY IF EXISTS duplicate_claims_owner_select ON duplicate_content_claims;
        CREATE POLICY duplicate_claims_owner_select ON duplicate_content_claims
            FOR SELECT
            USING (
                uploader_user_id = current_setting('app.current_user_id', true)
                OR original_owner_id = current_setting('app.current_user_id', true)
            );
    END IF;
END $$;
