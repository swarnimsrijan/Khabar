# 0001: Microservices with a service registry, config server and gateway

**Status:** Accepted (2026-12-16)

## Context
The product has workloads with very different scaling profiles: interactive reads (feeds,
articles), bursty ingestion of many publishers, and slow, expensive AI enrichment. The owner
chose a microservice architecture so each can be deployed and scaled on its own.

## Decision
- Java services on Spring Boot 4.2 and Spring Cloud 2026.0 in one Gradle multi-project build
  (`services/`), sharing `libs/platform`.
- **Eureka** (`service-registry`) for registration and discovery, with basic auth.
- **Spring Cloud Config** (`config-server`, native profile) for non-secret settings; clients import
  it optionally so they start without it.
- **Spring Cloud Gateway Server WebMVC** (`api-gateway`) as the only client entry point; routes use
  logical names (`lb://service`) with client-side load balancing.
- A service is split out along a data and scaling boundary, owns its schema, and never reads
  another service's tables.

## Consequences
- More moving parts than a monolith: network calls need timeouts, request ids and (later) tracing;
  integration tests must start several services together.
- Services scale independently by running more instances; the gateway balances across them.
- Eureka and the config server are infrastructure to run; on a container platform with built-in
  discovery they could be replaced without changing service code (logical names stay).
