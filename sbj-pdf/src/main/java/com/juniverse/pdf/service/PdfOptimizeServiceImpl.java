package com.juniverse.pdf.service;

import com.juniverse.pdf.exception.ServiceException;
import com.juniverse.pdf.utils.PdfLoaderUtil;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import javax.imageio.ImageIO;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.cos.COSDictionary;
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
     * Compresses the PDF by re-encoding its images as JPEG. An image is only replaced when the result is smaller
     * than the original, and images with transparency or masks are left as they are, because JPEG cannot keep them.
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
                if (resources == null) {
                    continue;
                }
                Iterable<COSName> xObjectNames = resources.getXObjectNames();
                for (var name : xObjectNames) {
                    if (resources.isImageXObject(name)) {
                        recompress(document, resources, name);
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

    /**
     * Replaces an image of the page resources with its JPEG version, if it can be recompressed and the result is
     * smaller.
     *
     * @param document the document the image belongs to
     * @param resources the resources of the page
     * @param name the name of the image in the resources
     * @throws IOException if the image cannot be read or encoded
     */
    private static void recompress(PDDocument document, PDResources resources, COSName name) throws IOException {
        PDImageXObject image = (PDImageXObject) resources.getXObject(name);
        if (!canBeRecompressed(image)) {
            return;
        }
        byte[] jpeg = toJpeg(image.getImage());
        if (jpeg.length < image.getCOSObject().getLength()) {
            resources.put(name, PDImageXObject.createFromByteArray(document, jpeg, name.getName()));
        }
    }

    /**
     * Tells whether an image can become a JPEG without changing how the page looks.
     *
     * @param image the image
     * @return false for stencils and images with a mask or soft mask (transparency)
     */
    private static boolean canBeRecompressed(PDImageXObject image) {
        COSDictionary dictionary = image.getCOSObject();
        return !image.isStencil() && !dictionary.containsKey(COSName.MASK) && !dictionary.containsKey(COSName.SMASK);
    }

    /**
     * Encodes an image as an RGB JPEG.
     *
     * @param source the image
     * @return the bytes of the JPEG file
     * @throws IOException if the image cannot be encoded
     */
    private static byte[] toJpeg(BufferedImage source) throws IOException {
        BufferedImage rgb = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = rgb.createGraphics();
        try {
            graphics.drawImage(source, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        try (ByteArrayOutputStream jpeg = new ByteArrayOutputStream()) {
            ImageIO.write(rgb, "jpg", jpeg);
            return jpeg.toByteArray();
        }
    }

}
