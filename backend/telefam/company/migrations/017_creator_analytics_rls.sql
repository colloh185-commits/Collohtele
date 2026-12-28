-- Telefam Migration 017: Server-Authoritative Creator Analytics with Forced RLS
-- Enforces strict owner-only access keyed to telefam.current_user_id.

CREATE TABLE IF NOT EXISTS creator_analytics_events (
    event_id        BIGSERIAL PRIMARY KEY,
    owner_user_id   TEXT        NOT NULL,
    viewer_user_id  TEXT        NOT NULL,
    post_id         TEXT        NOT NULL DEFAULT '',
    event_type      TEXT        NOT NULL CHECK (event_type IN ('view','watch','like','comment','share','save','repost','follow','unfollow')),
    source          TEXT        NOT NULL DEFAULT 'for_you' CHECK (source IN ('for_you','following','search','profile','shared_link')),
    watch_ms        BIGINT      NOT NULL DEFAULT 0 CHECK (watch_ms >= 0),
    duration_ms     BIGINT      NOT NULL DEFAULT 0 CHECK (duration_ms >= 0),
    day_utc         DATE        NOT NULL,
    created_at_ms   BIGINT      NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_creator_events_owner_day
    ON creator_analytics_events (owner_user_id, day_utc DESC);
CREATE INDEX IF NOT EXISTS idx_creator_events_owner_post_day
    ON creator_analytics_events (owner_user_id, post_id, day_utc DESC);

CREATE TABLE IF NOT EXISTS creator_daily_unique_reach (
    owner_user_id   TEXT NOT NULL,
    post_id         TEXT NOT NULL,
    viewer_user_id  TEXT NOT NULL,
    day_utc         DATE NOT NULL,
    source          TEXT NOT NULL DEFAULT 'for_you',
    PRIMARY KEY (owner_user_id, post_id, viewer_user_id, day_utc)
);

CREATE TABLE IF NOT EXISTS creator_daily_metrics (
    owner_user_id   TEXT   NOT NULL,
    day_utc         DATE   NOT NULL,
    views           BIGINT NOT NULL DEFAULT 0,
    unique_reach    BIGINT NOT NULL DEFAULT 0,
    likes           BIGINT NOT NULL DEFAULT 0,
    comments        BIGINT NOT NULL DEFAULT 0,
    shares          BIGINT NOT NULL DEFAULT 0,
    saves           BIGINT NOT NULL DEFAULT 0,
    reposts         BIGINT NOT NULL DEFAULT 0,
    follows_gained  BIGINT NOT NULL DEFAULT 0,
    follows_lost    BIGINT NOT NULL DEFAULT 0,
    watch_ms_total  BIGINT NOT NULL DEFAULT 0,
    watch_samples   BIGINT NOT NULL DEFAULT 0,
    completed_views BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (owner_user_id, day_utc)
);

CREATE TABLE IF NOT EXISTS post_daily_metrics (
    owner_user_id   TEXT   NOT NULL,
    post_id         TEXT   NOT NULL,
    day_utc         DATE   NOT NULL,
    views           BIGINT NOT NULL DEFAULT 0,
    unique_reach    BIGINT NOT NULL DEFAULT 0,
    likes           BIGINT NOT NULL DEFAULT 0,
    comments        BIGINT NOT NULL DEFAULT 0,
    shares          BIGINT NOT NULL DEFAULT 0,
    saves           BIGINT NOT NULL DEFAULT 0,
    reposts         BIGINT NOT NULL DEFAULT 0,
    watch_ms_total  BIGINT NOT NULL DEFAULT 0,
    watch_samples   BIGINT NOT NULL DEFAULT 0,
    completed_views BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (owner_user_id, post_id, day_utc)
);

ALTER TABLE creator_analytics_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE creator_analytics_events FORCE ROW LEVEL SECURITY;
CREATE POLICY creator_analytics_events_owner_only ON creator_analytics_events
    USING (owner_user_id = current_setting('telefam.current_user_id', TRUE))
    WITH CHECK (owner_user_id = current_setting('telefam.current_user_id', TRUE));

ALTER TABLE creator_daily_unique_reach ENABLE ROW LEVEL SECURITY;
ALTER TABLE creator_daily_unique_reach FORCE ROW LEVEL SECURITY;
CREATE POLICY creator_daily_unique_reach_owner_only ON creator_daily_unique_reach
    USING (owner_user_id = current_setting('telefam.current_user_id', TRUE))
    WITH CHECK (owner_user_id = current_setting('telefam.current_user_id', TRUE));

ALTER TABLE creator_daily_metrics ENABLE ROW LEVEL SECURITY;
ALTER TABLE creator_daily_metrics FORCE ROW LEVEL SECURITY;
CREATE POLICY creator_daily_metrics_owner_only ON creator_daily_metrics
    USING (owner_user_id = current_setting('telefam.current_user_id', TRUE))
    WITH CHECK (owner_user_id = current_setting('telefam.current_user_id', TRUE));

ALTER TABLE post_daily_metrics ENABLE ROW LEVEL SECURITY;
ALTER TABLE post_daily_metrics FORCE ROW LEVEL SECURITY;
CREATE POLICY post_daily_metrics_owner_only ON post_daily_metrics
    USING (owner_user_id = current_setting('telefam.current_user_id', TRUE))
    WITH CHECK (owner_user_id = current_setting('telefam.current_user_id', TRUE));
