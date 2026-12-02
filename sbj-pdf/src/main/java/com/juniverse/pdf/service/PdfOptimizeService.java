package com.juniverse.pdf.service;

import java.io.OutputStream;
import org.springframework.web.multipart.MultipartFile;

/**
 * PDF optimization: compression.
 *
 * @author Java Universe
 */
public interface PdfOptimizeService {

    /**
     * Compresses the PDF.
     *
     * @param inputFile the PDF to compress
     * @param outputFile the stream the compressed PDF is written to
     */
    void compress(MultipartFile inputFile, OutputStream outputFile);
}
