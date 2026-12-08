package com.jwebmp.plugins.ipgeography;

import com.jwebmp.core.Page;
import com.jwebmp.core.annotations.PageConfiguration;
import com.jwebmp.core.base.html.DivSimple;

/**
 * A page the lookup paths do not cover. It reads the result the router handler attached through {@link IPGeography#current()}
 * while it is constructed inside the JWebMP Vert.x call scope. Top-level so the connector binds it.
 */
@PageConfiguration(url = "/ipgeo-uncovered")
public class IPGeographyUncoveredPage
		extends Page<IPGeographyUncoveredPage>
{
	public IPGeographyUncoveredPage()
	{
		super("IP geography fixture");
		DivSimple<?> visitor = new DivSimple<>();
		visitor.setID("visitor");
		visitor.setText(IPGeography.current()
		                           .map(geo -> "geo-country=" + geo.getCountryCode() + ";geo-city=" + geo.getCity() + ";geo-ip=" + geo.getIp())
		                           .orElse("geo-none"));
		getBody().add(visitor);
	}
}
