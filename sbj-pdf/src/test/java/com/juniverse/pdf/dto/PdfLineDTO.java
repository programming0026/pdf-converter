package com.juniverse.pdf.dto;

import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

/**
 * A line of text to write in a generated test page.
 *
 * @param text the text of the line
 * @param font the standard font to use
 * @param size the font size in points
 * @param y the vertical position of the line in the page
 * @author Java Universe
 */
public record PdfLineDTO(String text, Standard14Fonts.FontName font, float size, float y) {

    /**
     * Creates a line of regular body text (Helvetica, 12 pt).
     *
     * @param text the text of the line
     * @param y the vertical position of the line in the page
     * @return the line
     */
    public static PdfLineDTO body(String text, float y) {
        return new PdfLineDTO(text, Standard14Fonts.FontName.HELVETICA, 12, y);
    }

    /**
     * Creates a line of bold text (Helvetica Bold).
     *
     * @param text the text of the line
     * @param size the font size in points
     * @param y the vertical position of the line in the page
     * @return the line
     */
    public static PdfLineDTO bold(String text, float size, float y) {
        return new PdfLineDTO(text, Standard14Fonts.FontName.HELVETICA_BOLD, size, y);
    }
}
