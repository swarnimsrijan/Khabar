package com.khabar.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

/**
 * Routes through the load balancer to a fake article-service registered via
 * the simple discovery client (no Eureka needed).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ApiGatewayApplicationTests {

	static HttpServer downstream;

	static final AtomicReference<String> seenPath = new AtomicReference<>();

	static final AtomicReference<String> seenRequestId = new AtomicReference<>();

	@BeforeAll
	static void startDownstream() throws Exception {
		downstream = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		downstream.createContext("/", exchange -> {
			seenPath.set(exchange.getRequestURI().getPath());
			seenRequestId.set(exchange.getRequestHeaders().getFirst("X-Request-Id"));
			exchange.getResponseHeaders().add("X-Request-Id", "downstream-echo-01");
			byte[] body = "from-article-service".getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(200, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		downstream.start();
	}

	@AfterAll
	static void stopDownstream() {
		downstream.stop(0);
	}

	@DynamicPropertySource
	static void discovery(DynamicPropertyRegistry registry) {
		registry.add("spring.cloud.discovery.client.simple.instances.article-service[0].uri",
				() -> "http://127.0.0.1:" + downstream.getAddress().getPort());
	}

	@LocalServerPort
	int port;

	private RestClient client() {
		return RestClient.builder().baseUrl("http://127.0.0.1:" + port)
			.defaultStatusHandler(HttpStatusCode::isError, (req, res) -> { })
			.build();
	}

	@Test
	void routesArticlesToTheArticleServiceAndPropagatesTheRequestId() {
		ResponseEntity<String> response = client().get().uri("/v1/articles/42")
			.header("X-Request-Id", "req-test-0001").retrieve().toEntity(String.class);
		assertThat(response.getStatusCode().value()).isEqualTo(200);
		assertThat(response.getBody()).isEqualTo("from-article-service");
		assertThat(seenPath.get()).isEqualTo("/v1/articles/42");
		assertThat(seenRequestId.get()).isEqualTo("req-test-0001");
		assertThat(response.getHeaders().get("X-Request-Id")).containsExactly("req-test-0001");
	}

	@Test
	void routesTheFeedToTheArticleService() {
		ResponseEntity<String> response = client().get().uri("/v1/feed?limit=20").retrieve().toEntity(String.class);
		assertThat(response.getStatusCode().value()).isEqualTo(200);
		assertThat(seenPath.get()).isEqualTo("/v1/feed");
	}

	@Test
	void createsARequestIdWhenTheClientSendsNone() {
		client().get().uri("/v1/stories/7").retrieve().toBodilessEntity();
		assertThat(seenRequestId.get()).matches("[0-9a-f-]{36}");
	}

	@org.springframework.beans.factory.annotation.Value("${local.management.port}")
	int managementPort;

	@Test
	void unroutedApiPathsReportNotFoundInsteadOfForbidden() {
		int status = client().get().uri("/v1/no-such-service/1").retrieve().toBodilessEntity().getStatusCode().value();
		assertThat(status).isEqualTo(404);
	}

	@Test
	void managementPortServesHealthWithoutCredentials() {
		int status = RestClient.create().get().uri("http://127.0.0.1:" + managementPort + "/actuator/health")
			.retrieve().toBodilessEntity().getStatusCode().value();
		assertThat(status).isEqualTo(200);
	}

	@Test
	void actuatorIsNotOnThePublicPort() {
		int status = client().get().uri("/actuator/health").retrieve().toBodilessEntity().getStatusCode().value();
		assertThat(status).isIn(403, 404);
	}

	@Test
	void unknownPathsAreDenied() {
		int status = client().get().uri("/eureka/apps").retrieve().toBodilessEntity().getStatusCode().value();
		assertThat(status).isIn(401, 403);
	}

	@Test
	void probesArePublic() {
		assertThat(client().get().uri("/readyz").retrieve().toBodilessEntity().getStatusCode().value())
			.isEqualTo(200);
	}

}
