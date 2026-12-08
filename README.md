# JWebMP IP Geography

Server-side IP geolocation for JWebMP applications on Vert.x. For a request the plugin works out the client address,
asks a geoiplookup.io compatible JSON service about it with the asynchronous Vert.x `WebClient`, and attaches the result
to the request so pages and handlers can read it.

Java 25, Maven 4, JPMS module `com.jwebmp.plugins.ipgeography`, Maven coordinates `com.jwebmp.plugins:ipgeography`.

## What changed from the 2.0.0-SNAPSHOT plugin

The old plugin returned a JavaScript snippet (`$.getJSON('https://json.geoiplookup.io', ...)`) through the removed
`guiced-websockets` `IWebSocketAuthDataProvider` hook, so the **visitor's browser** called the third party and sent
its own address there. Nothing in the current JWebMP runtime calls that hook, so the plugin could not have worked, and
the browser-side design leaks the visitor address by construction. It is replaced, not ported: the lookup happens on the
server, only for requests you choose, only for public addresses, with the base URL under your control. The old
`GeoBytesDataWSAuth`, `IPGeographyPageConfigurator` (an empty configurator) and `GeoBytesModuleExclusions` are removed;
the package moved from `com.jwebmp.plugins.security.ipgeography` to `com.jwebmp.plugins.ipgeography` and the artifact
from `com.jwebmp.plugins.security:jwebmp-plugins-ip-geography-security` to `com.jwebmp.plugins:ipgeography`.

## Integration point

`IPGeographyRouter` is a Guiced Web `VertxRouterConfigurator` (the same SPI the JWebMP Vert.x connector uses to install
its page routes), registered in `module-info.java`. It adds a handler at route order -1000, ahead of the page routes, so
the result is on the `RoutingContext` before a page is rendered. No change to JWebMP core or the connector is needed.
The handler **always continues the chain**; a failed lookup only means there is no result.

Reading the result:

```java
// anywhere you hold the RoutingContext (custom routes)
Optional<GeoData<?>> geo = IPGeography.of(routingContext);

// inside the JWebMP call scope: page construction, events. The connector publishes the RoutingContext there.
Optional<GeoData<?>> geo = IPGeography.current();
```

`GeoData` carries the service fields (`ip`, `isp`, `org`, `hostname`, `latitude`, `longitude`, `postalCode`, `city`,
`countryCode`, `countryName`, `continentCode`, `continentName`, `region`, `district`, `timezoneName`, `connectionType`,
`asnNumber`, `asnOrg`, `asn`, `currencyCode`, `currencyName`, `premium`, `success`). Setters return the generic self type.
The data is absent when the plugin is off, the route is not covered, the address is private or malformed, or the service
failed; always treat it as optional.

Not covered: traffic that does not pass a covered HTTP route, such as the Vert.x event-bus/STOMP bridge, never reaches the
handler. Read the result when the page is built and keep what you need, or cover the HTTP route (see `IPGEO_PATHS`).

## Configuration

System properties or environment variables (read through the Guiced `Environment`):

| Name | Default | Meaning |
|---|---|---|
| `IPGEO_ENABLED` | `false` | Opt in. Enabling it sends the address of every visitor on covered routes to the service. |
| `IPGEO_BASE_URL` | `https://json.geoiplookup.io` | Service base URL; the address is appended as a path segment (`GET {base}/{address}`). Absolute http/https, no credentials or query. Point it at your own or a paid compatible service. |
| `IPGEO_PATHS` | `/*` | Comma separated Vert.x route paths to cover. Narrow this to your page routes. |
| `IPGEO_TIMEOUT_MS` | `2000` | Whole-request timeout; the most a lookup can delay a request whose address is not cached. |
| `IPGEO_FORWARDED_HOPS` | `0` | Number of trusted reverse proxies that append to `X-Forwarded-For`. `0` ignores the header. |
| `IPGEO_CACHE_TTL_SECONDS` | `300` | Reuse of a successful lookup. |
| `IPGEO_FAILURE_TTL_SECONDS` | `30` | A failed lookup is remembered so a failing service is not called for every request. |
| `IPGEO_CACHE_MAX` | `10000` | Cache bound. |

A malformed number falls back to its default; an invalid base URL logs an error and leaves the plugin disabled.

### Client address rules

- Only literal IPv4/IPv6 addresses are accepted; nothing is resolved through DNS. IPv4 may carry a port, IPv6 may be
  in brackets; IPv6 is looked up in compressed (RFC 5952) form.
- Loopback, private (10/8, 172.16/12, 192.168/16), link-local, carrier-grade NAT (100.64/10), documentation, benchmarking,
  multicast, reserved (240/4), unspecified, IPv6 unique-local and documentation ranges are skipped and never sent to the
  service.
- `X-Forwarded-For` is client controlled. With `IPGEO_FORWARDED_HOPS=0` it is ignored. With `n > 0` the n-th entry from
  the right is used (the entry your own proxy appended); entries to its left are never trusted. If the header has fewer
  entries than `n`, or the chosen entry is private or malformed, nothing is looked up. Without the header the transport
  address is used. `Forwarded` (RFC 7239) is not read.

## Privacy and licence

The service is a third party with no support policy found. Enabling the plugin discloses visitor addresses to it, which
may need a privacy notice or a data processing agreement. The repository declares no licence yet; that decision is pending
with the owner.

## Tests

`mvn test` runs 105 tests on JUnit with a local Vert.x stub in place of the service (no external network): address
validation, response mapping, the web client (success, malformed, empty, 4xx/5xx, redirect, oversized, timeout,
unreachable, cache and failure cache), configuration, and the real Guiced Vert.x page route of the JWebMP connector with
`X-Forwarded-For` handling and loopback/private skipping.
