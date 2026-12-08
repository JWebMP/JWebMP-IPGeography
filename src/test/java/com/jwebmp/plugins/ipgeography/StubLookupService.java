package com.jwebmp.plugins.ipgeography;

import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServer;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

/**
 * A local stand-in for json.geoiplookup.io: {@code GET /<address>}. No test talks to the real service.
 */
final class StubLookupService
		implements AutoCloseable
{
	/**
	 * The JSON the real service returns for a successful lookup (shape taken from its public documentation)
	 */
	static final String MOUNTAIN_VIEW = """
			{"ip":"8.8.8.8","isp":"Google LLC","org":"Google LLC","hostname":"dns.google","latitude":37.386,"longitude":-122.0838,
			"postal_code":"94035","city":"Mountain View","country_code":"US","country_name":"United States","continent_code":"NA",
			"continent_name":"North America","region":"California","district":"","timezone_name":"America/Los_Angeles",
			"connection_type":"Corporate","asn_number":15169,"asn_org":"Google LLC","asn":"AS15169 - Google LLC",
			"currency_code":"USD","currency_name":"US Dollar","success":true,"premium":false}""";

	private record Reply(int status, String body, boolean hang)
	{
	}

	private final Vertx vertx;
	private final HttpServer server;
	private final Map<String, Reply> replies = new ConcurrentHashMap<>();
	private final List<String> requests = new CopyOnWriteArrayList<>();
	private final List<String> userAgents = new CopyOnWriteArrayList<>();

	StubLookupService(Vertx vertx) throws Exception
	{
		this.vertx = vertx;
		this.server = vertx.createHttpServer()
		                   .requestHandler(request -> {
			                   String path = request.path();
			                   requests.add(path);
			                   String address = path.startsWith("/") ? path.substring(1) : path;
			                   Reply reply = replies.get(address);
			                   if (reply == null)
			                   {
				                   request.response()
				                          .setStatusCode(404)
				                          .end("{\"success\":false,\"error\":\"unknown\"}");
				                   return;
			                   }
			                   if (reply.hang())
			                   {
				                   return; // never answers: the client has to time out
			                   }
			                   request.response()
			                          .setStatusCode(reply.status())
			                          .putHeader("Content-Type", "application/json")
			                          .end(reply.body());
		                   })
		                   .listen(0, "127.0.0.1")
		                   .toCompletionStage()
		                   .toCompletableFuture()
		                   .get(20, TimeUnit.SECONDS);
	}

	String baseUrl()
	{
		return "http://127.0.0.1:" + server.actualPort();
	}

	int port()
	{
		return server.actualPort();
	}

	StubLookupService respond(String address, int status, String body)
	{
		replies.put(address, new Reply(status, body, false));
		return this;
	}

	StubLookupService hang(String address)
	{
		replies.put(address, new Reply(200, "", true));
		return this;
	}

	List<String> requests()
	{
		return List.copyOf(requests);
	}

	long requestsFor(String address)
	{
		return requests.stream()
		               .filter(("/" + address)::equals)
		               .count();
	}

	@Override
	public void close() throws Exception
	{
		server.close()
		      .toCompletionStage()
		      .toCompletableFuture()
		      .get(20, TimeUnit.SECONDS);
	}
}
