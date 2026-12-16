package com.khabar.article;

import com.khabar.article.Articles.ArticlePage;
import com.khabar.article.Articles.ArticleView;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The briefing feed the web and mobile apps read ({@code GET /v1/feed}).
 *
 * <p>Until story clustering and summaries exist, every article is its own
 * single-source story: the headline is the article title, the summary is the
 * publisher's own excerpt, and the kind is {@code fact} ("Reported"), because
 * the text is the publisher's report, not Khabar's analysis. The contract is
 * the one the apps already use, so multi-source stories can replace these
 * without an app change.
 */
@RestController
class FeedController {

	/** Must match {@code ClaimKind} in the apps: fact, analysis, forecast. */
	static final String REPORTED = "fact";

	private final ArticleStore store;

	FeedController(ArticleStore store) {
		this.store = store;
	}

	record SourceRef(String articleId, String publisher, String title, String url, Instant publishedAt) {
	}

	record StorySummary(String id, String headline, String summary, String kind, List<String> topics, Instant eventAt,
			Instant updatedAt, List<SourceRef> sources) {
	}

	record FeedPage(List<StorySummary> items, String nextCursor) {
	}

	@GetMapping("/v1/feed")
	FeedPage feed(@RequestParam(defaultValue = "20") int limit, @RequestParam(required = false) String cursor) {
		ArticlePage page = store.latest(limit, cursor);
		return new FeedPage(page.items().stream().map(FeedController::story).toList(), page.nextCursor());
	}

	static StorySummary story(ArticleView article) {
		String id = String.valueOf(article.id());
		return new StorySummary("article-" + id, article.title(), article.summary() == null ? "" : article.summary(),
				REPORTED, List.of(), null, article.publishedAt(),
				List.of(new SourceRef(id, article.source(), article.title(), article.url(), article.publishedAt())));
	}

	@ExceptionHandler(ArticleStore.InvalidCursorException.class)
	ProblemDetail invalidCursor(ArticleStore.InvalidCursorException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "invalid cursor");
	}

}
