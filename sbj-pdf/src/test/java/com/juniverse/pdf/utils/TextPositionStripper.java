package com.juniverse.pdf.utils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/**
 * Text stripper that keeps the position of every character, to check where a text was drawn.
 *
 * @author Java Universe
 */
public class TextPositionStripper extends PDFTextStripper {

    /** The characters found, in reading order. */
    private final List<TextPosition> positions = new ArrayList<>();

    /**
     * Creates the stripper.
     *
     * @throws IOException if the stripper cannot be created
     */
    public TextPositionStripper() throws IOException {
        super();
    }

    @Override
    protected void processTextPosition(TextPosition text) {
        positions.add(text);
        super.processTextPosition(text);
    }

    /**
     * Gets the characters found.
     *
     * @return the position of each character
     */
    public List<TextPosition> positions() {
        return positions;
    }
}
