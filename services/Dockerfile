# One runtime image definition for every service. The boot jar is built on
# the host or CI agent first (`./gradlew bootJar`), then copied in:
#   docker build --build-arg SERVICE=api-gateway -t khabar/api-gateway .
FROM eclipse-temurin:21.0.13.1_2-jre-alpine-3.24

ARG SERVICE
RUN test -n "$SERVICE" || (echo "--build-arg SERVICE=<module> is required" && exit 1) \
 && addgroup -S khabar && adduser -S -G khabar -H -s /sbin/nologin khabar

WORKDIR /app
COPY --chown=root:root ${SERVICE}/build/libs/${SERVICE}-*.jar /app/app.jar

# Inside a container the service listens on all interfaces of its private
# network; only ports the compose file publishes (on 127.0.0.1) are reachable.
ENV SERVER_ADDRESS=0.0.0.0 \
    MANAGEMENT_ADDRESS=0.0.0.0 \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

USER khabar
HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=6 \
  CMD wget -q -O /dev/null "http://127.0.0.1:${PORT:-8080}/readyz" || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
