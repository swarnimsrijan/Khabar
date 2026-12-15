package com.khabar.platform;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Gives every request an id that follows it across services: reuses a
 * well-formed incoming {@code X-Request-Id} (set by the gateway), otherwise
 * creates one. The id is put in the logging MDC, echoed on the response, and
 * visible to downstream calls made from the request (the gateway forwards it).
 * The response carries exactly one id, even when a proxied downstream
 * response tries to add its own.
 */
public class RequestIdFilter extends OncePerRequestFilter {

	public static final String HEADER = "X-Request-Id";

	public static final String MDC_KEY = "requestId";

	// Client-supplied ids end up in logs, so only accept a short, safe charset.
	private static final Pattern VALID = Pattern.compile("[A-Za-z0-9-]{8,64}");

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String incoming = request.getHeader(HEADER);
		String id = incoming != null && VALID.matcher(incoming).matches() ? incoming : UUID.randomUUID().toString();
		response.setHeader(HEADER, id);
		MDC.put(MDC_KEY, id);
		try {
			chain.doFilter(new WithRequestId(request, id), new KeepsRequestId(response));
		}
		finally {
			MDC.remove(MDC_KEY);
		}
	}

	/** Presents the chosen id as the request's only X-Request-Id header. */
	private static final class WithRequestId extends HttpServletRequestWrapper {

		private final String id;

		WithRequestId(HttpServletRequest request, String id) {
			super(request);
			this.id = id;
		}

		@Override
		public String getHeader(String name) {
			return HEADER.equalsIgnoreCase(name) ? id : super.getHeader(name);
		}

		@Override
		public Enumeration<String> getHeaders(String name) {
			return HEADER.equalsIgnoreCase(name) ? Collections.enumeration(Set.of(id)) : super.getHeaders(name);
		}

		@Override
		public Enumeration<String> getHeaderNames() {
			Set<String> names = new LinkedHashSet<>(Collections.list(super.getHeaderNames()));
			names.removeIf(HEADER::equalsIgnoreCase);
			names.add(HEADER);
			return Collections.enumeration(names);
		}

	}

	/** Ignores later attempts to set or add X-Request-Id on the response. */
	private static final class KeepsRequestId extends HttpServletResponseWrapper {

		KeepsRequestId(HttpServletResponse response) {
			super(response);
		}

		@Override
		public void setHeader(String name, String value) {
			if (!HEADER.equalsIgnoreCase(name)) {
				super.setHeader(name, value);
			}
		}

		@Override
		public void addHeader(String name, String value) {
			if (!HEADER.equalsIgnoreCase(name)) {
				super.addHeader(name, value);
			}
		}

	}

}
