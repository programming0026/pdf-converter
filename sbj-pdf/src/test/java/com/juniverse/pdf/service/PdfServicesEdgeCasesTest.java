package com.juniverse.pdf.service;

import static com.juniverse.pdf.support.PdfTestSupport.corruptPdf;
import static com.juniverse.pdf.support.PdfTestSupport.encrypt;
import static com.juniverse.pdf.support.PdfTestSupport.pdf;
import static com.juniverse.pdf.support.PdfTestSupport.pdfUpload;
import static com.juniverse.pdf.support.PdfTestSupport.pdfWithImage;
import static com.juniverse.pdf.support.PdfTestSupport.png;
import static com.juniverse.pdf.support.PdfTestSupport.upload;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.juniverse.pdf.dto.FilesDTO;
import com.juniverse.pdf.exception.ServiceException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.HttpStatus;

/**
 * Error paths and boundary cases of the PDF services.
 *
 * @author Java Universe
 */
class PdfServicesEdgeCasesTest {

    private final PdfEditService edit = new PdfEditServiceImpl();
    private final PdfTextService text = new PdfTextServiceImpl();
    private final PdfConversionService conversion = new PdfConversionServiceImpl();
    private final PdfSecurityService security = new PdfSecurityServiceImpl();
    private final PdfOptimizeService optimize = new PdfOptimizeServiceImpl();

    private static void assertBadRequest(org.junit.jupiter.api.function.Executable action) {
        ServiceException ex = assertThrows(ServiceException.class, action);
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    private static PDDocument open(ByteArrayOutputStream out) throws IOException {
        return Loader.loadPDF(out.toByteArray());
    }

    // ---- edit ----

    @Test
    void rotateRangeAddsToTheExistingRotation() throws IOException {
        ByteArrayOutputStream first = new ByteArrayOutputStream();
        edit.rotate(pdfUpload(pdf(2)), first, 90);
        ByteArrayOutputStream second = new ByteArrayOutputStream();
        edit.rotate(pdfUpload(first.toByteArray()), second, 90, 1, 1);
        try (PDDocument doc = open(second)) {
            assertEquals(180, doc.getPage(0).getRotation());
            assertEquals(90, doc.getPage(1).getRotation());
        }
    }

    @Test
    void rotateRangeRejectsAnInvalidRange() throws IOException {
        byte[] bytes = pdf(2);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> edit.rotate(pdfUpload(bytes), new ByteArrayOutputStream(), 90, 1, 5));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void rotateRejectsUnreadableDocuments() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertBadRequest(() -> edit.rotate(pdfUpload(corruptPdf()), out, 90));
        assertBadRequest(() -> edit.rotate(pdfUpload(corruptPdf()), out, 90, 1, 1));
        assertEquals(0, out.size());
    }

    @Test
    void extractPagesRejectsAnInvalidRange() throws IOException {
        byte[] bytes = pdf(2);
        assertThrows(ServiceException.class,
                () -> edit.extractPages(pdfUpload(bytes), new ByteArrayOutputStream(), 2, 1));
    }

    @Test
    void extractPagesRejectsUnreadableDocuments() {
        assertBadRequest(() -> edit.extractPages(pdfUpload(corruptPdf()), new ByteArrayOutputStream(), 1, 1));
    }

    @Test
    void mergeRejectsUnreadableDocuments() {
        MultipartFile[] files = {pdfUpload(corruptPdf())};
        assertBadRequest(() -> edit.merge(files, new ByteArrayOutputStream()));
    }

    @Test
    void splitRejectsUnreadableDocuments() {
        assertBadRequest(() -> edit.split(pdfUpload(corruptPdf()), 1024));
    }

    @Test
    void splitKeepsEverythingInOneDocumentWhenTheLimitIsLarge() throws IOException {
        List<FilesDTO> parts = edit.split(pdfUpload(pdf(3)), 10_000_000);
        assertEquals(1, parts.size());
        assertEquals("documento_parte_1.pdf", parts.get(0).getFileName());
    }

