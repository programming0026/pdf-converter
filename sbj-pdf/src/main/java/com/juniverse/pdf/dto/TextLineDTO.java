package com.juniverse.pdf.dto;

/**
 * @author Java Universe
 */
public record TextLineDTO(String text, float fontSize, boolean bold, int pageNumber, boolean paragraphEnd) {

	/**
	 * Returns a copy of this line marked as the end of a paragraph.
	 *
	 * @return a new line with {@code paragraphEnd} set to true
	 */
	public TextLineDTO withParagraphEnd() {
		return new TextLineDTO(text, fontSize, bold, pageNumber, true);
	}

	/**
	 * Tells whether the line has no visible text.
	 *
	 * @return true if the text is null or only whitespace
	 */
	public boolean isBlank() {
		return text == null || text.isBlank();
	}
}
