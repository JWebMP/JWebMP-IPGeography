package com.jwebmp.plugins.ipgeography;

import com.guicedee.client.IGuiceContext;
import com.guicedee.vertx.web.spi.VertxRouterConfigurator;
import io.vertx.core.Vertx;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.client.WebClient;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The integration point with the JWebMP Vert.x connector. Guiced Web calls every registered
 * {@link VertxRouterConfigurator} when it builds the router that serves the JWebMP pages; this one installs a handler
 * ahead of the page routes (route order -1000) so the lookup result is on the request before a page is rendered.
 * <p>
 * Nothing is installed unless {@code IPGEO_ENABLED=true}; see {@link IPGeographyConfiguration}.
 */
public class IPGeographyRouter
		implements VertxRouterConfigurator<IPGeographyRouter>
{
	private static final Logger log = Logger.getLogger(IPGeographyRouter.class.getName());
	/**
	 * Runs before routes with the default (registration based) order, which start at 0
	 */
	static final int ROUTE_ORDER = -1000;

	@Override
	public Router builder(Router router)
	{
		IPGeographyConfiguration configuration;
		try
		{
			configuration = IPGeographyConfiguration.fromEnvironment();
		}
		catch (IllegalArgumentException e)
		{
			log.log(Level.SEVERE, "IP geography lookup disabled, invalid configuration: " + e.getMessage());
			return router;
		}
		if (!configuration.enabled())
		{
			log.log(Level.FINE, "IP geography lookup is not enabled (IPGEO_ENABLED)");
			return router;
		}
		Vertx vertx = IGuiceContext.get(Vertx.class);
		IPGeographyHandler handler = new IPGeographyHandler(new GeoLookupClient(WebClient.create(vertx), configuration), configuration);
		for (String path : configuration.paths())
		{
			router.route(path)
			      .order(ROUTE_ORDER)
			      .handler(handler);
		}
		log.log(Level.INFO, "IP geography lookup enabled against {0} for {1}", new Object[]{configuration.baseUrl(), configuration.paths()});
		return router;
	}
}
