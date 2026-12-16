plugins {
	`java-library`
}

dependencies {
	// Error reporting with the Sentry SDK; sends to any Sentry-protocol server
	// (self-hosted GlitchTip or Sentry). Disabled unless SENTRY_DSN is set.
	api("io.sentry:sentry-spring-boot-4-starter:8.68.0")
	// Distributed tracing: Micrometer Observation -> OpenTelemetry SDK -> OTLP
	// (Tempo in compose.tracing.yaml). Off unless OTEL_EXPORTER_OTLP_ENDPOINT is set.
	api("org.springframework.boot:spring-boot-starter-opentelemetry")
	compileOnly("org.springframework.boot:spring-boot-autoconfigure")
	compileOnly("org.springframework.boot:spring-boot-starter-security")
	compileOnly("org.springframework.boot:spring-boot-starter-webmvc")

	testImplementation("org.springframework.boot:spring-boot-starter-test")
	testImplementation("org.springframework.security:spring-security-test")
	testImplementation("org.springframework.boot:spring-boot-starter-restclient")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc")
	testImplementation("org.springframework.boot:spring-boot-starter-security")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
