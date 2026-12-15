package com.khabar.platform;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

	private final RequestIdFilter filter = new RequestIdFilter();

	private record Seen(String header, String mdc, int headerCount) {
	}

	private Seen run(MockHttpServletRequest request, MockHttpServletResponse response) throws Exception {
		AtomicReference<Seen> seen = new AtomicReference<>();
		filter.doFilter(request, response, new MockFilterChain() {
			@Override
			public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
				HttpServletRequest r = (HttpServletRequest) req;
				seen.set(new Seen(r.getHeader(RequestIdFilter.HEADER), MDC.get(RequestIdFilter.MDC_KEY),
						Collections.list(r.getHeaders(RequestIdFilter.HEADER)).size()));
			}
		});
		return seen.get();
	}

	@Test
	void keepsAWellFormedIncomingId() throws Exception {
		var request = new MockHttpServletRequest();
		request.addHeader(RequestIdFilter.HEADER, "abc-12345678");
		var response = new MockHttpServletResponse();
		Seen seen = run(request, response);
		assertThat(seen.header()).isEqualTo("abc-12345678");
		assertThat(seen.mdc()).isEqualTo("abc-12345678");
		assertThat(response.getHeader(RequestIdFilter.HEADER)).isEqualTo("abc-12345678");
		assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
	}

	@Test
	void replacesAMalformedIdSoLogsCannotBeForged() throws Exception {
		var request = new MockHttpServletRequest();
		request.addHeader(RequestIdFilter.HEADER, "evil\nINFO fake log line");
		request.addHeader(RequestIdFilter.HEADER, "second-value-000");
		var response = new MockHttpServletResponse();
		Seen seen = run(request, response);
		assertThat(seen.header()).matches("[0-9a-f-]{36}");
		assertThat(seen.headerCount()).isEqualTo(1);
		assertThat(response.getHeader(RequestIdFilter.HEADER)).isEqualTo(seen.header());
	}

	@Test
	void responseKeepsASingleIdWhenDownstreamAddsAnother() throws Exception {
		var request = new MockHttpServletRequest();
		request.addHeader(RequestIdFilter.HEADER, "abc-12345678");
		var response = new MockHttpServletResponse();
		filter.doFilter(request, response, (req, res) -> {
			((jakarta.servlet.http.HttpServletResponse) res).addHeader(RequestIdFilter.HEADER, "downstream-0001");
			((jakarta.servlet.http.HttpServletResponse) res).setHeader("X-Other", "kept");
		});
		assertThat(response.getHeaders(RequestIdFilter.HEADER)).containsExactly("abc-12345678");
		assertThat(response.getHeader("X-Other")).isEqualTo("kept");
	}

	@Test
	void createsAnIdWhenMissing() throws Exception {
		var response = new MockHttpServletResponse();
		Seen seen = run(new MockHttpServletRequest(), response);
		assertThat(seen.header()).isNotBlank().isEqualTo(seen.mdc());
	}

}
