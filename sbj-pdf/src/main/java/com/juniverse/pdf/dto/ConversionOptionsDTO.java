package com.juniverse.pdf.dto;

import com.juniverse.pdf.enums.OcrMode;

/**
 * Conversion options.
 *
 * @param pageSeparators     inserts {@code ---} between pages
 * @param removePageNumbers  drops lines that contain only a number (typical page footers)
 * @param ocrMode            when to apply OCR
 * @param ocrLanguage        Tesseract languages, for example {@code spa+eng}
 *
 * @author Java Universe
 */
public record ConversionOptionsDTO(boolean pageSeparators,
								boolean removePageNumbers,
								OcrMode ocrMode,
								String ocrLanguage) {
}
