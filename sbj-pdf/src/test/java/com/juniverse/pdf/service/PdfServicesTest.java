package com.juniverse.pdf.service;

import static com.juniverse.pdf.utils.PdfTestUtil.corruptPdf;
import static com.juniverse.pdf.utils.PdfTestUtil.encrypt;
import static com.juniverse.pdf.utils.PdfTestUtil.pdf;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfUpload;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfWithImage;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfWithPagesOfDifferentWeight;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfWithPhoto;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfWithTransparentImage;
import static com.juniverse.pdf.utils.PdfTestUtil.png;
import static com.juniverse.pdf.utils.PdfTestUtil.unzip;
import static com.juniverse.pdf.utils.PdfTestUtil.upload;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.juniverse.pdf.dto.HeavyWorkPropertiesDTO;
import com.juniverse.pdf.exception.ServiceException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

/**
 * Tests of the PDF services using documents generated in memory: the normal flows and the error paths and boundary
 * cases.
 *
 * @author Java Universe
 */
class PdfServicesTest {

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
    void extractsTextFromWholeDocumentAndFromRange() throws IOException {
        MockMultipartFile input = pdfUpload(pdf(3));
        String all = text.extractText(input);
        assertTrue(all.contains("Page 1") && all.contains("Page 3"));
        String range = text.extractText(input, 2, 2);
        assertTrue(range.contains("Page 2"));
        assertFalse(range.contains("Page 1"));
    }

    @Test
    void invalidTextRangeThrowsServiceException() throws IOException {
        MockMultipartFile input = pdfUpload(pdf(2));
        assertThrows(ServiceException.class, () -> text.extractText(input, 0, 1));
        assertThrows(ServiceException.class, () -> text.extractText(input, 2, 5));
        assertThrows(ServiceException.class, () -> text.extractText(input, 2, 1));
    }

    @Test
    void rotatesAllPages() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        edit.rotate(pdfUpload(pdf(2)), out, 90);
        try (PDDocument doc = open(out)) {
            assertEquals(90, doc.getPage(0).getRotation());
            assertEquals(90, doc.getPage(1).getRotation());
        }
    }

    @Test
    void rotatesOnlyGivenRange() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        edit.rotate(pdfUpload(pdf(3)), out, 180, 2, 2);
        try (PDDocument doc = open(out)) {
            assertEquals(0, doc.getPage(0).getRotation());
            assertEquals(180, doc.getPage(1).getRotation());
            assertEquals(0, doc.getPage(2).getRotation());
        }
    }

    @Test
    void extractsPageRange() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        edit.extractPages(pdfUpload(pdf(4)), out, 2, 3);
        try (PDDocument doc = open(out)) {
            assertEquals(2, doc.getNumberOfPages());
        }
    }

    @Test
    void mergesPdfsIntoSingleDocument() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        MockMultipartFile[] files = {pdfUpload(pdf(2)), pdfUpload(pdf(3))};
        edit.merge(files, out);
        try (PDDocument doc = open(out)) {
            assertEquals(5, doc.getNumberOfPages());
        }
    }

    @Test
    void splitsPdfIntoSeveralDocuments() throws IOException {
        byte[] bytes = pdf(6);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        edit.split(pdfUpload(bytes), bytes.length / 3 + 1, out);
        Map<String, byte[]> parts = unzip(out.toByteArray());
        assertTrue(parts.size() > 1, "there must be more than one document");
        assertTrue(parts.values().stream().allMatch(p -> p.length > 0));
    }

    @Test
    void convertsPagesToImages() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        conversion.pdfToImage(pdfUpload(pdf(2)), 72, out);
        assertEquals(2, unzip(out.toByteArray()).size());
    }

    @Test
    void convertsImageToPdf() throws IOException {
        BufferedImage image = new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        conversion.imageToPdf(new MockMultipartFile("file", "x.png", "image/png", png.toByteArray()), out);
        try (PDDocument doc = open(out)) {
            assertEquals(1, doc.getNumberOfPages());
        }
    }

    @Test
    void compressesWithoutLosingPages() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        optimize.compress(pdfUpload(pdf(3)), out);
        try (PDDocument doc = open(out)) {
            assertEquals(3, doc.getNumberOfPages());
        }
    }

    @Test
    void removesPasswordFromEncryptedPdf() throws IOException {
        ByteArrayOutputStream encrypted = new ByteArrayOutputStream();
        try (PDDocument doc = Loader.loadPDF(pdf(2))) {
            StandardProtectionPolicy policy = new StandardProtectionPolicy("owner", "secret", new AccessPermission());
            policy.setEncryptionKeyLength(128);
            doc.protect(policy);
            doc.save(encrypted);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        security.removePassword(pdfUpload(encrypted.toByteArray()), out, "secret");
        try (PDDocument doc = open(out)) {
            assertEquals(2, doc.getNumberOfPages());
        }
    }

    @Test
    void addsWatermarkToDocument() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        edit.watermark(pdfUpload(pdf(1)), out, "DRAFT", 45);
        try (PDDocument doc = open(out)) {
            assertEquals(1, doc.getNumberOfPages());
        }
        assertTrue(out.size() > 0);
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
