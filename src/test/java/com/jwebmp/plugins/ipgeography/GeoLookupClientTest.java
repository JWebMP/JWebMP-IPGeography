package com.jwebmp.plugins.ipgeography;

import io.vertx.core.Vertx;
import io.vertx.ext.web.client.WebClient;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.ServerSocket;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The lookup client against a local stub of the lookup service; the real service is never called.
 */
class GeoLookupClientTest
{
	private static Vertx vertx;
	private static WebClient webClient;
	private StubLookupService stub;
	private final AtomicLong clock = new AtomicLong(1_000_000_000L);

	@BeforeAll
	static void start() throws Exception
	{
		vertx = Vertx.vertx();
		webClient = WebClient.create(vertx);
	}

	@AfterAll
	static void stop() throws Exception
	{
		webClient.close();
		vertx.close()
		     .toCompletionStage()
		     .toCompletableFuture()
		     .get(20, TimeUnit.SECONDS);
	}

	@BeforeEach
	void ok() throws Exception
	{
		stub = new StubLookupService(vertx);
		stub.respond("8.8.8.8", 200, StubLookupService.MOUNTAIN_VIEW);
	}

	@AfterEach
	void closeStub() throws Exception
	{
		stub.close();
	}

	private GeoLookupClient client(long timeoutMillis, long ttl, long failureTtl)
	{
		return new GeoLookupClient(webClient, new IPGeographyConfiguration(true, stub.baseUrl(), timeoutMillis, 0, ttl, failureTtl, 100, List.of()), clock::get);
	}

	private static Optional<GeoData<?>> lookup(GeoLookupClient client, String address) throws Exception
	{
		return client.lookup(address)
		             .toCompletionStage()
		             .toCompletableFuture()
		             .get(15, TimeUnit.SECONDS);
	}

	@Test
	void aSuccessfulLookupIsMappedAndRequestedByPath() throws Exception
	{
		Optional<GeoData<?>> result = lookup(client(2000, 60, 5), "8.8.8.8");
		assertTrue(result.isPresent());
		assertEquals("US", result.get()
		                         .getCountryCode());
		assertEquals("Mountain View", result.get()
		                                    .getCity());
		assertEquals(1, stub.requestsFor("8.8.8.8"));
	}

	@Test
	void aTrailingSlashOnTheBaseUrlIsHarmless() throws Exception
	{
		GeoLookupClient slash = new GeoLookupClient(webClient, new IPGeographyConfiguration(true, stub.baseUrl() + "///", 2000, 0, 60, 5, 100, null));
		assertTrue(lookup(slash, "8.8.8.8").isPresent());
	}

	@Test
	void ipv6AddressesAreRequestedAsPathSegments() throws Exception
	{
		stub.respond("2606:4700:4700::1111", 200, "{\"ip\":\"2606:4700:4700::1111\",\"country_code\":\"AU\",\"success\":true}");
		Optional<GeoData<?>> result = lookup(client(2000, 60, 5), "2606:4700:4700::1111");
		assertEquals("AU", result.orElseThrow()
		                         .getCountryCode());
	}

	@Test
	void malformedBodiesGiveNoResultAndNoFailure() throws Exception
	{
		stub.respond("9.9.9.1", 200, "<html>maintenance</html>");
		stub.respond("9.9.9.2", 200, "{\"ip\":");
		stub.respond("9.9.9.3", 200, "[1,2,3]");
		stub.respond("9.9.9.4", 200, "\"just a string\"");
		stub.respond("9.9.9.5", 200, "null");
		GeoLookupClient client = client(2000, 60, 5);
		for (String address : List.of("9.9.9.1", "9.9.9.2", "9.9.9.3", "9.9.9.4", "9.9.9.5"))
		{
			assertFalse(lookup(client, address).isPresent(), address);
		}
	}

	@Test
	void anEmptyBodyGivesNoResult() throws Exception
	{
		stub.respond("9.9.8.1", 200, "");
		stub.respond("9.9.8.2", 200, "{}");
		stub.respond("9.9.8.3", 204, "");
		GeoLookupClient client = client(2000, 60, 5);
		assertFalse(lookup(client, "9.9.8.1").isPresent());
		assertFalse(lookup(client, "9.9.8.2").isPresent());
		assertFalse(lookup(client, "9.9.8.3").isPresent());
	}

	@Test
	void anUnsuccessfulLookupAnswerGivesNoResult() throws Exception
	{
		stub.respond("9.9.7.1", 200, "{\"success\":false,\"error\":\"Invalid IP address\"}");
		assertFalse(lookup(client(2000, 60, 5), "9.9.7.1").isPresent());
	}

