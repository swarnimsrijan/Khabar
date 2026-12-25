package com.khabar.article;

import com.khabar.article.Articles.ArticlePage;
import com.khabar.article.Articles.ArticleView;
import com.khabar.article.Articles.IngestItem;
import com.khabar.article.Articles.IngestResult;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Stores articles idempotently and reads them newest first. */
@Service
class ArticleStore {

	static final int TITLE_MAX = 500;

	static final int SUMMARY_MAX = 2000;

	static final int PAGE_MAX = 50;

	static final double RELATED_MIN_SIMILARITY = 0.3;

	static final Duration RELATED_WINDOW = Duration.ofDays(3);

	/** Publishers sometimes stamp articles in the future; clamp to "now". */
	private static final Duration CLOCK_SKEW = Duration.ofMinutes(5);

	private static final Pattern LANGUAGE = Pattern.compile("^[a-z]{2,3}(-[A-Za-z0-9]{2,8})*$");

	private final JdbcClient jdbc;

	private final Clock clock;

	ArticleStore(JdbcClient jdbc, Optional<Clock> clock) {
		this.jdbc = jdbc;
		this.clock = clock.orElse(Clock.systemUTC());
	}

	@Transactional
	IngestResult ingest(List<IngestItem> items) {
		int created = 0;
		int duplicates = 0;
		int rejected = 0;
		Instant now = clock.instant();
		for (IngestItem item : items) {
			Optional<String> url = UrlCanonicalizer.canonicalize(item.url());
			String title = TextCleaner.plain(item.title(), TITLE_MAX);
			String source = TextCleaner.plain(item.sourceName(), 200);
			if (url.isEmpty() || title == null || source == null) {
				rejected++;
				continue;
			}
			Instant published = item.publishedAt() == null || item.publishedAt().isAfter(now.plus(CLOCK_SKEW)) ? now
					: item.publishedAt();
			int inserted = jdbc.sql("""
					INSERT INTO article (url, url_hash, title, summary, source_name, language, published_at)
					VALUES (:url, :hash, :title, :summary, :source, :language, :published)
					ON CONFLICT (url_hash) DO NOTHING
					""")
				.param("url", url.get())
				.param("hash", sha256(url.get()))
				.param("title", title)
				.param("summary", TextCleaner.plain(item.summary(), SUMMARY_MAX))
				.param("source", source)
				.param("language", language(item.language()))
				.param("published", Timestamp.from(published.truncatedTo(ChronoUnit.MICROS)))
				.update();
			if (inserted == 1) {
				created++;
			}
			else {
				duplicates++;
			}
		}
		return new IngestResult(items.size(), created, duplicates, rejected);
	}

	Optional<ArticleView> find(long id) {
		return jdbc.sql("SELECT id, url, title, summary, source_name, language, published_at FROM article WHERE id = :id")
			.param("id", id)
			.query(ArticleStore::view)
			.optional();
	}

	/**
	 * Other coverage of the same event: titles at least {@link #RELATED_MIN_SIMILARITY} alike
	 * (pg_trgm) and published within {@link #RELATED_WINDOW} of the article, most alike first.
	 * Empty when the article doesn't exist.
	 */
	List<ArticleView> related(long id, int limit) {
		return jdbc.sql("""
				SELECT a.id, a.url, a.title, a.summary, a.source_name, a.language, a.published_at
				FROM article t
				JOIN article a ON a.id <> t.id
					AND a.published_at BETWEEN t.published_at - CAST(:window AS interval)
						AND t.published_at + CAST(:window AS interval)
					AND similarity(a.title, t.title) >= :similarity
				WHERE t.id = :id
				ORDER BY similarity(a.title, t.title) DESC, a.published_at DESC, a.id DESC
				LIMIT :limit
				""")
			.param("id", id)
			.param("window", RELATED_WINDOW.toHours() + " hours")
			.param("similarity", RELATED_MIN_SIMILARITY)
			.param("limit", Math.clamp(limit, 1, PAGE_MAX))
			.query(ArticleStore::view)
			.list();
	}

	/** Newest first; the cursor is the (published_at, id) of the last item of the previous page. */
	ArticlePage latest(int limit, String cursor) {
		int size = Math.clamp(limit, 1, PAGE_MAX);
		Cursor after = Cursor.decode(cursor);
		List<ArticleView> rows = jdbc.sql("""
				SELECT id, url, title, summary, source_name, language, published_at FROM article
				WHERE (CAST(:published AS timestamptz) IS NULL OR (published_at, id) < (:published, :id))
				ORDER BY published_at DESC, id DESC
				LIMIT :limit
				""")
			.param("published", after == null ? null : Timestamp.from(after.publishedAt()))
			.param("id", after == null ? 0L : after.id())
			.param("limit", size + 1)
			.query(ArticleStore::view)
			.list();
		boolean more = rows.size() > size;
		List<ArticleView> page = more ? rows.subList(0, size) : rows;
		String next = more ? new Cursor(page.getLast().publishedAt(), page.getLast().id()).encode() : null;
		return new ArticlePage(List.copyOf(page), next);
	}

	private static ArticleView view(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
		return new ArticleView(rs.getLong("id"), rs.getString("url"), rs.getString("title"), rs.getString("summary"),
				rs.getString("source_name"), rs.getString("language"), rs.getTimestamp("published_at").toInstant());
	}

	private static String language(String raw) {
		if (raw == null) {
			return null;
		}
		String tag = raw.strip().replace('_', '-');
		int dash = tag.indexOf('-');
		tag = dash < 0 ? tag.toLowerCase(Locale.ROOT) : tag.substring(0, dash).toLowerCase(Locale.ROOT) + tag.substring(dash);
		return LANGUAGE.matcher(tag).matches() ? tag : null;
	}

	static byte[] sha256(String text) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Opaque to clients: base64url of (epoch micros, id). Anything malformed is a bad request. */
	record Cursor(Instant publishedAt, long id) {

		String encode() {
			ByteBuffer buffer = ByteBuffer.allocate(16);
			buffer.putLong(ChronoUnit.MICROS.between(Instant.EPOCH, publishedAt)).putLong(id);
			return Base64.getUrlEncoder().withoutPadding().encodeToString(buffer.array());
		}

		static Cursor decode(String value) {
			if (value == null || value.isEmpty()) {
				return null;
			}
			byte[] bytes;
			try {
				bytes = Base64.getUrlDecoder().decode(value);
			}
			catch (IllegalArgumentException e) {
				throw new InvalidCursorException();
			}
			if (bytes.length != 16) {
				throw new InvalidCursorException();
			}
			ByteBuffer buffer = ByteBuffer.wrap(bytes);
			return new Cursor(Instant.EPOCH.plus(buffer.getLong(), ChronoUnit.MICROS), buffer.getLong());
		}

	}

	static class InvalidCursorException extends RuntimeException {

		InvalidCursorException() {
			super("invalid cursor");
		}

	}

}
