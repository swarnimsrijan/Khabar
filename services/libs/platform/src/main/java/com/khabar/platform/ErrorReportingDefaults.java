package com.khabar.platform;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Error-reporting defaults for every service, at the lowest precedence so a
 * service or the environment can override them. Without {@code SENTRY_DSN}
 * nothing is sent.
 */
public class ErrorReportingDefaults implements EnvironmentPostProcessor {

	static final String SOURCE = "khabarErrorReportingDefaults";

	@Override
	public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
		Map<String, Object> defaults = new LinkedHashMap<>();
		defaults.put("sentry.dsn", "${SENTRY_DSN:}");
		defaults.put("sentry.environment", "${SENTRY_ENVIRONMENT:local}");
		defaults.put("sentry.release", "${SENTRY_RELEASE:}");
		defaults.put("sentry.server-name", "${spring.application.name:}");
		// No personal data: no IP, cookies, headers with credentials, or request bodies.
		defaults.put("sentry.send-default-pii", "false");
		defaults.put("sentry.max-request-body-size", "none");
		// Unhandled exceptions and ERROR logs become events; WARN+ become breadcrumbs.
		defaults.put("sentry.logging.minimum-event-level", "error");
		defaults.put("sentry.logging.minimum-breadcrumb-level", "info");
		defaults.put("sentry.in-app-includes", "com.khabar");
		// Tracing goes through OpenTelemetry, not Sentry.
		defaults.put("sentry.traces-sample-rate", "0");
		environment.getPropertySources().addLast(new MapPropertySource(SOURCE, defaults));
	}

}
