# 0003: PostgreSQL + pgvector, schema per service

**Status:** Accepted (2026-12-16)

## Context
Historical context needs relational queries (entities, dates), full-text search, fuzzy title
matching and semantic similarity. Running a separate search engine and vector database early
adds operational load before it is needed.

## Decision
- PostgreSQL 18 with `pgvector` (embeddings) and `pg_trgm` (fuzzy matching), installed in
  `public`. Image `pgvector/pgvector:1.0.0-pg18`.
- Each service owns a schema (`article`, `source`, …) migrated by its own Flyway history.
  Locally they share one server; moving a service to its own database is a configuration change.
- Valkey (Redis protocol) for caches, rate-limit counters and short-lived locks.

## Consequences
- One database technology to operate, back up and tune.
- No cross-schema joins between services; cross-service data goes through APIs or events.
- Revisit with OpenSearch or a dedicated vector store only when measured search load or
  relevance needs justify it.
