-- Telefam Create Post Redesign: Chunked Uploads, Sandboxed Processing,
-- Per-Frame Fingerprinting, Transcripts, Topics & Hidden Moderation RLS Migration

-- 1. Extend posts table with audience, permissions, AI metadata & internal moderation state.
ALTER TABLE posts ADD COLUMN IF NOT EXISTS who_can_comment TEXT NOT NULL DEFAULT 'everyone';
ALTER TABLE posts ADD COLUMN IF NOT EXISTS allow_comments BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE posts ADD COLUMN IF NOT EXISTS allow_downloads BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE posts ADD COLUMN IF NOT EXISTS ai_generated BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE posts ADD COLUMN IF NOT EXISTS extracted_audio_key TEXT NOT NULL DEFAULT '';
ALTER TABLE posts ADD COLUMN IF NOT EXISTS transcript_text TEXT NOT NULL DEFAULT '';
ALTER TABLE posts ADD COLUMN IF NOT EXISTS topics_json TEXT NOT NULL DEFAULT '[]';
-- Internal-only fields: never returned to end-user API payloads.
ALTER TABLE posts ADD COLUMN IF NOT EXISTS moderation_status TEXT NOT NULL DEFAULT 'approved'
    CHECK (moderation_status IN ('approved', 'pending', 'review_flagged', 'blocked'));
ALTER TABLE posts ADD COLUMN IF NOT EXISTS moderation_reason TEXT NOT NULL DEFAULT '';
ALTER TABLE posts ADD COLUMN IF NOT EXISTS review_flagged BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE posts ADD COLUMN IF NOT EXISTS moderation_updated_at_ms BIGINT NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_posts_moderation_queue
    ON posts(moderation_status, created_at_ms DESC)
    WHERE moderation_status IN ('pending', 'review_flagged');

-- 2. Chunked resumable upload sessions (idempotent background upload queue)
CREATE TABLE IF NOT EXISTS post_upload_sessions (
    upload_id            TEXT PRIMARY KEY,
    owner_user_id        TEXT NOT NULL,
    client_op_id         TEXT NOT NULL,
    mode                 TEXT NOT NULL CHECK (mode IN ('text', 'photos', 'video')),
    media_kind           TEXT NOT NULL CHECK (media_kind IN ('photo', 'video', 'thumbnail')),
    expected_total_bytes BIGINT NOT NULL CHECK (expected_total_bytes > 0 AND expected_total_bytes <= 209715200),
    chunk_size_bytes     INTEGER NOT NULL CHECK (chunk_size_bytes >= 65536 AND chunk_size_bytes <= 8388608),
    total_chunks         INTEGER NOT NULL CHECK (total_chunks >= 1 AND total_chunks <= 512),
    received_chunks      INTEGER NOT NULL DEFAULT 0,
    mime_type            TEXT NOT NULL DEFAULT '',
    sha256_expected      TEXT NOT NULL DEFAULT '',
    stage                TEXT NOT NULL DEFAULT 'uploading'
        CHECK (stage IN ('uploading', 'processing', 'publishing', 'ready', 'duplicate_found', 'blocked', 'failed', 'cancelled')),
    result_media_id      TEXT NOT NULL DEFAULT '',
    result_post_id       TEXT NOT NULL DEFAULT '',
    duplicate_claim_id   TEXT NOT NULL DEFAULT '',
    error_message        TEXT NOT NULL DEFAULT '',
    expires_at_ms        BIGINT NOT NULL,
    created_at_ms        BIGINT NOT NULL,
    updated_at_ms        BIGINT NOT NULL,
    UNIQUE (owner_user_id, client_op_id, media_kind)
);

CREATE INDEX IF NOT EXISTS idx_post_upload_sessions_owner
    ON post_upload_sessions(owner_user_id, updated_at_ms DESC);

ALTER TABLE post_upload_sessions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS post_upload_sessions_owner_select ON post_upload_sessions;
CREATE POLICY post_upload_sessions_owner_select ON post_upload_sessions
    FOR SELECT
    USING (owner_user_id = current_setting('app.current_user_id', true));

DROP POLICY IF EXISTS post_upload_sessions_owner_insert ON post_upload_sessions;
CREATE POLICY post_upload_sessions_owner_insert ON post_upload_sessions
    FOR INSERT
    WITH CHECK (owner_user_id = current_setting('app.current_user_id', true));

