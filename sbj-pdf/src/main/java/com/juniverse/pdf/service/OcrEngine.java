package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.TextLineDTO;

import java.awt.image.BufferedImage;
import java.util.List;

/**
 * @author Java Universe
 */
public interface OcrEngine {
	/**
	 * Recognizes the text of a page image.
	 *
	 * @param pageImage the page image
	 * @param pageNumber the page number (1-based)
	 * @param language the Tesseract languages, for example {@code spa+eng}
	 * @param dpi the resolution used to rasterize the image
	 * @return the recognized text lines
	 */
	List<TextLineDTO> recognize(BufferedImage pageImage, int pageNumber, String language, int dpi);
}
