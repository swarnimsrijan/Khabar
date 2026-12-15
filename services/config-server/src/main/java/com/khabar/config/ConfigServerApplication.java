package com.khabar.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

/**
 * Central configuration: shared and per-service settings, served from files
 * baked into this image (native profile). Services fall back to their own
 * defaults when it is unreachable. Never put secrets here; they come from
 * each service's environment.
 */
@SpringBootApplication
@EnableConfigServer
public class ConfigServerApplication {

	public static void main(String[] args) {
		SpringApplication.run(ConfigServerApplication.class, args);
	}

}
