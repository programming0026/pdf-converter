package com.juniverse.pdf.dto;

/**
 * A line of text with the data needed to render it as Markdown.
 *
 * @param text the text of the line
 * @param fontSize the average font size in points
 * @param bold whether most of the characters are bold
 * @param pageNumber the page the line belongs to (1-based)
 * @param paragraphEnd whether the line closes a paragraph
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
