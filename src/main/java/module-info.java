import com.guicedee.client.services.config.IGuiceScanModuleInclusions;
import com.guicedee.vertx.web.spi.VertxRouterConfigurator;
import com.jwebmp.plugins.ipgeography.IPGeographyRouter;
import com.jwebmp.plugins.ipgeography.implementations.IPGeographyModuleInclusions;

module com.jwebmp.plugins.ipgeography {

	exports com.jwebmp.plugins.ipgeography;

	requires transitive com.jwebmp.core;
	requires transitive com.jwebmp.client;
	requires transitive com.guicedee.vertx.web;
	requires transitive io.vertx.core;
	requires transitive io.vertx.web;
	requires io.vertx.web.client;
	requires jakarta.validation;
	requires com.guicedee.client;
	requires com.fasterxml.jackson.annotation;
	requires java.logging;

	provides VertxRouterConfigurator with IPGeographyRouter;
	provides IGuiceScanModuleInclusions with IPGeographyModuleInclusions;

	opens com.jwebmp.plugins.ipgeography.implementations to com.google.guice;
	opens com.jwebmp.plugins.ipgeography to tools.jackson.databind, com.google.guice, com.jwebmp.core;
}
