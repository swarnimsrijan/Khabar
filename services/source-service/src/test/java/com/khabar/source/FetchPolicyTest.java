package com.khabar.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetAddress;
import java.net.URI;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FetchPolicyTest {

	@ParameterizedTest
	@ValueSource(strings = { "127.0.0.1", "127.8.9.10", "10.1.2.3", "172.16.0.1", "172.31.255.255", "192.168.1.1",
			"169.254.169.254", "100.64.0.1", "0.0.0.0", "224.0.0.1", "255.255.255.255", "198.18.0.1", "::1",
			"fe80::1", "fc00::1", "fd12:3456::1", "::ffff:10.0.0.1", "::ffff:127.0.0.1", "::" })
	void internalAddressesAreRefused(String address) throws Exception {
		assertThat(FetchPolicy.isPublic(InetAddress.getByName(address))).isFalse();
	}

	@ParameterizedTest
	@ValueSource(strings = { "1.1.1.1", "8.8.8.8", "151.101.1.1", "2606:4700:4700::1111", "172.32.0.1", "100.128.0.1" })
	void publicAddressesAreAllowed(String address) throws Exception {
		assertThat(FetchPolicy.isPublic(InetAddress.getByName(address))).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = { "file:///etc/passwd", "ftp://example.com/feed", "gopher://example.com", "jar:file:/x!/y" })
	void onlyHttpSchemes(String url) {
		assertThat(FetchPolicy.publicInternetOnly().allowsScheme(URI.create(url))).isFalse();
	}

	@ParameterizedTest
	@ValueSource(ints = { 22, 6379, 5432, 8761, 9101, 8080 })
	void onlyStandardPorts(int port) {
		assertThat(FetchPolicy.publicInternetOnly().ports().test(port)).isFalse();
	}

}
