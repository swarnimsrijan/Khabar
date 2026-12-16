package com.khabar.source;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

/**
 * Fetches one feed under {@link FetchPolicy}: every hop's address is resolved
 * and checked before connecting, redirects are followed by hand (and checked
 * again), bodies are capped, and conditional GET keeps repeat polls cheap for
 * the publisher.
 *
 * <p>Residual risk: the HTTP client resolves the host again when it connects, so
 * a hostile DNS server could answer differently the second time (DNS
 * rebinding). Feeds are configured by the operator, not by users, which keeps
 * this out of reach of untrusted input.
 */
class SafeFetcher {

	static final String USER_AGENT = "KhabarBot/0.1 (+https://github.com/swarnimsrijan/Khabar)";

	private final FetchPolicy policy;

	private final HttpClient http;

	private final Duration timeout;

	private final int maxBytes;

	private final int maxRedirects;

	SafeFetcher(FetchPolicy policy, Duration timeout, int maxBytes, int maxRedirects) {
		this.policy = policy;
		this.timeout = timeout;
		this.maxBytes = maxBytes;
		this.maxRedirects = maxRedirects;
		this.http = HttpClient.newBuilder()
			.followRedirects(HttpClient.Redirect.NEVER)
			.connectTimeout(Duration.ofSeconds(5))
			.build();
	}

	/** Validators from the previous successful fetch, sent back so the publisher can answer 304. */
	record Validators(String etag, String lastModified) {

		static final Validators NONE = new Validators(null, null);

	}

	sealed interface Result {

		record Fetched(byte[] body, URI finalUri, Validators validators) implements Result {
		}

		record NotModified() implements Result {
		}

	}

	Result fetch(URI start, Validators validators) throws IOException, InterruptedException {
		URI uri = start;
		for (int hop = 0; hop <= maxRedirects; hop++) {
			check(uri);
			HttpRequest.Builder request = HttpRequest.newBuilder(uri)
				.timeout(timeout)
				.header("User-Agent", USER_AGENT)
				.header("Accept", "application/rss+xml, application/atom+xml, application/xml;q=0.9, text/xml;q=0.8");
			if (hop == 0 && validators.etag() != null) {
				request.header("If-None-Match", validators.etag());
			}
			if (hop == 0 && validators.lastModified() != null) {
				request.header("If-Modified-Since", validators.lastModified());
			}
			HttpResponse<InputStream> response = http.send(request.GET().build(), HttpResponse.BodyHandlers.ofInputStream());
			int status = response.statusCode();
			if (status == 304) {
				response.body().close();
				return new Result.NotModified();
			}
			if (status >= 300 && status < 400) {
				response.body().close();
				Optional<String> location = response.headers().firstValue("Location");
				if (location.isEmpty()) {
					throw new FetchException("redirect without Location from " + safe(uri));
				}
				uri = uri.resolve(location.get());
				continue;
			}
			if (status != 200) {
				response.body().close();
				throw new FetchException("HTTP " + status + " from " + safe(uri));
			}
			byte[] body = readCapped(response.body(), uri);
			return new Result.Fetched(body, uri, new Validators(response.headers().firstValue("ETag").orElse(null),
					response.headers().firstValue("Last-Modified").orElse(null)));
		}
		throw new FetchException("too many redirects from " + safe(start));
	}

	private void check(URI uri) {
		if (!policy.allowsScheme(uri) || uri.getHost() == null || uri.getRawUserInfo() != null) {
			throw new FetchException("refused URL " + safe(uri));
		}
		if (!policy.ports().test(FetchPolicy.port(uri))) {
			throw new FetchException("refused port " + FetchPolicy.port(uri) + " for " + safe(uri));
		}
		InetAddress[] addresses;
		try {
			addresses = InetAddress.getAllByName(uri.getHost());
		}
		catch (UnknownHostException e) {
			throw new FetchException("unknown host " + uri.getHost());
		}
		for (InetAddress address : addresses) {
			// Every answer must be allowed: one internal address in a round-robin set is enough to refuse.
			if (!policy.addresses().test(address)) {
				throw new FetchException("refused address " + address.getHostAddress() + " for " + uri.getHost());
			}
		}
	}

	private byte[] readCapped(InputStream in, URI uri) throws IOException {
		try (in) {
			byte[] body = in.readNBytes(maxBytes + 1);
			if (body.length > maxBytes) {
				throw new FetchException("feed larger than " + maxBytes + " bytes at " + safe(uri));
			}
			return body;
		}
	}

	/** Scheme, host and path only: feed URLs may carry access keys in the query. */
	static String safe(URI uri) {
		return uri.getScheme() + "://" + uri.getHost() + (uri.getPort() == -1 ? "" : ":" + uri.getPort())
				+ (uri.getRawPath() == null ? "" : uri.getRawPath());
	}

	static class FetchException extends RuntimeException {

		FetchException(String message) {
			super(message);
		}

	}

}
