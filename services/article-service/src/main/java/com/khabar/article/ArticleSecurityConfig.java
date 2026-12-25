package com.khabar.article;

import com.khabar.platform.PlatformSecurityAutoConfiguration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Reading published articles, stories and the feed is public. Writing is only for source-service,
 * with HTTP basic and the ingest account ({@code ARTICLE_INGEST_PASSWORD}, no
 * default: the service won't start without it). Everything else is denied.
 */
@Configuration(proxyBeanMethods = false)
class ArticleSecurityConfig {

	static final String INGEST_ROLE = "INGEST";

	static final int MIN_PASSWORD_LENGTH = 16;

	@Bean
	SecurityFilterChain articleSecurityFilterChain(HttpSecurity http, Environment env) throws Exception {
		return PlatformSecurityAutoConfiguration.stateless(http)
			.authorizeHttpRequests(auth -> auth
				.requestMatchers(PlatformSecurityAutoConfiguration.publicRequests(env)).permitAll()
				.requestMatchers(HttpMethod.GET, "/v1/articles", "/v1/articles/*", "/v1/feed", "/v1/stories/*").permitAll()
				.requestMatchers(HttpMethod.POST, "/internal/articles").hasRole(INGEST_ROLE)
				.anyRequest().denyAll())
			.httpBasic(Customizer.withDefaults())
			.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	UserDetailsService ingestAccount(@Value("${khabar.ingest.username:source-service}") String username,
			@Value("${khabar.ingest.password:${ARTICLE_INGEST_PASSWORD:}}") String password, PasswordEncoder encoder) {
		if (password.length() < MIN_PASSWORD_LENGTH) {
			throw new IllegalStateException(
					"ARTICLE_INGEST_PASSWORD must be set (at least " + MIN_PASSWORD_LENGTH + " characters)");
		}
		return new InMemoryUserDetailsManager(
				User.withUsername(username).password(encoder.encode(password)).roles(INGEST_ROLE).build());
	}

}
