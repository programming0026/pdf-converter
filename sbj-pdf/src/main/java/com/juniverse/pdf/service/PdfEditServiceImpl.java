package com.juniverse.pdf.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import com.juniverse.pdf.exception.ServiceException;
import com.juniverse.pdf.utils.PdfLoaderUtil;
import com.juniverse.pdf.utils.ValidatorUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState;
import org.apache.pdfbox.util.Matrix;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Implementation of {@link PdfEditService} using Apache PDFBox.
 *
 * @author Java Universe
 */
@Slf4j
@Service
public class PdfEditServiceImpl implements PdfEditService {

    /** Font size of the watermark, reduced only when the text does not fit on the page. */
    private static final float WATERMARK_FONT_SIZE = 50f;

    /** The watermark never gets smaller than this, even for a very long text. */
    private static final float MIN_WATERMARK_FONT_SIZE = 8f;

    /** Share of the page the watermark may take in the direction it is written. */
    private static final double WATERMARK_FILL_RATIO = 0.8;

    /** Height of the capital letters of Helvetica, relative to the font size. */
    private static final float WATERMARK_CAP_HEIGHT_RATIO = 0.7f;

    /** PDF fonts measure the width of a text in thousandths of the font size. */
    private static final float FONT_UNITS_PER_POINT = 1000f;

    /** Below this value a sine or cosine is treated as zero, to avoid dividing by it. */
    private static final double MIN_TRIGONOMETRIC_VALUE = 1e-6;

    /**
     * Rotates the pages in the given range by adding the angle to their current rotation.
     *
     * @param inputPdfPath the source PDF
     * @param outputPdfPath the stream the result is written to
     * @param rotationAngle the rotation angle in degrees
     * @param startPage first page to rotate
     * @param endPage last page to rotate (inclusive)
     * @throws ServiceException if the PDF cannot be read, the page range is invalid or the result cannot be written
     */
    @Override
    public void rotate(MultipartFile inputPdfPath, OutputStream outputPdfPath, int rotationAngle,
            int startPage, int endPage) {
        ValidatorUtil.validatePageRotation(rotationAngle);
        try (PDDocument document = PdfLoaderUtil.load(inputPdfPath)) {
            ValidatorUtil.validatePages(startPage, endPage, document.getNumberOfPages());
            for (int i = 0; i < document.getNumberOfPages(); i++) {
                PDPage page = document.getPage(i);
                int currentPage = i + 1;
                if (currentPage >= startPage && currentPage <= endPage) {
                    page.setRotation(page.getRotation() + rotationAngle);
                }
            }
            document.save(outputPdfPath);
        } catch (IOException ex) {
            throw writeError("Rotate", ex);
        }
    }


    /**
     * Rotates all the pages of the PDF.
     *
     * @param inputPdfPath the source PDF
     * @param outputPdfPath the stream the result is written to
     * @param rotationAngle the rotation angle in degrees
     * @throws ServiceException if the PDF cannot be read or the result cannot be written
     */
    @Override
    public void rotate(MultipartFile inputPdfPath, OutputStream outputPdfPath, int rotationAngle) {
        ValidatorUtil.validatePageRotation(rotationAngle);
        try (PDDocument document = PdfLoaderUtil.load(inputPdfPath)) {
            for (PDPage page : document.getPages()) {
                page.setRotation(page.getRotation() + rotationAngle);
            }
            document.save(outputPdfPath);
        } catch (IOException ex) {
            throw writeError("Rotate", ex);
        }
    }


    /**
     * Copies a page range into a new PDF.
     *
     * @param inputPdfPath the source PDF
     * @param outputPdfPath the stream the new PDF is written to
     * @param startPage first page to extract (1-based)
     * @param endPage last page to extract (inclusive)
     * @throws ServiceException if the PDF cannot be read, the page range is invalid or the result cannot be written
     */
    @Override
    public void extractPages(MultipartFile inputPdfPath, OutputStream outputPdfPath, int startPage, int endPage) {
        try (PDDocument originalDocument = PdfLoaderUtil.load(inputPdfPath);
                PDDocument newDocument = new PDDocument()) {
            ValidatorUtil.validatePages(startPage, endPage, originalDocument.getNumberOfPages());
            for (int i = startPage - 1; i < endPage; i++) {
                newDocument.addPage(originalDocument.getPage(i));
            }
            newDocument.save(outputPdfPath);
        } catch (IOException ex) {
            throw writeError("ExtractPages", ex);
        }
    }


