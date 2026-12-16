package com.khabar.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatusCode;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

/**
 * The whole poll loop against a stub publisher and a stub article-service
 * (found through the simple discovery client, as the registry would).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(SourceServiceTests.LoopbackFeeds.class)
class SourceServiceTests {

	/** The stub publisher is on loopback, which the real policy (rightly) refuses. */
	@TestConfiguration
	static class LoopbackFeeds {

		@Bean
		@org.springframework.context.annotation.Primary
		FetchPolicy loopbackFetchPolicy() {
			return SafeFetcherTest.ONLY_THIS_HOST;
		}

	}

	static Stub publisher;

	static Stub articleService;

	static final List<String> ingested = new CopyOnWriteArrayList<>();

	static final List<String> authorizations = new CopyOnWriteArrayList<>();

	@BeforeAll
	static void stubs() throws Exception {
		publisher = new Stub()
			.on("/rss", ex -> {
				if ("\"v1\"".equals(ex.getRequestHeaders().getFirst("If-None-Match"))) {
					Stub.send(ex, 304, "application/rss+xml", "");
					return;
				}
				ex.getResponseHeaders().add("ETag", "\"v1\"");
				Stub.send(ex, 200, "application/rss+xml", Stub.RSS);
			})
			.on("/broken", ex -> Stub.send(ex, 500, "text/plain", "down"));
		articleService = new Stub().on("/internal/articles", ex -> {
			authorizations.add(ex.getRequestHeaders().getFirst("Authorization"));
			ingested.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			Stub.send(ex, 200, "application/json", "{\"received\":2,\"created\":2,\"duplicates\":0,\"rejected\":0}");
		});
	}

	@AfterAll
	static void stop() {
		publisher.close();
		articleService.close();
	}

	@DynamicPropertySource
	static void properties(DynamicPropertyRegistry registry) {
		registry.add("spring.cloud.discovery.client.simple.instances.article-service[0].uri",
				() -> articleService.url(""));
		registry.add("khabar.sources.feeds[0].name", () -> "Working feed");
		registry.add("khabar.sources.feeds[0].url", () -> publisher.url("/rss"));
		registry.add("khabar.sources.feeds[1].name", () -> "Broken feed");
		registry.add("khabar.sources.feeds[1].url", () -> publisher.url("/broken"));
		registry.add("khabar.sources.feeds[2].name", () -> "Metadata endpoint");
		registry.add("khabar.sources.feeds[2].url", () -> "http://169.254.169.254/latest/meta-data/");
	}

	@Autowired
	FeedPoller poller;

	@LocalServerPort
	int port;

	@Test
	void pollsFeedsIngestsNewItemsAndIsolatesFailures() {
		Map<String, FeedPoller.Status> first = poller.pollAll();
		assertThat(first).containsExactly(Map.entry("Working feed", FeedPoller.Status.INGESTED),
				Map.entry("Broken feed", FeedPoller.Status.FAILED), Map.entry("Metadata endpoint", FeedPoller.Status.FAILED));
		assertThat(ingested).hasSize(1);
		assertThat(ingested.getFirst()).contains("\"title\":\"First & foremost\"", "\"sourceName\":\"Working feed\"",
				"\"url\":\"" + publisher.url("/news/2") + "\""); // relative links resolve against the feed
		assertThat(authorizations.getFirst()).startsWith("Basic ");

		// Second round: the publisher answers 304 and nothing is re-sent.
		Map<String, FeedPoller.Status> second = poller.pollAll();
		assertThat(second.get("Working feed")).isEqualTo(FeedPoller.Status.NOT_MODIFIED);
		assertThat(ingested).hasSize(1);
	}

	@Test
	void noPublicApiOnlyProbes() {
		RestClient client = RestClient.builder().baseUrl("http://127.0.0.1:" + port)
			.defaultStatusHandler(HttpStatusCode::isError, (req, res) -> { })
			.build();
		assertThat(client.get().uri("/readyz").retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(200);
		assertThat(client.get().uri("/v1/sources").retrieve().toBodilessEntity().getStatusCode().value()).isIn(401, 403);
	}

}
