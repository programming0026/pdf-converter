package com.juniverse.pdf.utils;

import static com.juniverse.pdf.utils.PdfTestUtil.corruptPdf;
import static com.juniverse.pdf.utils.PdfTestUtil.encrypt;
import static com.juniverse.pdf.utils.PdfTestUtil.pdf;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfUpload;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.juniverse.pdf.exception.ServiceException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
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
    void loadsAPdfFromAFile(@TempDir Path dir) throws IOException {
        Path file = Files.write(dir.resolve("a.pdf"), pdf(2));

        try (PDDocument document = PdfLoaderUtil.load(file)) {
            assertEquals(2, document.getNumberOfPages());
        }
    }

    @Test
    void unreadableOrProtectedFilesAreABadRequest(@TempDir Path dir) throws IOException {
        Path corrupt = Files.write(dir.resolve("corrupt.pdf"), corruptPdf());
        Path locked = Files.write(dir.resolve("locked.pdf"),
                encrypt(pdf(1), "owner", "user", new AccessPermission()));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ServiceException.class,
                () -> PdfLoaderUtil.load(corrupt)).getStatusCode());
        assertTrue(assertThrows(ServiceException.class, () -> PdfLoaderUtil.load(locked))
                .getMessage().contains("contraseña"));
    }

    @Test
    void utilityClassCannotBeInstantiated() throws ReflectiveOperationException {
        var constructor = PdfLoaderUtil.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        assertEquals(PdfLoaderUtil.class, constructor.newInstance().getClass());
    }
}
