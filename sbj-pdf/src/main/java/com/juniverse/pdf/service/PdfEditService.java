package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.FilesDTO;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

/**
 * Operations that change the structure or content of a PDF: rotate, extract pages, merge, split and watermark.
 *
 * @author Java Universe
 */
public interface PdfEditService {

    /**
     * Rotates the pages in the given range (the first page is 1).
     *
     * @param inputPdfPath the source PDF
     * @param outputPdfPath the stream the result is written to
     * @param rotationAngle the rotation angle in degrees
     * @param startPage first page to rotate
     * @param endPage last page to rotate (inclusive)
     */
    void rotate(MultipartFile inputPdfPath, OutputStream outputPdfPath, int rotationAngle, int startPage, int endPage);

    /**
     * Rotates all the pages.
     *
     * @param inputPdfPath the source PDF
     * @param outputPdfPath the stream the result is written to
     * @param rotationAngle the rotation angle in degrees
     */
    void rotate(MultipartFile inputPdfPath, OutputStream outputPdfPath, int rotationAngle);

    /**
     * Extracts a page range into a new PDF.
     *
     * @param inputPdfPath the source PDF
     * @param outputPdfPath the stream the new PDF is written to
     * @param startPage first page to extract (1-based)
     * @param endPage last page to extract (inclusive)
     */
    void extractPages(MultipartFile inputPdfPath, OutputStream outputPdfPath, int startPage, int endPage);

    /**
     * Merges several PDFs into one.
     *
     * @param pdfFiles the PDFs to merge, in order
     * @param outputPdfPath the stream the merged PDF is written to
     */
    void merge(MultipartFile[] pdfFiles, OutputStream outputPdfPath);

    /**
     * Splits the PDF into documents that do not exceed a size.
     *
     * @param inputPdfPath the PDF to split
     * @param maxSizePerDocument the maximum size of each document in bytes
     * @return the resulting documents
     */
    List<FilesDTO> split(MultipartFile inputPdfPath, long maxSizePerDocument);

    /**
     * Writes a text watermark on every page.
     *
     * @param inputFile the source PDF
     * @param output the stream the result is written to
     * @param watermarkText the text to write
     * @param rotationAngle the angle of the text in degrees
     * @throws IOException if the PDF cannot be read or written
     */
    void watermark(MultipartFile inputFile, OutputStream output, String watermarkText, int rotationAngle)
            throws IOException;
}
