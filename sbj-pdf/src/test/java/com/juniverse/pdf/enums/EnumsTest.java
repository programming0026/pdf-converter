package com.juniverse.pdf.enums;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests of the enums.
 *
 * @author Java Universe
 */
class EnumsTest {

    @Test
    void anglesExposeTheirDegrees() {
        assertEquals(45, Angles.DEGREE_45.getDegree());
        assertEquals(90, Angles.DEGREE_90.getDegree());
        assertEquals(180, Angles.DEGREE_180.getDegree());
        assertEquals(270, Angles.DEGREE_270.getDegree());
        assertEquals(360, Angles.DEGREE_360.getDegree());
        assertEquals(Angles.DEGREE_90, Angles.valueOf("DEGREE_90"));
    }

    @Test
    void languagesExposeTheirTesseractCode() {
        assertEquals("spa", OcrLanguage.SPANISH.getCode());
        assertEquals("eng", OcrLanguage.ENGLISH.getCode());
    }

    @Test
    void toTesseractCodeJoinsDistinctLanguages() {
        assertEquals("spa+eng", OcrLanguage.toTesseractCode(List.of(OcrLanguage.SPANISH, OcrLanguage.ENGLISH)));
        assertEquals("eng", OcrLanguage.toTesseractCode(List.of(OcrLanguage.ENGLISH, OcrLanguage.ENGLISH)));
    }

    @Test
    void toTesseractCodeReturnsNullWithoutLanguages() {
        assertNull(OcrLanguage.toTesseractCode(null));
        assertNull(OcrLanguage.toTesseractCode(List.of()));
    }

    @Test
    void ocrModeHasThreeValues() {
        assertEquals(3, OcrMode.values().length);
        assertEquals(OcrMode.NEVER, OcrMode.valueOf("NEVER"));
    }
}
