package com.khabar.it;

import java.io.File;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * One service started from its boot jar as a child process, on random ports,
 * with configuration passed only through environment variables (secrets never
 * appear on the command line). Logs go to build/service-logs/&lt;name&gt;.log.
 */
final class ServiceProcess implements AutoCloseable {

	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();

	final String name;

	final int port;

	final int managementPort;

	final Path log;

	private final Process process;

	private ServiceProcess(String name, int port, int managementPort, Path log, Process process) {
		this.name = name;
		this.port = port;
		this.managementPort = managementPort;
		this.log = log;
		this.process = process;
	}

	static ServiceProcess start(String name, int port, Path workDir, Map<String, String> env) throws IOException {
		String jar = required("khabar.jar." + name);
		Path logs = Path.of(required("khabar.logs"));
		Files.createDirectories(logs);
		Path log = logs.resolve(name + "-" + port + ".log");
		int managementPort = freePort();
		List<String> command = new ArrayList<>(List.of(required("khabar.java"), "-XX:TieredStopAtLevel=1", "-jar", jar));
		ProcessBuilder builder = new ProcessBuilder(command).directory(workDir.toFile())
			.redirectErrorStream(true)
			.redirectOutput(log.toFile());
		builder.environment().putAll(env);
		builder.environment().put("PORT", String.valueOf(port));
		builder.environment().put("MANAGEMENT_PORT", String.valueOf(managementPort));
		return new ServiceProcess(name, port, managementPort, log, builder.start());
	}

	static int freePort() throws IOException {
		try (ServerSocket socket = new ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
			return socket.getLocalPort();
		}
	}

	String baseUrl() {
		return "http://127.0.0.1:" + port;
	}

	/** Waits until /readyz answers 200, or fails with the end of the service log. */
	ServiceProcess awaitReady(Duration timeout) throws Exception {
		Instant deadline = Instant.now().plus(timeout);
		while (Instant.now().isBefore(deadline)) {
			if (!process.isAlive()) {
				throw new IllegalStateException(name + " exited with " + process.exitValue() + "\n" + tail());
			}
			try {
				var response = HTTP.send(HttpRequest.newBuilder(URI.create(baseUrl() + "/readyz"))
					.timeout(Duration.ofSeconds(2)).build(), HttpResponse.BodyHandlers.discarding());
				if (response.statusCode() == 200) {
					return this;
				}
			}
			catch (IOException notYet) {
				// still starting
			}
			Thread.sleep(250);
		}
		throw new IllegalStateException(name + " not ready after " + timeout + "\n" + tail());
	}

	boolean isAlive() {
		return process.isAlive();
	}

	String tail() {
		try {
			List<String> lines = Files.readAllLines(log);
			return String.join("\n", lines.subList(Math.max(0, lines.size() - 40), lines.size()));
		}
		catch (IOException e) {
			return "(no log: " + e.getMessage() + ")";
		}
	}

	String logText() throws IOException {
		return Files.readString(log);
	}

	@Override
	public void close() {
		process.destroy(); // SIGTERM: graceful shutdown
		try {
			if (!process.waitFor(20, TimeUnit.SECONDS)) {
				process.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
			}
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			process.destroyForcibly();
		}
	}

	private static String required(String property) {
		String value = System.getProperty(property);
		if (value == null || value.isBlank()) {
			throw new IllegalStateException("Missing system property " + property + " (run via ./gradlew integrationTest)");
		}
		if (property.startsWith("khabar.jar.") && !new File(value).isFile()) {
			throw new IllegalStateException("Boot jar not found: " + value);
		}
		return value;
	}

}
