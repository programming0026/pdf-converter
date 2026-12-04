package com.juniverse.pdf.service;

import java.io.IOException;
import java.io.OutputStream;
import org.springframework.web.multipart.MultipartFile;

/**
 * Conversion between PDF and images.
 *
 * @author Java Universe
 */
public interface PdfConversionService {

    /**
     * Converts an image into a PDF.
     *
     * @param inputPdfPath the image to convert
     * @param outputPdfPath the stream the PDF is written to
     */
    void imageToPdf(MultipartFile inputPdfPath, OutputStream outputPdfPath);

    /**
     * Converts each page of the PDF into an image and writes them to a ZIP archive page by page, so only one page is
     * in memory at a time.
     *
     * @param inputFile the PDF to convert
     * @param dpi the resolution of the images
     * @param out the stream the ZIP archive is written to
     * @throws IOException if the PDF cannot be rendered or the archive cannot be written
     */
    void pdfToImage(MultipartFile inputFile, int dpi, OutputStream out) throws IOException;
}