    /**
     * Merges several PDFs into one with PDFBox's merger utility.
     *
     * @param pdfFiles the PDFs to merge, in order
     * @param outputPdfPath the stream the merged PDF is written to
     * @throws ServiceException if a PDF cannot be read or the merged PDF cannot be written
     */
    @Override
    public void merge(MultipartFile[] pdfFiles, OutputStream outputPdfPath) {
        try {
            PDFMergerUtility pdfMerger = new PDFMergerUtility();
            for (MultipartFile pdfFile : pdfFiles) {
                pdfMerger.addSource(new RandomAccessReadBuffer(pdfFile.getInputStream()));
            }
            pdfMerger.setDestinationStream(outputPdfPath);
            pdfMerger.mergeDocuments(org.apache.pdfbox.io.IOUtils.createMemoryOnlyStreamCache());
        } catch (IOException ex) {
            log.error("Error Merge: ", ex);
            throw new ServiceException(HttpStatus.BAD_REQUEST,
                    "No se pudieron combinar los PDF; verifica que ninguno esté dañado o protegido con contraseña", ex);
        }
    }


    /**
     * Splits the PDF into documents that do not exceed a size, estimating the number of pages per document
     * from the total file size.
     *
     * @param inputPdfPath the PDF to split
     * @param maxSizePerDocument the maximum size of each document in bytes
     * @param out the stream the ZIP archive is written to
     * @throws ServiceException if the PDF cannot be read or a document cannot be written
     */
    @Override
    public void split(MultipartFile inputPdfPath, long maxSizePerDocument, OutputStream out) {
        try (PDDocument document = PdfLoaderUtil.load(inputPdfPath)) {
            long totalFileSize = inputPdfPath.getSize();
            log.debug("Total PDF file size: {} bytes", totalFileSize);
            int totalPages = document.getNumberOfPages();
            int numberOfDocuments = (int) Math.ceil((double) totalFileSize / maxSizePerDocument);
            log.debug("Number of documents needed: {}", numberOfDocuments);
            int pagesPerDocument = (int) Math.ceil((double) totalPages / numberOfDocuments);
            log.debug("Pages per document: {}", pagesPerDocument);
            if (totalFileSize <= maxSizePerDocument) {
                writeSinglePart(inputPdfPath, out);
            } else {
                splitPdf(document, pagesPerDocument, maxSizePerDocument, out);
            }
        } catch (IOException ex) {
            throw writeError("Split", ex);
        }
    }

