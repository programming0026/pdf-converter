package com.juniverse.pdf.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * Text extraction from a PDF.
 *
 * @author Java Universe
 */
public interface PdfTextService {

    /**
     * Extracts the text of the whole PDF.
     *
     * @param inputPdfPath the PDF to read
     * @return the extracted text
     */
    String extractText(MultipartFile inputPdfPath);

    /**
     * Extracts the text of a page range.
     *
     * @param inputPdfPath the PDF to read
     * @param startPage first page to read (1-based)
     * @param endPage last page to read (inclusive)
     * @return the extracted text
     */
    String extractText(MultipartFile inputPdfPath, int startPage, int endPage);
}
