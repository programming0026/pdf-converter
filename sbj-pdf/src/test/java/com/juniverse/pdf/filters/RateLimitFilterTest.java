package com.juniverse.pdf.filters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.juniverse.pdf.dto.RateLimitPropertiesDTO;
import com.juniverse.pdf.utils.Constants;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests of {@link RateLimitFilter}, with a manual clock so no test has to wait.
 *
 * @author Java Universe
 */
class RateLimitFilterTest {

    private final AtomicLong nanos = new AtomicLong(TimeUnit.HOURS.toNanos(1));

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    private RateLimitFilter filter(int requestsPerMinute, int burst, boolean trustForwarded) {
        return new RateLimitFilter(new RateLimitPropertiesDTO(true, requestsPerMinute, burst, trustForwarded),
                jsonMapper, nanos::get);
    }

    private static MockHttpServletRequest request(String method, String remoteAddr, String forwardedFor) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/pdf/rotate");
        request.setRemoteAddr(remoteAddr);
        if (forwardedFor != null) {
            request.addHeader("X-Forwarded-For", forwardedFor);
        }
        return request;
    }

    private static MockHttpServletResponse send(RateLimitFilter filter, MockHttpServletRequest request)
            throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    private static int status(RateLimitFilter filter, String remoteAddr) throws Exception {
        return send(filter, request("POST", remoteAddr, null)).getStatus();
    }

    @Test
    void allowsTheBurstAndThenRejectsWithRetryAfter() throws Exception {
        RateLimitFilter filter = filter(60, 3, false);

        assertEquals(200, status(filter, "10.0.0.1"));
        assertEquals(200, status(filter, "10.0.0.1"));
        assertEquals(200, status(filter, "10.0.0.1"));
        MockHttpServletResponse rejected = send(filter, request("POST", "10.0.0.1", null));

        assertEquals(429, rejected.getStatus());
        assertEquals("1", rejected.getHeader("Retry-After"));
        assertTrue(rejected.getContentType().startsWith("application/problem+json"));
        String body = rejected.getContentAsString();
        assertTrue(body.contains("\"status\":429"));
        assertTrue(body.contains("\"title\":\"Too Many Requests\""));
        assertTrue(body.contains("Demasiadas solicitudes; vuelve a intentarlo en 1 segundos"));
        assertTrue(body.contains("\"instance\":\"/api/pdf/rotate\""));
    }

    @Test
    void theRejectionBodyIsAProblemJsonThatCanBeReadBack() throws Exception {
        MDC.put(Constants.TRACE_TX, "trace-7");
        RateLimitFilter filter = filter(60, 1, false);
        status(filter, "10.0.0.1");

        MockHttpServletResponse rejected = send(filter, request("POST", "10.0.0.1", null));
        Map<?, ?> body = jsonMapper.readValue(rejected.getContentAsString(), Map.class);

        assertEquals(429, body.get("status"));
        assertEquals("Too Many Requests", body.get("title"));
        assertEquals("/api/pdf/rotate", body.get("instance"));
        assertEquals("/api/pdf/rotate", body.get("type"));
        assertEquals("trace-7", body.get("trace"));
        assertEquals(body.get("detail"), body.get("message"));
        assertTrue(body.get("detail").toString().contains("Demasiadas solicitudes"));
        assertFalse(body.get("timestamp").toString().isBlank());
        assertFalse(body.containsKey("properties"), "the extra properties must be flattened");
    }

    @Test
    void theRejectionCarriesTheTraceOfTheRequest() throws Exception {
        MDC.put(Constants.TRACE_TX, "trace-42");
        RateLimitFilter filter = filter(60, 1, false);
        status(filter, "10.0.0.1");

        String body = send(filter, request("POST", "10.0.0.1", null)).getContentAsString();

        assertTrue(body.contains("\"trace\":\"trace-42\""));
    }

    @Test
    void tokensAreRefilledWithTime() throws Exception {
        RateLimitFilter filter = filter(60, 2, false);
        status(filter, "10.0.0.1");
        status(filter, "10.0.0.1");
        assertEquals(429, status(filter, "10.0.0.1"));

        nanos.addAndGet(TimeUnit.SECONDS.toNanos(1));
        assertEquals(200, status(filter, "10.0.0.1"));
        assertEquals(429, status(filter, "10.0.0.1"));

        nanos.addAndGet(TimeUnit.MINUTES.toNanos(10));
        assertEquals(200, status(filter, "10.0.0.1"));
        assertEquals(200, status(filter, "10.0.0.1"));
        assertEquals(429, status(filter, "10.0.0.1"));
    }

    @Test
    void retryAfterGrowsWhenTheRefillIsSlow() throws Exception {
        RateLimitFilter filter = filter(6, 1, false);
        status(filter, "10.0.0.1");

        assertEquals("10", send(filter, request("POST", "10.0.0.1", null)).getHeader("Retry-After"));
    }

    @Test
    void eachClientHasItsOwnBucket() throws Exception {
        RateLimitFilter filter = filter(60, 1, false);

        assertEquals(200, status(filter, "10.0.0.1"));
        assertEquals(429, status(filter, "10.0.0.1"));
        assertEquals(200, status(filter, "10.0.0.2"));
    }

    @Test
    void theForwardedHeaderIsIgnoredUnlessItIsTrusted() throws Exception {
        RateLimitFilter filter = filter(60, 1, false);

        assertEquals(200, send(filter, request("POST", "10.0.0.1", "1.1.1.1")).getStatus());
        assertEquals(429, send(filter, request("POST", "10.0.0.1", "2.2.2.2")).getStatus());
    }

    @Test
    void aTrustedForwardedHeaderIdentifiesTheRealClient() throws Exception {
        RateLimitFilter filter = filter(60, 1, true);

        assertEquals(200, send(filter, request("POST", "10.0.0.1", "1.1.1.1, 10.0.0.9")).getStatus());
        assertEquals(200, send(filter, request("POST", "10.0.0.1", "2.2.2.2")).getStatus());
        assertEquals(429, send(filter, request("POST", "10.0.0.1", "1.1.1.1")).getStatus());
    }

    @Test
    void anInvalidForwardedHeaderFallsBackToTheRemoteAddress() throws Exception {
        RateLimitFilter filter = filter(60, 1, true);

        assertEquals(200, send(filter, request("POST", "10.0.0.1", "x".repeat(200))).getStatus());
        assertEquals(429, send(filter, request("POST", "10.0.0.1", "  ")).getStatus());
        assertEquals(429, send(filter, request("POST", "10.0.0.1", " , 1.1.1.1")).getStatus());
    }

    @Test
    void aDisabledLimitNeverRejects() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(new RateLimitPropertiesDTO(false, 0, 0, false), jsonMapper, nanos::get);

        for (int i = 0; i < 20; i++) {
            assertEquals(200, status(filter, "10.0.0.1"));
        }
        assertEquals(0, filter.trackedClients());
    }

    @Test
    void preflightRequestsDoNotConsumeTokens() throws Exception {
        RateLimitFilter filter = filter(60, 1, false);

        for (int i = 0; i < 10; i++) {
            assertEquals(200, send(filter, request("OPTIONS", "10.0.0.1", null)).getStatus());
        }
        assertEquals(200, status(filter, "10.0.0.1"));
    }

    @Test
    void anEnabledLimitNeedsPositiveValues() {
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimitFilter(new RateLimitPropertiesDTO(true, 0, 5, false), jsonMapper));
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimitFilter(new RateLimitPropertiesDTO(true, 5, 0, false), jsonMapper));
    }

    @Test
    void theDefaultConstructorUsesTheSystemClock() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(new RateLimitPropertiesDTO(true, 60, 1, false), jsonMapper);

        assertEquals(200, status(filter, "10.0.0.1"));
        assertEquals(429, status(filter, "10.0.0.1"));
    }

    @Test
    void idleBucketsAreForgotten() throws Exception {
        RateLimitFilter filter = filter(6000, 5000, false);
        for (int i = 1; i <= 5; i++) {
            status(filter, "10.0.1." + i);
        }
        assertEquals(5, filter.trackedClients());

        nanos.addAndGet(TimeUnit.MINUTES.toNanos(11));
        for (int i = 0; i < 1019; i++) {
            status(filter, "10.0.2.1");
        }

        assertEquals(1, filter.trackedClients());
    }
}
