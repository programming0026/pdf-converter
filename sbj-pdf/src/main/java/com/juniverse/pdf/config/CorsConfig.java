package com.juniverse.pdf.config;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 *
 * @author Java Universe
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {
	/**
	 * Register the CORS rules.
	 *
	 * @param registry interceptor or CORS registry
	 */
	@Override
	public void addCorsMappings(CorsRegistry registry) {
		registry.addMapping("/**")
				.allowedMethods("POST", "OPTIONS")
				.allowedOrigins("*")
				.allowedHeaders("*")
				.exposedHeaders("Content-Disposition", "X-Trace-Id")
				.maxAge(3600);
	}
}
