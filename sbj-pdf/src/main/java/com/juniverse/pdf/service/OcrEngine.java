package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.TextLineDTO;

import java.awt.image.BufferedImage;
import java.util.List;

public interface OcrEngine {
	/**
	 * @param pageImage  imagen de la página
	 * @param pageNumber número de página (base 1)
	 * @param language   idiomas de Tesseract, p. ej. {@code spa+eng}
	 * @param dpi        resolución con la que se rasterizó la imagen
	 */
	List<TextLineDTO> recognize(BufferedImage pageImage, int pageNumber, String language, int dpi);
}