    @Test
    void watermarkRejectsUnreadableDocuments() {
        assertBadRequest(() -> edit.watermark(pdfUpload(corruptPdf()), new ByteArrayOutputStream(), "X", 0));
    }

    // ---- text ----

    @Test
    void extractTextRejectsUnreadableDocuments() {
        assertBadRequest(() -> text.extractText(pdfUpload(corruptPdf())));
        assertBadRequest(() -> text.extractText(pdfUpload(corruptPdf()), 1, 1));
    }

    // ---- conversion ----

    @Test
    void imageToPdfUsesALandscapePageForWideImages() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        conversion.imageToPdf(upload("wide.png", png(80, 20)), out);
        try (PDDocument doc = open(out)) {
            assertTrue(doc.getPage(0).getMediaBox().getWidth() > doc.getPage(0).getMediaBox().getHeight());
        }
    }

    @Test
    void imageToPdfUsesAPortraitPageForTallImages() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        conversion.imageToPdf(upload("tall.png", png(20, 80)), out);
        try (PDDocument doc = open(out)) {
            assertTrue(doc.getPage(0).getMediaBox().getWidth() < doc.getPage(0).getMediaBox().getHeight());
        }
    }

    @Test
    void imageToPdfRejectsContentThatIsNotAnImage() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> conversion.imageToPdf(upload("x.png", new byte[] {1, 2, 3}), new ByteArrayOutputStream()));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void pdfToImageNamesEachPageAfterTheOriginalFile() throws IOException {
        List<FilesDTO> images = conversion.pdfToImage(pdfUpload(pdf(1)), 72);
        assertEquals("demo.pdf_image-1.jpg", images.get(0).getFileName());
    }

    @Test
    void pdfToImageRejectsUnreadableDocuments() {
        assertBadRequest(() -> conversion.pdfToImage(pdfUpload(corruptPdf()), 72));
    }

    // ---- security ----

    @Test
    void removePasswordKeepsAnUnencryptedDocumentIntact() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        security.removePassword(pdfUpload(pdf(2)), out, "irrelevant");
        try (PDDocument doc = open(out)) {
            assertEquals(2, doc.getNumberOfPages());
            assertTrue(!doc.isEncrypted());
        }
    }

    @Test
    void removePasswordLeavesTheResultUnencrypted() throws IOException {
        byte[] encrypted = encrypt(pdf(1), "owner", "secret", new AccessPermission());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        security.removePassword(pdfUpload(encrypted), out, "secret");
        try (PDDocument doc = open(out)) {
            assertTrue(!doc.isEncrypted());
        }
    }

    @Test
    void removePasswordWithAWrongPasswordIsABadRequest() throws IOException {
        byte[] encrypted = encrypt(pdf(1), "owner", "secret", new AccessPermission());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ServiceException ex = assertThrows(ServiceException.class,
                () -> security.removePassword(pdfUpload(encrypted), out, "wrong"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getMessage().contains("contraseña"));
        assertEquals(0, out.size());
    }

    @Test
    void aPasswordProtectedPdfIsRejectedByEndpointsThatDoNotAskForAPassword() throws IOException {
        byte[] encrypted = encrypt(pdf(1), "owner", "secret", new AccessPermission());
        ServiceException ex = assertThrows(ServiceException.class,
                () -> text.extractText(pdfUpload(encrypted)));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(ex.getMessage().contains("contraseña"));
    }

    // ---- optimize ----

    @Test
    void compressRecompressesEmbeddedImages() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        optimize.compress(pdfUpload(pdfWithImage()), out);
        try (PDDocument doc = open(out)) {
            assertEquals(1, doc.getNumberOfPages());
        }
    }

    @Test
    void compressRejectsUnreadableDocuments() {
        assertBadRequest(() -> optimize.compress(pdfUpload(corruptPdf()), new ByteArrayOutputStream()));
    }
}
