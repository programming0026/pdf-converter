package com.juniverse.pdf.config;

import com.juniverse.pdf.dto.CorsPropertiesDTO;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * CORS rules of the API. They are applied by a servlet filter, so the CORS headers are also present in the responses
 * produced by the other filters (for example the 413 and 429 errors) and the browser can read them.
 *
 * @author Java Universe
 */
@Configuration
@EnableConfigurationProperties(CorsPropertiesDTO.class)
public class CorsConfig {

	/** Seconds a browser may cache the answer to a preflight request. */
	private static final long PREFLIGHT_MAX_AGE_SECONDS = 3600;

	/**
	 * Registers the CORS filter right after the trace filter and before the rest of the filters.
	 *
	 * @param properties the allowed origins
	 * @return the registration of the filter
	 */
	@Bean
	public FilterRegistrationBean<CorsFilter> corsFilter(CorsPropertiesDTO properties) {
		CorsConfiguration configuration = new CorsConfiguration();
		configuration.setAllowedOrigins(properties.allowedOrigins());
		configuration.addAllowedMethod("GET");
		configuration.addAllowedMethod("POST");
		configuration.addAllowedMethod("DELETE");
		configuration.addAllowedMethod("OPTIONS");
		configuration.addAllowedHeader("*");
		configuration.addExposedHeader("Content-Disposition");
		configuration.addExposedHeader("X-Trace-Id");
		configuration.addExposedHeader("Retry-After");
		configuration.setMaxAge(PREFLIGHT_MAX_AGE_SECONDS);

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", configuration);

		FilterRegistrationBean<CorsFilter> registration = new FilterRegistrationBean<>(new CorsFilter(source));
		registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
		return registration;
	}
}
