package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.FilesDTO;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

import com.juniverse.pdf.exception.ServiceException;
import com.juniverse.pdf.utils.ValidatorUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.fdf.FDFDocument;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState;
import org.apache.pdfbox.util.Matrix;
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
     * @throws ServiceException if the page range is invalid
     */
    @Override
    public void rotate(MultipartFile inputPdfPath, OutputStream outputPdfPath, int rotationAngle, int startPage, int endPage) {
        try (
            PDDocument document = Loader.loadPDF(inputPdfPath.getBytes())) {
            ValidatorUtil.validatePages(startPage, endPage, document.getNumberOfPages());
            for (int i = 0; i < document.getNumberOfPages(); i++) {
                PDPage page = document.getPage(i);
                int currentPage = i + 1;
                int currentRotation = page.getRotation();
                if (currentPage >= startPage && currentPage <= endPage) {
                    page.setRotation(currentRotation + rotationAngle);
                } else {
                    page.setRotation(currentRotation);
                }
            }
            document.save(outputPdfPath);
        } catch (IOException ex) {
            log.error("Error Rotate: ", ex);
        }
    }


    /**
     * Rotates all the pages of the PDF.
     *
     * @param inputPdfPath the source PDF
     * @param outputPdfPath the stream the result is written to
     * @param rotationAngle the rotation angle in degrees
     */
    @Override
    public void rotate(MultipartFile inputPdfPath, OutputStream outputPdfPath, int rotationAngle) {
        try (
            PDDocument document = Loader.loadPDF(inputPdfPath.getBytes())) {
            for (PDPage page : document.getPages()) {
                int currentRotation = page.getRotation();
                page.setRotation(currentRotation + rotationAngle);
            }
            document.save(outputPdfPath);

		} catch (IOException ex) {
            log.error("Error Rotate: ", ex);
        }
    }


    /**
     * Copies a page range into a new PDF.
     *
     * @param inputPdfPath the source PDF
     * @param outputPdfPath the stream the new PDF is written to
     * @param startPage first page to extract (1-based)
     * @param endPage last page to extract (inclusive)
     */
    @Override
    public void extractPages(MultipartFile inputPdfPath, OutputStream outputPdfPath, int startPage, int endPage) {
        PDDocument newDocument;
        try (PDDocument originalDocument = Loader.loadPDF(inputPdfPath.getBytes())) {
            newDocument = new PDDocument();
            int totalPages = originalDocument.getNumberOfPages();
            ValidatorUtil.validatePages(startPage, endPage, totalPages);
            for (int i = startPage - 1; i < endPage; i++) {
                PDPage page = originalDocument.getPage(i);
                newDocument.addPage(page);
            }
            newDocument.save(outputPdfPath);
            newDocument.close();
        } catch (ServiceException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Error-ExtractPages: ", ex);
        }
    }


    /**
     * Merges several PDFs into one with PDFBox's merger utility.
     *
     * @param pdfFiles the PDFs to merge, in order
     * @param outputPdfPath the stream the merged PDF is written to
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
        }
    }


    /**
     * Splits the PDF into documents that do not exceed a size, estimating the number of pages per document from the total file size.
     *
     * @param inputPdfPath the PDF to split
     * @param maxSizePerDocument the maximum size of each document in bytes
     * @return the resulting documents, or an empty list if the PDF cannot be read
     */
    @Override
    public List<FilesDTO> split(MultipartFile inputPdfPath, long maxSizePerDocument) {
        try (PDDocument document = Loader.loadPDF(inputPdfPath.getBytes())) {
            long totalFileSize = inputPdfPath.getSize();
            log.debug("Total PDF file size: {} bytes", totalFileSize);
            int totalPages = document.getNumberOfPages();
            int numberOfDocuments = (int) Math.ceil((double) totalFileSize / maxSizePerDocument);
            log.debug("Number of documents needed: {}", numberOfDocuments);
            int pagesPerDocument = (int) Math.ceil((double) totalPages / numberOfDocuments);
            log.debug("Pages per document: {}", pagesPerDocument);
            return splitPdf(document, pagesPerDocument);
        } catch (IOException ex) {
            log.error("Error: ", ex);
            return Collections.emptyList();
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
            PDDocument newDocument = new PDDocument();

            int startPage = i;
            int endPage = Math.min(i + pagesPerDocument, totalPages);

            for (int j = startPage; j < endPage; j++) {
                PDPage page = document.getPage(j);
                newDocument.addPage(page);
            }

            String outputFileName = "documento_parte_" + documentIndex + ".pdf";
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                newDocument.save(out);
                log.info("Document created: {}", outputFileName);
                newDocument.close();
                byte[] bytes = out.toByteArray();
                pdfs.add(new FilesDTO(outputFileName, Base64.getEncoder().encodeToString(bytes)));
            } catch (IOException ex) {
                log.error("Error: ", ex);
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
     * @throws IOException if the PDF cannot be read or written
     */
    @Override
    public void watermark(MultipartFile inputFile, OutputStream output, String watermarkText, int rotationAngle) throws IOException {
        try (PDDocument document = Loader.loadPDF(inputFile.getBytes())) {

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

}
