package com.juniverse.pdf.service;

import static com.juniverse.pdf.utils.PdfTestUtil.pdfUpload;
import static com.juniverse.pdf.utils.PdfTestUtil.pdfWithPageSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.juniverse.pdf.exception.ServiceException;
import com.juniverse.pdf.utils.TextPositionStripper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/**
 * Tests of where {@link PdfEditServiceImpl} draws the watermark.
 *
 * @author Java Universe
 */
class PdfWatermarkPlacementTest {

    private static final float TOLERANCE = 3f;

    private final PdfEditService edit = new PdfEditServiceImpl();

    private List<TextPosition> watermarkOf(float width, float height, String text, int angle) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        edit.watermark(pdfUpload(pdfWithPageSize(width, height)), out, text, angle);
        try (PDDocument document = Loader.loadPDF(out.toByteArray())) {
            TextPositionStripper stripper = new TextPositionStripper();
            stripper.getText(document);
            return stripper.positions();
        }
    }

    @Test
    void theWatermarkIsCenteredOnPagesOfAnySize() throws IOException {
        for (float[] size : new float[][] {{612, 792}, {1190, 842}, {300, 300}}) {
            List<TextPosition> chars = watermarkOf(size[0], size[1], "DRAFT", 0);

            TextPosition first = chars.get(0);
            TextPosition last = chars.get(chars.size() - 1);
            float centerX = (first.getXDirAdj() + last.getXDirAdj() + last.getWidthDirAdj()) / 2;
            assertEquals(size[0] / 2, centerX, TOLERANCE, "horizontal center of a " + size[0] + "x" + size[1]);
            assertTrue(first.getYDirAdj() > size[1] / 2 && first.getYDirAdj() < size[1] / 2 + first.getFontSize(),
                    "the baseline is just below the vertical center");
        }
    }

    @Test
    void aLongTextIsShrunkToFitOnThePage() throws IOException {
        List<TextPosition> chars = watermarkOf(612, 792, "ESTE ES UN TEXTO DE MARCA DE AGUA MUY LARGO", 0);

        TextPosition first = chars.get(0);
        TextPosition last = chars.get(chars.size() - 1);
        assertTrue(first.getXDirAdj() >= 0, "starts inside the page");
        assertTrue(last.getXDirAdj() + last.getWidthDirAdj() <= 612, "ends inside the page");
        assertTrue(first.getFontSize() < 50, "the font is smaller than the default one");
    }

    @Test
    void aShortTextKeepsTheDefaultFontSize() throws IOException {
        assertEquals(50f, watermarkOf(612, 792, "OK", 0).get(0).getFontSize(), 0.01f);
    }

    @Test
    void aTextThatTheFontCannotDrawIsRejected() throws IOException {
        var upload = pdfUpload(pdfWithPageSize(612, 792));
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        ServiceException ex = assertThrows(ServiceException.class,
                () -> edit.watermark(upload, out, "日本語", 0));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(0, out.size());
    }
}
