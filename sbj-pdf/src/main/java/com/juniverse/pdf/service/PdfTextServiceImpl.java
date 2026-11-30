package com.juniverse.pdf.service;

import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Implementación de {@link PdfTextService} con Apache PDFBox.
 */
@Slf4j
@Service
public class PdfTextServiceImpl implements PdfTextService {

    @Override
    public String extractText(MultipartFile inputPdfPath) {
        String text = "";
        try (
                PDDocument document = Loader.loadPDF(inputPdfPath.getBytes())) {
            PDFTextStripper pdfStripper = new PDFTextStripper();
            // Extraer el texto del PDF
            text = pdfStripper.getText(document);
            log.debug("Text: {}", text);
        } catch (IOException ex) {
            log.error("Error: ", ex);
        }
        return text;
    }


    @Override
    public String extractText(MultipartFile inputPdfPath, int startPage, int endPage) {
        String text = "";
        try (PDDocument document = Loader.loadPDF(inputPdfPath.getBytes())) {
            int totalPages = document.getNumberOfPages();
            if (startPage < 1 || endPage > totalPages || startPage > endPage) {
                throw new IllegalArgumentException("Invalid page range.");
            }
            PDFTextStripper pdfStripper = new PDFTextStripper();
            pdfStripper.setStartPage(startPage);
            pdfStripper.setEndPage(endPage);
            text = pdfStripper.getText(document);
        } catch (IOException ex) {
            log.error("Error: ", ex);
        }
        return text;
    }

}
