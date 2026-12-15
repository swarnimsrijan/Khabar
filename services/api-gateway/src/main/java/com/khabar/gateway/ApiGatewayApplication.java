package com.khabar.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * API gateway: the only service clients talk to. Routes /v1/** to the owning
 * service through the registry (client-side load balancing), stamps a request
 * id on every call, and applies a downstream timeout.
 */
@SpringBootApplication
public class ApiGatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(ApiGatewayApplication.class, args);
	}

}