DROP POLICY IF EXISTS post_upload_sessions_owner_update ON post_upload_sessions;
CREATE POLICY post_upload_sessions_owner_update ON post_upload_sessions
    FOR UPDATE
    USING (owner_user_id = current_setting('app.current_user_id', true))
    WITH CHECK (owner_user_id = current_setting('app.current_user_id', true));

DROP POLICY IF EXISTS post_upload_sessions_owner_delete ON post_upload_sessions;
CREATE POLICY post_upload_sessions_owner_delete ON post_upload_sessions
    FOR DELETE
    USING (owner_user_id = current_setting('app.current_user_id', true));

-- 3. Individual uploaded chunk tracking
CREATE TABLE IF NOT EXISTS post_upload_chunks (
    upload_id      TEXT NOT NULL REFERENCES post_upload_sessions(upload_id) ON DELETE CASCADE,
    chunk_index    INTEGER NOT NULL CHECK (chunk_index >= 0),
    owner_user_id  TEXT NOT NULL,
    byte_size      INTEGER NOT NULL CHECK (byte_size > 0),
    sha256_hex     TEXT NOT NULL,
    storage_key    TEXT NOT NULL,
    created_at_ms  BIGINT NOT NULL,
    PRIMARY KEY (upload_id, chunk_index)
);

ALTER TABLE post_upload_chunks ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS post_upload_chunks_owner_all ON post_upload_chunks;
CREATE POLICY post_upload_chunks_owner_all ON post_upload_chunks
    FOR ALL
    USING (owner_user_id = current_setting('app.current_user_id', true))
    WITH CHECK (owner_user_id = current_setting('app.current_user_id', true));

