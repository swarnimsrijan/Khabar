package com.khabar.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The whole platform started together: registry, config server,
 * article-service (real Postgres + pgvector and Valkey) and gateway, each its
 * own JVM. Checks discovery, central config, auth on infrastructure services,
 * routing through the gateway, request ids end to end and behaviour under
 * concurrent load.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PlatformIntegrationTest {

	static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();

	static final JsonMapper JSON = JsonMapper.builder().build();

	static final Duration STARTUP = Duration.ofSeconds(120);

	static PostgreSQLContainer postgres;

	static GenericContainer<?> valkey;

	static Path workDir;

	static String eurekaPassword;

	static String configPassword;

	static String ingestPassword;

	static ServiceProcess registry;

	static ServiceProcess config;

	static ServiceProcess article;

	static ServiceProcess gateway;

	@BeforeAll
	static void startPlatform() throws Exception {
		postgres = new PostgreSQLContainer(
				DockerImageName.parse("pgvector/pgvector:1.0.0-pg18").asCompatibleSubstituteFor("postgres"))
			.withDatabaseName("khabar");
		valkey = new GenericContainer<>(DockerImageName.parse("valkey/valkey:9.2.2-alpine")).withExposedPorts(6379);
		postgres.start();
		valkey.start();

		// Empty working dir: no developer .env is picked up.
		workDir = Files.createTempDirectory("khabar-it-");
		eurekaPassword = randomSecret();
		configPassword = randomSecret();

		int registryPort = ServiceProcess.freePort();
		int configPort = ServiceProcess.freePort();
		Map<String, String> common = new HashMap<>();
		common.put("EUREKA_PASSWORD", eurekaPassword);
		common.put("CONFIG_PASSWORD", configPassword);
		common.put("EUREKA_URL", "http://khabar:" + eurekaPassword + "@127.0.0.1:" + registryPort + "/eureka/");
		common.put("CONFIG_SERVER_URL", "http://127.0.0.1:" + configPort);

		registry = ServiceProcess.start("service-registry", registryPort, workDir, common).awaitReady(STARTUP);
		config = ServiceProcess.start("config-server", configPort, workDir, common).awaitReady(STARTUP);

		Map<String, String> articleEnv = new HashMap<>(common);
		articleEnv.put("SPRING_DATASOURCE_URL", postgres.getJdbcUrl());
		articleEnv.put("SPRING_DATASOURCE_USERNAME", postgres.getUsername());
		articleEnv.put("SPRING_DATASOURCE_PASSWORD", postgres.getPassword());
		articleEnv.put("SPRING_DATA_REDIS_HOST", valkey.getHost());
		articleEnv.put("SPRING_DATA_REDIS_PORT", String.valueOf(valkey.getMappedPort(6379)));
		ingestPassword = randomSecret();
		articleEnv.put("ARTICLE_INGEST_PASSWORD", ingestPassword);
		article = ServiceProcess.start("article-service", ServiceProcess.freePort(), workDir, articleEnv);
		gateway = ServiceProcess.start("api-gateway", ServiceProcess.freePort(), workDir, common);
		article.awaitReady(STARTUP);
		gateway.awaitReady(STARTUP);
	}

	@AfterAll
	static void stopPlatform() throws Exception {
		for (ServiceProcess p : new ServiceProcess[] { gateway, article, config, registry }) {
			if (p != null) {
				p.close();
			}
		}
		if (valkey != null) {
			valkey.stop();
		}
		if (postgres != null) {
			postgres.stop();
		}
		if (workDir != null) {
			Files.deleteIfExists(workDir);
		}
	}

	@Test
	@Order(1)
	void everyServiceRegistersWithTheRegistry() {
		await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofSeconds(1))
			.untilAsserted(() -> assertThat(registeredUp()).containsExactlyInAnyOrder("CONFIG-SERVER",
					"ARTICLE-SERVICE", "API-GATEWAY"));
	}

	@Test
	@Order(2)
	void infrastructureServicesRejectAnonymousAndWrongCredentials() throws Exception {
		assertThat(get(registry.baseUrl() + "/eureka/apps", null).statusCode()).isEqualTo(401);
		assertThat(get(registry.baseUrl() + "/eureka/apps", basic("wrong-password-wrong-password")).statusCode())
			.isEqualTo(401);
		assertThat(get(config.baseUrl() + "/article-service/default", null).statusCode()).isEqualTo(401);
	}

	@Test
	@Order(3)
	void clientsLoadTheirConfigFromTheConfigServer() throws Exception {
		assertThat(article.logText()).contains("Located environment: name=article-service");
		assertThat(gateway.logText()).contains("Located environment: name=api-gateway");
	}

	@Test
	@Order(4)
	void articleServiceMigratedItsOwnSchema() throws Exception {
		try (var conn = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
				postgres.getPassword());
				var rs = conn.createStatement()
					.executeQuery("SELECT count(*) FROM article.flyway_schema_history WHERE success")) {
			rs.next();
			assertThat(rs.getInt(1)).isPositive();
		}
	}

	@Test
	@Order(5)
	void gatewayRoutesToArticleServiceWithOneRequestIdEndToEnd() throws Exception {
		awaitGatewayKnowsArticleService();
		HttpResponse<String> response = HTTP.send(HttpRequest.newBuilder(URI.create(gateway.baseUrl() + "/v1/articles/1"))
			.header("X-Request-Id", "it-request-0001").timeout(Duration.ofSeconds(5)).build(),
				HttpResponse.BodyHandlers.ofString());
		// No article 1 yet: a 404 from article-service means the request reached it.
		assertThat(response.statusCode()).isEqualTo(404);
		assertThat(response.headers().allValues("X-Request-Id")).containsExactly("it-request-0001");
	}

	@Test
	@Order(8)
	void ingestedArticlesAreReadableThroughTheGatewayButIngestIsNot() throws Exception {
		String body = """
				{"articles":[{"url":"https://example.org/it/story?utm_source=it","title":"<b>Integration</b> story",
				"summary":"Excerpt","sourceName":"IT News","language":"en","publishedAt":"2026-12-01T09:00:00Z"}]}""";
		String auth = java.util.Base64.getEncoder()
			.encodeToString(("source-service:" + ingestPassword).getBytes(java.nio.charset.StandardCharsets.UTF_8));
		HttpResponse<String> ingest = HTTP.send(HttpRequest.newBuilder(URI.create(article.baseUrl() + "/internal/articles"))
			.header("Authorization", "Basic " + auth).header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(body)).timeout(Duration.ofSeconds(5)).build(),
				HttpResponse.BodyHandlers.ofString());
		assertThat(ingest.statusCode()).isEqualTo(200);
		assertThat(ingest.body()).contains("\"created\":1");

		HttpResponse<String> list = HTTP.send(HttpRequest.newBuilder(URI.create(gateway.baseUrl() + "/v1/articles"))
			.timeout(Duration.ofSeconds(5)).build(), HttpResponse.BodyHandlers.ofString());
		assertThat(list.statusCode()).isEqualTo(200);
		assertThat(list.body()).contains("\"title\":\"Integration story\"", "https://example.org/it/story")
			.doesNotContain("utm_source");

		// The internal endpoint isn't routed by the gateway, even with the right credentials.
		HttpResponse<Void> viaGateway = HTTP.send(HttpRequest.newBuilder(URI.create(gateway.baseUrl() + "/internal/articles"))
			.header("Authorization", "Basic " + auth).header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(body)).timeout(Duration.ofSeconds(5)).build(),
				HttpResponse.BodyHandlers.discarding());
		assertThat(viaGateway.statusCode()).isIn(403, 404);
	}

	@Test
	@Order(6)
	void gatewayHandlesConcurrentLoadWithoutErrors() throws Exception {
		awaitGatewayKnowsArticleService();
		int requests = 200;
		List<Callable<HttpResponse<Void>>> calls = new ArrayList<>();
		for (int i = 0; i < requests; i++) {
			calls.add(() -> HTTP.send(HttpRequest.newBuilder(URI.create(gateway.baseUrl() + "/v1/articles/" + (1_000_000 + calls.size())))
				.timeout(Duration.ofSeconds(15)).build(), HttpResponse.BodyHandlers.discarding()));
		}
		Map<Integer, Integer> statuses = new HashMap<>();
		Set<String> requestIds = new HashSet<>();
		try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
			for (Future<HttpResponse<Void>> f : pool.invokeAll(calls)) {
				HttpResponse<Void> r = f.get();
				statuses.merge(r.statusCode(), 1, Integer::sum);
				requestIds.add(r.headers().firstValue("X-Request-Id").orElseThrow());
			}
		}
		assertThat(statuses).containsExactly(Map.entry(404, requests)); // reached article-service, no such article
		assertThat(requestIds).hasSize(requests); // every request got its own id
	}

	@Test
	@Order(7)
	void probesArePublicAndActuatorStaysOffThePublicPort() throws Exception {
		for (ServiceProcess p : List.of(registry, config, article, gateway)) {
			assertThat(get(p.baseUrl() + "/livez", null).statusCode()).as(p.name + " /livez").isEqualTo(200);
			assertThat(get(p.baseUrl() + "/actuator/prometheus", null).statusCode()).as(p.name + " actuator")
				.isIn(401, 403, 404);
			assertThat(get("http://127.0.0.1:" + p.managementPort + "/actuator/health", null).statusCode())
				.as(p.name + " management port").isEqualTo(200);
		}
	}

	@Test
	@Order(100)
	void gatewayFailsFastWhenArticleServiceIsDown() throws Exception {
		article.close();
		HttpResponse<Void> response = HTTP.send(HttpRequest.newBuilder(URI.create(gateway.baseUrl() + "/v1/articles/1"))
			.timeout(Duration.ofSeconds(15)).build(), HttpResponse.BodyHandlers.discarding());
		// 503 while the registry still lists the stopped instance (refused) and after it is dropped (no instance).
		assertThat(response.statusCode()).isEqualTo(503);
		assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
		assertThat(gateway.isAlive()).isTrue();
	}

	// ---- helpers ----

	private static void awaitGatewayKnowsArticleService() {
		// The gateway's registry cache refreshes on an interval; until then the route has no instance.
		await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(500))
			.until(() -> get(gateway.baseUrl() + "/v1/articles/1", null).statusCode() == 404); // 503 until then
	}

	private static List<String> registeredUp() throws Exception {
		HttpResponse<String> response = get(registry.baseUrl() + "/eureka/apps", basic(eurekaPassword));
		JsonNode apps = JSON.readTree(response.body()).path("applications").path("application");
		List<String> up = new ArrayList<>();
		for (JsonNode app : apps) {
			for (JsonNode instance : app.path("instance")) {
				if ("UP".equals(instance.path("status").asString())) {
					up.add(app.path("name").asString());
				}
			}
		}
		return up;
	}

	private static HttpResponse<String> get(String url, String authorization) throws Exception {
		var builder = HttpRequest.newBuilder(URI.create(url)).header("Accept", "application/json")
			.timeout(Duration.ofSeconds(5));
		if (authorization != null) {
			builder.header("Authorization", authorization);
		}
		return HTTP.send(builder.build(), HttpResponse.BodyHandlers.ofString());
	}

	private static String basic(String password) {
		return "Basic " + Base64.getEncoder().encodeToString(("khabar:" + password).getBytes(StandardCharsets.UTF_8));
	}

	private static String randomSecret() {
		byte[] bytes = new byte[24];
		new SecureRandom().nextBytes(bytes);
		return HexFormat.of().formatHex(bytes);
	}

}
