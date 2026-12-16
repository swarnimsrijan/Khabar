package com.khabar.platform;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Tracing defaults for every service, at the lowest precedence. Spans and the
 * trace id in logs always exist; export over OTLP only happens when
 * {@code TRACING_EXPORT_ENABLED=true} (compose.tracing.yaml sets it, with Tempo).
 */
public class TracingDefaults implements EnvironmentPostProcessor {

	static final String SOURCE = "khabarTracingDefaults";

	@Override
	public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
		Map<String, Object> defaults = new LinkedHashMap<>();
		defaults.put("management.tracing.export.enabled", "${TRACING_EXPORT_ENABLED:false}");
		defaults.put("management.opentelemetry.tracing.export.otlp.endpoint",
				"${OTLP_TRACES_ENDPOINT:http://localhost:4318/v1/traces}");
		defaults.put("management.tracing.sampling.probability", "${TRACING_SAMPLE_PROBABILITY:0.1}");
		// W3C trace context in and out; B3 is still accepted from older callers.
		defaults.put("management.tracing.propagation.produce", "W3C");
		// Bounded attribute size: a runaway value can't blow up a span.
		defaults.put("management.opentelemetry.tracing.limits.max-attribute-value-length", "1024");
		// OpenTelemetry is for traces only: metrics are scraped by Prometheus and logs are
		// shipped by Alloy, so the starter's OTLP metrics and logs exporters stay off.
		defaults.put("management.otlp.metrics.export.enabled", "false");
		defaults.put("management.logging.export.otlp.enabled", "false");
		environment.getPropertySources().addLast(new MapPropertySource(SOURCE, defaults));
	}

}
