package com.juniverse.pdf.filters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * Tests of {@link MaxUploadSizeFilter}.
 *
 * @author Java Universe
 */
class MaxUploadSizeFilterTest {

    private static final long LIMIT = 100L * 1024 * 1024;

    private final MaxUploadSizeFilter filter = new MaxUploadSizeFilter();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final FilterChain chain = mock(FilterChain.class);

    private HttpServletRequest requestOfLength(long length) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getContentLengthLong()).thenReturn(length);
        return request;
    }

    @Test
    void rejectsRequestsAboveTheLimit() throws Exception {
        HttpServletRequest request = requestOfLength(LIMIT + 1);

        filter.doFilter(request, response, chain);

        assertEquals(413, response.getStatus());
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void letsRequestsAtTheLimitPass() throws Exception {
        HttpServletRequest request = requestOfLength(LIMIT);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertEquals(200, response.getStatus());
    }

    @Test
    void letsRequestsWithUnknownLengthPass() throws Exception {
        HttpServletRequest request = requestOfLength(-1);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
    }
}
