package com.juniverse.pdf.service;

import static com.juniverse.pdf.utils.PdfTestUtil.pdfWithLines;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.juniverse.pdf.dto.PdfLineDTO;
import com.juniverse.pdf.dto.TextLineDTO;
import java.io.IOException;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link LineCollectingStripper}.
 *
 * @author Java Universe
 */
class LineCollectingStripperTest {

    private static List<TextLineDTO> collect(byte[] pdf) throws IOException {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            LineCollectingStripper stripper = new LineCollectingStripper();
            stripper.getText(doc);
            return stripper.getLines();
        }
    }

    @Test
    void collectsLinesWithFontSizeAndBoldness() throws IOException {
        List<TextLineDTO> lines = collect(pdfWithLines(new PdfLineDTO[] {
            PdfLineDTO.bold("Big Title", 24, 750),
            PdfLineDTO.body("Plain body line", 700)}));

        assertEquals(2, lines.size());
        TextLineDTO title = lines.get(0);
        assertEquals("Big Title", title.text());
        assertTrue(title.bold());
        assertEquals(24f, title.fontSize(), 0.5f);
        assertEquals(1, title.pageNumber());

        TextLineDTO body = lines.get(1);
        assertEquals("Plain body line", body.text());
        assertFalse(body.bold());
        assertEquals(12f, body.fontSize(), 0.5f);
    }

    @Test
    void recordsThePageNumberOfEachLine() throws IOException {
        List<TextLineDTO> lines = collect(pdfWithLines(
                new PdfLineDTO[] {PdfLineDTO.body("one", 700)},
                new PdfLineDTO[] {PdfLineDTO.body("two", 700)}));

        assertEquals(2, lines.size());
        assertEquals(1, lines.get(0).pageNumber());
        assertEquals(2, lines.get(1).pageNumber());
    }

    @Test
    void marksTheEndOfParagraphs() throws IOException {
        List<TextLineDTO> lines = collect(pdfWithLines(new PdfLineDTO[] {
            PdfLineDTO.body("first paragraph", 700),
            PdfLineDTO.body("second paragraph", 500)}));

        assertTrue(lines.stream().anyMatch(TextLineDTO::paragraphEnd));
    }

    @Test
    void blankPageProducesNoLines() throws IOException {
        assertTrue(collect(pdfWithLines(new PdfLineDTO[0])).isEmpty());
    }

    @Test
    void wordsOfTheSameLineAreSeparatedBySpaces() throws IOException {
        List<TextLineDTO> lines = collect(pdfWithLines(new PdfLineDTO[] {PdfLineDTO.body("several separate words", 700)}));
        assertEquals("several separate words", lines.get(0).text());
    }
}
