FROM grafana/alloy:v1.23.0
COPY config.alloy /etc/alloy/config.alloy
# No --server.http.listen-addr on 0.0.0.0: the Alloy UI stays inside the container.
CMD ["run", "--storage.path=/var/lib/alloy/data", "--disable-reporting", "/etc/alloy/config.alloy"]
