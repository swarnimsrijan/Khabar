package com.khabar.source;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Feeds to poll and how politely. The feed list lives in the config server
 * ({@code config/source-service.properties}); only feeds whose publishers
 * offer them for syndication belong there.
 */
@Validated
@ConfigurationProperties("khabar.sources")
record SourceProperties(@DefaultValue("10m") Duration pollInterval, @DefaultValue("30s") Duration initialDelay,
		@DefaultValue("8") @Min(1) @Max(64) int maxConcurrency, @DefaultValue("20s") Duration fetchTimeout,
		@DefaultValue("2097152") @Min(1024) int maxFeedBytes, @DefaultValue("50") @Min(1) @Max(500) int maxItemsPerFeed,
		@DefaultValue("3") @Min(0) @Max(5) int maxRedirects, @DefaultValue List<@Valid Feed> feeds) {

	record Feed(@NotBlank String name, @NotBlank String url, String language) {
	}

}
