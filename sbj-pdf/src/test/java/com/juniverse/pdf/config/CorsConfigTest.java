package com.juniverse.pdf.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.juniverse.pdf.dto.CorsPropertiesDTO;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.core.Ordered;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.filter.CorsFilter;

/**
 * Tests of {@link CorsConfig}.
 *
 * @author Java Universe
 */
class CorsConfigTest {

    private static FilterRegistrationBean<CorsFilter> registration(String... origins) {
        return new CorsConfig().corsFilter(new CorsPropertiesDTO(List.of(origins)));
    }

    private static MockHttpServletResponse post(CorsFilter filter, String origin) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/pdf/rotate");
        request.addHeader("Origin", origin);
        request.setServerName("api.example.com");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    void runsRightAfterTheTraceFilter() {
        assertEquals(Ordered.HIGHEST_PRECEDENCE + 1, registration("https://a.example").getOrder());
    }

    @Test
    void allowsOnlyTheConfiguredOrigins() throws Exception {
        CorsFilter filter = registration("https://a.example", "https://b.example").getFilter();

        assertEquals("https://a.example", post(filter, "https://a.example").getHeader("Access-Control-Allow-Origin"));
        assertEquals("https://b.example", post(filter, "https://b.example").getHeader("Access-Control-Allow-Origin"));

        MockHttpServletResponse rejected = post(filter, "https://evil.example");
        assertEquals(403, rejected.getStatus());
        assertNull(rejected.getHeader("Access-Control-Allow-Origin"));
    }

    @Test
    void aWildcardAllowsAnyOrigin() throws Exception {
        CorsFilter filter = registration("*").getFilter();

        assertEquals("*", post(filter, "https://anything.example").getHeader("Access-Control-Allow-Origin"));
    }

    @Test
    void exposesTheHeadersTheFrontendReads() throws Exception {
        CorsFilter filter = registration("https://a.example").getFilter();

        String exposed = post(filter, "https://a.example").getHeader("Access-Control-Expose-Headers");

        assertEquals("Content-Disposition, X-Trace-Id, Retry-After", exposed);
    }

    @Test
    void preflightAllowsOnlyTheMethodsTheApiUses() throws Exception {
        CorsFilter filter = registration("https://a.example").getFilter();

        assertEquals(200, preflight(filter, "POST").getStatus());
        assertEquals(200, preflight(filter, "GET").getStatus());
        assertEquals(200, preflight(filter, "DELETE").getStatus());
        assertEquals(403, preflight(filter, "PUT").getStatus());
    }

    private static MockHttpServletResponse preflight(CorsFilter filter, String method) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("OPTIONS", "/api/pdf/rotate");
        request.addHeader("Origin", "https://a.example");
        request.addHeader("Access-Control-Request-Method", method);
        request.setServerName("api.example.com");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }
}
