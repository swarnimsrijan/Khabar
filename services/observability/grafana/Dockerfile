FROM grafana/grafana:13.3.3
COPY provisioning/ /etc/grafana/provisioning/
# Outside /var/lib/grafana: the data volume there would hide dashboard updates.
COPY dashboards/ /etc/grafana/dashboards/
