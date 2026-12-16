package com.khabar.source;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.util.Locale;
import java.util.function.IntPredicate;
import java.util.function.Predicate;

/**
 * Where source-service may connect. Feed URLs come from configuration and
 * redirects come from the internet, so every hop is checked: only http(s),
 * only the standard ports, and only public addresses. Loopback, private,
 * link-local (including cloud metadata at 169.254.169.254), carrier-grade NAT,
 * multicast and unique-local IPv6 are refused, so a feed can never be used to
 * reach the registry, the databases or anything else on the internal network.
 */
record FetchPolicy(Predicate<InetAddress> addresses, IntPredicate ports) {

	static FetchPolicy publicInternetOnly() {
		return new FetchPolicy(FetchPolicy::isPublic, port -> port == 80 || port == 443);
	}

	boolean allowsScheme(URI uri) {
		String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
		return scheme.equals("http") || scheme.equals("https");
	}

	static int port(URI uri) {
		if (uri.getPort() != -1) {
			return uri.getPort();
		}
		return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
	}

	static boolean isPublic(InetAddress address) {
		if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
				|| address.isSiteLocalAddress() || address.isMulticastAddress()) {
			return false;
		}
		byte[] b = address.getAddress();
		if (address instanceof Inet4Address) {
			int first = b[0] & 0xff;
			int second = b[1] & 0xff;
			return !(first == 0 // "this network"
					|| (first == 100 && second >= 64 && second <= 127) // carrier-grade NAT
					|| (first == 192 && second == 0 && (b[2] & 0xff) == 0) // IETF protocol assignments
					|| (first == 198 && (second == 18 || second == 19)) // benchmarking
					|| first >= 240); // reserved and broadcast
		}
		if (address instanceof Inet6Address) {
			int first = b[0] & 0xff;
			boolean uniqueLocal = (first & 0xfe) == 0xfc; // fc00::/7
			boolean ipv4Mapped = isIpv4Mapped(b);
			if (ipv4Mapped) {
				try {
					return isPublic(InetAddress.getByAddress(java.util.Arrays.copyOfRange(b, 12, 16)));
				}
				catch (java.net.UnknownHostException e) {
					return false;
				}
			}
			return !uniqueLocal;
		}
		return false;
	}

	private static boolean isIpv4Mapped(byte[] b) {
		for (int i = 0; i < 10; i++) {
			if (b[i] != 0) {
				return false;
			}
		}
		return (b[10] & 0xff) == 0xff && (b[11] & 0xff) == 0xff;
	}

}
