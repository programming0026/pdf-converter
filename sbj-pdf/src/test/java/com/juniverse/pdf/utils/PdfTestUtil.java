package com.juniverse.pdf.utils;

import com.juniverse.pdf.dto.PdfLineDTO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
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
public final class PdfTestUtil {

    private PdfTestUtil() {
    }

    /** Creates a PDF with the text "Page N" on each page. */
    public static byte[] pdf(int pages) throws IOException {
        PdfLineDTO[][] content = new PdfLineDTO[pages][];
        for (int i = 0; i < pages; i++) {
            content[i] = new PdfLineDTO[] {PdfLineDTO.body("Page " + (i + 1), 700)};
        }
        return pdfWithLines(content);
    }

    /** Creates a PDF with one page that shows a big photo-like image (smooth with slight noise), which JPEG makes much smaller. */
    public static byte[] pdfWithPhoto() throws IOException {
        Random noise = new Random(3);
        BufferedImage photo = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < photo.getHeight(); y++) {
            for (int x = 0; x < photo.getWidth(); x++) {
                int red = Math.min(255, x * 240 / photo.getWidth() + noise.nextInt(16));
                int green = Math.min(255, y * 240 / photo.getHeight() + noise.nextInt(16));
                int blue = 100 + noise.nextInt(16);
                photo.setRGB(x, y, (red << 16) | (green << 8) | blue);
            }
        }
        return pdfWithImage(photo);
    }

    /** Creates a PDF with one page that shows an image with semi-transparent pixels (it has a soft mask). */
    public static byte[] pdfWithTransparentImage() throws IOException {
        BufferedImage logo = new BufferedImage(200, 200, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < logo.getHeight(); y++) {
            for (int x = 0; x < logo.getWidth(); x++) {
                logo.setRGB(x, y, x < logo.getWidth() / 2 ? 0x00000000 : 0xFFC81E1E);
            }
        }
        return pdfWithImage(logo);
    }

    /**
     * Creates a PDF where each argument is a page: a heavy page shows an image of random pixels, which hardly
     * compresses, and a light page only has a line of text.
     */
    public static byte[] pdfWithPagesOfDifferentWeight(boolean... heavy) throws IOException {
        Random random = new Random(7);
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (boolean isHeavy : heavy) {
                PDPage page = new PDPage();
                doc.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                    content.beginText();
                    content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    content.newLineAtOffset(50, 700);
                    content.showText(isHeavy ? "heavy" : "light");
                    content.endText();
                    if (isHeavy) {
                        BufferedImage noise = new BufferedImage(160, 160, BufferedImage.TYPE_INT_RGB);
                        for (int y = 0; y < 160; y++) {
                            for (int x = 0; x < 160; x++) {
                                noise.setRGB(x, y, random.nextInt(0xFFFFFF));
                            }
                        }
                        content.drawImage(LosslessFactory.createFromImage(doc, noise), 50, 400, 160, 160);
                    }
                }
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static byte[] pdfWithImage(BufferedImage image) throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                content.drawImage(LosslessFactory.createFromImage(doc, image), 50, 50, 300, 300);
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    /** Creates a PDF with one blank page of the given size, in points. */
    public static byte[] pdfWithPageSize(float width, float height) throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            doc.addPage(new PDPage(new PDRectangle(width, height)));
            doc.save(out);
            return out.toByteArray();
        }
    }

    /** Creates a PDF where each argument holds the lines of one page (an empty array makes a blank page). */
    public static byte[] pdfWithLines(PdfLineDTO[]... pages) throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (PdfLineDTO[] lines : pages) {
                PDPage page = new PDPage();
                doc.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                    for (PdfLineDTO line : lines) {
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

    /**
     * Reads a ZIP archive into memory.
     *
     * @param zip the bytes of the archive
     * @return the content of each entry, by name and in archive order
     * @throws IOException if the archive cannot be read
     */
    public static Map<String, byte[]> unzip(byte[] zip) throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                entries.put(entry.getName(), in.readAllBytes());
            }
        }
        return entries;
    }
}
