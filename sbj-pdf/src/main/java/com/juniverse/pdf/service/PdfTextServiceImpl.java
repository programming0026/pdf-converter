package com.juniverse.pdf.service;

import java.io.IOException;

import com.juniverse.pdf.exception.ServiceException;
import com.juniverse.pdf.utils.PdfLoaderUtil;
import com.juniverse.pdf.utils.ValidatorUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpStatus;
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
        try (PDDocument document = PdfLoaderUtil.load(inputPdfPath)) {
            return new PDFTextStripper().getText(document);
        } catch (IOException ex) {
            throw readError(ex);
        }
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
        try (PDDocument document = PdfLoaderUtil.load(inputPdfPath)) {
            int totalPages = document.getNumberOfPages();
            ValidatorUtil.validatePages(startPage, endPage, totalPages);
            PDFTextStripper pdfStripper = new PDFTextStripper();
            pdfStripper.setStartPage(startPage);
            pdfStripper.setEndPage(endPage);
            return pdfStripper.getText(document);
        } catch (IOException ex) {
            throw readError(ex);
        }
    }

    /**
     * Logs and wraps a failure while extracting the text of a PDF that was read correctly.
     *
     * @param cause the original exception
     * @return the exception to throw
     */
    private static ServiceException readError(IOException cause) {
        log.error("Error extracting text: ", cause);
        return new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo extraer el texto del PDF", cause);
    }

}
