package com.juniverse.pdf.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;

/**
 * @author Java Universe
 */
@Configuration
public class SwaggerConfig {

    /**
     * Builds the OpenAPI configuration.
     *
     * @return the OpenAPI configuration
     */
    @Bean
    OpenAPI openAPI() {
        return new OpenAPI().info(new Info().title("Pdf").version("1.0.2")
                .description("Application for PDF files").contact(getContact()));
    }

    /**
     * Builds the contact data shown in the API documentation.
     *
     * @return the contact data
     */
    private Contact getContact() {
        return new Contact().name("Java Universe")
                .url("https://github.com/programming0026");
    }
}
