package com.khabar.gateway;

import jakarta.servlet.http.HttpServletRequest;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.server.mvc.common.MvcUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

/**
 * Turns a failed hop to a downstream service into an honest status for the
 * client: 503 when the service has no instance or refuses the connection,
 * 504 when it doesn't answer in time. Without this both surface as a 500,
 * which reads as a bug in the gateway and gets reported as one.
 *
 * <p>A controller advice rather than a route {@code onError}: {@code lb()}
 * runs as a request processor ahead of every route filter, so only a global
 * handler sees "no instance".
 */
@RestControllerAdvice
class DownstreamErrors {

	private static final Logger log = LoggerFactory.getLogger(DownstreamErrors.class);

	@ExceptionHandler(ResourceAccessException.class)
	ResponseEntity<ProblemDetail> unreachable(ResourceAccessException error, HttpServletRequest request) {
		return isTimeout(error) ? respond(HttpStatus.GATEWAY_TIMEOUT, "did not answer in time", error, request)
				: respond(HttpStatus.SERVICE_UNAVAILABLE, "is unavailable", error, request);
	}

	/** {@code lb()} throws this with 503 when the registry has no instance of the service. */
	@ExceptionHandler(HttpServerErrorException.class)
	ResponseEntity<ProblemDetail> noInstance(HttpServerErrorException error, HttpServletRequest request) {
		return error.getStatusCode().value() == 503
				? respond(HttpStatus.SERVICE_UNAVAILABLE, "is unavailable", error, request)
				: respond(HttpStatus.BAD_GATEWAY, "failed", error, request);
	}

	private static ResponseEntity<ProblemDetail> respond(HttpStatus status, String what, Exception error,
			HttpServletRequest request) {
		String service = service(request);
		// Path only: the query string can carry tokens.
		log.warn("{} {} -> {}: {}", request.getMethod(), request.getRequestURI(), service, error.toString());
		ResponseEntity.BodyBuilder response = ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON);
		if (status == HttpStatus.SERVICE_UNAVAILABLE) {
			response.header("Retry-After", "5");
		}
		return response.body(ProblemDetail.forStatusAndDetail(status, service + " " + what));
	}

	private static String service(HttpServletRequest request) {
		return request.getAttribute(MvcUtils.GATEWAY_ROUTE_ID_ATTR) instanceof String id ? id : "upstream service";
	}

	private static boolean isTimeout(Throwable error) {
		for (Throwable cause = error; cause != null; cause = cause.getCause()) {
			if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException) {
				return true;
			}
		}
		return false;
	}

}
