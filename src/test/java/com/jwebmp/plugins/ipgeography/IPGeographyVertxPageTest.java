package com.jwebmp.plugins.ipgeography;

import com.guicedee.client.IGuiceContext;
import io.vertx.core.Vertx;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Starts the real Guiced Vert.x HTTP server through the JWebMP Vert.x connector, with the plugin enabled against a
 * local stub of the lookup service, and drives pages over loopback. The server is configured as if one trusted reverse
 * proxy sat in front of it (IPGEO_FORWARDED_HOPS=1), because the test client itself connects from loopback, which is
 * always skipped.
 */
class IPGeographyVertxPageTest
{
	private static Vertx vertx;
	private static StubLookupService stub;
	private static int port;

	@BeforeAll
	static void startServer() throws Exception
	{
		vertx = Vertx.vertx();
		stub = new StubLookupService(vertx);
		try (ServerSocket free = new ServerSocket(0))
		{
			port = free.getLocalPort();
		}
		System.setProperty("IPGEO_ENABLED", "true");
		System.setProperty("IPGEO_BASE_URL", stub.baseUrl());
		System.setProperty("IPGEO_FORWARDED_HOPS", "1");
		System.setProperty("IPGEO_TIMEOUT_MS", "600");
		System.setProperty("IPGEO_PATHS", "/ipgeo-fixture");
		System.setProperty("HTTP_ENABLED", "true");
		System.setProperty("HTTP_HOST", "127.0.0.1");
		System.setProperty("HTTP_PORT", Integer.toString(port));
		IGuiceContext.instance()
		             .inject();
	}

	@AfterAll
	static void stopServer() throws Exception
	{
		IGuiceContext.instance()
		             .destroy();
		stub.close();
		vertx.close()
		     .toCompletionStage()
		     .toCompletableFuture()
		     .get(20, TimeUnit.SECONDS);
	}

	private record Response(int statusCode, String body)
	{
	}

	/**
	 * The Guiced server finishes binding on the Vert.x event loop after the injector returns, so retry the first
	 * connections until it is listening.
	 */
	private static Response get(String path, String forwardedFor) throws Exception
	{
		long deadline = System.nanoTime() + Duration.ofSeconds(20)
		                                            .toNanos();
		while (true)
		{
			HttpURLConnection connection = (HttpURLConnection) URI.create("http://127.0.0.1:" + port + path)
			                                                      .toURL()
			                                                      .openConnection();
			connection.setConnectTimeout(5000);
			connection.setReadTimeout(15000);
			if (forwardedFor != null)
			{
				connection.setRequestProperty("X-Forwarded-For", forwardedFor);
			}
			try
			{
				int status = connection.getResponseCode();
				InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
				String body = stream == null ? "" : new String(stream.readAllBytes(), StandardCharsets.UTF_8);
				return new Response(status, body);
			}
			catch (ConnectException notListeningYet)
			{
				if (System.nanoTime() > deadline)
				{
					throw notListeningYet;
				}
				Thread.sleep(100);
			}
			finally
			{
				connection.disconnect();
			}
		}
	}

	private static String ok(String address, String country, String city)
	{
		return "{\"ip\":\"" + address + "\",\"country_code\":\"" + country + "\",\"city\":\"" + city + "\",\"latitude\":1.5,\"success\":true}";
	}

	private static Response page(String forwardedFor) throws Exception
	{
		Response response = get("/ipgeo-fixture", forwardedFor);
		assertEquals(200, response.statusCode(), () -> "the page must never fail because of the lookup: " + response.body());
		return response;
	}

	@Test
	void aForwardedPublicAddressIsLookedUpAndThePageSeesTheResult() throws Exception
	{
		stub.respond("8.8.8.8", 200, StubLookupService.MOUNTAIN_VIEW);
		Response response = page("8.8.8.8");
		assertTrue(response.body()
		                   .contains("geo-country=US;geo-city=Mountain View;geo-ip=8.8.8.8"), response.body());
		assertEquals(1, stub.requestsFor("8.8.8.8"));
	}

	@Test
	void aRepeatVisitorIsServedFromTheCache() throws Exception
	{
		stub.respond("8.8.4.4", 200, ok("8.8.4.4", "ZA", "Johannesburg"));
		assertTrue(page("8.8.4.4").body()
		                          .contains("geo-country=ZA"));
		assertTrue(page("8.8.4.4").body()
		                          .contains("geo-city=Johannesburg"));
		assertEquals(1, stub.requestsFor("8.8.4.4"));
	}

	@Test
	void anIpv6ClientIsLookedUpInCompressedForm() throws Exception
	{
		stub.respond("2606:4700:4700::1111", 200, ok("2606:4700:4700::1111", "AU", "Sydney"));
		assertTrue(page("2606:4700:4700:0:0:0:0:1111").body()
		                                              .contains("geo-country=AU"));
		assertEquals(1, stub.requestsFor("2606:4700:4700::1111"));
	}

