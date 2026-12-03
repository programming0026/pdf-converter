package com.juniverse.pdf.dto;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * CORS configuration (prefix {@code cors} in application.properties).
 *
 * @param allowedOrigins origins (scheme, host and port) whose browsers may call the API, for example
 *                       {@code https://pdf.example.com}; {@code *} allows any origin
 *
 * @author Java Universe
 */
@ConfigurationProperties("cors")
public record CorsPropertiesDTO(
		@DefaultValue("http://localhost:5173") List<String> allowedOrigins) {
}
