package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.HeavyWorkPropertiesDTO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;

import com.juniverse.pdf.exception.ServiceException;
import com.juniverse.pdf.utils.PdfLoaderUtil;
import com.juniverse.pdf.utils.ValidatorUtil;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.tools.imageio.ImageIOUtil;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Implementation of {@link PdfConversionService} using Apache PDFBox.
 *
 * @author Java Universe
 */
@Slf4j
@Service
@AllArgsConstructor
public class PdfConversionServiceImpl implements PdfConversionService {

    /** The limits of the heavy operations, among them the maximum number of pages. */
    private final HeavyWorkPropertiesDTO heavyWork;

    /**
     * Creates a one-page PDF containing the image.
     *
     * @param inputPdfPath the image to convert
     * @param outputPdfPath the stream the PDF is written to
     * @throws ServiceException if the image is invalid or the PDF cannot be written
     */
    @Override
    public void imageToPdf(MultipartFile inputPdfPath, OutputStream outputPdfPath) {
        try (
            PDDocument document = new PDDocument()) {
            BufferedImage image = ImageIO.read(inputPdfPath.getInputStream());
            ValidatorUtil.validateImage(image);

            int width = image.getWidth();
            int height = image.getHeight();
            PDRectangle rectA4;

            if (width > height) {
                rectA4 = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
            } else {
                rectA4 = new PDRectangle(PDRectangle.A4.getWidth(), PDRectangle.A4.getHeight());
            }

            PDPage page = new PDPage(rectA4);
            document.addPage(page);
            PDImageXObject pdImage = PDImageXObject.createFromByteArray(
                    document, inputPdfPath.getBytes(), inputPdfPath.getName());
            float imageWidth = (float) pdImage.getWidth();
            float imageHeight = (float) pdImage.getHeight();

            PDRectangle pageSize = rectA4;
            float pageWidth = pageSize.getWidth();
            float pageHeight = pageSize.getHeight();

            float scale = Math.min(pageWidth / imageWidth, pageHeight / imageHeight);

            float scaledWidth = imageWidth * scale;
            float scaledHeight = imageHeight * scale;

            float xPosition = (pageWidth - scaledWidth) / 2;
            float yPosition = (pageHeight - scaledHeight) / 2;

            try (
                PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
                contentStream.drawImage(pdImage, xPosition, yPosition, scaledWidth, scaledHeight);
            }
            document.save(outputPdfPath);
        } catch (IOException ex) {
            log.error("Error converting the image: ", ex);
            throw new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo convertir la imagen a PDF", ex);
        }
    }

    /**
     * Renders each page as a JPEG and writes it to a ZIP archive as soon as it is ready.
     *
     * @param inputFile the PDF to convert
     * @param dpi the resolution of the images
     * @param out the stream the ZIP archive is written to
     * @throws IOException if a page cannot be rendered or the archive cannot be written
     * @throws ServiceException if the PDF is damaged, protected or has more pages than the limit
     */
    @Override
    public void pdfToImage(MultipartFile inputFile, int dpi, OutputStream out) throws IOException {
        String extension = "jpg";
        try (PDDocument document = PdfLoaderUtil.load(inputFile)) {
            ValidatorUtil.validatePageCount(document, heavyWork.maxPages());
            PDFRenderer pdfRenderer = new PDFRenderer(document);
            try (ZipOutputStream zip = new ZipOutputStream(out)) {
                for (int page = 0; page < document.getNumberOfPages(); ++page) {
                    BufferedImage bim = pdfRenderer.renderImageWithDPI(page, (float) dpi, ImageType.RGB);
                    try (ByteArrayOutputStream image = new ByteArrayOutputStream()) {
                        ImageIOUtil.writeImage(bim, extension, image, dpi);
                        String fileName = String.format("%s_image-%d.%s",
                                inputFile.getOriginalFilename(), page + 1, extension);
                        zip.putNextEntry(new ZipEntry(fileName));
                        image.writeTo(zip);
                        zip.closeEntry();
                    } finally {
                        bim.flush();
                    }
                }
            }
        }
    }

}