	@Test
	void theClientIsTheEntryTheTrustedProxyAppendedNotWhatTheClientClaimed() throws Exception
	{
		stub.respond("9.9.9.9", 200, ok("9.9.9.9", "CH", "Zurich"));
		stub.respond("1.2.3.4", 200, ok("1.2.3.4", "XX", "Spoofed"));
		Response response = page("1.2.3.4, 9.9.9.9");
		assertTrue(response.body()
		                   .contains("geo-country=CH"), response.body());
		assertEquals(0, stub.requestsFor("1.2.3.4"), "a spoofed leading entry is never looked up");
	}

	@Test
	void aPrivateClientBehindTheProxyIsNotLookedUp() throws Exception
	{
		stub.respond("1.1.1.1", 200, ok("1.1.1.1", "AU", "Brisbane"));
		String[] privateClients = {"10.1.2.3", "192.168.0.7", "127.0.0.1", "169.254.1.1", "::1", "fd00::5", "172.16.5.5"};
		for (String forwarded : privateClients)
		{
			Response response = page(forwarded);
			assertTrue(response.body()
			                   .contains("geo-none"), forwarded + " -> " + response.body());
		}
		assertTrue(page("1.1.1.1, 172.16.5.5").body()
		                                      .contains("geo-none"), "only the proxy appended entry counts");
		assertEquals(0, stub.requestsFor("1.1.1.1"));
		for (String privateClient : privateClients)
		{
			assertEquals(0, stub.requestsFor(privateClient), "no private address reached the lookup service: " + stub.requests());
		}
	}

	@Test
	void aDirectLoopbackVisitorAndAMalformedHeaderAreSkipped() throws Exception
	{
		int before = stub.requests()
		                 .size();
		assertTrue(page(null).body()
		                     .contains("geo-none"), "no header: the transport address is loopback");
		assertTrue(page("not-an-ip").body()
		                            .contains("geo-none"));
		assertTrue(page("8.8.8.8; drop table").body()
		                                      .contains("geo-none"));
		assertTrue(page("").body()
		                   .contains("geo-none"));
		assertEquals(before, stub.requests()
		                         .size(), "no request left the server for those");
	}

	@Test
	void aServiceErrorStillServesThePage() throws Exception
	{
		stub.respond("5.5.5.5", 500, "{\"error\":\"boom\"}");
		stub.respond("5.5.5.6", 503, "");
		assertTrue(page("5.5.5.5").body()
		                          .contains("geo-none"));
		assertTrue(page("5.5.5.6").body()
		                          .contains("geo-none"));
		assertTrue(page("5.5.5.7").body()
		                          .contains("geo-none"), "unknown to the stub: 404");
	}

	@Test
	void malformedAndEmptyAnswersStillServeThePage() throws Exception
	{
		stub.respond("4.4.4.1", 200, "{\"ip\":");
		stub.respond("4.4.4.2", 200, "");
		stub.respond("4.4.4.3", 200, "<html>nope</html>");
		stub.respond("4.4.4.4", 200, "{\"success\":false,\"error\":\"Invalid IP address\"}");
		for (String address : new String[]{"4.4.4.1", "4.4.4.2", "4.4.4.3", "4.4.4.4"})
		{
			assertTrue(page(address).body()
			                        .contains("geo-none"), address);
			assertEquals(1, stub.requestsFor(address));
		}
	}

	@Test
	void aServiceThatNeverAnswersDelaysThePageByNoMoreThanTheTimeout() throws Exception
	{
		stub.hang("6.6.6.6");
		long start = System.nanoTime();
		Response response = page("6.6.6.6");
		long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
		assertTrue(response.body()
		                   .contains("geo-none"));
		assertTrue(elapsedMillis < 8000, "bounded by the 600 ms timeout, took " + elapsedMillis);
		long again = System.nanoTime();
		page("6.6.6.6");
		assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - again) < 400, "the failure is remembered, so the next request is not delayed");
		assertEquals(1, stub.requestsFor("6.6.6.6"));
	}

	@Test
	void routesOutsideTheConfiguredPathsAreNotLookedUp() throws Exception
	{
		stub.respond("3.3.3.3", 200, ok("3.3.3.3", "IE", "Dublin"));
		Response response = get("/ipgeo-uncovered", "3.3.3.3");
		assertEquals(200, response.statusCode());
		assertTrue(response.body()
		                   .contains("geo-none"));
		assertEquals(0, stub.requestsFor("3.3.3.3"));
	}

	@Test
	void unknownRouteIsStillNotServed() throws Exception
	{
		assertEquals(404, get("/no-such-page", "8.8.8.8").statusCode());
	}
}
