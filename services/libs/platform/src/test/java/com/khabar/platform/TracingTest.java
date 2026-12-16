package com.khabar.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.GZIPInputStream;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

/**
 * Tracing end to end: a real app handles a request, makes a downstream call
 * with a token in its query string, and exports spans over OTLP to a stub
 * collector. The exported bytes must carry the spans but not the token.
 */
@SpringBootTest(classes = TracingTest.App.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TracingTest {

	// No component scan: test apps in this package must not pick each other up.
	@SpringBootConfiguration
	@EnableAutoConfiguration
	@Import(Hop.class)
	static class App {

		@Bean
		SecurityFilterChain open(HttpSecurity http) throws Exception {
			return PlatformSecurityAutoConfiguration.stateless(http)
				.authorizeHttpRequests(a -> a.anyRequest().permitAll())
				.build();
		}

	}

	@RestController
	static class Hop {

		private final RestClient client;

		Hop(RestClient.Builder builder) {
			this.client = builder.build();
		}

		@GetMapping("/hop")
		String hop() {
			return client.get()
				.uri("http://127.0.0.1:" + collector.getAddress().getPort() + "/downstream?token=trace-secret-777")
				.retrieve().body(String.class);
		}

	}

	static HttpServer collector;

	static final List<String> exports = new CopyOnWriteArrayList<>();

	static final AtomicReference<String> traceparent = new AtomicReference<>();

	@BeforeAll
	static void startCollector() throws Exception {
		collector = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		collector.createContext("/v1/traces", exchange -> {
			try (InputStream in = exchange.getRequestBody()) {
				byte[] raw = in.readAllBytes();
				boolean gzip = "gzip".equalsIgnoreCase(exchange.getRequestHeaders().getFirst("Content-Encoding"));
				byte[] body = gzip ? new GZIPInputStream(new ByteArrayInputStream(raw)).readAllBytes() : raw;
				// Protobuf keeps strings as raw UTF-8, so a text search finds attribute values.
				exports.add(new String(body, StandardCharsets.ISO_8859_1));
			}
			exchange.sendResponseHeaders(200, -1);
			exchange.close();
		});
		collector.createContext("/downstream", exchange -> {
			traceparent.set(exchange.getRequestHeaders().getFirst("traceparent"));
			byte[] body = "ok".getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(200, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		collector.start();
	}

	@AfterAll
	static void stopCollector() {
		collector.stop(0);
	}

	@DynamicPropertySource
	static void otlp(DynamicPropertyRegistry registry) {
		registry.add("TRACING_EXPORT_ENABLED", () -> "true");
		registry.add("TRACING_SAMPLE_PROBABILITY", () -> "1.0");
		registry.add("OTLP_TRACES_ENDPOINT",
				() -> "http://127.0.0.1:" + collector.getAddress().getPort() + "/v1/traces");
		registry.add("management.opentelemetry.tracing.export.schedule-delay", () -> "100ms");
		registry.add("spring.application.name", () -> "tracing-test");
	}

	@LocalServerPort
	int port;

	@org.springframework.beans.factory.annotation.Autowired
	org.springframework.context.ApplicationContext context;

	@Test
	void openTelemetryExportsTracesOnlyNotMetricsOrLogs() throws Exception {
		// Both are on the runtime classpath through the OpenTelemetry starter.
		assertThat(context.getBeanNamesForType(Class.forName("io.micrometer.registry.otlp.OtlpMeterRegistry"))).isEmpty();
		assertThat(context.getBeanNamesForType(Class.forName("io.opentelemetry.sdk.logs.export.LogRecordExporter")))
			.isEmpty();
	}

	@Test
	void spansAreExportedWithPropagationButWithoutQueryStrings() {
		int status = RestClient.builder().baseUrl("http://127.0.0.1:" + port)
			.defaultStatusHandler(HttpStatusCode::isError, (req, res) -> { })
			.build()
			.get().uri("/hop?token=caller-secret-888")
			.retrieve().toBodilessEntity().getStatusCode().value();
		assertThat(status).isEqualTo(200);
		assertThat(traceparent.get()).as("W3C trace context on the downstream call")
			.matches("00-[0-9a-f]{32}-[0-9a-f]{16}-0[13]"); // sampled (03 = also random trace id)

		Awaitility.await().atMost(Duration.ofSeconds(10))
			.until(() -> exports.stream().anyMatch(e -> e.contains("/downstream")) && exports.stream().anyMatch(e -> e.contains("/hop")));
		String all = String.join("\n", exports);
		assertThat(all).contains("tracing-test", "/downstream", "/hop");
		assertThat(all).doesNotContain("trace-secret-777", "caller-secret-888");
	}

	@Test
	void observationFilterStripsQueriesFromUrlsAndPathsAndDropsQueryKeys() {
		Observation.Context context = new Observation.Context();
		context.addLowCardinalityKeyValue(KeyValue.of("uri", "/v1/articles/1?token=a"));
		context.addLowCardinalityKeyValue(KeyValue.of("method", "GET"));
		context.addHighCardinalityKeyValue(KeyValue.of("http.url", "http://article-service:8101/v1/articles/1?token=b#x"));
		context.addHighCardinalityKeyValue(KeyValue.of("url.query", "token=c"));

		TracingAutoConfiguration.scrub(context);

		assertThat(context.getLowCardinalityKeyValue("uri").getValue()).isEqualTo("/v1/articles/1");
		assertThat(context.getLowCardinalityKeyValue("method").getValue()).isEqualTo("GET");
		assertThat(context.getHighCardinalityKeyValue("http.url").getValue())
			.isEqualTo("http://article-service:8101/v1/articles/1");
		assertThat(context.getHighCardinalityKeyValue("url.query")).isNull();
	}

}
