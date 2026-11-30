package com.juniverse.pdf.dto;

public record TextLineDTO(String text, float fontSize, boolean bold, int pageNumber, boolean paragraphEnd) {

	/** Devuelve una copia marcada como fin de párrafo. */
	public TextLineDTO withParagraphEnd() {
		return new TextLineDTO(text, fontSize, bold, pageNumber, true);
	}

	public boolean isBlank() {
		return text == null || text.isBlank();
	}
}
