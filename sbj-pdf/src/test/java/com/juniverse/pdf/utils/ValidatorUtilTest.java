package com.juniverse.pdf.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.juniverse.pdf.exception.ServiceException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/**
 * Tests of {@link ValidatorUtil}.
 *
 * @author Java Universe
 */
class ValidatorUtilTest {

    @Test
    void decodesBase64AsUtf8() {
        String encoded = Base64.getEncoder().encodeToString("contraseña".getBytes(StandardCharsets.UTF_8));
        assertEquals("contraseña", ValidatorUtil.decodeBase64(encoded));
    }

    @Test
    void invalidBase64IsABadRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> ValidatorUtil.decodeBase64("no es base64!"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("El valor debe estar codificado en Base64", ex.getMessage());
    }
}
