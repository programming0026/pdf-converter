package com.juniverse.pdf.dto;

import com.juniverse.pdf.enums.OcrMode;

/**
 * Opciones de conversión.
 *
 * @param pageSeparators     inserta {@code ---} entre páginas
 * @param removePageNumbers  descarta líneas que solo contienen un número (pies de página típicos)
 * @param ocrMode            cuándo aplicar OCR
 * @param ocrLanguage        idiomas de Tesseract, p. ej. {@code spa+eng}
 */
public record ConversionOptionsDTO(boolean pageSeparators,
								boolean removePageNumbers,
								OcrMode ocrMode,
								String ocrLanguage) {
}
