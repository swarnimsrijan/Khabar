# Config baked in (bind mounts from the project directory are not available on every Docker host).
FROM prom/prometheus:v3.17.0
COPY prometheus.yml /etc/prometheus/prometheus.yml
COPY rules/ /etc/prometheus/rules/
