package com.juniverse.pdf.config;

import com.juniverse.pdf.dto.RateLimitPropertiesDTO;
import com.juniverse.pdf.filters.RateLimitFilter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * Registers the rate limit filter for the PDF endpoints.
 *
 * @author Java Universe
 */
@Configuration
@EnableConfigurationProperties(RateLimitPropertiesDTO.class)
public class RateLimitConfig {

	/** Runs after the CORS filter (so the 429 carries CORS headers) and the upload size filter. */
	private static final int FILTER_ORDER = 2;

	/**
	 * Registers the rate limit filter, limited to the PDF endpoints so health checks and the API documentation are
	 * never throttled.
	 *
	 * @param properties the rate limit configuration
	 * @param jsonMapper the mapper used as the base of the one that writes the 429 response
	 * @return the registration of the filter
	 */
	@Bean
	public FilterRegistrationBean<RateLimitFilter> rateLimitFilter(RateLimitPropertiesDTO properties,
			JsonMapper jsonMapper) {
		FilterRegistrationBean<RateLimitFilter> registration =
				new FilterRegistrationBean<>(new RateLimitFilter(properties, jsonMapper));
		registration.addUrlPatterns("/pdf/*");
		registration.setOrder(FILTER_ORDER);
		return registration;
	}
}
