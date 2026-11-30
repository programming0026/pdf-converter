package com.juniverse.pdf.dto;

import com.juniverse.pdf.tools.OcrMode;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuración del OCR (prefijo {@code ocr} en application.yaml).
 *
 * @param defaultMode   modo por defecto si la petición no indica otro
 * @param tessdataPath  carpeta que contiene los archivos {@code *.traineddata}
 * @param language      idiomas de Tesseract, p. ej. {@code spa+eng}
 * @param dpi           resolución a la que se rasteriza cada página (300 es el punto óptimo)
 * @param minTextChars  en modo AUTO, una página con menos caracteres que esto se manda a OCR
 * @param minConfidence descarta líneas OCR con confianza menor (0–100)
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