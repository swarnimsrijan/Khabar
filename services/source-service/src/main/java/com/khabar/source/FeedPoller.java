package com.khabar.source;

import com.khabar.platform.BoundedExecutor;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Polls every configured feed on a fixed delay. Each feed is one task on a
 * {@link BoundedExecutor} (virtual threads, a global cap, a deadline per feed),
 * so one slow or broken publisher never holds up the others.
 */
class FeedPoller {

	private static final Logger log = LoggerFactory.getLogger(FeedPoller.class);

	private final SourceProperties properties;

	private final SafeFetcher fetcher;

	private final ArticleClient articles;

	private final BoundedExecutor executor;

	private final MeterRegistry meters;

	/** Last ETag / Last-Modified per feed URL, for conditional GET. In memory: a restart costs one full fetch. */
	private final Map<String, SafeFetcher.Validators> validators = new ConcurrentHashMap<>();

	FeedPoller(SourceProperties properties, SafeFetcher fetcher, ArticleClient articles, BoundedExecutor executor,
			MeterRegistry meters) {
		this.properties = properties;
		this.fetcher = fetcher;
		this.articles = articles;
		this.executor = executor;
		this.meters = meters;
	}

	/** Outcome of one feed in one round. */
	enum Status {
		INGESTED, NOT_MODIFIED, FAILED
	}

	@Scheduled(initialDelayString = "${khabar.sources.initial-delay:30s}", fixedDelayString = "${khabar.sources.poll-interval:10m}")
	void scheduled() {
		pollAll();
	}

	Map<String, Status> pollAll() {
		List<SourceProperties.Feed> feeds = properties.feeds();
		List<Callable<Status>> tasks = feeds.stream().<Callable<Status>>map(feed -> () -> poll(feed)).toList();
		Duration deadline = properties.fetchTimeout().multipliedBy(2);
		List<BoundedExecutor.Outcome<Status>> outcomes = executor.invokeAll(tasks, deadline);
		Map<String, Status> result = new java.util.LinkedHashMap<>();
		for (int i = 0; i < feeds.size(); i++) {
			BoundedExecutor.Outcome<Status> outcome = outcomes.get(i);
			Status status = outcome.succeeded() ? outcome.value() : Status.FAILED;
			if (!outcome.succeeded()) {
				log.warn("feed {} failed: {}", feeds.get(i).name(), describe(outcome.error()));
			}
			counter(feeds.get(i), status).increment();
			result.put(feeds.get(i).name(), status);
		}
		return result;
	}

	private Status poll(SourceProperties.Feed feed) throws Exception {
		URI uri = URI.create(feed.url());
		SafeFetcher.Result fetched = fetcher.fetch(uri, validators.getOrDefault(feed.url(), SafeFetcher.Validators.NONE));
		if (fetched instanceof SafeFetcher.Result.NotModified) {
			return Status.NOT_MODIFIED;
		}
		SafeFetcher.Result.Fetched body = (SafeFetcher.Result.Fetched) fetched;
		List<FeedParser.Item> items = FeedParser.parse(body.body(), body.finalUri(), feed, properties.maxItemsPerFeed());
		ArticleClient.Result result = items.isEmpty() ? new ArticleClient.Result(0, 0, 0) : articles.ingest(items);
		// Only remember validators once the articles are safely stored, so a failed ingest is retried.
		validators.put(feed.url(), body.validators());
		meters.counter("khabar.source.articles", "feed", feed.name(), "result", "created").increment(result.created());
		meters.counter("khabar.source.articles", "feed", feed.name(), "result", "duplicate").increment(result.duplicates());
		meters.counter("khabar.source.articles", "feed", feed.name(), "result", "rejected").increment(result.rejected());
		log.info("feed {}: {} items, {} new, {} duplicates, {} rejected", feed.name(), items.size(), result.created(),
				result.duplicates(), result.rejected());
		return Status.INGESTED;
	}

	private Counter counter(SourceProperties.Feed feed, Status status) {
		return meters.counter("khabar.source.polls", "feed", feed.name(), "status", status.name().toLowerCase());
	}

	private static String describe(Throwable error) {
		Throwable root = error;
		while (root.getCause() != null && root != root.getCause()) {
			root = root.getCause();
		}
		return root.getClass().getSimpleName() + ": " + root.getMessage();
	}

}
