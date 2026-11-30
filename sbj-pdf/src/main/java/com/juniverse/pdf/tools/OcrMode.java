package com.juniverse.pdf.tools;
/**
 * Cuándo aplicar OCR a una página.
 */
public enum OcrMode {
	/** Solo en páginas sin texto digital suficiente (PDF escaneado o mixto). */
	AUTO,
	/** En todas las páginas, ignorando el texto digital. */
	ALWAYS,
	/** Nunca: solo extracción de texto con PDFBox. */
	NEVER
}
