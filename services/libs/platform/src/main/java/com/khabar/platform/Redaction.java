package com.khabar.platform;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Removes query strings and fragments, which can carry tokens, from text that
 * leaves a service: error events, span attributes and metric tags.
 */
public final class Redaction {

	/** Keys that hold a query string or a body and are dropped outright. */
	static final Set<String> QUERY_KEYS = Set.of("http.query", "http.fragment", "query", "body", "url.query",
			"url.fragment");

	/** The query string and fragment of any http(s) URL inside free text. */
	private static final Pattern URL_QUERY = Pattern.compile("(https?://[^\\s\"'?#]*)[?#][^\\s\"']*");

	/** A whole value that is a path with a query: {@code /v1/articles/1?token=...}. */
	private static final Pattern PATH_QUERY = Pattern.compile("^(/[^\\s?#]*)[?#]\\S*$");

	private Redaction() {
	}

	public static String stripQuery(String text) {
		if (text == null || (text.indexOf('?') < 0 && text.indexOf('#') < 0)) {
			return text;
		}
		String stripped = PATH_QUERY.matcher(text).replaceAll("$1");
		return URL_QUERY.matcher(stripped).replaceAll("$1");
	}

	public static boolean isQueryKey(String key) {
		return QUERY_KEYS.contains(key.toLowerCase(Locale.ROOT));
	}

}
