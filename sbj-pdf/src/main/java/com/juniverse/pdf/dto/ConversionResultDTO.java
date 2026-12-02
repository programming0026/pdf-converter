package com.juniverse.pdf.dto;

import java.util.List;

/**
 * Result of a conversion.
 *
 * @param markdown     generated Markdown content
 * @param pageCount    total number of pages in the PDF
 * @param ocrPages     pages (1-based) that were processed with OCR
 *
 * @author Java Universe
 */
public record ConversionResultDTO(String markdown, int pageCount, List<Integer> ocrPages) {
}
