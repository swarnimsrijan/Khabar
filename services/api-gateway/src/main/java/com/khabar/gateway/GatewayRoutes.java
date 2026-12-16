package com.khabar.gateway;

import static org.springframework.cloud.gateway.server.mvc.filter.LoadBalancerFilterFunctions.lb;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.web.servlet.function.RequestPredicates.path;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * One route per owning service. Targets are logical service names resolved
 * through the registry ({@code lb(...)}), never host names or ports. A
 * downstream that is down or slow answers 503 or 504 ({@link DownstreamErrors}).
 */
@Configuration(proxyBeanMethods = false)
class GatewayRoutes {

	@Bean
	RouterFunction<ServerResponse> articleServiceRoute() {
		return route("article-service")
			.route(path("/v1/articles/**").or(path("/v1/stories/**")).or(path("/v1/feed")), http())
			.filter(lb("article-service"))
			.build();
	}

}
