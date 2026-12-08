package com.jwebmp.plugins.ipgeography;

import io.vertx.core.Vertx;
import io.vertx.ext.web.Router;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Nothing may be installed on the router unless the lookup is explicitly enabled with a usable configuration.
 */
class IPGeographyRouterTest
{
	private static Vertx vertx;

	@BeforeAll
	static void start()
	{
		vertx = Vertx.vertx();
	}

	@AfterAll
	static void stop() throws Exception
	{
		vertx.close()
		     .toCompletionStage()
		     .toCompletableFuture()
		     .get(20, TimeUnit.SECONDS);
	}

	@AfterEach
	void clear()
	{
		System.clearProperty("IPGEO_ENABLED");
		System.clearProperty("IPGEO_BASE_URL");
	}

	@Test
	void disabledByDefaultInstallsNoRoute()
	{
		Router router = Router.router(vertx);
		assertSame(router, new IPGeographyRouter().builder(router));
		assertEquals(0, router.getRoutes()
		                      .size());
	}

	@Test
	void anInvalidConfigurationDisablesTheLookupInsteadOfFailingStartup()
	{
		System.setProperty("IPGEO_ENABLED", "true");
		System.setProperty("IPGEO_BASE_URL", "not a url");
		Router router = Router.router(vertx);
		assertSame(router, new IPGeographyRouter().builder(router));
		assertEquals(0, router.getRoutes()
		                      .size());
	}
}
