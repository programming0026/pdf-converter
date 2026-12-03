package com.juniverse.pdf.filters;

import com.juniverse.pdf.dto.RateLimitPropertiesDTO;
import com.juniverse.pdf.utils.Constants;
import com.juniverse.pdf.utils.TokenBucketUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;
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
 * Limits how many requests each client can send, with a token bucket per client: a client can send up to
 * {@code burst} requests at once and then as many as {@code requestsPerMinute} per minute. When the bucket is empty
 * the request is rejected with 429 and a {@code Retry-After} header, before the upload is read.
 * <p>
 * The buckets live in memory, so the limit is per instance. It protects the service against a single client
 * flooding the CPU-heavy endpoints; an API gateway remains the place for a global limit.
 *
 * @author Java Universe
 */
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter {

	/** Header with the chain of addresses a request went through. */
	private static final String FORWARDED_FOR = "X-Forwarded-For";

	/** Longest client identifier accepted from the forwarded header. */
	private static final int MAX_CLIENT_ID_LENGTH = 64;

	/** Every this many requests the idle buckets are removed. */
	private static final int PURGE_EVERY_REQUESTS = 1024;

	/** A bucket not used for this long is full again, so it can be forgotten. */
	private static final long IDLE_NANOS = TimeUnit.MINUTES.toNanos(10);

	/** Seconds in a minute. */
	private static final double SECONDS_PER_MINUTE = 60d;

	/** The rate limit configuration. */
	private final RateLimitPropertiesDTO properties;

	/** Tokens added to a bucket each second. */
	private final double refillPerSecond;

	/** The source of time, in nanoseconds. */
	private final LongSupplier nanoClock;

	/** Writes the body of the 429 response, flattening the extra properties of the problem detail. */
	private final JsonMapper jsonMapper;

	/** The bucket of each client. */
	private final Map<String, TokenBucketUtil> buckets = new ConcurrentHashMap<>();

	/** Counts the requests to purge the idle buckets from time to time. */
	private final AtomicInteger requestCounter = new AtomicInteger();

	/**
	 * Creates the filter with the system clock.
	 *
	 * @param properties the rate limit configuration
	 * @param jsonMapper the mapper used as the base of the one that writes the 429 response
	 */
	public RateLimitFilter(RateLimitPropertiesDTO properties, JsonMapper jsonMapper) {
		this(properties, jsonMapper, System::nanoTime);
	}

	/**
	 * Creates the filter with a given clock.
	 *
	 * @param properties the rate limit configuration
	 * @param jsonMapper the mapper used as the base of the one that writes the 429 response
	 * @param nanoClock the source of time, in nanoseconds
	 * @throws IllegalArgumentException if the limit is enabled with a non-positive rate or burst
	 */
	public RateLimitFilter(RateLimitPropertiesDTO properties, JsonMapper jsonMapper, LongSupplier nanoClock) {
		if (properties.enabled() && (properties.requestsPerMinute() <= 0 || properties.burst() <= 0)) {
			throw new IllegalArgumentException(
					"ratelimit.requests-per-minute y ratelimit.burst deben ser mayores que cero");
		}
		this.properties = properties;
		this.refillPerSecond = properties.requestsPerMinute() / SECONDS_PER_MINUTE;
		this.jsonMapper = jsonMapper.rebuild()
				.addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class)
				.build();
		this.nanoClock = nanoClock;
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
	 * Lets the request pass if its client has tokens left, or rejects it with 429.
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
		long now = nanoClock.getAsLong();
		purgeIdleBuckets(now);
		String client = clientOf(request);
		long retryAfterSeconds = tryConsume(client, now);
		if (retryAfterSeconds == 0) {
			filterChain.doFilter(request, response);
			return;
		}
		log.warn("Rate limit exceeded by client {}; retry in {} s", client, retryAfterSeconds);
		rejectTooManyRequests(request, response, retryAfterSeconds);
	}

	/**
	 * Number of clients with a bucket in memory.
	 *
	 * @return the number of tracked clients
	 */
	public int trackedClients() {
		return buckets.size();
	}

	/**
	 * Takes one token from the bucket of the client.
	 *
	 * @param client the client identifier
	 * @param now the current time in nanoseconds
	 * @return 0 if a token was taken, otherwise the seconds to wait for the next token
	 */
	private long tryConsume(String client, long now) {
		TokenBucketUtil bucket = buckets.computeIfAbsent(client,
				key -> new TokenBucketUtil(properties.burst(), refillPerSecond, now));
		return bucket.tryConsume(now);
	}

	/**
	 * Removes the buckets that have not been used for a long time, every {@value #PURGE_EVERY_REQUESTS} requests.
	 *
	 * @param now the current time in nanoseconds
	 */
	private void purgeIdleBuckets(long now) {
		if (requestCounter.incrementAndGet() % PURGE_EVERY_REQUESTS == 0) {
			buckets.values().removeIf(bucket -> now - bucket.getLastRefill() > IDLE_NANOS);
		}
	}

	/**
	 * Identifies the client of a request.
	 *
	 * @param request the current request
	 * @return the first address of {@code X-Forwarded-For} if it is trusted and valid, otherwise the remote address
	 */
	private String clientOf(HttpServletRequest request) {
		if (properties.trustForwardedHeader()) {
			String forwarded = request.getHeader(FORWARDED_FOR);
			if (forwarded != null && !forwarded.isBlank()) {
				String first = forwarded.split(",")[0].strip();
				if (!first.isEmpty() && first.length() <= MAX_CLIENT_ID_LENGTH) {
					return first;
				}
			}
		}
		return request.getRemoteAddr();
	}

	/**
	 * Writes the 429 response in the same problem-detail format as the other errors.
	 *
	 * @param request the current request
	 * @param response the response to write
	 * @param retryAfterSeconds the seconds the client must wait
	 * @throws IOException if the response cannot be written
	 */
	private void rejectTooManyRequests(HttpServletRequest request, HttpServletResponse response,
			long retryAfterSeconds) throws IOException {
		String message = "Demasiadas solicitudes; vuelve a intentarlo en " + retryAfterSeconds + " segundos";
		String trace = MDC.get(Constants.TRACE_TX);
		response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
		response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
		response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, message);
		problem.setTitle(HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase());
		problem.setType(URI.create(request.getRequestURI()));
		problem.setInstance(URI.create(request.getRequestURI()));
		problem.setProperty("timestamp", LocalDateTime.now(ZoneOffset.UTC));
		problem.setProperty("trace", trace == null ? "" : trace);
		problem.setProperty("message", message);
		response.getWriter().write(jsonMapper.writeValueAsString(problem));
	}
}