	@Test
	void serverErrorsAndRateLimitsGiveNoResult() throws Exception
	{
		stub.respond("5.5.5.1", 500, "{\"error\":\"boom\"}");
		stub.respond("5.5.5.2", 503, StubLookupService.MOUNTAIN_VIEW);
		stub.respond("5.5.5.3", 429, StubLookupService.MOUNTAIN_VIEW);
		stub.respond("5.5.5.4", 403, "");
		GeoLookupClient client = client(2000, 60, 5);
		for (String address : List.of("5.5.5.1", "5.5.5.2", "5.5.5.3", "5.5.5.4", "5.5.5.9"))
		{
			assertFalse(lookup(client, address).isPresent(), address + " (an unknown address is a 404)");
		}
	}

	@Test
	void aRedirectIsNotFollowed() throws Exception
	{
		stub.respond("5.5.6.1", 302, StubLookupService.MOUNTAIN_VIEW);
		assertFalse(lookup(client(2000, 60, 5), "5.5.6.1").isPresent());
	}

	@Test
	void anOversizedAnswerIsNotALookup() throws Exception
	{
		stub.respond("5.5.7.1", 200, "{\"ip\":\"5.5.7.1\",\"org\":\"" + "x".repeat(GeoLookupClient.MAX_BODY_BYTES) + "\"}");
		assertFalse(lookup(client(2000, 60, 5), "5.5.7.1").isPresent());
	}

	@Test
	void aServiceThatNeverAnswersTimesOutInsteadOfHanging() throws Exception
	{
		stub.hang("6.6.6.6");
		long start = System.nanoTime();
		Optional<GeoData<?>> result = lookup(client(400, 60, 5), "6.6.6.6");
		long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
		assertFalse(result.isPresent());
		assertTrue(elapsedMillis >= 300, "waited for the timeout: " + elapsedMillis);
		assertTrue(elapsedMillis < 5000, "but not much longer: " + elapsedMillis);
	}

	@Test
	void anUnreachableServiceGivesNoResult() throws Exception
	{
		int closedPort;
		try (ServerSocket free = new ServerSocket(0))
		{
			closedPort = free.getLocalPort();
		}
		GeoLookupClient client = new GeoLookupClient(webClient, new IPGeographyConfiguration(true, "http://127.0.0.1:" + closedPort, 1000, 0, 60, 5, 100, null));
		assertFalse(lookup(client, "8.8.8.8").isPresent());
	}

	@Test
	void successfulLookupsAreCachedUntilTheTtlExpires() throws Exception
	{
		stub.respond("8.8.4.4", 200, "{\"ip\":\"8.8.4.4\",\"country_code\":\"US\",\"success\":true}");
		GeoLookupClient client = client(2000, 60, 5);
		assertTrue(lookup(client, "8.8.4.4").isPresent());
		assertTrue(lookup(client, "8.8.4.4").isPresent());
		assertEquals(1, stub.requestsFor("8.8.4.4"), "second answer came from the cache");
		clock.addAndGet(TimeUnit.SECONDS.toNanos(59));
		assertTrue(lookup(client, "8.8.4.4").isPresent());
		assertEquals(1, stub.requestsFor("8.8.4.4"));
		clock.addAndGet(TimeUnit.SECONDS.toNanos(2));
		assertTrue(lookup(client, "8.8.4.4").isPresent());
		assertEquals(2, stub.requestsFor("8.8.4.4"), "expired entries are looked up again");
	}

	@Test
	void failuresAreRememberedBrieflySoAFailingServiceIsNotHammered() throws Exception
	{
		stub.respond("5.5.8.1", 500, "");
		GeoLookupClient client = client(2000, 60, 5);
		assertFalse(lookup(client, "5.5.8.1").isPresent());
		assertFalse(lookup(client, "5.5.8.1").isPresent());
		assertFalse(lookup(client, "5.5.8.1").isPresent());
		assertEquals(1, stub.requestsFor("5.5.8.1"));
		// the service recovers; after the failure ttl the address is retried
		stub.respond("5.5.8.1", 200, "{\"ip\":\"5.5.8.1\",\"country_code\":\"DE\",\"success\":true}");
		clock.addAndGet(TimeUnit.SECONDS.toNanos(6));
		assertEquals("DE", lookup(client, "5.5.8.1").orElseThrow()
		                                            .getCountryCode());
		assertEquals(2, stub.requestsFor("5.5.8.1"));
	}

	@Test
	void aZeroTtlDisablesCaching() throws Exception
	{
		stub.respond("8.8.4.8", 200, "{\"ip\":\"8.8.4.8\",\"country_code\":\"US\",\"success\":true}");
		GeoLookupClient client = client(2000, 0, 0);
		lookup(client, "8.8.4.8");
		lookup(client, "8.8.4.8");
		assertEquals(2, stub.requestsFor("8.8.4.8"));
		assertEquals(0, client.cacheSize());
	}

	@Test
	void theCacheIsBounded() throws Exception
	{
		GeoLookupClient small = new GeoLookupClient(webClient, new IPGeographyConfiguration(true, stub.baseUrl(), 2000, 0, 60, 60, 3, null), clock::get);
		for (int i = 1; i <= 10; i++)
		{
			lookup(small, "7.7.7." + i);
		}
		assertTrue(small.cacheSize() <= 3, "size " + small.cacheSize());
	}
}
