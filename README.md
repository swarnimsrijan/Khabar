# Khabar

Personalized news intelligence: what happened, why, what came before, who is
connected, and what it might mean for you. Every claim links to its sources;
reported facts, analysis and forecasts are labelled separately.

## Layout

| Path | What |
|---|---|
| `services/` | Java 21 microservices (Spring Boot 4.2, Spring Cloud 2026.0), one Gradle multi-project build |
| `services/libs/platform` | Shared library: bounded virtual-thread concurrency, deny-by-default security, request ids |
| `services/integration-tests` | End-to-end tests that start every service together (`./gradlew integrationTest`) |
| `services/compose.stack.yaml` | The whole platform in containers (only the gateway is published) |
| `apps/web` | Vue 3 + TypeScript web app: personalized briefing feed ([README](apps/web/README.md)) |
| `apps/mobile` | Flutter app for Android and iOS (in progress) |
| `docs/` | [Architecture](docs/architecture/README.md) and [decision records](docs/adr/README.md) |
| `Jenkinsfile`, `ci/` | Jenkins pipeline on the shared library ([CI](ci/README.md)) |

### Services

| Service | Port (local) | Role |
|---|---|---|
| `service-registry` | 8761 | Eureka registry; services register and discover each other by name |
| `config-server` | 8888 | Central non-secret configuration (native profile, baked into the image) |
| `api-gateway` | 8080 | Single entry point for clients; routes `/v1/**` to services through the registry |
| `article-service` | 8101 | Articles: public `GET /v1/articles` (newest first, cursor pages) and `/v1/articles/{id}`, the app feed `GET /v1/feed`; deduplicating ingest for source-service (PostgreSQL + pgvector, Valkey) |

Each service exposes `/livez` and `/readyz` on its main port; metrics are on a
separate management port (main port + 1000, e.g. 9101) that is never published.
Everything binds to `127.0.0.1` by default.

## Concurrency model

- Every request and background task runs on a **virtual thread**
  (`spring.threads.virtual.enabled=true`), so blocking I/O is cheap.
- What those threads wait on is **bounded**: database pools, statement
  timeouts, HTTP connect/read timeouts, and `BoundedExecutor` for fan-out work
  (for example polling many feeds) with a per-task deadline.
- Services are stateless; scale them by running more instances. They register
  with Eureka and the gateway load-balances across instances.

## Run locally

Needs JDK 21+ and Docker (Colima on macOS: `colima start --memory 6`).

```sh
cd services
cp .env.example .env        # replace every change-me (openssl rand -hex 24)
./gradlew test              # unit and service tests, all modules (Testcontainers needs Docker)
./gradlew integrationTest   # starts every service from its jar and tests them together (~1 min)

./gradlew :service-registry:bootRun   # terminal 1
./gradlew :config-server:bootRun      # terminal 2
./gradlew :article-service:bootRun    # terminal 3 (starts compose.yaml)
./gradlew :api-gateway:bootRun        # terminal 4
```

### Whole stack in containers

```sh
cd services
./gradlew bootJar
docker-compose -f compose.stack.yaml up -d --build   # only the gateway is published: http://127.0.0.1:8080
docker-compose -f compose.stack.yaml down             # add -v to also delete the database volume
```

With `bootRun`, the Eureka dashboard is http://127.0.0.1:8761 (user `khabar`, `EUREKA_PASSWORD`).

### Error reporting (Sentry SDK → self-hosted GlitchTip)

Every service carries the Sentry SDK through `libs/platform`. It stays off until `SENTRY_DSN` is set.
Before an event leaves a service it is scrubbed: only `accept`, `content-type`, `user-agent` and
`x-request-id` headers are kept; query strings are dropped from the request, from URLs in exception
messages and from HTTP breadcrumbs; cookies, bodies and user data are removed. Each event is tagged
with `request_id`.

```sh
cd services   # GLITCHTIP_DB_PASSWORD and GLITCHTIP_SECRET_KEY in .env
docker-compose -f compose.stack.yaml -f compose.errors.yaml up -d --build   # GlitchTip: http://127.0.0.1:8000
docker-compose -f compose.stack.yaml -f compose.errors.yaml exec glitchtip ./manage.py createsuperuser
# create an organization and project in the UI, then put its DSN (host glitchtip:8000) in SENTRY_DSN and re-run up
### Web app

```sh
cd apps/web
npm install
npm run dev        # http://127.0.0.1:5173, proxies /v1 to the gateway on 127.0.0.1:8080
```

## Adding a service

Create `services/<name>/build.gradle.kts` (it is picked up automatically),
depend on `project(":libs:platform")`, add the Eureka and config clients, give
it its own port and database schema, and add a gateway route.
