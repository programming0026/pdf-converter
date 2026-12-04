package com.juniverse.pdf.service;

import static com.juniverse.pdf.utils.PdfTestUtil.unzip;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.juniverse.pdf.dto.HeavyWorkPropertiesDTO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

import com.juniverse.pdf.exception.ServiceException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Tests of the PDF services using documents generated in memory.
 *
 * @author Java Universe
 */
class PdfServicesTest {

    private final PdfEditService edit = new PdfEditServiceImpl();
    private final PdfTextService text = new PdfTextServiceImpl();
    private final PdfConversionService conversion = new PdfConversionServiceImpl(new HeavyWorkPropertiesDTO(true, 2, 10, 5));
    private final PdfSecurityService security = new PdfSecurityServiceImpl();
    private final PdfOptimizeService optimize = new PdfOptimizeServiceImpl();

    /** Creates a PDF with a text line "Page N" on each page. */
    private static byte[] pdf(int pages) throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = 1; i <= pages; i++) {
                PDPage page = new PDPage();
                doc.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                    content.beginText();
                    content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    content.newLineAtOffset(50, 700);
                    content.showText("Page " + i);
                    content.endText();
                }
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static MockMultipartFile file(byte[] bytes) {
        return new MockMultipartFile("file", "demo.pdf", "application/pdf", bytes);
    }

    private static PDDocument open(ByteArrayOutputStream out) throws IOException {
        return Loader.loadPDF(out.toByteArray());
    }

    @Test
    void extractsTextFromWholeDocumentAndFromRange() throws IOException {
        MockMultipartFile input = file(pdf(3));
        String all = text.extractText(input);
        assertTrue(all.contains("Page 1") && all.contains("Page 3"));
        String range = text.extractText(input, 2, 2);
        assertTrue(range.contains("Page 2"));
		assertFalse(range.contains("Page 1"));
    }

    @Test
    void invalidTextRangeThrowsServiceException() throws IOException {
        MockMultipartFile input = file(pdf(2));
        assertThrows(ServiceException.class, () -> text.extractText(input, 0, 1));
        assertThrows(ServiceException.class, () -> text.extractText(input, 2, 5));
        assertThrows(ServiceException.class, () -> text.extractText(input, 2, 1));
    }

    @Test
    void rotatesAllPages() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        edit.rotate(file(pdf(2)), out, 90);
        try (PDDocument doc = open(out)) {
            assertEquals(90, doc.getPage(0).getRotation());
            assertEquals(90, doc.getPage(1).getRotation());
        }
    }

    @Test
    void rotatesOnlyGivenRange() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        edit.rotate(file(pdf(3)), out, 180, 2, 2);
        try (PDDocument doc = open(out)) {
            assertEquals(0, doc.getPage(0).getRotation());
            assertEquals(180, doc.getPage(1).getRotation());
            assertEquals(0, doc.getPage(2).getRotation());
        }
    }

    @Test
    void extractsPageRange() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        edit.extractPages(file(pdf(4)), out, 2, 3);
        try (PDDocument doc = open(out)) {
            assertEquals(2, doc.getNumberOfPages());
        }
    }

    @Test
    void mergesPdfsIntoSingleDocument() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        MockMultipartFile[] files = {file(pdf(2)), file(pdf(3))};
        edit.merge(files, out);
        try (PDDocument doc = open(out)) {
            assertEquals(5, doc.getNumberOfPages());
        }
    }

    @Test
    void splitsPdfIntoSeveralDocuments() throws IOException {
        byte[] bytes = pdf(6);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        edit.split(file(bytes), bytes.length / 3 + 1, out);
        Map<String, byte[]> parts = unzip(out.toByteArray());
        assertTrue(parts.size() > 1, "there must be more than one document");
        assertTrue(parts.values().stream().allMatch(p -> p.length > 0));
    }

    @Test
    void convertsPagesToImages() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        conversion.pdfToImage(file(pdf(2)), 72, out);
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
        optimize.compress(file(pdf(3)), out);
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
        security.removePassword(file(encrypted.toByteArray()), out, "secret");
        try (PDDocument doc = open(out)) {
            assertEquals(2, doc.getNumberOfPages());
        }
    }

    @Test
    void addsWatermarkToDocument() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        edit.watermark(file(pdf(1)), out, "DRAFT", 45);
        try (PDDocument doc = open(out)) {
            assertEquals(1, doc.getNumberOfPages());
        }
        assertTrue(out.size() > 0);
    }
}
