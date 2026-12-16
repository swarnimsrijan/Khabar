# Khabar architecture

**Status:** accepted for the MVP, revisited per ADR in [`docs/adr`](../adr).

Khabar is a personalized news intelligence product. For every story it answers:
what happened, why, what happened before that explains it, who and what is
connected, what the plausible implications are, and why this user should care.
Reported facts, analysis and forecasts are always labelled separately, and every
generated claim links to its sources.

## 1. Stack

| Area | Choice | ADR |
|---|---|---|
| Services | Java 21, Spring Boot 4.2, Spring Cloud 2026.0, microservices | [0001](../adr/0001-microservices-with-service-registry.md) |
| Concurrency | Virtual threads everywhere, bounded resources | [0002](../adr/0002-virtual-threads-and-bounded-resources.md) |
| Discovery / config / edge | Eureka, Spring Cloud Config (native), Spring Cloud Gateway (WebMVC) | [0001](../adr/0001-microservices-with-service-registry.md) |
| Data | PostgreSQL + pgvector + pg_trgm, schema per service; Valkey cache | [0003](../adr/0003-postgres-pgvector-schema-per-service.md) |
| Web | Vue 3 + TypeScript + Vite | [0004](../adr/0004-vue-web-and-flutter-mobile.md) |
| Mobile | Flutter | [0004](../adr/0004-vue-web-and-flutter-mobile.md) |
| Messaging | Apache Kafka (KRaft, no ZooKeeper): topics per pipeline stage, dead-letter topics | [0005](../adr/0005-open-source-platform.md) |
| Object storage | SeaweedFS (S3-compatible, Apache-2.0) for raw and normalized article payloads | [0005](../adr/0005-open-source-platform.md) |
| Identity | Keycloak (OIDC + PKCE), JWT checked at the gateway and in services | planned |
| Containers / runtime | Docker images; Docker Compose locally; Kubernetes + Istio (mTLS, retries, traffic policy) for clusters; Helm charts | [0005](../adr/0005-open-source-platform.md) |
| Observability | OpenTelemetry, Prometheus, Grafana, Loki, Tempo | [0005](../adr/0005-open-source-platform.md) |
| AI | Provider interface; open-weight local models first (e.g. via Ollama) | open |
| CI | Jenkins with the existing shared library, or GitHub Actions for PR checks | open |

**Open source first.** Every runtime component is open source and self-hostable; no managed
cloud service (SQS, SNS, S3, RDS, Cognito, ...) is required. Any cloud or bare VM that runs
containers can host Khabar.

## 2. System view

```mermaid
flowchart TB
    WEB[Vue web app] --> GW
    MOB[Flutter app] --> GW
    GW[api-gateway :8080] -->|lb://| ART[article-service]
    GW -->|lb://| SRC[source-service]
    GW -->|lb://| FEED[feed-service]
    GW -->|lb://| USR[user-service]

    REG[(service-registry\nEureka :8761)]
    CFG[(config-server :8888)]
    GW -.registers / discovers.-> REG
    ART -.-> REG
    SRC -.-> REG
    FEED -.-> REG
    USR -.-> REG
    ART -.config.-> CFG
    GW -.config.-> CFG

    SRC -->|article.fetched| K[[Kafka]]
    K --> ART
    ART -->|story.updated| K
    K --> ENR[enrichment-service]
    ENR -->|story.enriched| K
    K --> FEED
    ART --> OBJ[(SeaweedFS\nS3 API)]

    ART --> PG[(PostgreSQL + pgvector)]
    SRC --> PG
    FEED --> PG
    USR --> PG
    FEED --> VK[(Valkey)]
    ART --> VK
    KC[Keycloak] -.JWT.-> GW
```

Solid boxes beyond `api-gateway` and `article-service` are planned; see the roadmap below.

## 3. Services

| Service | Owns | Status |
|---|---|---|
| `service-registry` | Service instances (Eureka) | done |
| `config-server` | Non-secret shared/per-service settings | done |
| `api-gateway` | Routing, request ids, timeouts; later JWT validation, rate limits, CORS | done |
| `article-service` | Articles, versions, story clusters, embeddings, entities (`article` schema) | articles + ingest; stories planned |
| `source-service` | Publishers, feeds, polling schedule, fetch history (`source` schema) | planned |
| `enrichment-service` | Summaries, historical context, implications, provenance (`enrichment` schema) | planned |
| `user-service` | Profiles, interests, feedback, data export and deletion (`users` schema) | planned |
| `feed-service` | Ranking and personalized feed pages (`feed` schema, Valkey cache) | planned |

Rules every service follows:

- Depends on `libs/platform`; deny by default; only `/livez` and `/readyz` public on the main port.
- Metrics on a separate management port (main + 1000), never published.
- Binds to `127.0.0.1` by default; only the gateway is ever exposed, and only on purpose.
- Owns its schema; no service reads another service's tables. Cross-service data
  goes through an API call or an event.
- Calls other services by logical name (`lb://name`), with timeouts.
- Secrets only from the environment (`.env` locally); the config server holds non-secrets.

## 4. Ingestion and intelligence pipeline

