package com.juniverse.pdf.service;

import java.io.OutputStream;
import org.springframework.web.multipart.MultipartFile;

/**
 * PDF security: password removal.
 *
 * @author Java Universe
 */
public interface PdfSecurityService {

    /**
     * Removes the password of the PDF.
     *
     * @param inputFile the protected PDF
     * @param outputFile the stream the unprotected PDF is written to
     * @param password the current password
     */
    void removePassword(MultipartFile inputFile, OutputStream outputFile, String password);
}
