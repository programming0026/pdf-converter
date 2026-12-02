package com.juniverse.pdf.service;

import java.io.IOException;

import com.juniverse.pdf.utils.ValidatorUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Implementation of {@link PdfTextService} using Apache PDFBox.
 *
 * @author Java Universe
 */
@Slf4j
@Service
public class PdfTextServiceImpl implements PdfTextService {

    /**
     * Extracts the text of the whole PDF with PDFBox.
     *
     * @param inputPdfPath the PDF to read
     * @return the extracted text
     */
    @Override
    public String extractText(MultipartFile inputPdfPath) {
        String text = "";
        try (PDDocument document = Loader.loadPDF(inputPdfPath.getBytes())) {
            PDFTextStripper pdfStripper = new PDFTextStripper();
            text = pdfStripper.getText(document);
            log.debug("Text: {}", text);
        } catch (IOException ex) {
            log.error("Error: ", ex);
        }
        return text;
    }


    /**
     * Extracts the text of a page range with PDFBox.
     *
     * @param inputPdfPath the PDF to read
     * @param startPage first page to read (1-based)
     * @param endPage last page to read (inclusive)
     * @return the extracted text
     */
    @Override
    public String extractText(MultipartFile inputPdfPath, int startPage, int endPage) {
        String text = "";
        try (PDDocument document = Loader.loadPDF(inputPdfPath.getBytes())) {
            int totalPages = document.getNumberOfPages();
            ValidatorUtil.validatePages(startPage,endPage,totalPages);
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
