package com.juniverse.pdf.filters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.juniverse.pdf.dto.HeavyWorkPropertiesDTO;
import jakarta.servlet.FilterChain;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

class HeavyWorkFilterTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    private HeavyWorkFilter filter(boolean enabled, int max, int timeout) {
        return new HeavyWorkFilter(new HeavyWorkPropertiesDTO(enabled, max, timeout, 500), jsonMapper);
    }

    private MockHttpServletRequest request(String method) {
        return new MockHttpServletRequest(method, "/api/pdf/compress/document");
    }

    @Test
    void letsTheRequestPassAndReleasesTheSlot() throws Exception {
        HeavyWorkFilter filter = filter(true, 1, 0);
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicInteger inside = new AtomicInteger();

        filter.doFilter(request("POST"), response, (req, res) -> inside.set(filter.availableSlots()));

        assertEquals(0, inside.get(), "the slot is taken while the request runs");
        assertEquals(1, filter.availableSlots(), "and released afterwards");
        assertEquals(200, response.getStatus());
    }

    @Test
    void releasesTheSlotWhenTheChainFails() {
        HeavyWorkFilter filter = filter(true, 1, 0);
        FilterChain failing = (req, res) -> {
            throw new IllegalStateException("boom");
        };

        assertThrows(IllegalStateException.class,
                () -> filter.doFilter(request("POST"), new MockHttpServletResponse(), failing));

        assertEquals(1, filter.availableSlots());
    }

    @Test
    void rejectsWith503WhenNoSlotIsFree() throws Exception {
        HeavyWorkFilter filter = filter(true, 1, 0);
        CountDownLatch running = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        Thread first = new Thread(() -> {
            try {
                filter.doFilter(request("POST"), new MockHttpServletResponse(), (req, res) -> {
                    running.countDown();
                    try {
                        finish.await(10, TimeUnit.SECONDS);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                });
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        });
        first.start();
        assertTrue(running.await(5, TimeUnit.SECONDS));

        MockHttpServletResponse rejected = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request("POST"), rejected, chain);
        finish.countDown();
        first.join(5000);

        assertEquals(503, rejected.getStatus());
        assertNotNull(rejected.getHeader("Retry-After"));
        assertTrue(rejected.getContentType().startsWith("application/problem+json"));
        assertEquals(null, chain.getRequest(), "the request must not reach the chain");
        Map<?, ?> body = jsonMapper.readValue(rejected.getContentAsString(), Map.class);
        assertEquals(503, body.get("status"));
        assertEquals("/api/pdf/compress/document", body.get("instance"));
        assertEquals(body.get("detail"), body.get("message"));
        assertFalse(body.containsKey("properties"));
        assertEquals(1, filter.availableSlots());
    }

    @Test
    void skipsPreflightAndDisabledLimit() throws Exception {
        HeavyWorkFilter enabled = filter(true, 1, 0);
        HeavyWorkFilter disabled = filter(false, 0, 0);
        MockFilterChain preflight = new MockFilterChain();
        MockFilterChain open = new MockFilterChain();

        enabled.doFilter(request("OPTIONS"), new MockHttpServletResponse(), preflight);
        disabled.doFilter(request("POST"), new MockHttpServletResponse(), open);

        assertNotNull(preflight.getRequest());
        assertNotNull(open.getRequest());
        assertEquals(1, enabled.availableSlots());
    }

    @Test
    void rejectsInvalidConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> filter(true, 0, 5));
        assertThrows(IllegalArgumentException.class, () -> filter(true, 2, -1));
    }
}
