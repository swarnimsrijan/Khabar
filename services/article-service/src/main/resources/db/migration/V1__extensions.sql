-- Extensions live in public so every service schema can use them.
-- pgvector: embeddings for semantic retrieval of related coverage.
CREATE EXTENSION IF NOT EXISTS vector SCHEMA public;
-- pg_trgm: fuzzy title matching for deduplication and search.
CREATE EXTENSION IF NOT EXISTS pg_trgm SCHEMA public;
