package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.ConversionResultDTO;
import com.juniverse.pdf.dto.ResponseDTO;
import com.juniverse.pdf.exception.ServiceException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.function.BiConsumer;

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

	/**
	 * Converts a PDF stored in a file into Markdown, reporting the progress after each page.
	 *
	 * @param pdf the PDF file
	 * @param options the conversion options
	 * @param progress receives the number of pages done and the total, first with zero pages done
	 * @return the Markdown with the page count and the pages that needed OCR
	 * @throws ServiceException if the PDF is damaged, protected, too long, or the conversion is interrupted
	 */
	ConversionResultDTO convert(Path pdf, ConversionOptionsDTO options, BiConsumer<Integer, Integer> progress);
}
