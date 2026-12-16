package com.khabar.article;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatusCode;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ArticleServiceApplicationTests {

	@LocalServerPort
	int port;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	StringRedisTemplate redis;

	private RestClient client() {
		return RestClient.builder()
			.baseUrl("http://127.0.0.1:" + port)
			.defaultStatusHandler(HttpStatusCode::isError, (req, res) -> { })
			.build();
	}

	@Test
	void migrationsInstallSearchExtensions() {
		List<String> ext = jdbc.sql("SELECT extname FROM pg_extension").query(String.class).list();
		assertThat(ext).contains("vector", "pg_trgm");
		// pgvector actually works, not just installed
		Double distance = jdbc.sql("SELECT '[1,0]'::vector <-> '[0,1]'::vector").query(Double.class).single();
		assertThat(distance).isCloseTo(Math.sqrt(2), org.assertj.core.data.Offset.offset(1e-9));
	}

	@Test
	void ownsItsSchema() {
		String schema = jdbc.sql("SELECT current_schema()").query(String.class).single();
		assertThat(schema).isEqualTo("article");
		Integer migrations = jdbc.sql("SELECT count(*) FROM article.flyway_schema_history WHERE success")
			.query(Integer.class).single();
		assertThat(migrations).isPositive();
	}

	@Test
	void statementTimeoutIsBounded() {
		String timeout = jdbc.sql("SHOW statement_timeout").query(String.class).single();
		assertThat(timeout).isEqualTo("5s");
	}

	@Test
	void valkeyIsReachable() {
		redis.opsForValue().set("khabar:test", "ok");
		assertThat(redis.opsForValue().get("khabar:test")).isEqualTo("ok");
	}

	@Test
	void probesArePublic() {
		assertThat(client().get().uri("/livez").retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(200);
		assertThat(client().get().uri("/readyz").retrieve().toBodilessEntity().getStatusCode().value()).isEqualTo(200);
	}

	@Test
	void everythingElseIsDenied() {
		int status = client().get().uri("/actuator/health").retrieve().toBodilessEntity().getStatusCode().value();
		assertThat(status).isIn(401, 403);
		int api = client().get().uri("/v1/admin/users").retrieve().toBodilessEntity().getStatusCode().value();
		assertThat(api).isIn(401, 403);
	}

	@Autowired
	org.springframework.core.task.AsyncTaskExecutor applicationTaskExecutor;

	@Test
	void applicationTasksRunOnVirtualThreads() throws Exception {
		boolean virtual = applicationTaskExecutor.submit(() -> Thread.currentThread().isVirtual()).get();
		assertThat(virtual).isTrue();
	}

}
