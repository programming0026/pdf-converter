package com.juniverse.pdf.filters;

import com.juniverse.pdf.utils.Constants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Propagates the trace identifier of each request through the logging context ({@code MDC}).
 * <p>
 * It runs first in the filter chain, so the identifier is available to everything that handles the request:
 * the other filters, the multipart parsing, the controllers and the exception handlers. It takes the
 * identifier from the {@value Constants#TRACE_HEADER} request header (so a caller can correlate its own logs)
 * or generates a new one, stores it in the MDC under {@value Constants#TRACE_TX} and echoes it in the response
 * header. When the request ends it removes it, so the value never leaks to another request served by the
 * same thread.
 *
 * @author Java Universe
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceFilter extends OncePerRequestFilter {

    /** Only short, harmless identifiers are accepted from the client, so the header cannot forge log lines. */
    private static final Pattern VALID_TRACE = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    /**
     * Puts the trace identifier in the MDC and in the response, runs the rest of the chain and cleans up.
     *
     * @param request the current request
     * @param response the current response
     * @param filterChain the rest of the filter chain
     * @throws ServletException if the chain fails
     * @throws IOException if the chain fails writing or reading
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String trace = request.getHeader(Constants.TRACE_HEADER);
        if (trace == null || !VALID_TRACE.matcher(trace).matches()) {
            trace = UUID.randomUUID().toString();
        }
        MDC.put(Constants.TRACE_TX, trace);
        response.setHeader(Constants.TRACE_HEADER, trace);
        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(Constants.TRACE_TX);
        }
    }
}
