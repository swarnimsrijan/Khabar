package com.khabar.article;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * One spelling per article URL, so the same story from two feeds (or with
 * tracking parameters) dedupes to one row. Only absolute http(s) URLs with a
 * host are accepted; anything else ({@code javascript:}, {@code file:},
 * relative paths, credentials in the URL) is rejected.
 */
final class UrlCanonicalizer {

	static final int MAX_LENGTH = 2048;

	private static final Set<String> TRACKING = Set.of("fbclid", "gclid", "dclid", "msclkid", "mc_cid", "mc_eid",
			"igshid", "ref", "ref_src", "cmpid", "ocid", "smid");

	private UrlCanonicalizer() {
	}

	static Optional<String> canonicalize(String raw) {
		if (raw == null || raw.isBlank() || raw.length() > MAX_LENGTH) {
			return Optional.empty();
		}
		URI uri;
		try {
			uri = new URI(raw.strip());
		}
		catch (URISyntaxException e) {
			return Optional.empty();
		}
		String scheme = uri.getScheme() == null ? null : uri.getScheme().toLowerCase(Locale.ROOT);
		if (!"http".equals(scheme) && !"https".equals(scheme)) {
			return Optional.empty();
		}
		String host = uri.getHost();
		if (host == null || host.isBlank() || uri.getRawUserInfo() != null) {
			return Optional.empty();
		}
		host = host.toLowerCase(Locale.ROOT);
		int port = uri.getPort();
		boolean defaultPort = port == -1 || ("http".equals(scheme) && port == 80) || ("https".equals(scheme) && port == 443);
		String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
		String query = uri.getRawQuery() == null ? null
				: Arrays.stream(uri.getRawQuery().split("&"))
					.filter(p -> !p.isEmpty())
					.filter(p -> !isTracking(p.split("=", 2)[0]))
					.sorted()
					.collect(Collectors.joining("&"));
		String canonical = scheme + "://" + host + (defaultPort ? "" : ":" + port) + path
				+ (query == null || query.isEmpty() ? "" : "?" + query);
		return canonical.length() > MAX_LENGTH ? Optional.empty() : Optional.of(canonical);
	}

	private static boolean isTracking(String name) {
		String key = name.toLowerCase(Locale.ROOT);
		return key.startsWith("utm_") || TRACKING.contains(key);
	}

}
