package com.khabar.platform;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * Default security for every Khabar service: deny by default, stateless. Only
 * {@link #publicRequests(Environment) public requests} are allowed: the probes,
 * the error page, and anything on the separate management port. A service that needs more
 * (user endpoints, basic auth) declares its own {@link SecurityFilterChain}
 * and this one backs off.
 */
@AutoConfiguration(beforeName = {
		"org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration",
		"org.springframework.boot.security.autoconfigure.actuate.web.servlet.ManagementWebSecurityAutoConfiguration" })
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(HttpSecurity.class)
public class PlatformSecurityAutoConfiguration {

	/** Paths every service serves on its main port without auth. */
	public static final String[] PUBLIC_PATHS = {
			"/livez", "/readyz",
			// Error rendering after a failed request: without it every error
			// (404, 503, ...) would be reported as 403 by deny-by-default.
			"/error" };

	@Bean
	@ConditionalOnMissingBean(SecurityFilterChain.class)
	SecurityFilterChain denyByDefaultSecurityFilterChain(HttpSecurity http, Environment env) throws Exception {
		return stateless(http)
			.authorizeHttpRequests(auth -> auth
				.requestMatchers(publicRequests(env)).permitAll()
				.anyRequest().denyAll())
			.build();
	}

	/**
	 * Requests that never need credentials: {@link #PUBLIC_PATHS} and every
	 * request on the management port (metrics and health for Prometheus and the
	 * orchestrator). The management port binds to 127.0.0.1 or the private
	 * network and is never published; when it is the same as the main port,
	 * nothing extra is opened.
	 */
	public static RequestMatcher publicRequests(Environment env) {
		RequestMatcher[] paths = java.util.Arrays.stream(PUBLIC_PATHS)
			.map(path -> PathPatternRequestMatcher.withDefaults().matcher(path))
			.toArray(RequestMatcher[]::new);
		RequestMatcher managementPort = request -> {
			String management = env.getProperty("local.management.port");
			String server = env.getProperty("local.server.port");
			return management != null && !management.equals(server)
					&& String.valueOf(request.getLocalPort()).equals(management);
		};
		var all = new java.util.ArrayList<>(java.util.List.of(paths));
		all.add(managementPort);
		return new OrRequestMatcher(all);
	}

	/** Stateless API defaults shared by every service's filter chain. */
	public static HttpSecurity stateless(HttpSecurity http) throws Exception {
		return http
			.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.csrf(csrf -> csrf.disable()) // no cookies, no browser sessions
			.formLogin(form -> form.disable())
			.logout(logout -> logout.disable());
	}

}
