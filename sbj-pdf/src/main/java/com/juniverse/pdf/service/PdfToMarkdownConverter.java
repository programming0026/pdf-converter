package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.ConversionResultDTO;
import com.juniverse.pdf.dto.ResponseDTO;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * @author Java Universe
 */
public interface PdfToMarkdownConverter {
	/**
	 * Converts a PDF into Markdown.
	 *
	 * @param file the PDF to convert
	 * @param options the conversion options
	 * @return the Markdown with the page count and the pages that needed OCR
	 * @throws IOException if the PDF cannot be read
	 */
	ResponseDTO<ConversionResultDTO> convert(MultipartFile file, ConversionOptionsDTO options) throws IOException;
}