```mermaid
flowchart TD
    A[Scheduled poll per feed] --> B[Fetch permitted metadata/content\nSSRF guard, per-source rate limit]
    B --> C[Normalize]
    C --> D[Canonical URL + content hash]
    D --> E{Duplicate?}
    E -->|yes| F[Attach to existing story]
    E -->|no| G[Store article + version]
    F --> H[Story clustering\nentities, time, title + embedding similarity]
    G --> H
    H --> I[Entity and topic extraction]
    I --> J[Historical context retrieval\nfull text + vector + time]
    J --> K[Summary and implications from an evidence pack]
    K --> L[Validate: every claim cites sources]
    L --> M[Publish story]
    M --> N[Refresh personalized feeds]
```

- Sources in order of preference: publisher APIs and licensed feeds, RSS/Atom where permitted,
  open data, and crawling only where terms, robots rules and law allow. Store metadata, canonical
  URLs and permitted excerpts; link to the publisher.
- Fetching uses `BoundedExecutor`: one virtual thread per feed, a global cap, a per-source rate
  limit and a per-request deadline. One failing publisher never blocks the others.
- Stages talk through **Kafka topics** (`source.poll`, `article.fetched`, `article.normalized`,
  `story.updated`, `story.enriched`, `feed.refresh`). Keys keep related events ordered
  (source id for fetches, story id afterwards); consumer groups scale each stage by adding
  instances, up to the partition count.
- Delivery is at-least-once, so every consumer is idempotent (dedupe on event id / content hash).
  Retries use bounded backoff; poison messages go to a `<topic>.dlt` dead-letter topic.
- Consumers run on virtual threads with a bounded number of in-flight records per instance;
  expensive AI calls have their own concurrency limit.
- Enrichment is cached per story version, not per user; personalization happens at presentation.

## 5. AI quality rules

- The model works from an evidence pack (retrieved articles), never as the source of truth.
- Structured, validated output (summary, what happened, dated historical context, implications
  with time horizon, assumptions and uncertainties, confidence). Unsupported claims are rejected.
- Article text is untrusted input: it cannot change instructions or tool permissions.
- Record model, prompt version, retrieval references and timestamp for every generation.
- Provider interfaces: `SummarizationProvider`, `EmbeddingProvider`, `EntityExtractionProvider`,
  `ClassificationProvider`.

## 6. Personalization

Explicit interests and feedback first, no opaque behavioural profiling. Starting score
(weights are hypotheses to tune):

```text
score = 0.30 topic + 0.25 entity + 0.20 freshness + 0.15 source quality + 0.10 feedback
```

with diversity constraints so one story or topic cannot fill a page. Cache keys always include the
user and the preference version.

## 7. API conventions

- REST under `/v1`, OpenAPI per service, typed clients generated for TypeScript and Dart.
- Cursor pagination for feeds; stable ids; publication and event time kept separate; source
  attribution on every item.
- Every request carries an `X-Request-Id` end to end.

## 8. Performance targets (to validate with load tests)

| Metric | Target |
|---|---:|
| Cached feed p95 | < 200 ms |
| Uncached feed p95 | < 500 ms |
| Article detail p95 | < 300 ms |
| Error rate under expected load | < 1% |

No concurrency figure is claimed until it has been measured.

## 9. Security and privacy

TLS outside; internal services private; least-privilege credentials per service; secrets in the
environment or a secret manager; encryption at rest; account deletion and data export; SSRF
protection on ingestion (allowlists, block private and link-local ranges, check redirects);
prompt-injection-safe enrichment; no article bodies, tokens or personal data in logs.

## 10. Testing strategy

| Level | Where | What |
|---|---|---|
| Unit | each module, `src/test` | Pure logic, filters, executors |
| Service | each service, Testcontainers | One service with real Postgres/Valkey; stubs for neighbours |
| Integration | `services/integration-tests` | Registry, config, gateway and services started together; routing, auth, request ids end to end |
| Web | `apps/web` | Vitest component tests, type check, production build |
| CI | GitHub Actions | All of the above on every PR |

## 11. Roadmap

1. Platform: registry, config, gateway, article-service skeleton, integration tests, CI.
2. Web and mobile scaffolds (Vue, Flutter) talking to the gateway.
3. Identity: Keycloak, JWT at the gateway, user-service.
4. source-service: feed registry and RSS ingestion with SSRF guard.
5. article-service: normalization, deduplication, story clustering.
6. enrichment-service: evidence-pack summaries, timelines, implications.
7. feed-service: ranking and personalized feeds.
8. Kafka in the local stack and the first event-driven stage (source-service to article-service).
9. Containers for every service, Docker Compose for the full stack, observability (Prometheus,
   Grafana, Loki, Tempo).
10. Kubernetes manifests / Helm charts with Istio (mTLS between services, retries, timeouts).

**First end-to-end milestone:** a user follows a company or topic; Khabar ingests permitted news
from several sources, groups coverage of the same event, generates a cited summary, retrieves
earlier relevant events, and shows a timeline with clearly labelled possible implications.

## 12. Not building yet

A separate vector database, OpenSearch, a GPU cluster, stream processing frameworks (Kafka Streams,
Flink) beyond plain consumers, a custom ML ranking platform, a graph database, multiple databases
for the same data.
