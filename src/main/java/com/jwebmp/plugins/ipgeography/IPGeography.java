package com.jwebmp.plugins.ipgeography;

import com.guicedee.client.IGuiceContext;
import com.guicedee.client.scopes.CallScopeProperties;
import io.vertx.ext.web.RoutingContext;

import java.util.Optional;

/**
 * Reads the geography the router handler attached to the current request.
 * <p>
 * Nothing is present when the lookup is disabled, the route is not covered, the client address is private, loopback or
 * malformed, or the lookup service failed. Callers must treat the data as optional.
 */
public final class IPGeography
{
	/**
	 * The {@link RoutingContext} data key the {@link GeoData} is stored under
	 */
	public static final String CONTEXT_KEY = "com.jwebmp.plugins.ipgeography.GeoData";
	/**
	 * The {@link RoutingContext} data key the looked-up address text is stored under
	 */
	public static final String ADDRESS_KEY = "com.jwebmp.plugins.ipgeography.Address";

	private IPGeography()
	{
	}

	/**
	 * @param context a routing context that passed the router handler
	 * @return the geography of the request, if one was found
	 */
	public static Optional<GeoData<?>> of(RoutingContext context)
	{
		if (context == null)
		{
			return Optional.empty();
		}
		Object data = context.get(CONTEXT_KEY);
		return data instanceof GeoData<?> geo ? Optional.of(geo) : Optional.empty();
	}

	/**
	 * The geography of the request being served, for code that runs inside the JWebMP Vert.x call scope such as page
	 * construction and event handlers. The JWebMP connector publishes the routing context in the scope properties.
	 *
	 * @return the geography of the request, or empty when out of scope or not found
	 */
	public static Optional<GeoData<?>> current()
	{
		try
		{
			Object context = IGuiceContext.get(CallScopeProperties.class)
			                              .getProperties()
			                              .get("RoutingContext");
			return context instanceof RoutingContext routing ? of(routing) : Optional.empty();
		}
		catch (RuntimeException outOfScope)
		{
			return Optional.empty();
		}
	}
}
