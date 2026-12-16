package com.khabar.source;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class SafeFetcherTest {

	/** Tests run on loopback, so allow exactly 127.0.0.1 (any port) and nothing else. */
	static final FetchPolicy ONLY_THIS_HOST = new FetchPolicy(
			a -> a.getHostAddress().equals("127.0.0.1"), port -> true);

	static SafeFetcher fetcher(FetchPolicy policy, int maxBytes) {
		return new SafeFetcher(policy, Duration.ofSeconds(5), maxBytes, 3);
	}

	@Test
	void fetchesWithBotUserAgentAndUsesConditionalGet() throws Exception {
		AtomicReference<String> agent = new AtomicReference<>();
		try (Stub stub = new Stub().on("/feed", ex -> {
			agent.set(ex.getRequestHeaders().getFirst("User-Agent"));
			if ("\"v1\"".equals(ex.getRequestHeaders().getFirst("If-None-Match"))) {
				Stub.send(ex, 304, "application/rss+xml", "");
				return;
			}
			ex.getResponseHeaders().add("ETag", "\"v1\"");
			Stub.send(ex, 200, "application/rss+xml", Stub.RSS);
		})) {
			SafeFetcher fetcher = fetcher(ONLY_THIS_HOST, 1_000_000);
			var first = (SafeFetcher.Result.Fetched) fetcher.fetch(URI.create(stub.url("/feed")), SafeFetcher.Validators.NONE);
			assertThat(new String(first.body())).contains("First &amp; foremost");
			assertThat(first.validators().etag()).isEqualTo("\"v1\"");
			assertThat(agent.get()).startsWith("KhabarBot/");
			assertThat(fetcher.fetch(URI.create(stub.url("/feed")), first.validators()))
				.isInstanceOf(SafeFetcher.Result.NotModified.class);
		}
	}

	@Test
	void followsAllowedRedirectsButChecksEveryHop() throws Exception {
		try (Stub stub = new Stub()
			.on("/old", ex -> {
				ex.getResponseHeaders().add("Location", "/feed");
				Stub.send(ex, 301, "text/plain", "");
			})
			.on("/feed", ex -> Stub.send(ex, 200, "application/rss+xml", Stub.RSS))
			.on("/to-metadata", ex -> {
				ex.getResponseHeaders().add("Location", "http://169.254.169.254/latest/meta-data/");
				Stub.send(ex, 302, "text/plain", "");
			})
			.on("/to-other-loopback", ex -> {
				ex.getResponseHeaders().add("Location", "http://127.0.0.2:" + ex.getLocalAddress().getPort() + "/feed");
				Stub.send(ex, 302, "text/plain", "");
			})
			.on("/loop", ex -> {
				ex.getResponseHeaders().add("Location", "/loop");
				Stub.send(ex, 302, "text/plain", "");
			})) {
			SafeFetcher fetcher = fetcher(ONLY_THIS_HOST, 1_000_000);
			var moved = (SafeFetcher.Result.Fetched) fetcher.fetch(URI.create(stub.url("/old")), SafeFetcher.Validators.NONE);
			assertThat(moved.finalUri().getPath()).isEqualTo("/feed");
			assertThatThrownBy(() -> fetcher.fetch(URI.create(stub.url("/to-metadata")), SafeFetcher.Validators.NONE))
				.hasMessageContaining("refused address 169.254.169.254");
			assertThatThrownBy(() -> fetcher.fetch(URI.create(stub.url("/to-other-loopback")), SafeFetcher.Validators.NONE))
				.hasMessageContaining("refused address 127.0.0.2");
			assertThatThrownBy(() -> fetcher.fetch(URI.create(stub.url("/loop")), SafeFetcher.Validators.NONE))
				.hasMessageContaining("too many redirects");
		}
	}

	@Test
	void theRealPolicyRefusesLocalTargetsBeforeConnecting() {
		SafeFetcher fetcher = fetcher(FetchPolicy.publicInternetOnly(), 1_000_000);
		assertThatThrownBy(() -> fetcher.fetch(URI.create("http://127.0.0.1/feed"), SafeFetcher.Validators.NONE))
			.hasMessageContaining("refused address 127.0.0.1");
		assertThatThrownBy(() -> fetcher.fetch(URI.create("http://localhost/feed"), SafeFetcher.Validators.NONE))
			.hasMessageContaining("refused address");
		assertThatThrownBy(() -> fetcher.fetch(URI.create("http://10.0.0.5/feed"), SafeFetcher.Validators.NONE))
			.hasMessageContaining("refused address 10.0.0.5");
		assertThatThrownBy(() -> fetcher.fetch(URI.create("https://example.com:6379/"), SafeFetcher.Validators.NONE))
			.hasMessageContaining("refused port 6379");
		assertThatThrownBy(() -> fetcher.fetch(URI.create("file:///etc/passwd"), SafeFetcher.Validators.NONE))
			.hasMessageContaining("refused URL");
		assertThatThrownBy(() -> fetcher.fetch(URI.create("http://user:pw@example.com/"), SafeFetcher.Validators.NONE))
			.hasMessageContaining("refused URL");
	}

	@Test
	void oversizedFeedsAndErrorsFail() throws Exception {
		try (Stub stub = new Stub()
			.on("/big", ex -> Stub.send(ex, 200, "application/rss+xml", "x".repeat(5000)))
			.on("/gone", ex -> Stub.send(ex, 404, "text/plain", "nope"))) {
			SafeFetcher fetcher = fetcher(ONLY_THIS_HOST, 4096);
			assertThatThrownBy(() -> fetcher.fetch(URI.create(stub.url("/big")), SafeFetcher.Validators.NONE))
				.hasMessageContaining("larger than 4096");
			assertThatThrownBy(() -> fetcher.fetch(URI.create(stub.url("/gone")), SafeFetcher.Validators.NONE))
				.hasMessageContaining("HTTP 404");
		}
	}

	@Test
	void logsNeverShowQueryStrings() {
		assertThat(SafeFetcher.safe(URI.create("https://feeds.example.com/rss?apikey=secret")))
			.isEqualTo("https://feeds.example.com/rss");
	}


}
