package com.juniverse.pdf.enums;
/**
 * When to apply OCR to a page.
 *
 * @author Java Universe
 */
public enum OcrMode {
	/** Only on pages without enough digital text (scanned or mixed PDF). */
	AUTO,
	/** On every page, ignoring the digital text. */
	ALWAYS,
	/** Never: only text extraction with PDFBox. */
	NEVER
}
