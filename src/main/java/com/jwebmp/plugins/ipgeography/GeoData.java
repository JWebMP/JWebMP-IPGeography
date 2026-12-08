package com.jwebmp.plugins.ipgeography;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.jwebmp.core.htmlbuilder.javascript.JavaScriptPart;
import io.vertx.core.json.JsonObject;

import java.util.Objects;

/**
 * The geography details the lookup service returned for one client address, in the shape of the geoiplookup.io JSON
 * response. Unknown properties are ignored and absent ones stay {@code null}.
 * <p>
 * Setters return the generic self type so subclasses keep their fluent chain. Instances produced by the lookup are
 * read with {@link #fromResponse(JsonObject)}, which tolerates numbers delivered as strings and the reverse.
 *
 * @param <J> the self type
 */
@SuppressWarnings("unchecked")
@JsonIgnoreProperties(ignoreUnknown = true)
public class GeoData<J extends GeoData<J>>
		extends JavaScriptPart<J>
{
	@JsonProperty("ip")
	private String ip;
	@JsonProperty("isp")
	private String isp;
	@JsonProperty("org")
	private String org;
	@JsonProperty("hostname")
	private String hostname;
	@JsonProperty("latitude")
	private Double latitude;
	@JsonProperty("longitude")
	private Double longitude;
	@JsonProperty("postal_code")
	private String postalCode;
	@JsonProperty("city")
	private String city;
	@JsonProperty("country_code")
	private String countryCode;
	@JsonProperty("country_name")
	private String countryName;
	@JsonProperty("continent_code")
	private String continentCode;
	@JsonProperty("continent_name")
	private String continentName;
	@JsonProperty("region")
	private String region;
	@JsonProperty("district")
	private String district;
	@JsonProperty("timezone_name")
	private String timezoneName;
	@JsonProperty("connection_type")
	private String connectionType;
	@JsonProperty("asn_number")
	private String asnNumber;
	@JsonProperty("asn_org")
	private String asnOrg;
	@JsonProperty("asn")
	private String asn;
	@JsonProperty("currency_code")
	private String currencyCode;
	@JsonProperty("currency_name")
	private String currencyName;
	@JsonProperty("premium")
	private Boolean premium;
	@JsonProperty("success")
	private Boolean success;

	public String getIp()
	{
		return ip;
	}

	public J setIp(String ip)
	{
		this.ip = ip;
		return (J) this;
	}

	public String getIsp()
	{
		return isp;
	}

	public J setIsp(String isp)
	{
		this.isp = isp;
		return (J) this;
	}

	public String getOrg()
	{
		return org;
	}

	public J setOrg(String org)
	{
		this.org = org;
		return (J) this;
	}

	public String getHostname()
	{
		return hostname;
	}

	public J setHostname(String hostname)
	{
		this.hostname = hostname;
		return (J) this;
	}

	public Double getLatitude()
	{
		return latitude;
	}

	public J setLatitude(Double latitude)
	{
		this.latitude = latitude;
		return (J) this;
	}

	public Double getLongitude()
	{
		return longitude;
	}

	public J setLongitude(Double longitude)
	{
		this.longitude = longitude;
		return (J) this;
	}

	public String getPostalCode()
	{
		return postalCode;
	}

	public J setPostalCode(String postalCode)
	{
		this.postalCode = postalCode;
		return (J) this;
	}

	public String getCity()
	{
		return city;
	}

	public J setCity(String city)
	{
		this.city = city;
		return (J) this;
	}

	public String getCountryCode()
	{
		return countryCode;
	}

	public J setCountryCode(String countryCode)
	{
		this.countryCode = countryCode;
		return (J) this;
	}

	public String getCountryName()
	{
		return countryName;
	}

	public J setCountryName(String countryName)
	{
		this.countryName = countryName;
		return (J) this;
	}

	public String getContinentCode()
	{
		return continentCode;
	}

	public J setContinentCode(String continentCode)
	{
		this.continentCode = continentCode;
		return (J) this;
	}

	public String getContinentName()
	{
		return continentName;
	}

	public J setContinentName(String continentName)
	{
		this.continentName = continentName;
		return (J) this;
	}

	public String getRegion()
	{
		return region;
	}

	public J setRegion(String region)
	{
		this.region = region;
		return (J) this;
	}

	public String getDistrict()
	{
		return district;
	}

	public J setDistrict(String district)
	{
		this.district = district;
		return (J) this;
	}

	public String getTimezoneName()
	{
		return timezoneName;
	}

	public J setTimezoneName(String timezoneName)
	{
		this.timezoneName = timezoneName;
		return (J) this;
	}

	public String getConnectionType()
	{
		return connectionType;
	}

	public J setConnectionType(String connectionType)
	{
		this.connectionType = connectionType;
		return (J) this;
	}

	public String getAsnNumber()
	{
		return asnNumber;
	}

	public J setAsnNumber(String asnNumber)
	{
		this.asnNumber = asnNumber;
		return (J) this;
	}

	public String getAsnOrg()
	{
		return asnOrg;
	}

	public J setAsnOrg(String asnOrg)
	{
		this.asnOrg = asnOrg;
		return (J) this;
	}

	public String getAsn()
	{
		return asn;
	}

	public J setAsn(String asn)
	{
		this.asn = asn;
		return (J) this;
	}

	public String getCurrencyCode()
	{
		return currencyCode;
	}

	public J setCurrencyCode(String currencyCode)
	{
		this.currencyCode = currencyCode;
		return (J) this;
	}

	public String getCurrencyName()
	{
		return currencyName;
	}

	public J setCurrencyName(String currencyName)
	{
		this.currencyName = currencyName;
		return (J) this;
	}

	public Boolean getPremium()
	{
		return premium;
	}

	public J setPremium(Boolean premium)
	{
		this.premium = premium;
		return (J) this;
	}

	public Boolean getSuccess()
	{
		return success;
	}

	public J setSuccess(Boolean success)
	{
		this.success = success;
		return (J) this;
	}

	/**
	 * The concrete type the lookup hands out
	 */
	private static final class Result
			extends GeoData<Result>
	{
	}

	/**
	 * Maps a lookup service response body.
	 *
	 * @param json the parsed response object
	 * @return the mapped data, or {@code null} when the body is not a successful lookup: {@code success} is
	 * {@code false}, or none of the identifying properties (ip, country code, city) carries a value
	 */
	public static GeoData<?> fromResponse(JsonObject json)
	{
		if (json == null)
		{
			return null;
		}
		Result result = new Result();
		result.setIp(text(json, "ip"));
		result.setIsp(text(json, "isp"));
		result.setOrg(text(json, "org"));
		result.setHostname(text(json, "hostname"));
		result.setLatitude(number(json, "latitude"));
		result.setLongitude(number(json, "longitude"));
		result.setPostalCode(text(json, "postal_code"));
		result.setCity(text(json, "city"));
		result.setCountryCode(text(json, "country_code"));
		result.setCountryName(text(json, "country_name"));
		result.setContinentCode(text(json, "continent_code"));
		result.setContinentName(text(json, "continent_name"));
		result.setRegion(text(json, "region"));
		result.setDistrict(text(json, "district"));
		result.setTimezoneName(text(json, "timezone_name"));
		result.setConnectionType(text(json, "connection_type"));
		result.setAsnNumber(text(json, "asn_number"));
		result.setAsnOrg(text(json, "asn_org"));
		result.setAsn(text(json, "asn"));
		result.setCurrencyCode(text(json, "currency_code"));
		result.setCurrencyName(text(json, "currency_name"));
		result.setPremium(flag(json, "premium"));
		result.setSuccess(flag(json, "success"));
		if (Boolean.FALSE.equals(result.getSuccess()))
		{
			return null;
		}
		if (blank(result.getIp()) && blank(result.getCountryCode()) && blank(result.getCity()))
		{
			return null;
		}
		return result;
	}

	private static boolean blank(String value)
	{
		return value == null || value.isBlank();
	}

	private static String text(JsonObject json, String key)
	{
		Object value = json.getValue(key);
		if (value == null || value instanceof JsonObject || value instanceof io.vertx.core.json.JsonArray)
		{
			return null;
		}
		return Objects.toString(value);
	}

	private static Double number(JsonObject json, String key)
	{
		Object value = json.getValue(key);
		if (value instanceof Number number)
		{
			return number.doubleValue();
		}
		if (value instanceof String string)
		{
			try
			{
				return Double.valueOf(string.trim());
			}
			catch (NumberFormatException notANumber)
			{
				return null;
			}
		}
		return null;
	}

	private static Boolean flag(JsonObject json, String key)
	{
		Object value = json.getValue(key);
		if (value instanceof Boolean bool)
		{
			return bool;
		}
		if (value instanceof String string)
		{
			if ("true".equalsIgnoreCase(string.trim()))
			{
				return Boolean.TRUE;
			}
			if ("false".equalsIgnoreCase(string.trim()))
			{
				return Boolean.FALSE;
			}
		}
		return null;
	}
}
