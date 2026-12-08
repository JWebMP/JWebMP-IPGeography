package com.jwebmp.plugins.ipgeography;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IPGeographyConfigurationTest
{
	private static final String[] KEYS = {"IPGEO_ENABLED", "IPGEO_BASE_URL", "IPGEO_TIMEOUT_MS", "IPGEO_FORWARDED_HOPS", "IPGEO_CACHE_TTL_SECONDS",
	                                      "IPGEO_FAILURE_TTL_SECONDS", "IPGEO_CACHE_MAX", "IPGEO_PATHS"};

	@AfterEach
	void clear()
	{
		for (String key : KEYS)
		{
			System.clearProperty(key);
		}
	}

	private static IPGeographyConfiguration with(String baseUrl)
	{
		return new IPGeographyConfiguration(true, baseUrl, 1000, 0, 10, 10, 10, List.of());
	}

	@Test
	void defaultsAreOffWithTheOriginalProviderAndNoProxyTrust()
	{
		IPGeographyConfiguration configuration = IPGeographyConfiguration.fromEnvironment();
		assertFalse(configuration.enabled(), "visitor addresses go to a third party, so it must be opt-in");
		assertEquals("https://json.geoiplookup.io", configuration.baseUrl());
		assertEquals(2000, configuration.timeoutMillis());
		assertEquals(0, configuration.trustedProxyHops());
		assertEquals(300, configuration.cacheTtlSeconds());
		assertEquals(30, configuration.failureTtlSeconds());
		assertEquals(10_000, configuration.cacheMaxEntries());
		assertEquals(List.of("/*"), configuration.paths());
	}

	@Test
	void everySettingIsReadFromSystemProperties()
	{
		System.setProperty("IPGEO_ENABLED", "true");
		System.setProperty("IPGEO_BASE_URL", "http://127.0.0.1:9999/lookup/");
		System.setProperty("IPGEO_TIMEOUT_MS", "750");
		System.setProperty("IPGEO_FORWARDED_HOPS", "2");
		System.setProperty("IPGEO_CACHE_TTL_SECONDS", "60");
		System.setProperty("IPGEO_FAILURE_TTL_SECONDS", "5");
		System.setProperty("IPGEO_CACHE_MAX", "50");
		System.setProperty("IPGEO_PATHS", " /a/* , /b ,,");
		IPGeographyConfiguration configuration = IPGeographyConfiguration.fromEnvironment();
		assertTrue(configuration.enabled());
		assertEquals("http://127.0.0.1:9999/lookup", configuration.baseUrl(), "trailing slashes are dropped");
		assertEquals(750, configuration.timeoutMillis());
		assertEquals(2, configuration.trustedProxyHops());
		assertEquals(60, configuration.cacheTtlSeconds());
		assertEquals(5, configuration.failureTtlSeconds());
		assertEquals(50, configuration.cacheMaxEntries());
		assertEquals(List.of("/a/*", "/b"), configuration.paths());
	}

	@Test
	void aMalformedNumberFallsBackToItsDefault()
	{
		System.setProperty("IPGEO_TIMEOUT_MS", "soon");
		System.setProperty("IPGEO_FORWARDED_HOPS", "one");
		IPGeographyConfiguration configuration = IPGeographyConfiguration.fromEnvironment();
		assertEquals(2000, configuration.timeoutMillis());
		assertEquals(0, configuration.trustedProxyHops());
	}

	@Test
	void anUnusableBaseUrlIsRejected()
	{
		assertThrows(IllegalArgumentException.class, () -> with(null));
		assertThrows(IllegalArgumentException.class, () -> with(" "));
		assertThrows(IllegalArgumentException.class, () -> with("json.geoiplookup.io"));
		assertThrows(IllegalArgumentException.class, () -> with("ftp://example.org"));
		assertThrows(IllegalArgumentException.class, () -> with("file:///etc/passwd"));
		assertThrows(IllegalArgumentException.class, () -> with("http://user:secret@example.org"));
		assertThrows(IllegalArgumentException.class, () -> with("http://example.org/?key=1"));
		assertThrows(IllegalArgumentException.class, () -> with("http://exa mple.org"));
	}

	@Test
	void outOfRangeNumbersAreRejected()
	{
		assertThrows(IllegalArgumentException.class, () -> new IPGeographyConfiguration(true, "http://h", 0, 0, 1, 1, 1, null));
		assertThrows(IllegalArgumentException.class, () -> new IPGeographyConfiguration(true, "http://h", 1, -1, 1, 1, 1, null));
		assertThrows(IllegalArgumentException.class, () -> new IPGeographyConfiguration(true, "http://h", 1, 0, -1, 1, 1, null));
		assertThrows(IllegalArgumentException.class, () -> new IPGeographyConfiguration(true, "http://h", 1, 0, 1, 1, 0, null));
	}
}
