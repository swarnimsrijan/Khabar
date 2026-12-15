package com.khabar.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class BoundedExecutorTest {

	@Test
	void neverRunsMoreThanTheLimitAtOnce() {
		AtomicInteger running = new AtomicInteger();
		AtomicInteger peak = new AtomicInteger();
		List<Callable<Integer>> tasks = new ArrayList<>();
		for (int i = 0; i < 200; i++) {
			int n = i;
			tasks.add(() -> {
				int now = running.incrementAndGet();
				peak.accumulateAndGet(now, Math::max);
				Thread.sleep(5);
				running.decrementAndGet();
				return n;
			});
		}
		try (var executor = new BoundedExecutor("test", 8)) {
			var outcomes = executor.invokeAll(tasks, Duration.ofSeconds(5));
			assertThat(outcomes).allMatch(BoundedExecutor.Outcome::succeeded);
			assertThat(outcomes.stream().map(BoundedExecutor.Outcome::value).toList())
				.containsExactlyElementsOf(java.util.stream.IntStream.range(0, 200).boxed().toList());
		}
		assertThat(peak.get()).isLessThanOrEqualTo(8).isGreaterThan(1);
	}

	@Test
	void runsTasksOnVirtualThreads() throws Exception {
		try (var executor = new BoundedExecutor("test", 2)) {
			assertThat(executor.submit(() -> Thread.currentThread().isVirtual()).get()).isTrue();
		}
	}

	@Test
	void slowAndFailingTasksDoNotFailTheBatch() {
		List<Callable<String>> tasks = List.of(
				() -> "fast",
				() -> { Thread.sleep(10_000); return "slow"; },
				() -> { throw new IllegalStateException("boom"); });
		long start = System.nanoTime();
		try (var executor = new BoundedExecutor("test", 4)) {
			var outcomes = executor.invokeAll(tasks, Duration.ofMillis(200));
			assertThat(outcomes.get(0).value()).isEqualTo("fast");
			assertThat(outcomes.get(1).error()).isInstanceOf(TimeoutException.class);
			assertThat(outcomes.get(2).error()).isInstanceOf(IllegalStateException.class).hasMessage("boom");
		}
		assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(3));
	}

	@Test
	void timedOutTaskReleasesItsPermit() {
		List<Callable<String>> tasks = List.of(
				() -> { Thread.sleep(10_000); return "stuck"; },
				() -> "after");
		try (var executor = new BoundedExecutor("test", 1)) {
			var outcomes = executor.invokeAll(tasks, Duration.ofMillis(100));
			assertThat(outcomes.get(1).value()).isEqualTo("after");
		}
	}

}
