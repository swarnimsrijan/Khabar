-- One row per canonical article URL. Only metadata and the publisher's own
-- short excerpt are stored; the full text stays with the publisher (we link to it).
CREATE TABLE article (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    url          TEXT        NOT NULL CHECK (length(url) <= 2048),
    -- sha256 of the canonical URL: the dedupe key, fixed size whatever the URL length.
    url_hash     BYTEA       NOT NULL UNIQUE CHECK (length(url_hash) = 32),
    title        TEXT        NOT NULL CHECK (length(title) BETWEEN 1 AND 500),
    summary      TEXT        CHECK (length(summary) <= 2000),
    source_name  TEXT        NOT NULL CHECK (length(source_name) BETWEEN 1 AND 200),
    language     TEXT        CHECK (language ~ '^[a-z]{2,3}(-[A-Za-z0-9]{2,8})*$'),
    published_at TIMESTAMPTZ NOT NULL,
    fetched_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Newest first, keyset pagination on (published_at, id).
CREATE INDEX article_published_idx ON article (published_at DESC, id DESC);
-- Fuzzy title matching for near-duplicate detection and search.
CREATE INDEX article_title_trgm_idx ON article USING gin (title gin_trgm_ops);
