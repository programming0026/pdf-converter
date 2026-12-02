package com.juniverse.pdf.dto;

import com.juniverse.pdf.enums.OcrMode;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * OCR configuration (prefix {@code ocr} in application.yaml).
 *
 * @param defaultMode   default mode when the request does not specify one
 * @param tessdataPath  folder that contains the {@code *.traineddata} files
 * @param language      Tesseract languages, for example {@code spa+eng}
 * @param dpi           resolution at which each page is rasterized (300 is the sweet spot)
 * @param minTextChars  in AUTO mode, a page with fewer characters than this is sent to OCR
 * @param minConfidence drops OCR lines with a lower confidence (0–100)
 *
 * @author Java Universe
 */
@ConfigurationProperties("ocr")
public record OcrPropertiesDTO(
		@DefaultValue("AUTO") OcrMode defaultMode,
		@DefaultValue("/tessdata") String tessdataPath,
		@DefaultValue("spa+eng") String language,
		@DefaultValue("300") int dpi,
		@DefaultValue("20") int minTextChars,
		@DefaultValue("30") float minConfidence) {
}