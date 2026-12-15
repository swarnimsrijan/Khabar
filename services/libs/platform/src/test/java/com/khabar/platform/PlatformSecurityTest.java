package com.khabar.platform;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The shared security defaults, exercised in a real (mock) servlet app. */
class PlatformSecurityTest {

	// No component scan: test apps in this package must not pick each other up.
	@SpringBootConfiguration
	@EnableAutoConfiguration
	@RestController
	static class App {

		@GetMapping({ "/readyz", "/livez" })
		String probe() {
			return "UP";
		}

		@GetMapping("/v1/anything")
		String anything() {
			return "secret";
		}

	}

	@Nested
	@SpringBootTest(classes = App.class)
	@AutoConfigureMockMvc
	class DenyByDefault {

		@Autowired
		MockMvc mvc;

		@Test
		void probesArePublicAndEverythingElseIsDenied() throws Exception {
			mvc.perform(get("/readyz")).andExpect(status().isOk()).andExpect(header().exists(RequestIdFilter.HEADER));
			mvc.perform(get("/livez")).andExpect(status().isOk());
			mvc.perform(get("/v1/anything")).andExpect(status().is4xxClientError());
		}

	}

	@Nested
	@SpringBootTest(classes = App.class, properties = { "khabar.service-account.enabled=true",
			"khabar.service-account.username=svc", "khabar.service-account.password=service-password-0123" })
	@AutoConfigureMockMvc
	class ServiceAccount {

		@Autowired
		MockMvc mvc;

		@Test
		void requiresTheServiceAccount() throws Exception {
			mvc.perform(get("/readyz")).andExpect(status().isOk());
			mvc.perform(get("/v1/anything")).andExpect(status().isUnauthorized());
			mvc.perform(get("/v1/anything").with(httpBasic("svc", "wrong-password-000000")))
				.andExpect(status().isUnauthorized());
			mvc.perform(get("/v1/anything").with(httpBasic("svc", "service-password-0123"))).andExpect(status().isOk());
		}

	}

	@Test
	void serviceAccountWithoutAStrongPasswordFailsAtStartup() {
		var app = new SpringApplicationBuilder(App.class).properties("khabar.service-account.enabled=true",
				"khabar.service-account.username=svc", "khabar.service-account.password=short", "server.port=0");
		Throwable failure = null;
		try (var ctx = app.run()) {
			// should not get here
		}
		catch (Exception e) {
			failure = e;
		}
		assertThat(failure).isNotNull().rootCause().hasMessageContaining("at least 16 characters");
	}

}
