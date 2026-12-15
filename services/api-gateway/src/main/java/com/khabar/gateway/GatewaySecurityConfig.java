package com.khabar.gateway;

import com.khabar.platform.PlatformSecurityAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * The gateway passes /v1/** through to the owning service, which enforces
 * its own authorization (deny by default). Anything else is rejected here.
 * User token validation moves to the gateway when authentication lands.
 */
@Configuration(proxyBeanMethods = false)
class GatewaySecurityConfig {

	@Bean
	SecurityFilterChain gatewaySecurityFilterChain(HttpSecurity http, Environment env) throws Exception {
		return PlatformSecurityAutoConfiguration.stateless(http)
			.authorizeHttpRequests(auth -> auth
				.requestMatchers(PlatformSecurityAutoConfiguration.publicRequests(env)).permitAll()
				.requestMatchers("/v1/**").permitAll()
				.anyRequest().denyAll())
			.build();
	}

}
