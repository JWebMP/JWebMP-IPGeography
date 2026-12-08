package com.jwebmp.plugins.ipgeography;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientAddressTest
{
	@ParameterizedTest
	@ValueSource(strings = {"127.0.0.1", "127.8.8.8", "10.1.2.3", "172.16.0.1", "172.31.255.255", "192.168.1.10", "169.254.10.10",
	                        "0.0.0.0", "0.1.2.3", "100.64.0.1", "100.127.255.254", "192.0.0.8", "192.0.2.1", "198.18.0.1", "198.19.255.1",
	                        "198.51.100.9", "203.0.113.50", "224.0.0.1", "239.255.255.255", "240.0.0.1", "255.255.255.255",
	                        "::1", "::", "fe80::1", "fc00::1", "fd12:3456:789a::1", "2001:db8::1", "ff02::1", "100::1",
	                        "::ffff:127.0.0.1", "::ffff:10.0.0.1", "::10.0.0.1"})
	void privateLoopbackAndReservedAddressesAreSkipped(String address)
	{
		assertEquals(Optional.empty(), ClientAddress.publicAddress(address), address);
	}

	@ParameterizedTest
	@ValueSource(strings = {"", " ", "not-an-ip", "localhost", "example.com", "8.8.8", "8.8.8.8.8", "256.1.1.1", "01.2.3.4", "8.8.8.08",
	                        "1.2.3.-4", "1.2.3.4/32", "1.2.3.4%eth0", "fe80::1%eth0", "8.8.8.8:notaport", "[::1", "[2606:4700::1111]:abc",
	                        "2606:4700:4700:::1111", "g::1", "1:2:3:4:5:6:7:8:9", "0x08.8.8.8", "2130706433", "8.8.8.8, 1.1.1.1",
	                        "8.8.8.8;rm -rf", "<script>", "../../etc"})
	void malformedTextIsNeverLookedUp(String text)
	{
		assertEquals(Optional.empty(), ClientAddress.publicAddress(text), text);
	}

	@Test
	void nullIsSkipped()
	{
		assertEquals(Optional.empty(), ClientAddress.publicAddress(null));
		assertEquals(Optional.empty(), ClientAddress.resolve(null, null, 0));
	}

	@Test
	void publicAddressesAreAcceptedAndNormalised()
	{
		assertEquals(Optional.of("8.8.8.8"), ClientAddress.publicAddress("8.8.8.8"));
		assertEquals(Optional.of("8.8.8.8"), ClientAddress.publicAddress("  8.8.8.8  "));
		assertEquals(Optional.of("8.8.8.8"), ClientAddress.publicAddress("8.8.8.8:5432"));
		assertEquals(Optional.of("1.1.1.1"), ClientAddress.publicAddress("::ffff:1.1.1.1"), "mapped IPv4 is looked up as IPv4");
		assertEquals(Optional.of("172.32.0.1"), ClientAddress.publicAddress("172.32.0.1"), "just outside 172.16/12");
		assertEquals(Optional.of("100.128.0.1"), ClientAddress.publicAddress("100.128.0.1"), "just outside 100.64/10");
		assertEquals(Optional.of("2606:4700:4700::1111"), ClientAddress.publicAddress("2606:4700:4700:0:0:0:0:1111"));
		assertEquals(Optional.of("2606:4700:4700::1111"), ClientAddress.publicAddress("[2606:4700:4700::1111]:443"));
		assertEquals(Optional.of("2606:4700:4700::1111"), ClientAddress.publicAddress("2606:4700:4700::1111"));
		assertEquals(Optional.of("2a00:1450:4001:81b::200e"), ClientAddress.publicAddress("2A00:1450:4001:081B:0000:0000:0000:200E"));
		assertEquals(Optional.of("2001:4860:0:1:2:3:4:5"), ClientAddress.publicAddress("2001:4860:0:1:2:3:4:5"), "no run of two zero groups, no compression");
	}

	@Test
	void forwardedForIsIgnoredUnlessProxiesAreTrusted()
	{
		assertEquals(Optional.of("8.8.8.8"), ClientAddress.resolve("8.8.8.8", "1.1.1.1", 0));
		assertEquals(Optional.empty(), ClientAddress.resolve("127.0.0.1", "1.1.1.1", 0), "the header is client controlled");
		assertEquals(Optional.empty(), ClientAddress.resolve("10.0.0.2", "1.1.1.1, 9.9.9.9", 0));
	}

	@Test
	void trustedProxyAppendsTheClientAsTheLastEntry()
	{
		assertEquals(Optional.of("9.9.9.9"), ClientAddress.resolve("10.0.0.2", "9.9.9.9", 1));
		assertEquals(Optional.of("9.9.9.9"), ClientAddress.resolve("10.0.0.2", "6.6.6.6, 9.9.9.9", 1), "entries before the proxy's are spoofable");
		assertEquals(Optional.of("9.9.9.9"), ClientAddress.resolve("10.0.0.2", " 9.9.9.9 ", 1));
	}

	@Test
	void twoTrustedProxiesSkipTheInnerProxyEntry()
	{
		assertEquals(Optional.of("9.9.9.9"), ClientAddress.resolve("10.0.0.2", "6.6.6.6, 9.9.9.9, 10.0.0.9", 2));
		assertEquals(Optional.empty(), ClientAddress.resolve("10.0.0.2", "9.9.9.9", 2), "fewer entries than trusted proxies");
	}

	@Test
	void aPrivateOrMalformedClientEntryIsSkippedWithoutFallingBackToTheHeaderHead()
	{
		assertEquals(Optional.empty(), ClientAddress.resolve("10.0.0.2", "9.9.9.9, 192.168.1.5", 1));
		assertEquals(Optional.empty(), ClientAddress.resolve("10.0.0.2", "9.9.9.9, unknown", 1));
		assertEquals(Optional.empty(), ClientAddress.resolve("10.0.0.2", "9.9.9.9, ", 1));
		assertEquals(Optional.empty(), ClientAddress.resolve("10.0.0.2", "9.9.9.9, 127.0.0.1", 1));
	}

	@Test
	void missingHeaderFallsBackToTheTransportAddress()
	{
		assertEquals(Optional.of("8.8.4.4"), ClientAddress.resolve("8.8.4.4", null, 1));
		assertEquals(Optional.of("8.8.4.4"), ClientAddress.resolve("8.8.4.4", "  ", 1));
		assertEquals(Optional.empty(), ClientAddress.resolve("127.0.0.1", null, 1));
	}

	@Test
	void nothingIsResolvedThroughDns()
	{
		// a host name must be rejected as text, instantly, without a resolver round trip
		long start = System.nanoTime();
		assertEquals(Optional.empty(), ClientAddress.publicAddress("dns.google"));
		assertEquals(Optional.empty(), ClientAddress.publicAddress("unresolvable.invalid"));
		assertTrue(System.nanoTime() - start < 500_000_000L);
	}
}
