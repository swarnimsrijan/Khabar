package com.khabar.article;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/** API shapes of article-service. */
final class Articles {

	private Articles() {
	}

	/** What the apps see. */
	record ArticleView(long id, String url, String title, String summary, String source, String language,
			Instant publishedAt) {
	}

	record ArticlePage(List<ArticleView> items, String nextCursor) {
	}

	/** One article from source-service. Text may contain HTML; it is cleaned on the way in. */
	record IngestItem(@NotBlank @Size(max = 2048) String url, @NotBlank @Size(max = 4000) String title,
			@Size(max = 20000) String summary, @NotBlank @Size(max = 200) String sourceName,
			@Size(max = 35) String language, Instant publishedAt) {
	}

	record IngestRequest(@NotNull @Size(min = 1, max = 100) List<@Valid @NotNull IngestItem> articles) {
	}

	/** {@code created} new rows; {@code duplicates} already known; {@code rejected} unusable (bad URL, empty title). */
	record IngestResult(int received, int created, int duplicates, int rejected) {
	}

}
