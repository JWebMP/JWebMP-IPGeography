package com.jwebmp.plugins.ipgeography;

import io.vertx.core.Handler;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.ext.web.RoutingContext;

import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Router handler that attaches the geography of the client to the {@link RoutingContext} and always continues the
 * chain, whatever happens to the lookup. The only cost of a failing service is the configured timeout on a request
 * whose address is not cached.
 */
public final class IPGeographyHandler
		implements Handler<RoutingContext>
{
	private static final Logger log = Logger.getLogger(IPGeographyHandler.class.getName());

	private final GeoLookupClient lookup;
	private final IPGeographyConfiguration configuration;

	/**
	 * @param lookup        the lookup client
	 * @param configuration the settings (proxy hops)
	 */
	public IPGeographyHandler(GeoLookupClient lookup, IPGeographyConfiguration configuration)
	{
		this.lookup = lookup;
		this.configuration = configuration;
	}

	@Override
	public void handle(RoutingContext context)
	{
		Optional<String> address;
		try
		{
			address = clientAddress(context.request());
		}
		catch (RuntimeException e)
		{
			log.log(Level.FINE, "Could not determine the client address", e);
			context.next();
			return;
		}
		if (address.isEmpty())
		{
			context.next();
			return;
		}
		String ip = address.get();
		lookup.lookup(ip)
		      .onComplete(outcome -> {
			      if (outcome.succeeded() && outcome.result()
			                                        .isPresent())
			      {
				      context.put(IPGeography.ADDRESS_KEY, ip);
				      context.put(IPGeography.CONTEXT_KEY, outcome.result()
				                                                  .get());
			      }
			      context.next();
		      });
	}

	Optional<String> clientAddress(HttpServerRequest request)
	{
		if (request.remoteAddress() == null)
		{
			return Optional.empty();
		}
		List<String> forwarded = request.headers()
		                                .getAll("X-Forwarded-For");
		return ClientAddress.resolve(request.remoteAddress()
		                                    .hostAddress(), forwarded.isEmpty() ? null : String.join(",", forwarded), configuration.trustedProxyHops());
	}
}
