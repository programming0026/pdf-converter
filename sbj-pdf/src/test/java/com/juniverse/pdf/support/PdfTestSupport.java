package com.juniverse.pdf.support;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Helpers that build PDFs, images and uploads in memory for the tests.
 *
 * @author Java Universe
 */
public final class PdfTestSupport {

    private PdfTestSupport() {
    }

    /** A line of text to write in a generated page. */
    public record Line(String text, Standard14Fonts.FontName font, float size, float y) {
        public static Line body(String text, float y) {
            return new Line(text, Standard14Fonts.FontName.HELVETICA, 12, y);
        }

        public static Line bold(String text, float size, float y) {
            return new Line(text, Standard14Fonts.FontName.HELVETICA_BOLD, size, y);
        }
    }

    /** Creates a PDF with the text "Page N" on each page. */
    public static byte[] pdf(int pages) throws IOException {
        Line[][] content = new Line[pages][];
        for (int i = 0; i < pages; i++) {
            content[i] = new Line[] {Line.body("Page " + (i + 1), 700)};
        }
        return pdfWithLines(content);
    }

    /** Creates a PDF where each argument holds the lines of one page (an empty array makes a blank page). */
    public static byte[] pdfWithLines(Line[]... pages) throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (Line[] lines : pages) {
                PDPage page = new PDPage();
                doc.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                    for (Line line : lines) {
                        content.beginText();
                        content.setFont(new PDType1Font(line.font()), line.size());
                        content.newLineAtOffset(50, line.y());
                        content.showText(line.text());
                        content.endText();
                    }
                }
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    /** Creates a one-page PDF that contains an image. */
    public static byte[] pdfWithImage() throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            BufferedImage image = new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB);
            PDImageXObject pdImage = LosslessFactory.createFromImage(doc, image);
            try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                content.drawImage(pdImage, 50, 50, 100, 100);
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    /** Encrypts a PDF with the given passwords and permissions. */
    public static byte[] encrypt(byte[] pdf, String ownerPassword, String userPassword, AccessPermission permission)
            throws IOException {
        try (PDDocument doc = Loader.loadPDF(pdf); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            StandardProtectionPolicy policy = new StandardProtectionPolicy(ownerPassword, userPassword, permission);
            policy.setEncryptionKeyLength(128);
            doc.protect(policy);
            doc.save(out);
            return out.toByteArray();
        }
    }

    /** Creates an image encoded as PNG. */
    public static byte[] png(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        }
    }

    /** Wraps bytes as a multipart upload named {@code file}. */
    public static MockMultipartFile upload(String name, byte[] bytes) {
        return new MockMultipartFile("file", name, "application/octet-stream", bytes);
    }

    /** Wraps bytes as a PDF upload named {@code demo.pdf}. */
    public static MockMultipartFile pdfUpload(byte[] bytes) {
        return upload("demo.pdf", bytes);
    }

    /** Bytes that start like a PDF but cannot be parsed, to exercise the I/O error paths. */
    public static byte[] corruptPdf() {
        return "%PDF-1.7 this is not a real document".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    }
}
