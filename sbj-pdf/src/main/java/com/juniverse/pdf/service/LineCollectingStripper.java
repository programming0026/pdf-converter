package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.TextLineDTO;
import lombok.Getter;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class LineCollectingStripper extends PDFTextStripper {
	@Getter
	private final List<TextLineDTO> lines = new ArrayList<>();
	private final StringBuilder currentText = new StringBuilder();
	private float fontSizeSum;
	private int charCount;
	private int boldCount;

	public LineCollectingStripper() {
		super();
		setSortByPosition(true);
		setSuppressDuplicateOverlappingText(true);
	}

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

	@Override
	protected void writeWordSeparator() {
		currentText.append(' ');
	}

	@Override
	protected void writeLineSeparator() {
		flushLine();
	}

	@Override
	protected void writeParagraphEnd() {
		flushLine();
		if (!lines.isEmpty()) {
			int last = lines.size() - 1;
			lines.set(last, lines.get(last).withParagraphEnd());
		}
	}

	@Override
	protected void writePageEnd() {
		flushLine();
	}

	/** Cierra la línea actual y la agrega a la lista si tiene contenido. */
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

	/** Heurística: muchas fuentes incluyen "Bold", "Black" o "Heavy" en su nombre. */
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
