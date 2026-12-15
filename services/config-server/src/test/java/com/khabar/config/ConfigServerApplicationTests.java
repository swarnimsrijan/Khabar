package com.khabar.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "CONFIG_PASSWORD=test-config-password-01234", "EUREKA_PASSWORD=unused-in-test-0000000",
				"eureka.client.enabled=false" })
class ConfigServerApplicationTests {

	@LocalServerPort
	int port;

	private RestClient client(String password) {
		var builder = RestClient.builder().baseUrl("http://127.0.0.1:" + port)
			.defaultStatusHandler(HttpStatusCode::isError, (req, res) -> { });
		if (password != null) {
			builder.defaultHeaders(h -> h.setBasicAuth("khabar", password));
		}
		return builder.build();
	}

	@Test
	void configRequiresCredentials() {
		assertThat(client(null).get().uri("/article-service/default").retrieve().toBodilessEntity()
			.getStatusCode().value()).isEqualTo(401);
	}

	@Test
	void servesSharedAndServiceConfig() {
		String body = client("test-config-password-01234").get().uri("/article-service/default")
			.retrieve().body(String.class);
		assertThat(body).contains("eureka.instance.lease-renewal-interval-in-seconds")
			.contains("spring.datasource.hikari.maximum-pool-size");
	}

	@Test
	void probesArePublic() {
		assertThat(client(null).get().uri("/readyz").retrieve().toBodilessEntity().getStatusCode().value())
			.isEqualTo(200);
	}

}
