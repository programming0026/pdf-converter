package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.FilesDTO;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

import com.juniverse.pdf.utils.ValidatorUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.fdf.FDFDocument;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState;
import org.apache.pdfbox.util.Matrix;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Implementación de {@link PdfEditService} con Apache PDFBox.
 */
@Slf4j
@Service
public class PdfEditServiceImpl implements PdfEditService {

    @Override
    public void rotate(MultipartFile inputPdfPath, OutputStream outputPdfPath, int rotationAngle, int startPage, int endPage) {
        try (
            PDDocument document = Loader.loadPDF(inputPdfPath.getBytes())) {
            for (int i = 0; i < document.getNumberOfPages(); i++) {
                PDPage page = document.getPage(i);
                int currentPage = i + 1;
                int currentRotation = page.getRotation();
                if (currentPage >= startPage && currentPage <= endPage) {
                    page.setRotation(currentRotation + rotationAngle);
                } else {
                    page.setRotation(currentRotation);
                }
            }
            document.save(outputPdfPath);
        } catch (IOException ex) {
            log.error("Error Rotate: ", ex);
        }
    }


    @Override
    public void rotate(MultipartFile inputPdfPath, OutputStream outputPdfPath, int rotationAngle) {
        try (
            PDDocument document = Loader.loadPDF(inputPdfPath.getBytes())) {
            for (PDPage page : document.getPages()) {
                int currentRotation = page.getRotation();
                page.setRotation(currentRotation + rotationAngle);
            }
            document.save(outputPdfPath);

		} catch (IOException ex) {
            log.error("Error Rotate: ", ex);
        }
    }


    @Override
    public void extractPages(MultipartFile inputPdfPath, OutputStream outputPdfPath, int startPage, int endPage) {
        PDDocument newDocument;
        try (PDDocument originalDocument = Loader.loadPDF(inputPdfPath.getBytes())) {
            newDocument = new PDDocument();
            int totalPages = originalDocument.getNumberOfPages();
            ValidatorUtil.validatePages(startPage, endPage, totalPages);
            for (int i = startPage - 1; i < endPage; i++) {
                PDPage page = originalDocument.getPage(i);
                newDocument.addPage(page);
            }
            newDocument.save(outputPdfPath);
            newDocument.close();
        } catch (Exception ex) {
            log.error("Error-ExtractPages: ", ex);
        }
    }


    @Override
    public void merge(MultipartFile[] pdfFiles, OutputStream outputPdfPath) {
        try {
            PDFMergerUtility pdfMerger = new PDFMergerUtility();
            for (MultipartFile pdfFile : pdfFiles) {
                pdfMerger.addSource(new RandomAccessReadBuffer(pdfFile.getInputStream()));
            }
            pdfMerger.setDestinationStream(outputPdfPath);
            pdfMerger.mergeDocuments(org.apache.pdfbox.io.IOUtils.createMemoryOnlyStreamCache());
        } catch (IOException ex) {
            log.error("Error Merge: ", ex);
        }
    }


    @Override
    public List<FilesDTO> split(MultipartFile inputPdfPath, long maxSizePerDocument) {
        try (PDDocument document = Loader.loadPDF(inputPdfPath.getBytes())) {
            long totalFileSize = inputPdfPath.getSize();
            log.debug("Tamaño total del archivo PDF: {} bytes", totalFileSize);
            int totalPages = document.getNumberOfPages();
            int numberOfDocuments = (int) Math.ceil((double) totalFileSize / maxSizePerDocument);
            log.debug("Número de documentos necesarios: {}", numberOfDocuments);
            int pagesPerDocument = (int) Math.ceil((double) totalPages / numberOfDocuments);
            log.debug("Páginas por documento: {}", pagesPerDocument);
            return splitPdf(document, pagesPerDocument);
        } catch (IOException ex) {
            log.error("Error: ", ex);
            return Collections.emptyList();
        }
    }

    // Función para dividir el PDF en documentos con un número específico de páginas
    private List<FilesDTO> splitPdf(PDDocument document, int pagesPerDocument) throws IOException {
        int totalPages = document.getNumberOfPages();
        int documentIndex = 1;

        List<FilesDTO> pdfs = new ArrayList<>();
        for (int i = 0; i < totalPages; i += pagesPerDocument) {
            PDDocument newDocument = new PDDocument();

            int startPage = i;
            int endPage = Math.min(i + pagesPerDocument, totalPages);

            for (int j = startPage; j < endPage; j++) {
                PDPage page = document.getPage(j);
                newDocument.addPage(page);
            }

            String outputFileName = "documento_parte_" + documentIndex + ".pdf";
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                newDocument.save(out);
                log.info("Documento creado: {}", outputFileName);
                newDocument.close();
                byte[] bytes = out.toByteArray();
                pdfs.add(new FilesDTO(outputFileName, Base64.getEncoder().encodeToString(bytes)));
            } catch (IOException ex) {
                log.error("Error: ", ex);
            }

            documentIndex++;
        }

        return pdfs;
    }


    @Override
    public void watermark(MultipartFile inputFile, OutputStream output, String watermarkText, int rotationAngle) throws IOException {
        try (PDDocument document = Loader.loadPDF(inputFile.getBytes())) {

            for (PDPage page : document.getPages()) {
                try (PDPageContentStream contentStream = new PDPageContentStream(document, page,
                        PDPageContentStream.AppendMode.APPEND, true, true)) {
                    PDExtendedGraphicsState graphicsState = new PDExtendedGraphicsState();
                    graphicsState.setNonStrokingAlphaConstant(0.3f);
                    contentStream.setGraphicsStateParameters(graphicsState);

                    contentStream.beginText();
                    contentStream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), 50);
                    contentStream.setNonStrokingColor(Color.LIGHT_GRAY);
                    Matrix matrix = Matrix.getRotateInstance(Math.toRadians(rotationAngle), 300, 400);
                    contentStream.setTextMatrix(matrix);
                    contentStream.showText(watermarkText);
                    contentStream.endText();
                }
            }

            document.save(output);
            log.info("Marca de agua añadida correctamente.");
        }
    }

}
