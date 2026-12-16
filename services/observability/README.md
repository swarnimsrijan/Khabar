# Observability

Metrics, alerting and logs for the container stack (open source: Prometheus, Alertmanager, Grafana,
Loki, Alloy).

```sh
cd services
./gradlew bootJar
docker-compose -f compose.stack.yaml -f compose.observability.yaml up -d --build
```

| UI | URL | Login |
|---|---|---|
| Grafana | http://127.0.0.1:3000 | `admin` / `GRAFANA_ADMIN_PASSWORD` from `.env` |
| Prometheus | http://127.0.0.1:9090 | none (loopback only) |
| Alertmanager | http://127.0.0.1:9093 | none (loopback only) |

All three are published on `127.0.0.1` only. In a shared environment put them behind an SSH
tunnel or SSO; never publish them.

## How it works

- Every service exposes Micrometer metrics at `/actuator/prometheus` on its **management port**
  (main port + 1000), which is never published.
- Services advertise that port in their Eureka metadata (`managementPort`). Prometheus uses
  `eureka_sd_configs` (with the registry's service account, passed as a compose secret), so new
  services and extra instances are scraped automatically. The registry itself is scraped statically.
- Latency histograms (`http.server.requests`) are on for every service (shared config from the
  config server; the registry sets it locally), so p95/p99 come from real buckets.

## Tracing

```sh
docker-compose -f compose.stack.yaml -f compose.observability.yaml -f compose.tracing.yaml up -d --build
```

- Every service (through `libs/platform`) records spans with Micrometer Observation and the
  OpenTelemetry SDK, and propagates W3C `traceparent` on every call. `traceId` and `spanId` are in
  the log MDC.
- Export over OTLP/HTTP is **off by default**. `compose.tracing.yaml` turns it on
  (`TRACING_EXPORT_ENABLED`, `OTLP_TRACES_ENDPOINT`) and samples everything locally
  (`TRACING_SAMPLE_PROBABILITY`, default 1.0 there, 0.1 otherwise).
- OpenTelemetry is used for traces only. The starter's OTLP metrics and logs exporters are turned
  off: Prometheus scrapes metrics and Alloy ships logs.
- Query strings are stripped from every observation before it becomes a span or a metric tag.
  HTTP client spans record the full URL, so a forwarded `?token=` would otherwise end up in Tempo.
- Tempo 3 keeps 72 hours on its volume and publishes no port. In Grafana, use Explore → Tempo, for
  example `{ resource.service.name = "api-gateway" }`.
## Logs

```sh
docker-compose -f compose.stack.yaml -f compose.observability.yaml -f compose.logging.yaml up -d --build
```

- In the stack, services log one JSON object per line in Elastic Common Schema
  (`LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs`; set `LOG_FORMAT=logstash` or `gelf` to change it). With
  `bootRun` logs stay plain text.
- Alloy reads container logs through the Docker socket, but only from containers labelled
  `org.khabar.logs=json` (the Khabar services), so other containers on the machine are never collected.
- Labels in Loki are kept few and bounded: `service`, `container`, `level`. The request id
  (`X-Request-Id`, the MDC `requestId`) and the logger are **structured metadata**, so you can filter
  on them without one stream per request:
  `{service="api-gateway"} | request_id="<id>"`.
- Loki keeps 7 days on its volume. Loki and Alloy publish no ports; Grafana reaches Loki on the compose network.
- The Docker socket gives Alloy full control of the Docker host, so this is for local stacks only.
  In a cluster, logs are shipped from each node (an Alloy DaemonSet).

## Dashboards

Both are in the folder **Khabar**, provisioned read-only:

- `grafana/dashboards/khabar-services.json`: instances up, requests per second, 5xx ratio,
  p95/p99 latency, heap, platform threads, database pool, CPU. Filter by service with the
  `Service` variable.
- `grafana/dashboards/khabar-logs.json`: log volume by level and the log lines, filtered by
  service, level and request id. Paste the `request_id` tag of a GlitchTip event to see that
  request in every service.

Dashboards live in `/etc/grafana/dashboards` in the image, outside the data volume, so a rebuild
always picks up changes. To change it, edit the JSON (or export from the
UI) and rebuild the Grafana image.

## Alerts

`prometheus/rules/khabar.yml`:

| Alert | Fires when |
|---|---|
| `ServiceDown` | a target cannot be scraped for 1 min |
| `ServiceMissingFromRegistry` | the gateway is not registered for 2 min |
| `HighErrorRate` | more than 5% 5xx for 5 min |
| `HighLatencyP95` | p95 above 500 ms for 10 min |
| `JvmHeapNearlyFull` | heap above 90% for 10 min |
| `DatabasePoolExhausted` | requests wait for DB connections for 5 min |

Alertmanager groups them; add a receiver (email, Slack, webhook) in
`alertmanager/alertmanager.yml` to be notified.

## Checks

```sh
export COPYFILE_DISABLE=1   # macOS tar: no ._ files
# config + rules
tar -C observability/prometheus -cf - prometheus.yml rules tests | docker run --rm -i --entrypoint sh prom/prometheus:v3.17.0 -c \
  'mkdir -p /tmp/p && tar -xf - -C /tmp/p && cd /tmp/p && sed -i "s#/etc/prometheus/rules#rules#; s#/run/secrets/eureka_password#pw#" prometheus.yml && echo x > pw \
   && promtool check config prometheus.yml && cd tests && promtool test rules khabar_test.yml'
# alertmanager
tar -C observability/alertmanager -cf - alertmanager.yml | docker run --rm -i --entrypoint sh prom/alertmanager:v0.35.1 -c \
  'mkdir -p /tmp/a && tar -xf - -C /tmp/a && amtool check-config /tmp/a/alertmanager.yml'
```

Coming next: error reporting (Sentry SDK, GlitchTip), logs (Loki) and traces (Tempo).
