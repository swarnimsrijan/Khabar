package com.khabar.registry;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "EUREKA_PASSWORD=test-registry-password-0123" })
class ServiceRegistryApplicationTests {

	@LocalServerPort
	int port;

	private int status(String path, String user, String password) {
		var builder = RestClient.builder().baseUrl("http://127.0.0.1:" + port)
			.defaultStatusHandler(HttpStatusCode::isError, (req, res) -> { });
		if (user != null) {
			builder.defaultHeaders(h -> h.setBasicAuth(user, password));
		}
		return builder.build().get().uri(path).header("Accept", "application/json")
			.retrieve().toBodilessEntity().getStatusCode().value();
	}

	@Test
	void probesArePublic() {
		assertThat(status("/livez", null, null)).isEqualTo(200);
		assertThat(status("/readyz", null, null)).isEqualTo(200);
	}

	@org.springframework.beans.factory.annotation.Value("${local.management.port}")
	int managementPort;

	@Test
	void managementPortServesHealthWithoutCredentials() {
		int status = RestClient.create().get().uri("http://127.0.0.1:" + managementPort + "/actuator/health")
			.retrieve().toBodilessEntity().getStatusCode().value();
		assertThat(status).isEqualTo(200);
	}

	@Test
	void registryRequiresCredentials() {
		assertThat(status("/eureka/apps", null, null)).isEqualTo(401);
		assertThat(status("/eureka/apps", "khabar", "wrong-password-xxxxxx")).isEqualTo(401);
		assertThat(status("/eureka/apps", "khabar", "test-registry-password-0123")).isEqualTo(200);
	}

}
