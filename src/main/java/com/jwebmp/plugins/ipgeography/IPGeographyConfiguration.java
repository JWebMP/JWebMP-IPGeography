package com.jwebmp.plugins.ipgeography;

import com.guicedee.client.Environment;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The settings of the lookup. Everything is read from system properties or environment variables by
 * {@link #fromEnvironment()}, so deployments and tests configure it the same way.
 * <p>
 * The lookup is <strong>off by default</strong>: enabling it sends the address of every visitor that reaches a covered
 * route to the lookup service.
 *
 * @param enabled           {@code IPGEO_ENABLED}, default {@code false}
 * @param baseUrl           {@code IPGEO_BASE_URL}, default {@value #DEFAULT_BASE_URL}; the address is appended as a path segment
 * @param timeoutMillis     {@code IPGEO_TIMEOUT_MS}, default 2000; the whole lookup request, so it bounds the delay added to a request
 * @param trustedProxyHops  {@code IPGEO_FORWARDED_HOPS}, default 0; how many trusted reverse proxies append to
 *                          {@code X-Forwarded-For}. 0 ignores the header, because it is client controlled unless a proxy you
 *                          operate sits in front. With n &gt; 0 the n-th entry from the right is the client address.
 * @param cacheTtlSeconds   {@code IPGEO_CACHE_TTL_SECONDS}, default 300; how long a successful lookup is reused
 * @param failureTtlSeconds {@code IPGEO_FAILURE_TTL_SECONDS}, default 30; how long a failed lookup is remembered so a
 *                          failing service is not called for every request
 * @param cacheMaxEntries   {@code IPGEO_CACHE_MAX}, default 10000
 * @param paths             {@code IPGEO_PATHS}, comma separated Vert.x route paths the lookup covers, default {@code /*}
 */
public record IPGeographyConfiguration(boolean enabled,
                                       String baseUrl,
                                       long timeoutMillis,
                                       int trustedProxyHops,
                                       long cacheTtlSeconds,
                                       long failureTtlSeconds,
                                       int cacheMaxEntries,
                                       List<String> paths)
{
	public static final String DEFAULT_BASE_URL = "https://json.geoiplookup.io";
	private static final Logger log = Logger.getLogger(IPGeographyConfiguration.class.getName());

	/**
	 * Validates and normalises the values.
	 *
	 * @throws IllegalArgumentException when the base URL is not an absolute http(s) URL, or a number is out of range
	 */
	public IPGeographyConfiguration
	{
		if (baseUrl == null || baseUrl.isBlank())
		{
			throw new IllegalArgumentException("The lookup base URL is required");
		}
		URI uri;
		try
		{
			uri = URI.create(baseUrl.trim());
		}
		catch (IllegalArgumentException e)
		{
			throw new IllegalArgumentException("The lookup base URL is not a valid URI: " + baseUrl, e);
		}
		if (uri.getHost() == null || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme())))
		{
			throw new IllegalArgumentException("The lookup base URL must be an absolute http or https URL: " + baseUrl);
		}
		if (uri.getRawQuery() != null || uri.getRawFragment() != null || uri.getRawUserInfo() != null)
		{
			throw new IllegalArgumentException("The lookup base URL must not carry credentials, a query or a fragment");
		}
		baseUrl = baseUrl.trim()
		                 .replaceAll("/+$", "");
		if (timeoutMillis < 1)
		{
			throw new IllegalArgumentException("The lookup timeout must be positive");
		}
		if (trustedProxyHops < 0)
		{
			throw new IllegalArgumentException("The trusted proxy hop count cannot be negative");
		}
		if (cacheTtlSeconds < 0 || failureTtlSeconds < 0 || cacheMaxEntries < 1)
		{
			throw new IllegalArgumentException("Cache settings out of range");
		}
		paths = paths == null || paths.isEmpty() ? List.of("/*") : List.copyOf(paths);
	}

	/**
	 * Reads the configuration. A malformed number falls back to its default with a warning; an unusable base URL
	 * throws.
	 *
	 * @return the configuration
	 * @throws IllegalArgumentException when the base URL is unusable
	 */
	public static IPGeographyConfiguration fromEnvironment()
	{
		List<String> paths = new ArrayList<>();
		for (String path : Environment.getProperty("IPGEO_PATHS", "/*")
		                              .split(","))
		{
			if (!path.isBlank())
			{
				paths.add(path.trim());
			}
		}
		return new IPGeographyConfiguration(Boolean.parseBoolean(Environment.getProperty("IPGEO_ENABLED", "false")
		                                                                    .trim()),
		                                    Environment.getProperty("IPGEO_BASE_URL", DEFAULT_BASE_URL),
		                                    number("IPGEO_TIMEOUT_MS", 2000),
		                                    (int) number("IPGEO_FORWARDED_HOPS", 0),
		                                    number("IPGEO_CACHE_TTL_SECONDS", 300),
		                                    number("IPGEO_FAILURE_TTL_SECONDS", 30),
		                                    (int) number("IPGEO_CACHE_MAX", 10_000),
		                                    paths);
	}

	private static long number(String name, long defaultValue)
	{
		String raw = Environment.getProperty(name, Long.toString(defaultValue));
		try
		{
			return Long.parseLong(raw.trim());
		}
		catch (NumberFormatException e)
		{
			log.log(Level.WARNING, "Ignoring non-numeric {0}=''{1}'', using {2}", new Object[]{name, raw, defaultValue});
			return defaultValue;
		}
	}
}
