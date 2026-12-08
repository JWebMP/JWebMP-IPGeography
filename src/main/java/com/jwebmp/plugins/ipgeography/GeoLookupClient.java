package com.jwebmp.plugins.ipgeography;

import io.vertx.core.Future;
import io.vertx.core.buffer.Buffer;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.client.WebClient;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Asks the lookup service about one address using the asynchronous Vert.x {@link WebClient}.
 * <p>
 * The returned future <strong>never fails</strong>: an unreachable service, a timeout, a non-200 status, an empty or
 * malformed body and an unsuccessful lookup all complete with an empty result, so a lookup problem can never fail the
 * request it was made for. Outcomes are cached (successes and, for a shorter period, failures).
 */
public final class GeoLookupClient
{
	private static final Logger log = Logger.getLogger(GeoLookupClient.class.getName());
	/**
	 * A lookup answer is a few hundred bytes; anything bigger is not a lookup answer
	 */
	static final int MAX_BODY_BYTES = 64 * 1024;

	private record Entry(GeoData<?> data, long expiresAtNanos)
	{
	}

	private final WebClient client;
	private final IPGeographyConfiguration configuration;
	private final LongSupplier nanoClock;
	private final ConcurrentHashMap<String, Entry> cache = new ConcurrentHashMap<>();

	/**
	 * @param client        the web client to use; it is not closed by this class
	 * @param configuration the settings
	 */
	public GeoLookupClient(WebClient client, IPGeographyConfiguration configuration)
	{
		this(client, configuration, System::nanoTime);
	}

	GeoLookupClient(WebClient client, IPGeographyConfiguration configuration, LongSupplier nanoClock)
	{
		this.client = client;
		this.configuration = configuration;
		this.nanoClock = nanoClock;
	}

	/**
	 * Looks an address up. The address must already be validated with {@link ClientAddress}; it is placed in the request
	 * path as is.
	 *
	 * @param address a public IP literal
	 * @return the data, or empty; never a failed future
	 */
	public Future<Optional<GeoData<?>>> lookup(String address)
	{
		Entry cached = cache.get(address);
		if (cached != null)
		{
			if (nanoClock.getAsLong() - cached.expiresAtNanos() < 0)
			{
				return Future.succeededFuture(Optional.ofNullable(cached.data()));
			}
			cache.remove(address, cached);
		}
		Future<Optional<GeoData<?>>> result;
		try
		{
			result = client.getAbs(configuration.baseUrl() + "/" + address)
			               .timeout(configuration.timeoutMillis())
			               .followRedirects(false)
			               .putHeader("Accept", "application/json")
			               .send()
			               .map(response -> {
				               if (response.statusCode() != 200)
				               {
					               log.log(Level.FINE, "Geography lookup answered status {0}", response.statusCode());
					               return Optional.<GeoData<?>>empty();
				               }
				               return parse(response.body());
			               });
		}
		catch (RuntimeException e)
		{
			result = Future.failedFuture(e);
		}
		return result.recover(failure -> {
			             log.log(Level.FINE, "Geography lookup failed: {0}", String.valueOf(failure));
			             return Future.succeededFuture(Optional.<GeoData<?>>empty());
		             })
		             .onSuccess(data -> remember(address, data.orElse(null)));
	}

	static Optional<GeoData<?>> parse(Buffer body)
	{
		if (body == null || body.length() == 0 || body.length() > MAX_BODY_BYTES)
		{
			return Optional.empty();
		}
		try
		{
			JsonObject json = body.toJsonObject();
			return Optional.ofNullable(GeoData.fromResponse(json));
		}
		catch (RuntimeException notAnObject)
		{
			log.log(Level.FINE, "Geography lookup answer is not a JSON object");
			return Optional.empty();
		}
	}

	private void remember(String address, GeoData<?> data)
	{
		long ttlSeconds = data == null ? configuration.failureTtlSeconds() : configuration.cacheTtlSeconds();
		if (ttlSeconds <= 0)
		{
			return;
		}
		if (cache.size() >= configuration.cacheMaxEntries())
		{
			long now = nanoClock.getAsLong();
			cache.values()
			     .removeIf(entry -> now - entry.expiresAtNanos() >= 0);
			if (cache.size() >= configuration.cacheMaxEntries())
			{
				cache.clear();
			}
		}
		cache.put(address, new Entry(data, nanoClock.getAsLong() + ttlSeconds * 1_000_000_000L));
	}

	/**
	 * @return the number of cached outcomes, for tests and diagnostics
	 */
	int cacheSize()
	{
		return cache.size();
	}
}
