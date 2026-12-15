package com.khabar.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import io.sentry.Breadcrumb;
import io.sentry.Sentry;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

/**
 * Error reporting end to end: a real Spring Boot app sends its unhandled
 * exception to a stub Sentry-protocol server, and the envelope that leaves
 * the service is checked for scrubbing.
 */
class ErrorReportingTest {

	// No component scan: test apps in this package must not pick each other up.
	@SpringBootConfiguration
	@EnableAutoConfiguration
	@RestController
	static class App {

		@GetMapping("/boom")
		String boom() {
			throw new IllegalStateException("boom-message");
		}

		/** Like the gateway: a downstream call whose URL carries the caller's query string fails. */
		@GetMapping("/downstream")
		String downstream() {
			String url = "http://127.0.0.1:1/v1/articles/1?token=downstream-secret-321";
			Breadcrumb crumb = Breadcrumb.http(url, "GET");
			crumb.setData("http.query", "token=downstream-secret-321");
			Sentry.addBreadcrumb(crumb);
			return RestClient.create().get().uri(url).retrieve().body(String.class);
		}

		@Bean
		SecurityFilterChain open(HttpSecurity http) throws Exception {
			return PlatformSecurityAutoConfiguration.stateless(http)
				.authorizeHttpRequests(a -> a.anyRequest().permitAll())
				.build();
		}

	}

	static HttpServer sentry;

	static final List<String> envelopes = new CopyOnWriteArrayList<>();

	@BeforeAll
	static void startStubSentry() throws Exception {
		sentry = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		sentry.createContext("/", exchange -> {
			try (InputStream in = exchange.getRequestBody()) {
				byte[] raw = in.readAllBytes();
				boolean gzip = "gzip".equalsIgnoreCase(exchange.getRequestHeaders().getFirst("Content-Encoding"));
				byte[] body = gzip ? new GZIPInputStream(new java.io.ByteArrayInputStream(raw)).readAllBytes() : raw;
				envelopes.add(new String(body, StandardCharsets.UTF_8));
			}
			exchange.sendResponseHeaders(200, -1);
			exchange.close();
		});
		sentry.start();
	}

	@AfterAll
	static void stopStubSentry() {
		sentry.stop(0);
	}

	@Nested
	@SpringBootTest(classes = App.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
	class WithDsn {

		@DynamicPropertySource
		static void dsn(DynamicPropertyRegistry registry) {
			registry.add("SENTRY_DSN", () -> "http://publickey@127.0.0.1:" + sentry.getAddress().getPort() + "/1");
			registry.add("SENTRY_ENVIRONMENT", () -> "test");
		}

		@LocalServerPort
		int port;

		RestClient client() {
			return RestClient.builder().baseUrl("http://127.0.0.1:" + port)
				.defaultStatusHandler(HttpStatusCode::isError, (req, res) -> { })
				.build();
		}

		@Test
		void downstreamUrlsInMessagesAndBreadcrumbsLoseTheirQueryString() {
			int status = client().get().uri("/downstream")
				.header("X-Request-Id", "err-test-00002")
				.retrieve().toBodilessEntity().getStatusCode().value();
			assertThat(status).isEqualTo(500);
			Sentry.flush(5000);

			String event = envelopes.stream().filter(e -> e.contains("err-test-00002")).findFirst().orElse(null);
			assertThat(event).as("an event reached the stub Sentry server").isNotNull();
			assertThat(event).contains("ResourceAccessException", "http://127.0.0.1:1/v1/articles/1");
			assertThat(event).doesNotContain("downstream-secret-321").doesNotContain("http.query");
		}

		@Test
		void unhandledExceptionIsReportedWithoutCredentialsOrPersonalData() throws Exception {
			int status = client()
				.get().uri("/boom?token=secret-token-123")
				.header("Authorization", "Bearer secret-bearer-456")
				.header("Cookie", "session=secret-cookie-789")
				.header("X-Request-Id", "err-test-00001")
				.retrieve().toBodilessEntity().getStatusCode().value();
			assertThat(status).isEqualTo(500);
			Sentry.flush(5000);

			String event = envelopes.stream().filter(e -> e.contains("boom-message")).findFirst().orElse(null);
			assertThat(event).as("an event reached the stub Sentry server").isNotNull();
			assertThat(event).contains("IllegalStateException", "\"environment\":\"test\"", "err-test-00001",
					"\"request_id\":\"err-test-00001\"");
			assertThat(event).doesNotContain("secret-token-123", "secret-bearer-456", "secret-cookie-789");
			assertThat(event).doesNotContainIgnoringCase("\"authorization\"").doesNotContainIgnoringCase("\"cookie\"");
		}

	}

	@Nested
	@SpringBootTest(classes = App.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
	class WithoutDsn {

		@Test
		void sentryStaysDisabled() {
			assertThat(Sentry.isEnabled()).isFalse();
		}

	}

}
