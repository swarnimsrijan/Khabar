# 0005: Open-source platform, no managed cloud services

**Status:** Accepted (2026-12-16). Supersedes the original brief's SQS, EventBridge, S3, RDS and
CloudFront choices.

## Context
The owner wants to use open-source tools wherever they can do the job, and not depend on AWS
managed services (SQS, SNS, S3, ...). Khabar should run anywhere containers run.

## Decision

| Need | Open-source choice | Instead of |
|---|---|---|
| Async messaging, events | **Apache Kafka** (KRaft mode) | SQS, SNS, EventBridge |
| Scheduling | Spring `@Scheduled` with a Valkey lock, or a Kafka-driven poll topic | EventBridge schedules |
| Cache, rate limits, locks | **Valkey** (Redis protocol) | ElastiCache |
| Database | **PostgreSQL** + pgvector (self-hosted or any Postgres host) | RDS (optional) |
| Object storage | **SeaweedFS** (S3-compatible API, Apache-2.0) | S3 |
| Identity | **Keycloak** | Cognito |
| Containers | **Docker** images, Docker Compose locally | ECS |
| Orchestration | **Kubernetes** + **Istio** + Helm | ECS/Fargate, ALB |
| Edge / static web | Istio ingress gateway or Caddy/NGINX serving the Vue build | CloudFront |
| Observability | **OpenTelemetry**, Prometheus, Grafana, Loki, Tempo | CloudWatch |
| Secrets | Environment / Kubernetes Secrets (Vault or OpenBao if needed) | Secrets Manager |

### Discovery: Eureka locally, Kubernetes + Istio in clusters
Istio runs on Kubernetes and uses Kubernetes service discovery; Eureka does the same job for
Docker Compose and bare processes. Services call each other only by logical name
(`lb://article-service`), so the same code works with either:

- **Local / Docker Compose:** Eureka + Spring Cloud LoadBalancer (as built).
- **Kubernetes + Istio:** disable the Eureka client (`eureka.client.enabled=false`); names
  resolve to Kubernetes Services, and Istio adds mTLS between services, retries, timeouts,
  circuit breaking and traffic shifting. The config server can be replaced by ConfigMaps.

## Consequences
- More components to run ourselves (Kafka, SeaweedFS, Keycloak, the Grafana stack); the local
  Compose stack and later Helm charts must make that one command.
- Kafka gives replayable streams and many independent consumers (feeds, notifications,
  analytics) without extra infrastructure, at the cost of partition planning and offset handling.
- Hosting stays portable: any cloud VM or Kubernetes cluster works, including the existing
  personal development options.
