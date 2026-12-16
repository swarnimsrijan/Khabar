package com.khabar.source;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Polls publisher feeds and hands new articles to article-service. */
@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan
public class SourceServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(SourceServiceApplication.class, args);
	}

}
