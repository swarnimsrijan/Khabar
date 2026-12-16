package com.khabar.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class FeedParserTest {

	static final URI FEED = URI.create("https://example.com/rss.xml");

	static final SourceProperties.Feed SOURCE = new SourceProperties.Feed("Example News", FEED.toString(), null);

	@Test
	void rssItemsBecomeIngestItems() {
		List<FeedParser.Item> items = FeedParser.parse(Stub.RSS.getBytes(StandardCharsets.UTF_8), FEED, SOURCE, 50);
		assertThat(items).hasSize(2); // the item without a title is skipped
		FeedParser.Item first = items.get(0);
		assertThat(first.title()).isEqualTo("First & foremost");
		assertThat(first.url()).isEqualTo("https://example.com/news/1?utm_source=rss");
		assertThat(first.summary()).contains("<b>bold</b>"); // cleaned to plain text by article-service
		assertThat(first.sourceName()).isEqualTo("Example News");
		assertThat(first.language()).isEqualTo("en-gb");
		assertThat(first.publishedAt()).isEqualTo(Instant.parse("2026-12-15T10:00:00Z"));
		assertThat(items.get(1).url()).isEqualTo("https://example.com/news/2");
	}

	@Test
	void atomWorksAndConfiguredLanguageWins() {
		String atom = """
				<?xml version="1.0" encoding="utf-8"?>
				<feed xmlns="http://www.w3.org/2005/Atom"><title>A</title><id>urn:a</id><updated>2026-12-15T08:00:00Z</updated>
				<entry><title>Atom story</title><id>urn:1</id><link href="https://example.org/a/1"/>
				<updated>2026-12-15T08:00:00Z</updated><summary>Short</summary></entry></feed>
				""";
		SourceProperties.Feed hindi = new SourceProperties.Feed("Atom", "https://example.org/atom", "hi");
		List<FeedParser.Item> items = FeedParser.parse(atom.getBytes(StandardCharsets.UTF_8),
				URI.create("https://example.org/atom"), hindi, 50);
		assertThat(items).singleElement().satisfies(item -> {
			assertThat(item.url()).isEqualTo("https://example.org/a/1");
			assertThat(item.summary()).isEqualTo("Short");
			assertThat(item.language()).isEqualTo("hi");
			assertThat(item.publishedAt()).isEqualTo(Instant.parse("2026-12-15T08:00:00Z"));
		});
	}

	@Test
	void doctypesAreRefusedSoExternalEntitiesCannotBeRead() {
		String xxe = """
				<?xml version="1.0"?>
				<!DOCTYPE rss [<!ENTITY secret SYSTEM "file:///etc/passwd">]>
				<rss version="2.0"><channel><title>x</title><item><title>&secret;</title><link>https://e.com/1</link></item></channel></rss>
				""";
		assertThatThrownBy(() -> FeedParser.parse(xxe.getBytes(StandardCharsets.UTF_8), FEED, SOURCE, 50))
			.hasMessageContaining("not a feed");
	}

	@Test
	void itemsAreCappedPerFeed() {
		assertThat(FeedParser.parse(Stub.RSS.getBytes(StandardCharsets.UTF_8), FEED, SOURCE, 1)).hasSize(1);
	}

	@Test
	void garbageIsNotAFeed() {
		assertThatThrownBy(() -> FeedParser.parse("<html>nope</html>".getBytes(StandardCharsets.UTF_8), FEED, SOURCE, 5))
			.hasMessageContaining("not a feed");
	}

}
