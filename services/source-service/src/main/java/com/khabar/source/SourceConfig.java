package com.khabar.source;

import com.khabar.platform.BoundedExecutor;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
class SourceConfig {

	static final int MIN_PASSWORD_LENGTH = 16;

	@Bean
	FetchPolicy fetchPolicy() {
		return FetchPolicy.publicInternetOnly();
	}

	@Bean
	SafeFetcher safeFetcher(FetchPolicy policy, SourceProperties properties) {
		return new SafeFetcher(policy, properties.fetchTimeout(), properties.maxFeedBytes(), properties.maxRedirects());
	}

	@Bean(destroyMethod = "close")
	BoundedExecutor feedExecutor(SourceProperties properties) {
		return new BoundedExecutor("feeds", properties.maxConcurrency());
	}

	/** Resolves article-service through the registry; the base URL can be overridden for tests. */
	@Bean
	@LoadBalanced
	RestClient.Builder loadBalancedRestClientBuilder() {
		return RestClient.builder();
	}

	@Bean
	ArticleClient articleClient(RestClient.Builder loadBalancedRestClientBuilder,
			@Value("${khabar.ingest.url:http://article-service}") String url,
			@Value("${khabar.ingest.username:source-service}") String username,
			@Value("${khabar.ingest.password:${ARTICLE_INGEST_PASSWORD:}}") String password) {
		if (password.length() < MIN_PASSWORD_LENGTH) {
			throw new IllegalStateException(
					"ARTICLE_INGEST_PASSWORD must be set (at least " + MIN_PASSWORD_LENGTH + " characters)");
		}
		return new ArticleClient(loadBalancedRestClientBuilder.baseUrl(url)
			.defaultHeader(HttpHeaders.AUTHORIZATION, ArticleClient.basic(username, password))
			.build());
	}

	@Bean
	FeedPoller feedPoller(SourceProperties properties, SafeFetcher fetcher, ArticleClient articles,
			BoundedExecutor feedExecutor, MeterRegistry meters) {
		return new FeedPoller(properties, fetcher, articles, feedExecutor, meters);
	}

}
