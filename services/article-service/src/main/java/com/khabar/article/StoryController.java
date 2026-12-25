package com.khabar.article;

import com.khabar.article.Articles.ArticleView;
import com.khabar.article.FeedController.SourceRef;
import com.khabar.article.FeedController.StorySummary;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * One story with everything the detail page shows ({@code GET /v1/stories/{id}}).
 *
 * <p>While every story is a single article, the story has one claim: the publisher's
 * excerpt, a reported fact citing that article. {@code related} is other coverage
 * with a similar title from around the same time; story clustering will fold those
 * into the story itself without changing this contract.
 */
@RestController
class StoryController {

	static final int RELATED_LIMIT = 5;

	private static final Pattern ARTICLE_STORY = Pattern.compile("article-(\\d{1,18})");

	private final ArticleStore store;

	StoryController(ArticleStore store) {
		this.store = store;
	}

	/** A statement in the story and the sources (article ids) that support it. */
	record Claim(String text, String kind, List<String> sourceIds) {
	}

	record StoryDetail(String id, String headline, String summary, String kind, List<String> topics, Instant eventAt,
			Instant updatedAt, List<SourceRef> sources, String language, List<Claim> claims,
			List<StorySummary> related) {
	}

	@GetMapping("/v1/stories/{id}")
	ResponseEntity<StoryDetail> story(@PathVariable String id) {
		return ResponseEntity.of(articleId(id).flatMap(store::find).map(this::detail));
	}

	private StoryDetail detail(ArticleView article) {
		StorySummary s = FeedController.story(article);
		List<Claim> claims = s.summary().isEmpty() ? List.of()
				: List.of(new Claim(s.summary(), s.kind(), List.of(String.valueOf(article.id()))));
		List<StorySummary> related = store.related(article.id(), RELATED_LIMIT)
			.stream()
			.map(FeedController::story)
			.toList();
		return new StoryDetail(s.id(), s.headline(), s.summary(), s.kind(), s.topics(), s.eventAt(), s.updatedAt(),
				s.sources(), article.language(), claims, related);
	}

	/** Unknown id shapes are simply not found, never an error. */
	static Optional<Long> articleId(String storyId) {
		var m = ARTICLE_STORY.matcher(storyId);
		return m.matches() ? Optional.of(Long.parseLong(m.group(1))) : Optional.empty();
	}

}
