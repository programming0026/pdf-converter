package com.juniverse.pdf.dto;

import java.util.List;

/**
 * Resultado de una conversión.
 *
 * @param markdown     contenido Markdown generado
 * @param pageCount    total de páginas del PDF
 * @param ocrPages     páginas (base 1) que se procesaron con OCR
 */
public record ConversionResultDTO(String markdown, int pageCount, List<Integer> ocrPages) {
}
