-- Telefam Feed Comments, Nested Replies, Pinning, Likes, Reports, Media & Star Gift Comments
-- Strict PostgreSQL Row-Level Security (RLS) enforced across all tables.

CREATE TABLE IF NOT EXISTS telefam_feed_comments (
    comment_id                  TEXT PRIMARY KEY,
    post_id                     TEXT NOT NULL,
    parent_comment_id           TEXT NOT NULL DEFAULT '',
    root_comment_id             TEXT NOT NULL DEFAULT '',
    depth                       INT NOT NULL DEFAULT 0 CHECK (depth >= 0 AND depth <= 6),
    author_user_id              TEXT NOT NULL,
    client_op_id                TEXT NOT NULL DEFAULT '',
    text_content                TEXT NOT NULL DEFAULT '',
    media_type                  TEXT NOT NULL DEFAULT '' CHECK (media_type IN ('', 'photo', 'sticker', 'gif', 'clip', 'star_gift')),
    media_id                    TEXT NOT NULL DEFAULT '',
    media_url                   TEXT NOT NULL DEFAULT '',
    preview_url                 TEXT NOT NULL DEFAULT '',
    transparent_bg              BOOLEAN NOT NULL DEFAULT FALSE,
    star_amount                 BIGINT NOT NULL DEFAULT 0 CHECK (star_amount >= 0),
    star_tx_id                  TEXT NOT NULL DEFAULT '',
    star_verified               BOOLEAN NOT NULL DEFAULT FALSE,
    is_pinned                   BOOLEAN NOT NULL DEFAULT FALSE,
    pinned_by_user_id           TEXT NOT NULL DEFAULT '',
    likes_count                 BIGINT NOT NULL DEFAULT 0 CHECK (likes_count >= 0),
    replies_count               BIGINT NOT NULL DEFAULT 0 CHECK (replies_count >= 0),
    is_edited                   BOOLEAN NOT NULL DEFAULT FALSE,
    is_deleted                  BOOLEAN NOT NULL DEFAULT FALSE,
    created_at_ms               BIGINT NOT NULL,
    updated_at_ms               BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_feed_comments_post_sort
    ON telefam_feed_comments (post_id, is_pinned DESC, likes_count DESC, created_at_ms DESC)
    WHERE parent_comment_id = '';

CREATE INDEX IF NOT EXISTS idx_feed_comments_parent_time
    ON telefam_feed_comments (parent_comment_id, created_at_ms ASC)
    WHERE parent_comment_id <> '';

CREATE UNIQUE INDEX IF NOT EXISTS idx_feed_comments_client_op
    ON telefam_feed_comments (author_user_id, post_id, client_op_id)
    WHERE client_op_id <> '';

CREATE TABLE IF NOT EXISTS telefam_feed_comment_likes (
    comment_id    TEXT NOT NULL REFERENCES telefam_feed_comments(comment_id) ON DELETE CASCADE,
    user_id       TEXT NOT NULL,
    created_at_ms BIGINT NOT NULL,
    PRIMARY KEY (comment_id, user_id)
);

CREATE TABLE IF NOT EXISTS telefam_feed_comment_reports (
    report_id        TEXT PRIMARY KEY,
    comment_id       TEXT NOT NULL REFERENCES telefam_feed_comments(comment_id) ON DELETE CASCADE,
    reporter_user_id TEXT NOT NULL,
    reason           TEXT NOT NULL,
    details          TEXT NOT NULL DEFAULT '',
    created_at_ms    BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS telefam_feed_comment_translations (
    comment_id       TEXT NOT NULL REFERENCES telefam_feed_comments(comment_id) ON DELETE CASCADE,
    target_lang      TEXT NOT NULL,
    source_sha256    CHAR(64) NOT NULL,
    translated_text  TEXT NOT NULL,
    detected_lang    TEXT NOT NULL DEFAULT '',
    updated_at_ms    BIGINT NOT NULL,
    PRIMARY KEY (comment_id, target_lang, source_sha256)
);

-- Extend Star transactions to support verified comment star gifts
ALTER TABLE telefam_star_transactions
    ADD COLUMN IF NOT EXISTS post_id TEXT NOT NULL DEFAULT '';
ALTER TABLE telefam_star_transactions
    ADD COLUMN IF NOT EXISTS comment_id TEXT NOT NULL DEFAULT '';

-- ============================================================================
-- STRICT POSTGRESQL ROW-LEVEL SECURITY (RLS)
-- ============================================================================
ALTER TABLE telefam_feed_comments              ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_feed_comments              FORCE ROW LEVEL SECURITY;
ALTER TABLE telefam_feed_comment_likes         ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_feed_comment_likes         FORCE ROW LEVEL SECURITY;
ALTER TABLE telefam_feed_comment_reports       ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_feed_comment_reports       FORCE ROW LEVEL SECURITY;
ALTER TABLE telefam_feed_comment_translations  ENABLE ROW LEVEL SECURITY;
ALTER TABLE telefam_feed_comment_translations  FORCE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS feed_comments_visible_select ON telefam_feed_comments;
CREATE POLICY feed_comments_visible_select ON telefam_feed_comments
    FOR SELECT
    USING (is_deleted = FALSE OR author_user_id = COALESCE(NULLIF(current_setting('app.current_user_id', true), ''), NULLIF(current_setting('telefam.current_user_id', true), '')));

DROP POLICY IF EXISTS feed_comments_owner_modify ON telefam_feed_comments;
CREATE POLICY feed_comments_owner_modify ON telefam_feed_comments
    FOR ALL
    USING (author_user_id = COALESCE(NULLIF(current_setting('app.current_user_id', true), ''), NULLIF(current_setting('telefam.current_user_id', true), '')))
    WITH CHECK (author_user_id = COALESCE(NULLIF(current_setting('app.current_user_id', true), ''), NULLIF(current_setting('telefam.current_user_id', true), '')));

DROP POLICY IF EXISTS feed_comment_likes_owner ON telefam_feed_comment_likes;
CREATE POLICY feed_comment_likes_owner ON telefam_feed_comment_likes
    FOR ALL
    USING (user_id = COALESCE(NULLIF(current_setting('app.current_user_id', true), ''), NULLIF(current_setting('telefam.current_user_id', true), '')))
    WITH CHECK (user_id = COALESCE(NULLIF(current_setting('app.current_user_id', true), ''), NULLIF(current_setting('telefam.current_user_id', true), '')));

DROP POLICY IF EXISTS feed_comment_reports_owner ON telefam_feed_comment_reports;
CREATE POLICY feed_comment_reports_owner ON telefam_feed_comment_reports
    FOR ALL
    USING (reporter_user_id = COALESCE(NULLIF(current_setting('app.current_user_id', true), ''), NULLIF(current_setting('telefam.current_user_id', true), '')))
    WITH CHECK (reporter_user_id = COALESCE(NULLIF(current_setting('app.current_user_id', true), ''), NULLIF(current_setting('telefam.current_user_id', true), '')));

DROP POLICY IF EXISTS feed_comment_translations_read ON telefam_feed_comment_translations;
CREATE POLICY feed_comment_translations_read ON telefam_feed_comment_translations
    FOR SELECT
    USING (TRUE);
