package com.juniverse.pdf.utils;

import lombok.Getter;

/**
 * A token bucket: it holds up to {@code capacity} tokens and gets a new one every {@code 1 / refillPerSecond}
 * seconds. Each request takes one token. It is thread-safe.
 *
 * @author Java Universe
 */
public class TokenBucketUtil {

	/** Nanoseconds in a second. */
	private static final double NANOS_PER_SECOND = 1_000_000_000d;

	/** Maximum number of tokens the bucket can hold. */
	private final double capacity;

	/** Tokens added each second. */
	private final double refillPerSecond;

	/** Tokens left. */
	private double tokens;

	/** Moment of the last refill, in nanoseconds; read without a lock to find idle buckets. */
	@Getter
	private volatile long lastRefill;

	/**
	 * Creates a full bucket.
	 *
	 * @param capacity the maximum number of tokens, also the initial amount
	 * @param refillPerSecond the tokens added each second; it must be greater than zero
	 * @param now the current time in nanoseconds
	 */
	public TokenBucketUtil(double capacity, double refillPerSecond, long now) {
		this.capacity = capacity;
		this.refillPerSecond = refillPerSecond;
		this.tokens = capacity;
		this.lastRefill = now;
	}

	/**
	 * Takes one token if there is one available, after adding the tokens earned since the last call.
	 *
	 * @param now the current time in nanoseconds
	 * @return 0 if a token was taken, otherwise the seconds to wait until the next token is available (at least 1)
	 */
	public synchronized long tryConsume(long now) {
		double elapsedSeconds = (now - lastRefill) / NANOS_PER_SECOND;
		tokens = Math.min(capacity, tokens + elapsedSeconds * refillPerSecond);
		lastRefill = now;
		if (tokens >= 1) {
			tokens -= 1;
			return 0;
		}
		return Math.max(1, (long) Math.ceil((1 - tokens) / refillPerSecond));
	}
}
