package com.juniverse.pdf.service;

import java.io.IOException;
import java.io.OutputStream;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Implementación de {@link PdfSecurityService} con Apache PDFBox.
 */
@Slf4j
@Service
public class PdfSecurityServiceImpl implements PdfSecurityService {

    @Override
    public void removePassword(MultipartFile inputFile, OutputStream outputFile, String password) {
        try (PDDocument document = Loader.loadPDF(inputFile.getBytes(), password)) {
            if (document.isEncrypted()) {
                document.setAllSecurityToBeRemoved(true);
            }
            document.save(outputFile);
            log.info("PDF guardado sin contraseña");
        } catch (IOException ex) {
            log.error("Error: ", ex);
        }
    }

}
