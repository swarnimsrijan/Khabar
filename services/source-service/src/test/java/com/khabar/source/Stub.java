package com.khabar.source;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/** Tiny HTTP server for tests. */
final class Stub implements AutoCloseable {

	interface Handler {

		void handle(HttpExchange exchange) throws IOException;

	}

	final HttpServer server;

	Stub() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.start();
	}

	Stub on(String path, Handler handler) {
		server.createContext(path, exchange -> {
			try (exchange) {
				handler.handle(exchange);
			}
		});
		return this;
	}

	String url(String path) {
		return "http://127.0.0.1:" + server.getAddress().getPort() + path;
	}

	static void send(HttpExchange exchange, int status, String contentType, String body) throws IOException {
		byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", contentType);
		exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
		if (bytes.length > 0) {
			exchange.getResponseBody().write(bytes);
		}
	}

	@Override
	public void close() {
		server.stop(0);
	}

	static final String RSS = """
			<?xml version="1.0" encoding="UTF-8"?>
			<rss version="2.0"><channel><title>Example</title><link>https://example.com/</link><language>en-gb</language>
			<item><title>First &amp; foremost</title><link>https://example.com/news/1?utm_source=rss</link>
			<description>&lt;p&gt;Some &lt;b&gt;bold&lt;/b&gt; text&lt;/p&gt;</description>
			<pubDate>Tue, 15 Dec 2026 10:00:00 GMT</pubDate></item>
			<item><title>Relative link</title><link>/news/2</link><pubDate>Tue, 15 Dec 2026 09:00:00 GMT</pubDate></item>
			<item><title></title><link>https://example.com/news/no-title</link></item>
			</channel></rss>
			""";

}
