package com.juniverse.pdf.filters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.juniverse.pdf.utils.Constants;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * Tests of {@link TraceFilter}.
 *
 * @author Java Universe
 */
class TraceFilterTest {

    private final TraceFilter filter = new TraceFilter();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    /** Runs the filter and returns the MDC value seen by the rest of the chain. */
    private String traceSeenByTheChain() throws Exception {
        AtomicReference<String> seen = new AtomicReference<>();
        filter.doFilter(request, response, new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                seen.set(MDC.get(Constants.TRACE_TX));
            }
        });
        return seen.get();
    }

    @Test
    void generatesATraceWhenTheRequestHasNone() throws Exception {
        String trace = traceSeenByTheChain();

        assertNotNull(trace);
        assertEquals(trace, response.getHeader(Constants.TRACE_HEADER));
    }

    @Test
    void reusesTheTraceSentByTheClient() throws Exception {
        request.addHeader(Constants.TRACE_HEADER, "abc-123");

        assertEquals("abc-123", traceSeenByTheChain());
        assertEquals("abc-123", response.getHeader(Constants.TRACE_HEADER));
    }

    @Test
    void replacesAnUnsafeTraceWithAGeneratedOne() throws Exception {
        request.addHeader(Constants.TRACE_HEADER, "bad value\nINJECTED");

        String trace = traceSeenByTheChain();

        assertNotEquals("bad value\nINJECTED", trace);
        assertEquals(trace, response.getHeader(Constants.TRACE_HEADER));
    }

    @Test
    void removesTheTraceWhenTheRequestCompletes() throws Exception {
        traceSeenByTheChain();

        assertNull(MDC.get(Constants.TRACE_TX));
    }

    @Test
    void removesTheTraceEvenWhenTheChainFails() {
        assertThrows(IllegalStateException.class, () -> filter.doFilter(request, response, new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                throw new IllegalStateException("boom");
            }
        }));

        assertNull(MDC.get(Constants.TRACE_TX));
    }
}
