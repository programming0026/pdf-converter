package com.juniverse.pdf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.juniverse.pdf.dto.OcrPropertiesDTO;
import com.juniverse.pdf.dto.TextLineDTO;
import com.juniverse.pdf.enums.OcrMode;
import com.juniverse.pdf.exception.ServiceException;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.Word;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedConstruction;
import org.springframework.http.HttpStatus;

/**
 * Tests of {@link OcrEngineImpl}. Tesseract is replaced with {@code mockConstruction}, so no native library is needed.
 *
 * @author Java Universe
 */
class OcrEngineImplTest {

    private static final BufferedImage IMAGE = new BufferedImage(10, 10, BufferedImage.TYPE_BYTE_GRAY);

    @TempDir
    private Path tessdata;

    private OcrEngineImpl engine() {
        return new OcrEngineImpl(new OcrPropertiesDTO(OcrMode.AUTO, tessdata.toString(), "eng", 72, 20, 50f));
    }

    private static Word word(String text, float confidence, int y, int height) {
        return new Word(text, confidence, new Rectangle(0, y, 100, height));
    }

    private List<TextLineDTO> recognizeWith(List<Word> words) {
        try (MockedConstruction<Tesseract> ignored = mockConstruction(Tesseract.class,
                (mock, context) -> when(mock.getWords(any(BufferedImage.class), anyInt())).thenReturn(words))) {
            return engine().recognize(IMAGE, 3, "eng", 72);
        }
    }

    @Test
    void dropsBlankNullAndLowConfidenceLines() {
        List<TextLineDTO> lines = recognizeWith(List.of(
                word("kept", 90f, 0, 20),
                word("   ", 90f, 30, 20),
                word(null, 90f, 60, 20),
                word("noisy", 10f, 90, 20)));

        assertEquals(1, lines.size());
        assertEquals("kept", lines.get(0).text());
        assertEquals(3, lines.get(0).pageNumber());
        assertFalse(lines.get(0).bold());
    }

    @Test
    void computesFontSizeFromTheLineHeightAndDpi() {
        // 100 px at 72 dpi = 100 pt, times the 0.75 line-box factor
        assertEquals(75f, recognizeWith(List.of(word("text", 90f, 0, 100))).get(0).fontSize(), 0.01f);
    }

    @Test
    void marksParagraphEndOnLargeGapsAndOnTheLastLine() {
        List<TextLineDTO> lines = recognizeWith(List.of(
                word("a", 90f, 0, 20),
                word("b", 90f, 22, 20),
                word("c", 90f, 102, 20),
                word("d", 90f, 50, 20)));

        assertFalse(lines.get(0).paragraphEnd());
        assertTrue(lines.get(1).paragraphEnd());
        assertTrue(lines.get(2).paragraphEnd());
        assertTrue(lines.get(3).paragraphEnd());
    }

    @Test
    void stripsTheTextOfEachLine() {
        assertEquals("padded", recognizeWith(List.of(word("  padded  ", 90f, 0, 20))).get(0).text());
    }

    @Test
    void configuresTesseractWithLanguageAndDpi() {
        try (MockedConstruction<Tesseract> constructed = mockConstruction(Tesseract.class,
                (mock, context) -> when(mock.getWords(any(BufferedImage.class), anyInt())).thenReturn(List.of()))) {
            engine().recognize(IMAGE, 1, "spa+eng", 300);

            Tesseract tesseract = constructed.constructed().get(0);
            verify(tesseract).setLanguage("spa+eng");
            verify(tesseract).setVariable("user_defined_dpi", "300");
            verify(tesseract).setDatapath(tessdata.toAbsolutePath().normalize().toString());
        }
    }

    @Test
    void missingNativeLibraryBecomesAServiceException() {
        try (MockedConstruction<Tesseract> ignored = mockConstruction(Tesseract.class,
                (mock, context) -> when(mock.getWords(any(BufferedImage.class), anyInt())).thenThrow(new UnsatisfiedLinkError("libtesseract")))) {
            ServiceException ex = assertThrows(ServiceException.class, () -> engine().recognize(IMAGE, 1, "eng", 72));
            assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, ex.getStatusCode());
        }
        try (MockedConstruction<Tesseract> ignored = mockConstruction(Tesseract.class,
                (mock, context) -> when(mock.getWords(any(BufferedImage.class), anyInt())).thenThrow(new NoClassDefFoundError("jna")))) {
            assertThrows(ServiceException.class, () -> engine().recognize(IMAGE, 1, "eng", 72));
        }
    }

    @Test
    void missingTessdataFolderBecomesAServiceException() {
        OcrEngineImpl missing = new OcrEngineImpl(
                new OcrPropertiesDTO(OcrMode.AUTO, "does/not/exist", "eng", 72, 20, 50f));

        try (MockedConstruction<Tesseract> ignored = mockConstruction(Tesseract.class)) {
            ServiceException ex = assertThrows(ServiceException.class, () -> missing.recognize(IMAGE, 1, "eng", 72));
            assertTrue(ex.getMessage().contains("tessdata"));
        }
    }
}
