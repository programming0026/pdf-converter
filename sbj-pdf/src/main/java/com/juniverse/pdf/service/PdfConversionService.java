package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.FilesDTO;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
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
     * Converts each page of the PDF into an image.
     *
     * @param inputFile the PDF to convert
     * @param dpi the resolution of the images
     * @return one image file per page
     * @throws IOException if the PDF cannot be read
     */
    List<FilesDTO> pdfToImage(MultipartFile inputFile, int dpi) throws IOException;
}
