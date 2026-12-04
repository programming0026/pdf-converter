package com.juniverse.pdf.utils;

import static com.juniverse.pdf.utils.PdfTestUtil.encrypt;
import static com.juniverse.pdf.utils.PdfTestUtil.pdf;
import static com.juniverse.pdf.utils.PdfTestUtil.png;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.juniverse.pdf.exception.ServiceException;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

/**
 * Validation tests of {@link ValidatorUtil}, {@link FileToolsUtil} and {@link Constants}.
 *
 * @author Java Universe
 */
class ValidatorUtilExtraTest {

    private static MockMultipartFile file(byte[] bytes) {
        return new MockMultipartFile("file", "f.bin", "application/octet-stream", bytes);
    }

    private static MultipartFile unreadable() throws IOException {
        MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(false);
        when(file.getInputStream()).thenThrow(new IOException("disk failure"));
        return file;
    }

    private static void assertBadRequest(Runnable action, String message) {
        ServiceException ex = assertThrows(ServiceException.class, action::run);
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(message, ex.getMessage());
    }

    @Test
    void validatePdfAcceptsARealPdf() throws IOException {
        byte[] bytes = pdf(1);
        assertDoesNotThrow(() -> ValidatorUtil.validatePdf(file(bytes)));
    }

    @Test
    void validatePdfAcceptsASignatureAfterLeadingBytes() {
        byte[] bytes = "junk before\n%PDF-1.4".getBytes(StandardCharsets.US_ASCII);
        assertDoesNotThrow(() -> ValidatorUtil.validatePdf(file(bytes)));
    }

    @Test
    void validatePdfRejectsNullEmptyAndForeignContent() {
        String empty = "El archivo está vacío o no se recibió";
        assertBadRequest(() -> ValidatorUtil.validatePdf(null), empty);
        assertBadRequest(() -> ValidatorUtil.validatePdf(file(new byte[0])), empty);
        assertBadRequest(() -> ValidatorUtil.validatePdf(file("hello".getBytes(StandardCharsets.US_ASCII))),
                "El archivo no es un PDF válido");
        assertBadRequest(() -> ValidatorUtil.validatePdf(file("%PD".getBytes(StandardCharsets.US_ASCII))),
                "El archivo no es un PDF válido");
    }

    @Test
    void validatePdfReportsReadErrors() throws IOException {
        MultipartFile broken = unreadable();
        assertBadRequest(() -> ValidatorUtil.validatePdf(broken), "No se pudo leer el archivo");
    }

    @Test
    void validateImageFileAcceptsARealImage() throws IOException {
        byte[] bytes = png(5, 5);
        assertDoesNotThrow(() -> ValidatorUtil.validateImageFile(file(bytes)));
    }

    @Test
    void validateImageFileRejectsNullEmptyAndForeignContent() {
        assertBadRequest(() -> ValidatorUtil.validateImageFile(null), "El archivo está vacío o no se recibió");
        assertBadRequest(() -> ValidatorUtil.validateImageFile(file(new byte[0])),
                "El archivo está vacío o no se recibió");
        assertBadRequest(() -> ValidatorUtil.validateImageFile(file("not an image".getBytes(StandardCharsets.US_ASCII))),
                "El archivo no es una imagen válida");
    }

    @Test
    void validateImageFileReportsReadErrors() throws IOException {
        MultipartFile broken = unreadable();
        assertBadRequest(() -> ValidatorUtil.validateImageFile(broken), "No se pudo leer el archivo");
    }

    @Test
    void validateImageRejectsNull() {
        assertBadRequest(() -> ValidatorUtil.validateImage(null), "La imagen no es válida");
        assertDoesNotThrow(() -> ValidatorUtil.validateImage(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB)));
    }

    @Test
    void validatePageRotationOnlyAcceptsMultiplesOf90() {
        for (int ok : new int[] {0, 90, 180, 270, 360}) {
            assertDoesNotThrow(() -> ValidatorUtil.validatePageRotation(ok));
        }
        for (int bad : new int[] {45, 91, 135, 1}) {
            ServiceException ex = assertThrows(ServiceException.class, () -> ValidatorUtil.validatePageRotation(bad));
            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        }
    }

    @Test
    void validatePageCountAcceptsUpToTheLimitAndRejectsMore() throws IOException {
        try (PDDocument document = Loader.loadPDF(pdf(3))) {
            assertDoesNotThrow(() -> ValidatorUtil.validatePageCount(document, 3));
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> ValidatorUtil.validatePageCount(document, 2));
            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
            assertTrue(ex.getMessage().contains("3 páginas") && ex.getMessage().contains("2"));
        }
    }

    @Test
    void validateDocumentAllowsPlainAndExtractableDocuments() throws IOException {
        try (PDDocument plain = Loader.loadPDF(pdf(1))) {
            assertDoesNotThrow(() -> ValidatorUtil.validateDocument(plain));
        }
        byte[] open = encrypt(pdf(1), "owner", "", new AccessPermission());
        try (PDDocument encrypted = Loader.loadPDF(open)) {
            assertDoesNotThrow(() -> ValidatorUtil.validateDocument(encrypted));
        }
    }

    @Test
    void validateDocumentRejectsDocumentsThatForbidExtraction() throws IOException {
        AccessPermission permission = new AccessPermission();
        permission.setCanExtractContent(false);
        try (PDDocument locked = Loader.loadPDF(encrypt(pdf(1), "owner", "", permission))) {
            ServiceException ex = assertThrows(ServiceException.class, () -> ValidatorUtil.validateDocument(locked));
            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ex.getStatusCode());
        }
    }

    @Test
    void validatePagesChecksTheBounds() {
        assertDoesNotThrow(() -> ValidatorUtil.validatePages(1, 3, 3));
        assertDoesNotThrow(() -> ValidatorUtil.validatePages(2, 2, 3));
        String message = "Rango de páginas no válido";
        assertBadRequest(() -> ValidatorUtil.validatePages(0, 1, 3), message);
        assertBadRequest(() -> ValidatorUtil.validatePages(1, 4, 3), message);
        assertBadRequest(() -> ValidatorUtil.validatePages(3, 2, 3), message);
    }

    @Test
    void fileToolsReplacesOrAppendsTheExtension() {
        assertEquals("report_rotate.pdf", FileToolsUtil.getExtension("report.pdf", "_rotate.pdf"));
        assertEquals("a.b_x.zip", FileToolsUtil.getExtension("a.b.txt", "_x.zip"));
        assertEquals("noext.md", FileToolsUtil.getExtension("noext", ".md"));
        assertEquals("unnamed.md", FileToolsUtil.getExtension(null, ".md"));
        assertEquals("unnamed.md", FileToolsUtil.getExtension("  ", ".md"));
    }

    @Test
    void utilityClassesCannotBeInstantiated() throws ReflectiveOperationException {
        for (Class<?> type : new Class<?>[] {ValidatorUtil.class, FileToolsUtil.class, Constants.class}) {
            var constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            assertEquals(type, constructor.newInstance().getClass());
        }
    }

    @Test
    void constantsHoldTheExpectedValues() {
        assertEquals("TRACE_TX", Constants.TRACE_TX);
        assertEquals("X-Trace-Id", Constants.TRACE_HEADER);
        assertEquals("Java Universe", Constants.SWAGGER_NAME);
        assertEquals("https://github.com/programming0026", Constants.SWAGGER_URL);
    }
}
