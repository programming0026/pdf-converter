package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.FilesDTO;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import com.juniverse.pdf.exception.ServiceException;
import com.juniverse.pdf.utils.PdfLoaderUtil;
import com.juniverse.pdf.utils.ValidatorUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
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
     * @return the resulting documents
     * @throws ServiceException if the PDF cannot be read or a document cannot be written
     */
    @Override
    public List<FilesDTO> split(MultipartFile inputPdfPath, long maxSizePerDocument) {
        try (PDDocument document = PdfLoaderUtil.load(inputPdfPath)) {
            long totalFileSize = inputPdfPath.getSize();
            log.debug("Total PDF file size: {} bytes", totalFileSize);
            int totalPages = document.getNumberOfPages();
            int numberOfDocuments = (int) Math.ceil((double) totalFileSize / maxSizePerDocument);
            log.debug("Number of documents needed: {}", numberOfDocuments);
            int pagesPerDocument = (int) Math.ceil((double) totalPages / numberOfDocuments);
            log.debug("Pages per document: {}", pagesPerDocument);
            return splitPdf(document, pagesPerDocument);
        } catch (IOException ex) {
            throw writeError("Split", ex);
        }
    }

    /**
     * Splits the PDF into documents with a fixed number of pages.
     *
     * @param document the PDF to split
     * @param pagesPerDocument the maximum number of pages in each document
     * @return the resulting documents
     * @throws IOException if a document cannot be written
     */
    private List<FilesDTO> splitPdf(PDDocument document, int pagesPerDocument) throws IOException {
        int totalPages = document.getNumberOfPages();
        int documentIndex = 1;

        List<FilesDTO> pdfs = new ArrayList<>();
        for (int i = 0; i < totalPages; i += pagesPerDocument) {
            int endPage = Math.min(i + pagesPerDocument, totalPages);
            String outputFileName = "documento_parte_" + documentIndex + ".pdf";

            try (PDDocument newDocument = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                for (int j = i; j < endPage; j++) {
                    newDocument.addPage(document.getPage(j));
                }
                newDocument.save(out);
                log.info("Document created: {}", outputFileName);
                pdfs.add(new FilesDTO(outputFileName, Base64.getEncoder().encodeToString(out.toByteArray())));
            }

            documentIndex++;
        }

        return pdfs;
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

            for (PDPage page : document.getPages()) {
                try (PDPageContentStream contentStream = new PDPageContentStream(document, page,
                        PDPageContentStream.AppendMode.APPEND, true, true)) {
                    PDExtendedGraphicsState graphicsState = new PDExtendedGraphicsState();
                    graphicsState.setNonStrokingAlphaConstant(0.3f);
                    contentStream.setGraphicsStateParameters(graphicsState);

                    contentStream.beginText();
                    contentStream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 50);
                    contentStream.setNonStrokingColor(Color.LIGHT_GRAY);
                    Matrix matrix = Matrix.getRotateInstance(Math.toRadians(rotationAngle), 300, 400);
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
