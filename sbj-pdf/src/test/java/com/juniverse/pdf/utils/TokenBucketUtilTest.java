package com.juniverse.pdf.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link TokenBucketUtil}.
 *
 * @author Java Universe
 */
class TokenBucketUtilTest {

    private static final long START = TimeUnit.HOURS.toNanos(1);

    @Test
    void startsFullAndEmptiesOneTokenPerCall() {
        TokenBucketUtil bucket = new TokenBucketUtil(3, 1, START);

        assertEquals(0, bucket.tryConsume(START));
        assertEquals(0, bucket.tryConsume(START));
        assertEquals(0, bucket.tryConsume(START));
        assertEquals(1, bucket.tryConsume(START));
    }

    @Test
    void reportsTheSecondsToWaitForTheNextToken() {
        TokenBucketUtil bucket = new TokenBucketUtil(1, 0.1, START);
        bucket.tryConsume(START);

        assertEquals(10, bucket.tryConsume(START));
        assertEquals(5, bucket.tryConsume(START + TimeUnit.SECONDS.toNanos(5)));
    }

    @Test
    void refillsWithTimeButNeverAboveTheCapacity() {
        TokenBucketUtil bucket = new TokenBucketUtil(2, 1, START);
        bucket.tryConsume(START);
        bucket.tryConsume(START);
        long later = START + TimeUnit.HOURS.toNanos(1);

        assertEquals(0, bucket.tryConsume(later));
        assertEquals(0, bucket.tryConsume(later));
        assertEquals(1, bucket.tryConsume(later));
    }

    @Test
    void remembersTheMomentOfTheLastRefill() {
        TokenBucketUtil bucket = new TokenBucketUtil(1, 1, START);
        assertEquals(START, bucket.getLastRefill());

        long later = START + TimeUnit.SECONDS.toNanos(3);
        bucket.tryConsume(later);

        assertEquals(later, bucket.getLastRefill());
    }
}
