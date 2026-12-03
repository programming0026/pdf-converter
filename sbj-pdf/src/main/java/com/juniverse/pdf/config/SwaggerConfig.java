package com.juniverse.pdf.config;

import com.juniverse.pdf.dto.ConfigSwaggerDTO;
import com.juniverse.pdf.utils.Constants;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;

/**
 * @author Java Universe
 */
@Configuration
@EnableConfigurationProperties(ConfigSwaggerDTO.class)
public class SwaggerConfig {
    /**
     * Configuración de Swagger.
     */
    private final ConfigSwaggerDTO config;

    public SwaggerConfig(ConfigSwaggerDTO config) {
        this.config = config;
    }
    /**
     * Builds the OpenAPI configuration.
     *
     * @return the OpenAPI configuration
     */
    @Bean
    OpenAPI openAPI() {
        return new OpenAPI().info(new Info().title(config.getApplication()).version(config.getVersion())
                .description("Application for PDF files").contact(getContact()));
    }

    /**
     * Builds the contact data shown in the API documentation.
     *
     * @return the contact data
     */
    private Contact getContact() {
        return new Contact().name(Constants.SWAGGER_NAME)
                .url(Constants.SWAGGER_URL);
    }
}
