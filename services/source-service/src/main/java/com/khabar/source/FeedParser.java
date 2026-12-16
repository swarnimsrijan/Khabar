package com.khabar.source;

import com.rometools.rome.feed.synd.SyndContent;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.FeedException;
import com.rometools.rome.io.SyndFeedInput;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.xml.sax.InputSource;

/** RSS/Atom to ingest items. Text cleanup and URL canonicalization happen in article-service. */
final class FeedParser {

	private FeedParser() {
	}

	record Item(String url, String title, String summary, String sourceName, String language, Instant publishedAt) {
	}

	static List<Item> parse(byte[] body, URI feedUri, SourceProperties.Feed feed, int maxItems) {
		SyndFeed parsed;
		try {
			SyndFeedInput input = new SyndFeedInput();
			input.setAllowDoctypes(false); // no DTDs, so no external entities (XXE)
			parsed = input.build(new InputSource(new ByteArrayInputStream(body)));
		}
		catch (FeedException | IllegalArgumentException e) {
			throw new SafeFetcher.FetchException("not a feed at " + SafeFetcher.safe(feedUri) + ": " + e.getMessage());
		}
		String language = feed.language() != null ? feed.language() : parsed.getLanguage();
		List<Item> items = new ArrayList<>();
		for (SyndEntry entry : parsed.getEntries()) {
			if (items.size() >= maxItems) {
				break;
			}
			String link = link(entry, feedUri);
			if (link == null || entry.getTitle() == null || entry.getTitle().isBlank()) {
				continue;
			}
			items.add(new Item(link, entry.getTitle(), summary(entry), feed.name(), language, published(entry)));
		}
		return items;
	}

	private static String link(SyndEntry entry, URI feedUri) {
		String raw = entry.getLink() != null ? entry.getLink() : entry.getUri();
		if (raw == null || raw.isBlank()) {
			return null;
		}
		try {
			// Relative links resolve against the feed; article-service rejects anything not http(s).
			return feedUri.resolve(raw.strip()).toString();
		}
		catch (IllegalArgumentException e) {
			return null;
		}
	}

	private static String summary(SyndEntry entry) {
		SyndContent description = entry.getDescription();
		if (description != null && description.getValue() != null) {
			return truncate(description.getValue());
		}
		if (!entry.getContents().isEmpty() && entry.getContents().getFirst().getValue() != null) {
			return truncate(entry.getContents().getFirst().getValue());
		}
		return null;
	}

	/** Raw HTML can be long; article-service keeps 2000 characters of plain text anyway. */
	private static String truncate(String html) {
		return html.length() > 20_000 ? html.substring(0, 20_000) : html;
	}

	private static Instant published(SyndEntry entry) {
		Date date = entry.getPublishedDate() != null ? entry.getPublishedDate() : entry.getUpdatedDate();
		return date == null ? null : date.toInstant();
	}

}
