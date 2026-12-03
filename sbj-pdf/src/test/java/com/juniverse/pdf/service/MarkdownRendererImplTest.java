package com.juniverse.pdf.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.TextLineDTO;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests of {@link MarkdownRendererImpl}.
 *
 * @author Java Universe
 */
class MarkdownRendererImplTest {

    private final MarkdownRenderer renderer = new MarkdownRendererImpl();
    private final ConversionOptionsDTO defaults = new ConversionOptionsDTO(false, true, null, null);

    private static TextLineDTO line(String text, float size, boolean bold, int page, boolean paragraphEnd) {
        return new TextLineDTO(text, size, bold, page, paragraphEnd);
    }

    private static TextLineDTO body(String text) {
        return line(text, 12f, false, 1, false);
    }

    @Test
    void emptyInputProducesOnlyALineBreak() {
        assertEquals("\n", renderer.render(List.of(), defaults));
    }

    @Test
    void blankLinesAreIgnored() {
        String md = renderer.render(List.of(body("   "), body("hello")), defaults);
        assertEquals("hello\n", md);
    }

    @Test
    void detectsHeadingLevelsFromFontSizeRatio() {
        String md = renderer.render(List.of(
                line("Level one", 20f, false, 1, false),
                line("Level two", 17f, false, 1, false),
                line("Level three", 14f, false, 1, false),
                body("Some body text that dominates the page and sets the body size."),
                body("More body text to make the body size the most frequent one.")), defaults);
        assertTrue(md.contains("# Level one\n"));
        assertTrue(md.contains("## Level two\n"));
        assertTrue(md.contains("### Level three\n"));
    }

    @Test
    void shortBoldLineIsALevelFourHeading() {
        String md = renderer.render(List.of(
                line("Bold title", 12f, true, 1, false),
                body("Normal text follows here and it is long enough to be the body.")), defaults);
        assertTrue(md.startsWith("#### Bold title\n"));
    }

    @Test
    void boldLineEndingInPunctuationIsNotAHeading() {
        String md = renderer.render(List.of(
                line("Bold sentence.", 12f, true, 1, false),
                line("Bold clause,", 12f, true, 1, true)), defaults);
        assertFalse(md.contains("#"));
    }

    @Test
    void longLineIsNeverAHeading() {
        String longText = "x".repeat(130);
        String md = renderer.render(List.of(line(longText, 30f, true, 1, true), body("short")), defaults);
        assertFalse(md.contains("#"));
    }

    @Test
    void convertsBulletsAndNumberedItems() {
        String md = renderer.render(List.of(
                body("• first"), body("- second"), body("1. one"), body("2) two")), defaults);
        assertEquals("- first\n- second\n1. one\n2. two\n", md);
    }

    @Test
    void joinsLinesOfTheSameParagraphAndRepairsHyphenation() {
        String md = renderer.render(List.of(
                body("A paragraph that wraps"),
                body("onto a second line and a hy-"),
                line("phenated word.", 12f, false, 1, true),
                body("Next paragraph.")), defaults);
        assertEquals("A paragraph that wraps onto a second line and a hyphenated word.\n\nNext paragraph.\n", md);
    }

    @Test
    void keepsHyphenWhenNextWordIsNotLowerCase() {
        String md = renderer.render(List.of(body("range 1-"), body("Next")), defaults);
        assertEquals("range 1- Next\n", md);
    }

    @Test
    void removesStandalonePageNumbersWhenEnabled() {
        List<TextLineDTO> lines = List.of(body("Content"), body("12"), body("Página 3 de 10"), body("pág. 4"));
        assertEquals("Content\n", renderer.render(lines, defaults));
        String kept = renderer.render(lines, new ConversionOptionsDTO(false, false, null, null));
        assertTrue(kept.contains("12"));
    }

    @Test
    void insertsSeparatorBetweenPagesOnlyWhenEnabled() {
        List<TextLineDTO> lines = List.of(
                line("First page", 12f, false, 1, false),
                line("Second page", 12f, false, 2, false));
        String without = renderer.render(lines, defaults);
        assertEquals("First page\n\nSecond page\n", without);
        String with = renderer.render(lines, new ConversionOptionsDTO(true, true, null, null));
        assertEquals("First page\n\n---\n\nSecond page\n", with);
    }

    @Test
    void headingFlushesThePendingParagraph() {
        String md = renderer.render(List.of(
                body("Intro text that is the body of the document and keeps going."),
                line("Heading", 24f, false, 1, false),
                body("After heading.")), defaults);
        assertEquals("Intro text that is the body of the document and keeps going.\n\n# Heading\n\nAfter heading.\n", md);
    }
}
