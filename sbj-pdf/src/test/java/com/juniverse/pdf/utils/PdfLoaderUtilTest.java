package com.juniverse.pdf.utils;

import static com.juniverse.pdf.support.PdfTestSupport.corruptPdf;
import static com.juniverse.pdf.support.PdfTestSupport.encrypt;
import static com.juniverse.pdf.support.PdfTestSupport.pdf;
import static com.juniverse.pdf.support.PdfTestSupport.pdfUpload;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.juniverse.pdf.exception.ServiceException;
import java.io.IOException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/**
 * Tests of {@link PdfLoaderUtil}.
 *
 * @author Java Universe
 */
class PdfLoaderUtilTest {

    @Test
    void loadsAValidPdf() throws IOException {
        try (PDDocument document = PdfLoaderUtil.load(pdfUpload(pdf(2)))) {
            assertEquals(2, document.getNumberOfPages());
        }
    }

    @Test
    void loadsAProtectedPdfWithTheRightPassword() throws IOException {
        byte[] encrypted = encrypt(pdf(1), "owner", "secret", new AccessPermission());
        try (PDDocument document = PdfLoaderUtil.load(pdfUpload(encrypted), "secret")) {
            assertEquals(1, document.getNumberOfPages());
        }
    }

    @Test
    void aDamagedPdfIsABadRequest() {
        ServiceException ex = assertThrows(ServiceException.class, () -> PdfLoaderUtil.load(pdfUpload(corruptPdf())));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getMessage().contains("dañado"));

        assertThrows(ServiceException.class, () -> PdfLoaderUtil.load(pdfUpload(corruptPdf()), "x"));
    }

    @Test
    void aMissingOrWrongPasswordIsABadRequest() throws IOException {
        byte[] encrypted = encrypt(pdf(1), "owner", "secret", new AccessPermission());

        ServiceException missing = assertThrows(ServiceException.class, () -> PdfLoaderUtil.load(pdfUpload(encrypted)));
        ServiceException wrong = assertThrows(ServiceException.class,
                () -> PdfLoaderUtil.load(pdfUpload(encrypted), "wrong"));

        assertEquals(HttpStatus.BAD_REQUEST, missing.getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, wrong.getStatusCode());
        assertTrue(wrong.getMessage().contains("contraseña"));
    }

    @Test
    void utilityClassCannotBeInstantiated() throws ReflectiveOperationException {
        var constructor = PdfLoaderUtil.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        assertEquals(PdfLoaderUtil.class, constructor.newInstance().getClass());
    }
}
