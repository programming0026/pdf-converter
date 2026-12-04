package com.juniverse.pdf.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.juniverse.pdf.dto.HeavyWorkPropertiesDTO;
import com.juniverse.pdf.filters.HeavyWorkFilter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import tools.jackson.databind.json.JsonMapper;

class HeavyWorkConfigTest {

    @Test
    void registersTheFilterOnlyOnTheHeavyEndpoints() {
        FilterRegistrationBean<HeavyWorkFilter> registration = new HeavyWorkConfig()
                .heavyWorkFilter(new HeavyWorkPropertiesDTO(true, 2, 10, 500), JsonMapper.builder().build());

        assertNotNull(registration.getFilter());
        assertEquals(5, registration.getUrlPatterns().size());
        assertTrue(registration.getUrlPatterns().contains("/pdf/converter/pdf-to-markdown"));
        assertTrue(registration.getUrlPatterns().contains("/pdf/watermark"));
        assertEquals(3, registration.getOrder());
    }
}
