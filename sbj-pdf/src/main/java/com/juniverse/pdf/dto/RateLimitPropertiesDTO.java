package com.juniverse.pdf.dto;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Rate limit configuration (prefix {@code ratelimit} in application.properties). Each client has a bucket of
 * {@code burst} requests that refills at {@code requestsPerMinute}.
 *
 * @param enabled               whether the limit is applied
 * @param requestsPerMinute     sustained number of requests per minute allowed for each client
 * @param burst                 maximum number of requests a client can send at once
 * @param trustForwardedHeader  identify the client by the first address of {@code X-Forwarded-For}; enable it only
 *                              behind a gateway or proxy that sets that header, because otherwise any client could
 *                              forge it
 *
 * @author Java Universe
 */
@ConfigurationProperties("ratelimit")
public record RateLimitPropertiesDTO(
		@DefaultValue("true") boolean enabled,
		@DefaultValue("60") int requestsPerMinute,
		@DefaultValue("20") int burst,
		@DefaultValue("false") boolean trustForwardedHeader) {
}
