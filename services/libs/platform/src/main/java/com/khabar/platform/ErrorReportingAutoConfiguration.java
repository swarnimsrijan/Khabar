package com.khabar.platform;

import io.sentry.Breadcrumb;
import io.sentry.Hint;
import io.sentry.SentryEvent;
import io.sentry.SentryOptions;
import io.sentry.protocol.Message;
import io.sentry.protocol.Request;
import io.sentry.protocol.SentryException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;

/**
 * Scrubs every error event before it leaves the service: keeps only a few
 * harmless request headers, drops query strings (from the request, URLs in
 * exception messages and HTTP client breadcrumbs), cookies, bodies and user
 * data, and tags the event with the request id so it can be matched with
 * logs and the gateway.
 */
@AutoConfiguration
@ConditionalOnClass(SentryOptions.class)
public class ErrorReportingAutoConfiguration {

	static final Set<String> KEPT_HEADERS = Set.of("accept", "content-type", "user-agent", "x-request-id");

	/** Breadcrumb data keys that can carry query strings or request and response bodies. */
	static final Set<String> DROPPED_BREADCRUMB_DATA = Set.of("http.query", "http.fragment", "query", "body");

	/** The query string and fragment of any http(s) URL inside free text. */
	private static final Pattern URL_QUERY = Pattern.compile("(https?://[^\\s\"'?#]*)[?#][^\\s\"']*");

	@Bean
	SentryOptions.BeforeSendCallback khabarScrubbingBeforeSend() {
		return ErrorReportingAutoConfiguration::scrub;
	}

	static SentryEvent scrub(SentryEvent event, Hint hint) {
		Request request = event.getRequest();
		if (request != null) {
			Map<String, String> headers = request.getHeaders();
			if (headers != null) {
				Map<String, String> kept = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
				headers.forEach((name, value) -> {
					if (KEPT_HEADERS.contains(name.toLowerCase(Locale.ROOT))) {
						kept.put(name, value);
					}
				});
				request.setHeaders(kept);
			}
			request.setUrl(stripQuery(request.getUrl()));
			request.setQueryString(null);
			request.setFragment(null);
			request.setCookies(null);
			request.setData(null);
			request.setEnvs(null);
		}
		event.setUser(null);
		List<SentryException> exceptions = event.getExceptions();
		if (exceptions != null) {
			exceptions.forEach(exception -> exception.setValue(stripQuery(exception.getValue())));
		}
		Message message = event.getMessage();
		if (message != null) {
			message.setMessage(stripQuery(message.getMessage()));
			message.setFormatted(stripQuery(message.getFormatted()));
			message.setParams(null);
		}
		List<Breadcrumb> breadcrumbs = event.getBreadcrumbs();
		if (breadcrumbs != null) {
			breadcrumbs.forEach(ErrorReportingAutoConfiguration::scrubBreadcrumb);
		}
		String requestId = MDC.get(RequestIdFilter.MDC_KEY);
		if (requestId != null) {
			event.setTag("request_id", requestId);
		}
		return event;
	}

	static void scrubBreadcrumb(Breadcrumb breadcrumb) {
		breadcrumb.setMessage(stripQuery(breadcrumb.getMessage()));
		Map<String, Object> data = breadcrumb.getData();
		data.keySet().removeIf(key -> DROPPED_BREADCRUMB_DATA.contains(key.toLowerCase(Locale.ROOT)));
		data.replaceAll((key, value) -> value instanceof String text ? stripQuery(text) : value);
	}

	static String stripQuery(String text) {
		return text == null ? null : URL_QUERY.matcher(text).replaceAll("$1");
	}

}
