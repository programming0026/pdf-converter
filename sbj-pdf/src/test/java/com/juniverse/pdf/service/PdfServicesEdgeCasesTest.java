package com.juniverse.pdf.service;

import static com.juniverse.pdf.utils.PdfTestUtil.corruptPdf;
import static com.juniverse.pdf.utils.PdfTestUtil.encrypt;
import static com.juniverse.pdf.utils.PdfTestUtil.pdf;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfUpload;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfWithImage;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfWithTransparentImage;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfWithPhoto;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfWithPagesOfDifferentWeight;
import static com.juniverse.pdf.utils.PdfTestUtil.png;
import static com.juniverse.pdf.utils.PdfTestUtil.upload;
import static com.juniverse.pdf.utils.PdfTestUtil.unzip;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.juniverse.pdf.dto.HeavyWorkPropertiesDTO;
import com.juniverse.pdf.exception.ServiceException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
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
    private final PdfConversionService conversion = new PdfConversionServiceImpl(new HeavyWorkPropertiesDTO(true, 2, 10, 5));
    private final PdfSecurityService security = new PdfSecurityServiceImpl();
    private final PdfOptimizeService optimize = new PdfOptimizeServiceImpl();

    private static void assertBadRequest(org.junit.jupiter.api.function.Executable action) {
        ServiceException ex = assertThrows(ServiceException.class, action);
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    private static PDDocument open(ByteArrayOutputStream out) throws IOException {
        return Loader.loadPDF(out.toByteArray());
    }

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
    void rotateRejectsAnglesThatAreNotMultiplesOf90() throws IOException {
        byte[] bytes = pdf(2);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        assertBadRequest(() -> edit.rotate(pdfUpload(bytes), out, 45));
        assertBadRequest(() -> edit.rotate(pdfUpload(bytes), out, 45, 1, 2));
        assertEquals(0, out.size(), "nothing may be written for an invalid rotation");
    }

    @Test
    void rotateAcceptsEveryMultipleOf90() throws IOException {
        for (int angle : new int[] {90, 180, 270, 360}) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            edit.rotate(pdfUpload(pdf(1)), out, angle);
            assertTrue(out.size() > 0, "angle " + angle);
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
        assertBadRequest(() -> edit.split(pdfUpload(corruptPdf()), 1024, new ByteArrayOutputStream()));
    }

    @Test
    void splitKeepsEverythingInOneDocumentWhenTheLimitIsLarge() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        edit.split(pdfUpload(pdf(3)), 10_000_000, out);
        assertEquals(List.of("documento_parte_1.pdf"), List.copyOf(unzip(out.toByteArray()).keySet()));
    }

    @Test
    void watermarkRejectsUnreadableDocuments() {
        assertBadRequest(() -> edit.watermark(pdfUpload(corruptPdf()), new ByteArrayOutputStream(), "X", 0));
    }

    @Test
    void extractTextRejectsUnreadableDocuments() {
        assertBadRequest(() -> text.extractText(pdfUpload(corruptPdf())));
        assertBadRequest(() -> text.extractText(pdfUpload(corruptPdf()), 1, 1));
    }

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
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        conversion.pdfToImage(pdfUpload(pdf(1)), 72, out);
        assertEquals(List.of("demo.pdf_image-1.jpg"), List.copyOf(unzip(out.toByteArray()).keySet()));
    }

    @Test
    void pdfToImageRejectsUnreadableDocuments() {
        assertBadRequest(() -> conversion.pdfToImage(pdfUpload(corruptPdf()), 72, new ByteArrayOutputStream()));
    }

    @Test
    void pdfToImageRejectsDocumentsWithMoreThanTheMaximumNumberOfPages() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        assertBadRequest(() -> conversion.pdfToImage(pdfUpload(pdf(6)), 72, out));

        assertEquals(0, out.size(), "nothing may be written before the document is accepted");
    }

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

    @Test
    void compressRecompressesEmbeddedImages() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        optimize.compress(pdfUpload(pdfWithImage()), out);
        try (PDDocument doc = open(out)) {
            assertEquals(1, doc.getNumberOfPages());
        }
    }

    @Test
    void compressMakesPhotosMuchSmaller() throws IOException {
        byte[] original = pdfWithPhoto();
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        optimize.compress(pdfUpload(original), out);

        assertTrue(out.size() < original.length / 2, out.size() + " bytes from " + original.length);
    }

    @Test
    void compressKeepsTheTransparencyOfImages() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        optimize.compress(pdfUpload(pdfWithTransparentImage()), out);

        try (PDDocument doc = open(out)) {
            PDResources resources = doc.getPage(0).getResources();
            PDImageXObject image = (PDImageXObject) resources.getXObject(resources.getXObjectNames().iterator().next());
            assertNotNull(image.getSoftMask(), "the soft mask must survive; JPEG cannot hold it");
            assertEquals("png", image.getSuffix(), "the image must not become a JPEG");
        }
    }

    @Test
    void compressDoesNotReplaceAnImageWithABiggerOne() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        optimize.compress(pdfUpload(pdfWithImage()), out);

        try (PDDocument doc = open(out)) {
            PDResources resources = doc.getPage(0).getResources();
            PDImageXObject image = (PDImageXObject) resources.getXObject(resources.getXObjectNames().iterator().next());
            assertEquals("png", image.getSuffix(), "a flat 20x20 image is smaller as Flate than as JPEG");
        }
    }

    @Test
    void splitKeepsEveryDocumentWithinTheLimitEvenWhenPagesWeighDifferently() throws IOException {
        byte[] pdf = pdfWithPagesOfDifferentWeight(false, false, false, false, true, true);
        long limit = pdf.length * 2 / 3;
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        edit.split(pdfUpload(pdf), limit, out);

        Map<String, byte[]> parts = unzip(out.toByteArray());
        int pages = 0;
        for (Map.Entry<String, byte[]> part : parts.entrySet()) {
            assertTrue(part.getValue().length <= limit, part.getKey() + " takes " + part.getValue().length
                    + " bytes, limit " + limit);
            try (PDDocument doc = Loader.loadPDF(part.getValue())) {
                pages += doc.getNumberOfPages();
            }
        }
        assertEquals(6, pages, "no page may be lost");
        assertTrue(parts.size() > 1);
    }

    @Test
    void splitDeliversTheOriginalFileWhenItAlreadyFits() throws IOException {
        byte[] pdf = pdf(3);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        edit.split(pdfUpload(pdf), pdf.length, out);

        Map<String, byte[]> parts = unzip(out.toByteArray());
        assertEquals(List.of("documento_parte_1.pdf"), List.copyOf(parts.keySet()));
        assertArrayEquals(pdf, parts.get("documento_parte_1.pdf"));
    }

    @Test
    void compressRejectsUnreadableDocuments() {
        assertBadRequest(() -> optimize.compress(pdfUpload(corruptPdf()), new ByteArrayOutputStream()));
    }
}
