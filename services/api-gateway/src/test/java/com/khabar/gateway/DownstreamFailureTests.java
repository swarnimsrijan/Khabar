package com.khabar.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

/** A downstream that is gone, refuses connections or hangs is reported as 503 or 504, never 500. */
class DownstreamFailureTests {

	static ResponseEntity<String> get(int port, String path) {
		return RestClient.builder().baseUrl("http://127.0.0.1:" + port)
			.defaultStatusHandler(HttpStatusCode::isError, (req, res) -> { })
			.build()
			.get().uri(path).retrieve().toEntity(String.class);
	}

	static void assertProblem(ResponseEntity<String> response, int status, String detail) {
		assertThat(response.getStatusCode().value()).isEqualTo(status);
		assertThat(response.getHeaders().getContentType()).hasToString("application/problem+json");
		assertThat(response.getBody()).contains("\"status\":" + status, detail).doesNotContain("secret-q");
	}

	@Nested
	@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
	@ActiveProfiles("test")
	class ConnectionRefused {

		@DynamicPropertySource
		static void discovery(DynamicPropertyRegistry registry) throws Exception {
			int closed;
			try (ServerSocket socket = new ServerSocket(0)) {
				closed = socket.getLocalPort();
			}
			int port = closed;
			registry.add("spring.cloud.discovery.client.simple.instances.article-service[0].uri",
					() -> "http://127.0.0.1:" + port);
		}

		@LocalServerPort
		int port;

		@Test
		void answersServiceUnavailableWithRetryAfter() {
			ResponseEntity<String> response = get(port, "/v1/articles/1?token=secret-q");
			assertProblem(response, 503, "article-service is unavailable");
			assertThat(response.getHeaders().getFirst("Retry-After")).isEqualTo("5");
		}

	}

	@Nested
	@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
	@ActiveProfiles("test")
	class NoInstanceRegistered {

		@LocalServerPort
		int port;

		@Test
		void answersServiceUnavailable() {
			assertProblem(get(port, "/v1/stories/1"), 503, "article-service is unavailable");
		}

	}

	@Nested
	@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
			properties = "spring.http.clients.read-timeout=300ms")
	@ActiveProfiles("test")
	class SlowDownstream {

		static HttpServer slow;

		@BeforeAll
		static void startSlow() throws Exception {
			slow = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
			slow.createContext("/", exchange -> {
				try {
					Thread.sleep(3_000);
				}
				catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
				exchange.close();
			});
			slow.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
			slow.start();
		}

		@AfterAll
		static void stopSlow() {
			slow.stop(0);
		}

		@DynamicPropertySource
		static void discovery(DynamicPropertyRegistry registry) {
			registry.add("spring.cloud.discovery.client.simple.instances.article-service[0].uri",
					() -> "http://127.0.0.1:" + slow.getAddress().getPort());
		}

		@LocalServerPort
		int port;

		@Test
		void answersGatewayTimeout() {
			assertProblem(get(port, "/v1/articles/1"), 504, "article-service did not answer in time");
		}

	}

}
