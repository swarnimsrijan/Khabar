package com.khabar.platform;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * HTTP basic auth with one service account, for infrastructure services that
 * other services call (registry, config server). Enabled with
 * {@code khabar.service-account.enabled=true}; the password has no default,
 * so a service without one fails at startup instead of running open.
 */
@AutoConfiguration(before = PlatformSecurityAutoConfiguration.class)
@ConditionalOnBooleanProperty("khabar.service-account.enabled")
public class ServiceAccountSecurityAutoConfiguration {

	static final int MIN_PASSWORD_LENGTH = 16;

	@Bean
	SecurityFilterChain serviceAccountSecurityFilterChain(HttpSecurity http, Environment env) throws Exception {
		return PlatformSecurityAutoConfiguration.stateless(http)
			.authorizeHttpRequests(auth -> auth
				.requestMatchers(PlatformSecurityAutoConfiguration.publicRequests(env)).permitAll()
				.anyRequest().hasRole("SERVICE"))
			.httpBasic(Customizer.withDefaults())
			.build();
	}

	@Bean
	PasswordEncoder serviceAccountPasswordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	UserDetailsService serviceAccountUsers(@Value("${khabar.service-account.username}") String username,
			@Value("${khabar.service-account.password}") String password, PasswordEncoder encoder) {
		if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
			throw new IllegalStateException(
					"khabar.service-account.password must be set (at least " + MIN_PASSWORD_LENGTH + " characters)");
		}
		return new InMemoryUserDetailsManager(
				User.withUsername(username).password(encoder.encode(password)).roles("SERVICE").build());
	}

}