    /**
     * Splits the PDF into documents and writes each one to the ZIP archive as soon as it is ready. The number of
     * pages is only a first estimate, because pages weigh differently: each document is measured once it is built,
     * and it is rebuilt with fewer pages while it exceeds the limit. A single page that is bigger than the limit is
     * written alone, since it cannot be divided.
     *
     * @param document the PDF to split
     * @param pagesPerDocument the number of pages to try in each document
     * @param maxSizePerDocument the maximum size of each document in bytes
     * @param out the stream the ZIP archive is written to
     * @throws IOException if a document cannot be written
     */
    private void splitPdf(PDDocument document, int pagesPerDocument, long maxSizePerDocument, OutputStream out)
            throws IOException {
        int totalPages = document.getNumberOfPages();
        int documentIndex = 1;

        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            int firstPage = 0;
            while (firstPage < totalPages) {
                int pages = Math.min(pagesPerDocument, totalPages - firstPage);
                byte[] part = extractPages(document, firstPage, pages);
                while (part.length > maxSizePerDocument && pages > 1) {
                    pages /= 2;
                    part = extractPages(document, firstPage, pages);
                }
                if (part.length > maxSizePerDocument) {
                    log.warn("Page {} alone takes {} bytes, more than the limit of {}", firstPage + 1, part.length,
                            maxSizePerDocument);
                }
                writePart(zip, documentIndex, part);
                firstPage += pages;
                documentIndex++;
            }
        }
    }

    /**
     * Builds a PDF with a range of pages of the document.
     *
     * @param document the source PDF
     * @param firstPage index of the first page to copy (0-based)
     * @param pages number of pages to copy
     * @return the bytes of the new PDF
     * @throws IOException if the new PDF cannot be written
     */
    private static byte[] extractPages(PDDocument document, int firstPage, int pages) throws IOException {
        try (PDDocument part = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (int i = firstPage; i < firstPage + pages; i++) {
                part.addPage(document.getPage(i));
            }
            part.save(out);
            return out.toByteArray();
        }
    }

    /**
     * Writes the uploaded PDF as the only document of the ZIP archive, because it already fits in the limit.
     *
     * @param inputPdfPath the uploaded PDF
     * @param out the stream the ZIP archive is written to
     * @throws IOException if the archive cannot be written
     */
    private void writeSinglePart(MultipartFile inputPdfPath, OutputStream out) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            writePart(zip, 1, inputPdfPath.getBytes());
        }
    }

    /**
     * Adds a document to the ZIP archive.
     *
     * @param zip the archive
     * @param index the number of the document, starting at 1
     * @param content the bytes of the document
     * @throws IOException if the entry cannot be written
     */
    private void writePart(ZipOutputStream zip, int index, byte[] content) throws IOException {
        String name = "documento_parte_" + index + ".pdf";
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content);
        zip.closeEntry();
        log.info("Document created: {}", name);
    }


    /**
     * Writes a text watermark on every page.
     *
     * @param inputFile the source PDF
     * @param output the stream the result is written to
     * @param watermarkText the text to write
     * @param rotationAngle the angle of the text in degrees
     * @throws IOException if the result cannot be written
     * @throws ServiceException if the PDF cannot be read
     */
    @Override
    public void watermark(MultipartFile inputFile, OutputStream output, String watermarkText, int rotationAngle)
            throws IOException {
        try (PDDocument document = PdfLoaderUtil.load(inputFile)) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            float widthPerPoint = widthPerPoint(font, watermarkText);
            double radians = Math.toRadians(rotationAngle);

            for (PDPage page : document.getPages()) {
                PDRectangle box = page.getMediaBox();
                float fontSize = fitFontSize(widthPerPoint, box, radians);
                float textWidth = widthPerPoint * fontSize;
                // The text is centered on the page: from the center, go back half of its width along the
                // text direction and half of its height across it.
                float centerX = box.getLowerLeftX() + box.getWidth() / 2;
                float centerY = box.getLowerLeftY() + box.getHeight() / 2;
                float halfHeight = fontSize * WATERMARK_CAP_HEIGHT_RATIO / 2;
                float startX = (float) (centerX - Math.cos(radians) * textWidth / 2 + Math.sin(radians) * halfHeight);
                float startY = (float) (centerY - Math.sin(radians) * textWidth / 2 - Math.cos(radians) * halfHeight);

                try (PDPageContentStream contentStream = new PDPageContentStream(document, page,
                        PDPageContentStream.AppendMode.APPEND, true, true)) {
                    PDExtendedGraphicsState graphicsState = new PDExtendedGraphicsState();
                    graphicsState.setNonStrokingAlphaConstant(0.3f);
                    contentStream.setGraphicsStateParameters(graphicsState);

                    contentStream.beginText();
                    contentStream.setFont(font, fontSize);
                    contentStream.setNonStrokingColor(Color.LIGHT_GRAY);
                    Matrix matrix = Matrix.getRotateInstance(radians, startX, startY);
                    contentStream.setTextMatrix(matrix);
                    contentStream.showText(watermarkText);
                    contentStream.endText();
                }
            }

            document.save(output);
            log.info("Watermark added successfully.");
        }
    }

    /**
     * Gets the width the text takes with a font size of one point.
     *
     * @param font the font of the watermark
     * @param text the watermark text
     * @return the width of the text per point of font size
     * @throws IOException if the font cannot be read
     * @throws ServiceException with status 400 if the font cannot draw some character of the text
     */
    private static float widthPerPoint(PDType1Font font, String text) throws IOException {
        try {
            return font.getStringWidth(text) / FONT_UNITS_PER_POINT;
        } catch (IllegalArgumentException ex) {
            throw new ServiceException(HttpStatus.BAD_REQUEST,
                    "El texto de la marca de agua tiene caracteres que no se pueden dibujar", ex);
        }
    }

    /**
     * Chooses the font size of the watermark: the default one, or a smaller one if the text would not fit on the
     * page in the direction it is written.
     *
     * @param widthPerPoint the width of the text per point of font size
     * @param box the size of the page
     * @param radians the angle of the text
     * @return the font size
     */
    private static float fitFontSize(float widthPerPoint, PDRectangle box, double radians) {
        double cos = Math.abs(Math.cos(radians));
        double sin = Math.abs(Math.sin(radians));
        double available = WATERMARK_FILL_RATIO * Math.min(
                cos < MIN_TRIGONOMETRIC_VALUE ? Double.MAX_VALUE : box.getWidth() / cos,
                sin < MIN_TRIGONOMETRIC_VALUE ? Double.MAX_VALUE : box.getHeight() / sin);
        return (float) Math.max(MIN_WATERMARK_FONT_SIZE,
                Math.min(WATERMARK_FONT_SIZE, available / widthPerPoint));
    }

    /**
     * Logs and wraps a failure while processing or writing a PDF that was read correctly.
     *
     * @param operation the name of the operation, for the log
     * @param cause the original exception
     * @return the exception to throw
     */
    private static ServiceException writeError(String operation, IOException cause) {
        log.error("Error {}: ", operation, cause);
        return new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo generar el PDF", cause);
    }

}
