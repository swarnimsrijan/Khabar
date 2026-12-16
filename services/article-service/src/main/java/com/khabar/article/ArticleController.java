package com.khabar.article;

import com.khabar.article.Articles.ArticlePage;
import com.khabar.article.Articles.ArticleView;
import com.khabar.article.Articles.IngestRequest;
import com.khabar.article.Articles.IngestResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public reads under {@code /v1/articles} (routed by the gateway) and the
 * internal ingest endpoint for source-service (never routed by the gateway,
 * and protected by its own service account).
 */
@RestController
class ArticleController {

	private final ArticleStore store;

	ArticleController(ArticleStore store) {
		this.store = store;
	}

	@GetMapping("/v1/articles")
	ArticlePage latest(@RequestParam(defaultValue = "20") int limit, @RequestParam(required = false) String cursor) {
		return store.latest(limit, cursor);
	}

	@GetMapping("/v1/articles/{id}")
	ResponseEntity<ArticleView> one(@PathVariable long id) {
		return ResponseEntity.of(store.find(id));
	}

	@PostMapping("/internal/articles")
	IngestResult ingest(@Valid @RequestBody IngestRequest request) {
		return store.ingest(request.articles());
	}

	@ExceptionHandler(ArticleStore.InvalidCursorException.class)
	ProblemDetail invalidCursor(ArticleStore.InvalidCursorException e) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "invalid cursor");
	}

}
