package com.juniverse.pdf.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/**
 * Tests of {@link ServiceException}.
 *
 * @author Java Universe
 */
class ServiceExceptionTest {

    @Test
    void keepsStatusAndMessage() {
        ServiceException ex = new ServiceException(HttpStatus.BAD_REQUEST, "bad");
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("bad", ex.getMessage());
        assertNull(ex.getCause());
        assertTrue(ex.toString().contains("BAD_REQUEST"));
    }

    @Test
    void keepsStatusMessageAndCause() {
        Exception cause = new IllegalStateException("root");
        ServiceException ex = new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR, "failed", cause);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ex.getStatusCode());
        assertEquals("failed", ex.getMessage());
        assertSame(cause, ex.getCause());
    }

    @Test
    void keepsStatusAndCause() {
        Exception cause = new IllegalStateException("root");
        ServiceException ex = new ServiceException(HttpStatus.CONFLICT, cause);
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertSame(cause, ex.getCause());
        assertTrue(ex.getMessage().contains("root"));
    }
}
