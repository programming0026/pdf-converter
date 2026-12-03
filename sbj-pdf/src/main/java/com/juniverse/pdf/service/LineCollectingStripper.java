package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.TextLineDTO;
import lombok.Getter;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * @author Java Universe
 */
public class LineCollectingStripper extends PDFTextStripper {
	/** The lines collected so far. */
	@Getter
	private final List<TextLineDTO> lines = new ArrayList<>();

	/** Text of the line being built. */
	private final StringBuilder currentText = new StringBuilder();

	/** Sum of the font sizes of the characters of the current line. */
	private float fontSizeSum;

	/** Number of characters of the current line. */
	private int charCount;

	/** Number of bold characters of the current line. */
	private int boldCount;

	/** Creates a stripper that sorts text by position and ignores duplicated overlapping text. */
	public LineCollectingStripper() {
		super();
		setSortByPosition(true);
		setSuppressDuplicateOverlappingText(true);
	}

	/**
	 * Accumulates the text of the current line and the font statistics (size and boldness) of its characters.
	 *
	 * @param text the text fragment
	 * @param textPositions the position and font data of each character
	 */
	@Override
	protected void writeString(String text, List<TextPosition> textPositions) {
		currentText.append(text);
		for (TextPosition position : textPositions) {
			fontSizeSum += position.getFontSizeInPt();
			charCount++;
			if (isBoldFont(position.getFont())) {
				boldCount++;
			}
		}
	}

	/** Appends a space between two words of the current line. */
	@Override
	protected void writeWordSeparator() {
		currentText.append(' ');
	}

	/** Closes the current line when PDFBox reaches a line break. */
	@Override
	protected void writeLineSeparator() {
		flushLine();
	}

	/** Closes the current line and marks it as the end of a paragraph. */
	@Override
	protected void writeParagraphEnd() {
		flushLine();
		if (!lines.isEmpty()) {
			int last = lines.size() - 1;
			lines.set(last, lines.get(last).withParagraphEnd());
		}
	}

	/** Closes the last line of the page. */
	@Override
	protected void writePageEnd() {
		flushLine();
	}

	/** Closes the current line and adds it to the list if it has content. */
	private void flushLine() {
		String text = currentText.toString().strip();
		if (!text.isEmpty() && charCount > 0) {
			float avgSize = fontSizeSum / charCount;
			boolean bold = boldCount * 2 > charCount;
			lines.add(new TextLineDTO(text, avgSize, bold, getCurrentPageNo(), false));
		}
		currentText.setLength(0);
		fontSizeSum = 0;
		charCount = 0;
		boldCount = 0;
	}

	/**
	 * Heuristic: many fonts include "Bold", "Black" or "Heavy" in their name.
	 *
	 * @param font the font to check
	 * @return true if the font looks bold
	 */
	private static boolean isBoldFont(PDFont font) {
		if (font == null || font.getName() == null) {
			return false;
		}
		String name = font.getName().toLowerCase(Locale.ROOT);
		if (name.contains("bold") || name.contains("black") || name.contains("heavy")) {
			return true;
		}
		var descriptor = font.getFontDescriptor();
		return descriptor != null && descriptor.isForceBold();
	}
}
