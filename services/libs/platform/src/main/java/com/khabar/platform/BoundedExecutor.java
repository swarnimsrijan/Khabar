package com.khabar.platform;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Runs blocking tasks on virtual threads with a hard cap on how many run at
 * once. Virtual threads make waiting cheap, but the things they wait on
 * (publishers, model providers, the database) are not unlimited, so fan-out
 * work such as polling many feeds goes through one of these.
 *
 * <p>Each task gets its own deadline; a task that overruns is cancelled
 * (interrupted) and reported as a failure without affecting the others.
 */
public final class BoundedExecutor implements AutoCloseable {

	private final ExecutorService executor;
	private final Semaphore permits;
	private final int maxConcurrency;

	public BoundedExecutor(String name, int maxConcurrency) {
		if (maxConcurrency < 1) {
			throw new IllegalArgumentException("maxConcurrency must be >= 1");
		}
		this.maxConcurrency = maxConcurrency;
		this.permits = new Semaphore(maxConcurrency);
		this.executor = Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name(name + "-", 0).factory());
	}

	public int maxConcurrency() {
		return maxConcurrency;
	}

	/** Submits a task; it starts once a permit is free. */
	public <T> Future<T> submit(Callable<T> task) {
		return executor.submit(() -> {
			permits.acquire();
			try {
				return task.call();
			}
			finally {
				permits.release();
			}
		});
	}

	/**
	 * Runs every task (at most {@code maxConcurrency} at a time) and waits for
	 * all of them. Results keep the input order; one task failing or timing
	 * out never fails the batch.
	 */
	public <T> List<Outcome<T>> invokeAll(List<? extends Callable<T>> tasks, Duration perTaskTimeout) {
		List<Future<T>> futures = new ArrayList<>(tasks.size());
		for (Callable<T> task : tasks) {
			futures.add(submit(withDeadline(task, perTaskTimeout)));
		}
		List<Outcome<T>> outcomes = new ArrayList<>(futures.size());
		for (Future<T> future : futures) {
			outcomes.add(await(future));
		}
		return outcomes;
	}

	private <T> Callable<T> withDeadline(Callable<T> task, Duration timeout) {
		return () -> {
			// The deadline starts when the task gets a permit, not while it queues.
			// On timeout the task is interrupted and its permit released without
			// waiting, so tasks must honour interruption (blocking I/O with its
			// own timeouts does).
			ExecutorService inner = Executors.newVirtualThreadPerTaskExecutor();
			Future<T> f = inner.submit(task);
			try {
				return f.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
			}
			catch (TimeoutException e) {
				f.cancel(true);
				throw e;
			}
			catch (ExecutionException e) {
				throw e.getCause() instanceof Exception ex ? ex : e;
			}
			finally {
				inner.shutdownNow();
			}
		};
	}

	private static <T> Outcome<T> await(Future<T> future) {
		try {
			return Outcome.success(future.get());
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			future.cancel(true);
			return Outcome.failure(e);
		}
		catch (ExecutionException e) {
			return Outcome.failure(e.getCause());
		}
	}

	@Override
	public void close() {
		executor.shutdownNow();
	}

	/** Result of one task: a value or the failure that stopped it. */
	public record Outcome<T>(T value, Throwable error) {

		static <T> Outcome<T> success(T value) {
			return new Outcome<>(value, null);
		}

		static <T> Outcome<T> failure(Throwable error) {
			return new Outcome<>(null, error);
		}

		public boolean succeeded() {
			return error == null;
		}

	}

}
