package com.khabar.source;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/** Writes articles to article-service's internal ingest endpoint, 100 per call. */
class ArticleClient {

	static final int BATCH = 100;

	record Result(int created, int duplicates, int rejected) {

		Result plus(Result other) {
			return new Result(created + other.created, duplicates + other.duplicates, rejected + other.rejected);
		}

	}

	private final RestClient client;

	ArticleClient(RestClient client) {
		this.client = client;
	}

	Result ingest(List<FeedParser.Item> items) {
		Result total = new Result(0, 0, 0);
		for (int from = 0; from < items.size(); from += BATCH) {
			List<FeedParser.Item> batch = items.subList(from, Math.min(items.size(), from + BATCH));
			Result result = client.post()
				.uri("/internal/articles")
				.contentType(MediaType.APPLICATION_JSON)
				.body(Map.of("articles", batch.stream().map(ArticleClient::json).toList()))
				.retrieve()
				.body(Result.class);
			total = total.plus(result);
		}
		return total;
	}

	private static Map<String, Object> json(FeedParser.Item item) {
		var map = new java.util.LinkedHashMap<String, Object>();
		map.put("url", item.url());
		map.put("title", item.title());
		map.put("summary", item.summary());
		map.put("sourceName", item.sourceName());
		map.put("language", item.language());
		map.put("publishedAt", item.publishedAt() == null ? null : item.publishedAt().toString());
		return map;
	}

	static String basic(String username, String password) {
		return "Basic " + HttpHeaders.encodeBasicAuth(username, password, null);
	}

}