-- 4. Isolated background media processing jobs
CREATE TABLE IF NOT EXISTS media_processing_jobs (
    job_id          TEXT PRIMARY KEY,
    upload_id       TEXT NOT NULL DEFAULT '',
    post_id         TEXT NOT NULL DEFAULT '',
    owner_user_id   TEXT NOT NULL,
    media_id        TEXT NOT NULL,
    media_kind      TEXT NOT NULL CHECK (media_kind IN ('photo', 'video', 'text')),
    state           TEXT NOT NULL DEFAULT 'queued'
        CHECK (state IN ('queued', 'running', 'completed', 'duplicate_found', 'blocked', 'failed')),
    attempt_count   INTEGER NOT NULL DEFAULT 0,
    max_attempts    INTEGER NOT NULL DEFAULT 3,
    timeout_ms      INTEGER NOT NULL DEFAULT 180000,
    sandbox_dir     TEXT NOT NULL DEFAULT '',
    last_error      TEXT NOT NULL DEFAULT '',
    created_at_ms   BIGINT NOT NULL,
    updated_at_ms   BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_media_processing_jobs_state
    ON media_processing_jobs(state, created_at_ms ASC);

ALTER TABLE media_processing_jobs ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS media_processing_jobs_owner_select ON media_processing_jobs;
CREATE POLICY media_processing_jobs_owner_select ON media_processing_jobs
    FOR SELECT
    USING (owner_user_id = current_setting('app.current_user_id', true));

-- 5. Extracted audio assets (split from video, stored for reuse & remuxing)
CREATE TABLE IF NOT EXISTS media_audio_assets (
    audio_id           TEXT PRIMARY KEY,
    owner_user_id      TEXT NOT NULL,
    source_media_id    TEXT NOT NULL,
    post_id            TEXT NOT NULL DEFAULT '',
    storage_object_key TEXT NOT NULL,
    codec              TEXT NOT NULL DEFAULT 'aac',
    duration_ms        BIGINT NOT NULL DEFAULT 0,
    byte_size          BIGINT NOT NULL DEFAULT 0,
    sha256_hex         TEXT NOT NULL DEFAULT '',
    created_at_ms      BIGINT NOT NULL
);

ALTER TABLE media_audio_assets ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS media_audio_assets_owner_select ON media_audio_assets;
CREATE POLICY media_audio_assets_owner_select ON media_audio_assets
    FOR SELECT
    USING (owner_user_id = current_setting('app.current_user_id', true));

-- 6. Multi-quality video renditions capped at source resolution
CREATE TABLE IF NOT EXISTS media_video_renditions (
    rendition_id       TEXT PRIMARY KEY,
    media_id           TEXT NOT NULL,
    post_id            TEXT NOT NULL DEFAULT '',
    owner_user_id      TEXT NOT NULL,
    quality_label      TEXT NOT NULL,
    width              INTEGER NOT NULL,
    height             INTEGER NOT NULL,
    bitrate_kbps       INTEGER NOT NULL,
    storage_object_key TEXT NOT NULL,
    byte_size          BIGINT NOT NULL DEFAULT 0,
    created_at_ms      BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_media_video_renditions_media
    ON media_video_renditions(media_id, height DESC);

ALTER TABLE media_video_renditions ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS media_video_renditions_owner_select ON media_video_renditions;
CREATE POLICY media_video_renditions_owner_select ON media_video_renditions
    FOR SELECT
    USING (owner_user_id = current_setting('app.current_user_id', true));

-- 7. Deterministic per-photo & per-frame video perceptual fingerprints
CREATE TABLE IF NOT EXISTS content_fingerprints (
    fingerprint_id TEXT PRIMARY KEY,
    media_id       TEXT NOT NULL,
    post_id        TEXT NOT NULL DEFAULT '',
    owner_user_id  TEXT NOT NULL,
    media_kind     TEXT NOT NULL CHECK (media_kind IN ('photo', 'video_frame')),
    frame_index    INTEGER NOT NULL DEFAULT 0,
    timestamp_ms   BIGINT NOT NULL DEFAULT 0,
    dhash_hex      TEXT NOT NULL,
    sha256_hex     TEXT NOT NULL,
    content_id     TEXT NOT NULL,
    created_at_ms  BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_content_fingerprints_dhash
    ON content_fingerprints(dhash_hex);
CREATE INDEX IF NOT EXISTS idx_content_fingerprints_sha256
    ON content_fingerprints(sha256_hex);
CREATE INDEX IF NOT EXISTS idx_content_fingerprints_content_id
    ON content_fingerprints(content_id);

ALTER TABLE content_fingerprints ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS content_fingerprints_owner_select ON content_fingerprints;
CREATE POLICY content_fingerprints_owner_select ON content_fingerprints
    FOR SELECT
    USING (owner_user_id = current_setting('app.current_user_id', true));

-- 8. Verified cross-user duplicate claims (powers Remove / Appeal / Post anyway modal)
CREATE TABLE IF NOT EXISTS duplicate_content_claims (
    claim_id             TEXT PRIMARY KEY,
    upload_id            TEXT NOT NULL DEFAULT '',
    uploader_user_id     TEXT NOT NULL,
    original_post_id     TEXT NOT NULL,
    original_media_id    TEXT NOT NULL DEFAULT '',
    original_owner_id    TEXT NOT NULL,
    match_kind           TEXT NOT NULL CHECK (match_kind IN ('exact', 'near_match')),
    similarity_pct       REAL NOT NULL CHECK (similarity_pct >= 0 AND similarity_pct <= 100),
    matched_frame_index  INTEGER NOT NULL DEFAULT 0,
    min_hamming_distance INTEGER NOT NULL DEFAULT 0,
    user_action          TEXT NOT NULL DEFAULT 'pending'
        CHECK (user_action IN ('pending', 'removed', 'appealed', 'posted_anyway')),
    created_at_ms        BIGINT NOT NULL,
    updated_at_ms        BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_duplicate_claims_uploader
    ON duplicate_content_claims(uploader_user_id, created_at_ms DESC);

ALTER TABLE duplicate_content_claims ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS duplicate_claims_uploader_select ON duplicate_content_claims;
CREATE POLICY duplicate_claims_uploader_select ON duplicate_content_claims
    FOR SELECT
    USING (uploader_user_id = current_setting('app.current_user_id', true));

DROP POLICY IF EXISTS duplicate_claims_uploader_update ON duplicate_content_claims;
CREATE POLICY duplicate_claims_uploader_update ON duplicate_content_claims
    FOR UPDATE
    USING (uploader_user_id = current_setting('app.current_user_id', true))
    WITH CHECK (uploader_user_id = current_setting('app.current_user_id', true));

-- 9. Whisper transcripts & extracted topics for recommendations
CREATE TABLE IF NOT EXISTS post_transcripts (
    post_id         TEXT PRIMARY KEY,
    media_id        TEXT NOT NULL,
    owner_user_id   TEXT NOT NULL,
    language_code   TEXT NOT NULL DEFAULT '',
    transcript_text TEXT NOT NULL DEFAULT '',
    source_engine   TEXT NOT NULL DEFAULT 'whisper',
    created_at_ms   BIGINT NOT NULL
);

ALTER TABLE post_transcripts ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS post_transcripts_owner_select ON post_transcripts;
CREATE POLICY post_transcripts_owner_select ON post_transcripts
    FOR SELECT
    USING (owner_user_id = current_setting('app.current_user_id', true));

CREATE TABLE IF NOT EXISTS post_topics (
    post_id       TEXT NOT NULL,
    topic         TEXT NOT NULL,
    weight        REAL NOT NULL DEFAULT 1.0,
    source        TEXT NOT NULL DEFAULT 'auto',
    created_at_ms BIGINT NOT NULL,
    PRIMARY KEY (post_id, topic)
);

CREATE INDEX IF NOT EXISTS idx_post_topics_topic_weight
    ON post_topics(topic, weight DESC);

ALTER TABLE post_topics ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS post_topics_public_read ON post_topics;
CREATE POLICY post_topics_public_read ON post_topics
    FOR SELECT
    USING (true);

-- 10. Hidden internal AI moderation records (NO client SELECT policy!)
CREATE TABLE IF NOT EXISTS post_moderation_records (
    record_id             TEXT PRIMARY KEY,
    post_id               TEXT NOT NULL DEFAULT '',
    media_id              TEXT NOT NULL DEFAULT '',
    owner_user_id         TEXT NOT NULL,
    provider              TEXT NOT NULL DEFAULT 'openai_omni_moderation',
    model_name            TEXT NOT NULL DEFAULT 'omni-moderation-latest',
    internal_status       TEXT NOT NULL
        CHECK (internal_status IN ('approved', 'pending', 'review_flagged', 'blocked')),
    flagged               BOOLEAN NOT NULL DEFAULT FALSE,
    illegal_content       BOOLEAN NOT NULL DEFAULT FALSE,
    categories_json       TEXT NOT NULL DEFAULT '{}',
    scores_json           TEXT NOT NULL DEFAULT '{}',
    profanity_filtered    BOOLEAN NOT NULL DEFAULT FALSE,
    sampled_frames_count  INTEGER NOT NULL DEFAULT 0,
    attempt_count         INTEGER NOT NULL DEFAULT 1,
    error_message         TEXT NOT NULL DEFAULT '',
    created_at_ms         BIGINT NOT NULL,
    updated_at_ms         BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_post_moderation_records_status
    ON post_moderation_records(internal_status, updated_at_ms ASC);

ALTER TABLE post_moderation_records ENABLE ROW LEVEL SECURITY;
-- Intentionally deny all non-service-role client access so hidden pending/flagged states never leak.

-- 11. Content ownership / illegal-block appeals & immutable audit log
CREATE TABLE IF NOT EXISTS content_appeals (
    appeal_id          TEXT PRIMARY KEY,
    user_id            TEXT NOT NULL,
    claim_id           TEXT NOT NULL DEFAULT '',
    post_id            TEXT NOT NULL DEFAULT '',
    media_id           TEXT NOT NULL DEFAULT '',
    appeal_kind        TEXT NOT NULL CHECK (appeal_kind IN ('duplicate_ownership', 'moderation_block')),
    explanation        TEXT NOT NULL DEFAULT '',
    status             TEXT NOT NULL DEFAULT 'pending_review'
        CHECK (status IN ('pending_review', 'approved', 'rejected')),
    decision_note      TEXT NOT NULL DEFAULT '',
    created_at_ms      BIGINT NOT NULL,
    updated_at_ms      BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_content_appeals_user
    ON content_appeals(user_id, created_at_ms DESC);

ALTER TABLE content_appeals ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS content_appeals_user_select ON content_appeals;
CREATE POLICY content_appeals_user_select ON content_appeals
    FOR SELECT
    USING (user_id = current_setting('app.current_user_id', true));

DROP POLICY IF EXISTS content_appeals_user_insert ON content_appeals;
CREATE POLICY content_appeals_user_insert ON content_appeals
    FOR INSERT
    WITH CHECK (user_id = current_setting('app.current_user_id', true));

CREATE TABLE IF NOT EXISTS content_moderation_audit_logs (
    audit_id      TEXT PRIMARY KEY,
    actor_user_id TEXT NOT NULL,
    action        TEXT NOT NULL,
    target_id     TEXT NOT NULL,
    detail_json   TEXT NOT NULL DEFAULT '{}',
    created_at_ms BIGINT NOT NULL
);

ALTER TABLE content_moderation_audit_logs ENABLE ROW LEVEL SECURITY;
-- Intentionally service-role only (immutable server audit trail).
