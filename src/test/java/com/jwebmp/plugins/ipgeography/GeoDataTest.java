package com.jwebmp.plugins.ipgeography;

import io.vertx.core.json.JsonObject;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeoDataTest
{
	@Test
	void aSuccessfulLookupIsMappedToTheDto()
	{
		GeoData<?> data = GeoData.fromResponse(new JsonObject(StubLookupService.MOUNTAIN_VIEW));
		assertNotNull(data);
		assertEquals("8.8.8.8", data.getIp());
		assertEquals("Google LLC", data.getIsp());
		assertEquals("dns.google", data.getHostname());
		assertEquals(37.386, data.getLatitude());
		assertEquals(-122.0838, data.getLongitude());
		assertEquals("94035", data.getPostalCode());
		assertEquals("Mountain View", data.getCity());
		assertEquals("US", data.getCountryCode());
		assertEquals("United States", data.getCountryName());
		assertEquals("NA", data.getContinentCode());
		assertEquals("North America", data.getContinentName());
		assertEquals("California", data.getRegion());
		assertEquals("America/Los_Angeles", data.getTimezoneName());
		assertEquals("15169", data.getAsnNumber(), "a numeric property is read as text");
		assertEquals("AS15169 - Google LLC", data.getAsn());
		assertEquals("USD", data.getCurrencyCode());
		assertEquals(Boolean.TRUE, data.getSuccess());
		assertEquals(Boolean.FALSE, data.getPremium());
	}

	@Test
	void unknownPropertiesAreIgnoredAndAbsentOnesStayNull()
	{
		GeoData<?> data = GeoData.fromResponse(new JsonObject("{\"ip\":\"1.1.1.1\",\"something_new\":{\"a\":1}}"));
		assertNotNull(data);
		assertEquals("1.1.1.1", data.getIp());
		assertNull(data.getCity());
		assertNull(data.getLatitude());
		assertNull(data.getSuccess());
	}

	@Test
	void numbersAndBooleansArriveInEitherEncoding()
	{
		GeoData<?> data = GeoData.fromResponse(new JsonObject("{\"ip\":\"1.1.1.1\",\"latitude\":\"-33.9\",\"longitude\":18,\"premium\":\"true\",\"success\":\"TRUE\"}"));
		assertNotNull(data);
		assertEquals(-33.9, data.getLatitude());
		assertEquals(18.0, data.getLongitude());
		assertEquals(Boolean.TRUE, data.getPremium());
		assertEquals(Boolean.TRUE, data.getSuccess());
		GeoData<?> junk = GeoData.fromResponse(new JsonObject("{\"ip\":\"1.1.1.1\",\"latitude\":\"north\",\"premium\":\"maybe\",\"city\":[1],\"region\":{\"a\":1}}"));
		assertNotNull(junk);
		assertNull(junk.getLatitude());
		assertNull(junk.getPremium());
		assertNull(junk.getCity(), "arrays are not text");
		assertNull(junk.getRegion(), "objects are not text");
	}

	@Test
	void anUnsuccessfulOrEmptyAnswerIsNotALookup()
	{
		assertNull(GeoData.fromResponse(null));
		assertNull(GeoData.fromResponse(new JsonObject()));
		assertNull(GeoData.fromResponse(new JsonObject("{\"success\":false,\"error\":\"Invalid IP address\"}")));
		assertNull(GeoData.fromResponse(new JsonObject("{\"ip\":\"1.1.1.1\",\"success\":false}")));
		assertNull(GeoData.fromResponse(new JsonObject("{\"ip\":\"\",\"city\":\" \",\"isp\":\"x\"}")), "no identifying property");
	}

	@Test
	void settersReturnTheGenericSelfTypeSoSubclassesKeepTheirChain()
	{
		class Custom
				extends GeoData<Custom>
		{
			Custom tag()
			{
				return this;
			}
		}
		Custom custom = new Custom();
		Custom chained = custom.setIp("8.8.8.8")
		                       .setCity("Mountain View")
		                       .setLatitude(1.5)
		                       .setPremium(true)
		                       .setCountryCode("US")
		                       .tag();
		assertSame(custom, chained);
		assertEquals("Mountain View", custom.getCity());
	}

	@Test
	void theDtoSerialisesWithTheServicePropertyNames()
	{
		GeoData<?> data = GeoData.fromResponse(new JsonObject(StubLookupService.MOUNTAIN_VIEW));
		String json = data.toString();
		assertTrue(json.contains("\"country_code\""), json);
		assertTrue(json.contains("\"postal_code\""), json);
		assertFalse(json.contains("countryCode"), json);
	}
}
