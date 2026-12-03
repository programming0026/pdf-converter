package com.juniverse.pdf.filters;

import com.juniverse.pdf.dto.HeavyWorkPropertiesDTO;
import com.juniverse.pdf.utils.Constants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Limits how many heavy operations (render, OCR, compression, split, watermark) run at the same time, so a burst of
 * requests cannot exhaust the heap. A request waits up to {@code queueTimeoutSeconds} for a free slot; if none is
 * released in that time it is rejected with 503 and a {@code Retry-After} header.
 * <p>
 * The slots are per instance.
 *
 * @author Java Universe
 */
@Slf4j
public class HeavyWorkFilter extends OncePerRequestFilter {

	/** The heavy work configuration. */
	private final HeavyWorkPropertiesDTO properties;

	/** The free slots for heavy operations. */
	private final Semaphore slots;

	/** Writes the body of the 503 response, flattening the extra properties of the problem detail. */
	private final JsonMapper jsonMapper;

	/**
	 * Creates the filter.
	 *
	 * @param properties the heavy work configuration
	 * @param jsonMapper the mapper used as the base of the one that writes the 503 response
	 * @throws IllegalArgumentException if the limit is enabled with non-positive values
	 */
	public HeavyWorkFilter(HeavyWorkPropertiesDTO properties, JsonMapper jsonMapper) {
		if (properties.enabled() && (properties.maxConcurrent() <= 0 || properties.queueTimeoutSeconds() < 0)) {
			throw new IllegalArgumentException("heavywork.max-concurrent debe ser mayor que cero y "
					+ "heavywork.queue-timeout-seconds no negativo");
		}
		this.properties = properties;
		this.slots = new Semaphore(Math.max(properties.maxConcurrent(), 1), true);
		this.jsonMapper = jsonMapper.rebuild()
				.addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class)
				.build();
	}

	/**
	 * Skips the limit when it is disabled and for preflight requests, which carry no work.
	 *
	 * @param request the current request
	 * @return true if the request must not be limited
	 */
	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !properties.enabled() || "OPTIONS".equals(request.getMethod());
	}

	/**
	 * Runs the request if a slot is free or becomes free in time, or rejects it with 503.
	 *
	 * @param request the current request
	 * @param response the current response
	 * @param filterChain the rest of the filter chain
	 * @throws ServletException if the chain fails
	 * @throws IOException if the chain or the error response cannot be written
	 */
	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		if (!acquire()) {
			log.warn("Server busy: no free slot for {} after {} s", request.getRequestURI(),
					properties.queueTimeoutSeconds());
			rejectBusy(request, response);
			return;
		}
		try {
			filterChain.doFilter(request, response);
		} finally {
			slots.release();
		}
	}

	/**
	 * Number of slots that are free right now.
	 *
	 * @return the free slots
	 */
	public int availableSlots() {
		return slots.availablePermits();
	}

	/**
	 * Waits for a free slot.
	 *
	 * @return true if a slot was acquired; false if the wait timed out or the thread was interrupted
	 */
	private boolean acquire() {
		try {
			return slots.tryAcquire(properties.queueTimeoutSeconds(), TimeUnit.SECONDS);
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	/**
	 * Writes the 503 response in the same problem-detail format as the other errors.
	 *
	 * @param request the current request
	 * @param response the response to write
	 * @throws IOException if the response cannot be written
	 */
	private void rejectBusy(HttpServletRequest request, HttpServletResponse response) throws IOException {
		String message = "El servicio está ocupado procesando otros documentos; "
				+ "vuelve a intentarlo en unos segundos";
		String trace = MDC.get(Constants.TRACE_TX);
		response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
		long retryAfter = Math.max(properties.queueTimeoutSeconds(), 1);
		response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfter));
		response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, message);
		problem.setTitle(HttpStatus.SERVICE_UNAVAILABLE.getReasonPhrase());
		problem.setType(URI.create(request.getRequestURI()));
		problem.setInstance(URI.create(request.getRequestURI()));
		problem.setProperty("timestamp", LocalDateTime.now(ZoneOffset.UTC));
		problem.setProperty("trace", trace == null ? "" : trace);
		problem.setProperty("message", message);
		response.getWriter().write(jsonMapper.writeValueAsString(problem));
	}
}
