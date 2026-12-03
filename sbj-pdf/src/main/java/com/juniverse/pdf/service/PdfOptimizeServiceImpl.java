package com.juniverse.pdf.service;

import com.juniverse.pdf.exception.ServiceException;
import com.juniverse.pdf.utils.PdfLoaderUtil;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import javax.imageio.ImageIO;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPageTree;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Implementation of {@link PdfOptimizeService} using Apache PDFBox.
 *
 * @author Java Universe
 */
@Slf4j
@Service
public class PdfOptimizeServiceImpl implements PdfOptimizeService {

    /**
     * Compresses the PDF.
     *
     * @param inputFile the PDF to compress
     * @param outputFile the stream the compressed PDF is written to
     * @throws ServiceException if the PDF cannot be read or the result cannot be written
     */
    @Override
    public void compress(MultipartFile inputFile, OutputStream outputFile) {
        try (PDDocument document = PdfLoaderUtil.load(inputFile)) {
            PDPageTree pages = document.getDocumentCatalog().getPages();
            for (var page : pages) {
                PDResources resources = page.getResources();
                Iterable<COSName> xObjectNames = resources.getXObjectNames();
                for (var name : xObjectNames) {
                    if (page.getResources().isImageXObject(name)) {
                        PDImageXObject imageXObject = (PDImageXObject) page.getResources().getXObject(name);
                        BufferedImage bufferedImage = imageXObject.getImage();
                        BufferedImage compressedImage = new BufferedImage(
                                bufferedImage.getWidth(), bufferedImage.getHeight(), BufferedImage.TYPE_INT_RGB);
                        compressedImage.getGraphics().drawImage(bufferedImage, 0, 0, null);
                        ByteArrayOutputStream compressedImageFile = new ByteArrayOutputStream();
                        ImageIO.write(compressedImage, "jpg", compressedImageFile);
                        PDImageXObject newImageXObject = PDImageXObject.createFromByteArray(
                                document, compressedImageFile.toByteArray(), inputFile.getName());
                        resources.put(name, newImageXObject);
                    }
                }
            }
            document.save(outputFile);
            log.info("Compressed PDF saved");
        } catch (IOException ex) {
            log.error("Error compressing PDF: ", ex);
            throw new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo comprimir el PDF", ex);
        }
    }

}
