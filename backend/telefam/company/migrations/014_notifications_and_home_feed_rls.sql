-- Telefam Home Feed, Plain Text Posts, Post Translations & Notifications RLS Migration

CREATE INDEX IF NOT EXISTS idx_posts_mode_created_at ON posts(mode, created_at_ms DESC);

CREATE TABLE IF NOT EXISTS notifications (
    notification_id    TEXT PRIMARY KEY,
    recipient_user_id  TEXT NOT NULL,
    actor_user_id      TEXT NOT NULL,
    kind               TEXT NOT NULL,
    title              TEXT NOT NULL DEFAULT '',
    body               TEXT NOT NULL DEFAULT '',
    post_id            TEXT NOT NULL DEFAULT '',
    comment_id         TEXT NOT NULL DEFAULT '',
    conversation_id    TEXT NOT NULL DEFAULT '',
    is_read            BOOLEAN NOT NULL DEFAULT FALSE,
    created_at_ms      BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_notifications_recipient_created
    ON notifications(recipient_user_id, created_at_ms DESC);

ALTER TABLE notifications ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS notifications_recipient_select ON notifications;
CREATE POLICY notifications_recipient_select ON notifications
    FOR SELECT
    USING (recipient_user_id = current_setting('app.current_user_id', true));

DROP POLICY IF EXISTS notifications_recipient_update ON notifications;
CREATE POLICY notifications_recipient_update ON notifications
    FOR UPDATE
    USING (recipient_user_id = current_setting('app.current_user_id', true))
    WITH CHECK (recipient_user_id = current_setting('app.current_user_id', true));

CREATE TABLE IF NOT EXISTS post_translations (
    cache_key       TEXT PRIMARY KEY,
    post_id         TEXT NOT NULL,
    target_lang     TEXT NOT NULL,
    detected_lang   TEXT NOT NULL DEFAULT '',
    translated_text TEXT NOT NULL,
    updated_at_ms   BIGINT NOT NULL
);
