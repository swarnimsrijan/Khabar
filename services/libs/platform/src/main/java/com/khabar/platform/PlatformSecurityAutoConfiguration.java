package com.khabar.platform;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Default security for every Khabar service: deny by default, stateless, only
 * the liveness and readiness probes are public. A service that needs more
 * (user endpoints, basic auth) declares its own {@link SecurityFilterChain}
 * and this one backs off.
 */
@AutoConfiguration(beforeName = {
		"org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration",
		"org.springframework.boot.security.autoconfigure.actuate.web.servlet.ManagementWebSecurityAutoConfiguration" })
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(HttpSecurity.class)
public class PlatformSecurityAutoConfiguration {

	/** Probe paths that every service exposes on its main port without auth. */
	public static final String[] PROBES = { "/livez", "/readyz" };

	@Bean
	@ConditionalOnMissingBean(SecurityFilterChain.class)
	SecurityFilterChain denyByDefaultSecurityFilterChain(HttpSecurity http) throws Exception {
		return stateless(http)
			.authorizeHttpRequests(auth -> auth
				.requestMatchers(PROBES).permitAll()
				.anyRequest().denyAll())
			.build();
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
