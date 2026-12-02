package com.juniverse.pdf.service;

import java.io.IOException;
import java.io.OutputStream;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Implementation of {@link PdfSecurityService} using Apache PDFBox.
 *
 * @author Java Universe
 */
@Slf4j
@Service
public class PdfSecurityServiceImpl implements PdfSecurityService {

    /**
     * Opens the PDF with the password and saves it without protection.
     *
     * @param inputFile the protected PDF
     * @param outputFile the stream the unprotected PDF is written to
     * @param password the current password
     */
    @Override
    public void removePassword(MultipartFile inputFile, OutputStream outputFile, String password) {
        try (PDDocument document = Loader.loadPDF(inputFile.getBytes(), password)) {
            if (document.isEncrypted()) {
                document.setAllSecurityToBeRemoved(true);
            }
            document.save(outputFile);
            log.info("PDF saved without password");
        } catch (IOException ex) {
            log.error("Error: ", ex);
        }
    }

}
