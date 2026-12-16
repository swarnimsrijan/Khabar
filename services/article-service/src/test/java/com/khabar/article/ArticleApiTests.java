package com.khabar.article;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ArticleApiTests {

	static final String INGEST_AUTH = HttpHeaders.encodeBasicAuth("source-service", "test-ingest-password-0001", null);

	@LocalServerPort
	int port;

	@Autowired
	JdbcClient jdbc;

	@BeforeEach
	void empty() {
		jdbc.sql("TRUNCATE article").update();
	}

	RestClient client() {
		return RestClient.builder().baseUrl("http://127.0.0.1:" + port)
			.defaultStatusHandler(HttpStatusCode::isError, (req, res) -> { })
			.build();
	}

	ResponseEntity<JsonNode> ingest(String auth, List<Map<String, Object>> articles) {
		RestClient.RequestBodySpec post = client().post().uri("/internal/articles").contentType(MediaType.APPLICATION_JSON);
		if (auth != null) {
			post = post.header(HttpHeaders.AUTHORIZATION, "Basic " + auth);
		}
		return post.body(Map.of("articles", articles)).retrieve().toEntity(JsonNode.class);
	}

	static Map<String, Object> article(String url, String title, Instant published) {
		return Map.of("url", url, "title", title, "summary", "<p>An <b>excerpt</b> <script>alert(1)</script>here.</p>",
				"sourceName", "Example News", "language", "en", "publishedAt", published.toString());
	}

	@Test
	void ingestNeedsTheIngestAccount() {
		List<Map<String, Object>> one = List.of(article("https://example.com/a", "A", Instant.now()));
		assertThat(ingest(null, one).getStatusCode().value()).isEqualTo(401);
		String wrong = HttpHeaders.encodeBasicAuth("source-service", "not-the-password-0001", null);
		assertThat(ingest(wrong, one).getStatusCode().value()).isEqualTo(401);
		assertThat(ingest(INGEST_AUTH, one).getStatusCode().value()).isEqualTo(200);
	}

	@Test
	void sameArticleWithTrackingParamsOrCaseDifferencesIsStoredOnce() {
		Instant t = Instant.parse("2026-12-01T10:00:00Z");
		JsonNode result = ingest(INGEST_AUTH, List.of(
				article("https://Example.com/world/story-1?utm_source=rss&id=7", "Story one", t),
				article("https://example.com:443/world/story-1?id=7&fbclid=x#top", "Story one again", t),
				article("https://example.com/world/story-2", "Story two", t)))
			.getBody();
		assertThat(result.get("created").asInt()).isEqualTo(2);
		assertThat(result.get("duplicates").asInt()).isEqualTo(1);
		assertThat(jdbc.sql("SELECT url FROM article ORDER BY url").query(String.class).list())
			.containsExactly("https://example.com/world/story-1?id=7", "https://example.com/world/story-2");

		// Re-sending the same batch (at-least-once delivery) creates nothing.
		JsonNode again = ingest(INGEST_AUTH, List.of(article("https://example.com/world/story-2", "Story two", t))).getBody();
		assertThat(again.get("created").asInt()).isZero();
	}

	@Test
	void unusableArticlesAreRejectedAndTextIsStoredPlain() {
		JsonNode result = ingest(INGEST_AUTH, List.of(
				article("javascript:alert(1)", "Bad scheme", Instant.now()),
				article("https://user:pw@example.com/x", "Credentials in URL", Instant.now()),
				article("/relative/path", "Relative", Instant.now()),
				article("https://example.com/ok", "<em>Good</em> &amp; clean", Instant.now())))
			.getBody();
		assertThat(result.get("rejected").asInt()).isEqualTo(3);
		assertThat(result.get("created").asInt()).isEqualTo(1);

		JsonNode page = client().get().uri("/v1/articles").retrieve().body(JsonNode.class);
		JsonNode item = page.get("items").get(0);
		assertThat(item.get("title").asString()).isEqualTo("Good & clean");
		assertThat(item.get("summary").asString()).isEqualTo("An excerpt here.");
	}

	@Test
	void futureTimestampsAreClampedToNow() {
		ingest(INGEST_AUTH, List.of(article("https://example.com/future", "From the future", Instant.now().plus(3, ChronoUnit.DAYS))));
		Instant stored = Instant.parse(client().get().uri("/v1/articles").retrieve().body(JsonNode.class)
			.get("items").get(0).get("publishedAt").asString());
		assertThat(stored).isBefore(Instant.now().plus(1, ChronoUnit.MINUTES));
	}

	@Test
	void listIsPublicNewestFirstAndPagesWithACursor() {
		Instant base = Instant.parse("2026-12-01T00:00:00Z");
		List<Map<String, Object>> batch = new ArrayList<>();
		for (int i = 0; i < 5; i++) {
			batch.add(article("https://example.com/n/" + i, "News " + i, base.plus(i, ChronoUnit.HOURS)));
		}
		ingest(INGEST_AUTH, batch);

		List<String> titles = new ArrayList<>();
		String cursor = null;
		int pages = 0;
		do {
			String uri = "/v1/articles?limit=2" + (cursor == null ? "" : "&cursor=" + cursor);
			JsonNode page = client().get().uri(uri).retrieve().body(JsonNode.class);
			page.get("items").forEach(i -> titles.add(i.get("title").asString()));
			cursor = page.get("nextCursor").isNull() ? null : page.get("nextCursor").asString();
			pages++;
		} while (cursor != null && pages < 10);
		assertThat(titles).containsExactly("News 4", "News 3", "News 2", "News 1", "News 0");
		assertThat(pages).isEqualTo(3);
	}

	@Test
	void singleArticleAndErrors() {
		ingest(INGEST_AUTH, List.of(article("https://example.com/one", "Just one", Instant.now())));
		long id = jdbc.sql("SELECT id FROM article").query(Long.class).single();
		assertThat(client().get().uri("/v1/articles/" + id).retrieve().body(JsonNode.class).get("title").asString())
			.isEqualTo("Just one");
		assertThat(client().get().uri("/v1/articles/" + (id + 1000)).retrieve().toBodilessEntity().getStatusCode().value())
			.isEqualTo(404);
		assertThat(client().get().uri("/v1/articles?cursor=not-a-cursor").retrieve().toBodilessEntity().getStatusCode().value())
			.isEqualTo(400);
	}

	@Test
	void oversizedOrEmptyBatchesAreBadRequests() {
		List<Map<String, Object>> many = new ArrayList<>();
		for (int i = 0; i < 101; i++) {
			many.add(article("https://example.com/m/" + i, "M", Instant.now()));
		}
		assertThat(ingest(INGEST_AUTH, many).getStatusCode().value()).isEqualTo(400);
		assertThat(ingest(INGEST_AUTH, List.of()).getStatusCode().value()).isEqualTo(400);
	}

	@Test
	void writesAndOtherPathsStayClosed() {
		assertThat(client().post().uri("/v1/articles").contentType(MediaType.APPLICATION_JSON).body("{}")
			.retrieve().toBodilessEntity().getStatusCode().value()).isIn(401, 403);
		assertThat(client().delete().uri("/v1/articles/1").header(HttpHeaders.AUTHORIZATION, "Basic " + INGEST_AUTH)
			.retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(403);
	}

}
