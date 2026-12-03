package com.juniverse.pdf.config;

import com.juniverse.pdf.dto.HeavyWorkPropertiesDTO;
import com.juniverse.pdf.filters.HeavyWorkFilter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Registers the filter that limits the simultaneous heavy operations.
 *
 * @author Java Universe
 */
@Configuration
@EnableConfigurationProperties(HeavyWorkPropertiesDTO.class)
public class HeavyWorkConfig {

	/** Runs after the rate limit filter, so rejected clients never take a slot. */
	private static final int FILTER_ORDER = 3;

	/**
	 * Registers the filter on the endpoints that render, recognize, compress, split or mark documents.
	 *
	 * @param properties the heavy work configuration
	 * @param jsonMapper the mapper used as the base of the one that writes the 503 response
	 * @return the registration of the filter
	 */
	@Bean
	public FilterRegistrationBean<HeavyWorkFilter> heavyWorkFilter(HeavyWorkPropertiesDTO properties,
			JsonMapper jsonMapper) {
		FilterRegistrationBean<HeavyWorkFilter> registration =
				new FilterRegistrationBean<>(new HeavyWorkFilter(properties, jsonMapper));
		registration.addUrlPatterns("/pdf/converter/pdf-to-image", "/pdf/converter/pdf-to-markdown",
				"/pdf/compress/document", "/pdf/split/document", "/pdf/watermark");
		registration.setOrder(FILTER_ORDER);
		return registration;
	}
}
