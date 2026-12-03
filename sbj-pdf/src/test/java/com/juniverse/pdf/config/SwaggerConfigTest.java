package com.juniverse.pdf.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.juniverse.pdf.dto.ConfigSwaggerDTO;
import com.juniverse.pdf.utils.Constants;
import io.swagger.v3.oas.models.OpenAPI;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link SwaggerConfig}.
 *
 * @author Java Universe
 */
class SwaggerConfigTest {

    @Test
    void buildsTheOpenApiInfoFromTheProperties() {
        ConfigSwaggerDTO properties = new ConfigSwaggerDTO();
        properties.setApplication("sbj-pdf");
        properties.setVersion("default - 1.0.2");

        OpenAPI openApi = new SwaggerConfig(properties).openAPI();

        assertEquals("sbj-pdf", openApi.getInfo().getTitle());
        assertEquals("default - 1.0.2", openApi.getInfo().getVersion());
        assertEquals("Application for PDF files", openApi.getInfo().getDescription());
        assertEquals(Constants.SWAGGER_NAME, openApi.getInfo().getContact().getName());
        assertEquals(Constants.SWAGGER_URL, openApi.getInfo().getContact().getUrl());
    }
}
