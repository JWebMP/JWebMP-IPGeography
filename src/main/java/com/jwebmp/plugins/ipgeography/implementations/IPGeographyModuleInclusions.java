package com.jwebmp.plugins.ipgeography.implementations;

import com.guicedee.client.services.config.IGuiceScanModuleInclusions;
import jakarta.validation.constraints.NotNull;

import java.util.Set;

/**
 * Test only: puts this module, which holds the fixture pages, in the Guice scan so the Vert.x connector binds them.
 */
public class IPGeographyModuleInclusions
		implements IGuiceScanModuleInclusions<IPGeographyModuleInclusions>
{
	@Override
	public @NotNull Set<String> includeModules()
	{
		return Set.of("com.jwebmp.plugins.ipgeography");
	}
}
