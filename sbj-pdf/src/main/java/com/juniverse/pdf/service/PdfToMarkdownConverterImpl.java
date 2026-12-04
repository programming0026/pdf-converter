package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.ConversionResultDTO;
import com.juniverse.pdf.dto.HeavyWorkPropertiesDTO;
import com.juniverse.pdf.dto.OcrPropertiesDTO;
import com.juniverse.pdf.dto.ResponseDTO;
import com.juniverse.pdf.dto.TextLineDTO;
import com.juniverse.pdf.exception.ServiceException;
import com.juniverse.pdf.enums.OcrMode;
import com.juniverse.pdf.utils.PdfLoaderUtil;
import com.juniverse.pdf.utils.ValidatorUtil;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * @author Java Universe
 */
@Service
@AllArgsConstructor
@Slf4j
public class PdfToMarkdownConverterImpl implements PdfToMarkdownConverter{
	/** Recognizes the text of pages without digital text. */
	private final OcrEngine ocrEngine;

	/** The OCR configuration. */
	private final OcrPropertiesDTO ocrPropertiesDTO;

	/** Renders the text lines as Markdown. */
	private final MarkdownRenderer markdownRenderer;

	/** The limits of the heavy operations, among them the maximum number of pages. */
	private final HeavyWorkPropertiesDTO heavyWorkPropertiesDTO;

	/**
	 * Loads the PDF and converts it into Markdown.
	 *
	 * @param file the PDF to convert
	 * @param options the conversion options
	 * @return the Markdown with the page count and the pages that needed OCR
	 * @throws IOException if the PDF cannot be read
	 */
	@Override
	public ResponseDTO<ConversionResultDTO> convert(MultipartFile file, ConversionOptionsDTO options)
			throws IOException {
		try (PDDocument document = PdfLoaderUtil.load(file)){
			return convert(document, options, (done, total) -> { });
		}
	}

	/**
	 * Loads the PDF from a file and converts it into Markdown, reporting the progress after each page.
	 *
	 * @param pdf the PDF file
	 * @param options the conversion options
	 * @param progress receives the number of pages done and the total
	 * @return the Markdown with the page count and the pages that needed OCR
	 * @throws ServiceException if the PDF cannot be read or converted
	 */
	@Override
	public ConversionResultDTO convert(Path pdf, ConversionOptionsDTO options,
			BiConsumer<Integer, Integer> progress) {
		try (PDDocument document = PdfLoaderUtil.load(pdf)) {
			return convert(document, options, progress).getContent();
		} catch (IOException ex) {
			log.error("Error converting the PDF to Markdown: ", ex);
			throw new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo convertir el PDF", ex);
		}
	}

	/**
	 * Converts an already loaded PDF page by page, using OCR when a page has too little digital text.
	 *
	 * @param document the loaded PDF
	 * @param options the conversion options
	 * @param progress receives the number of pages done and the total
	 * @return the Markdown with the page count and the pages that needed OCR
	 * @throws IOException if a page cannot be read or rendered
	 */
	private ResponseDTO<ConversionResultDTO> convert(PDDocument document, ConversionOptionsDTO options,
			BiConsumer<Integer, Integer> progress) throws IOException {
		ValidatorUtil.validateDocument(document);
		ValidatorUtil.validatePageCount(document, heavyWorkPropertiesDTO.maxPages());

		int pageCount = document.getNumberOfPages();
		var renderer = new PDFRenderer(document);
		List<TextLineDTO> allLines = new ArrayList<>();
		List<Integer> ocrPages = new ArrayList<>();
		OcrMode ocrMode = options.ocrMode() != null ? options.ocrMode() : ocrPropertiesDTO.defaultMode();
		String ocrLanguage = options.ocrLanguage() != null
				? options.ocrLanguage()
				: ocrPropertiesDTO.language();

		progress.accept(0, pageCount);
		for (int pageNumber = 1; pageNumber <= pageCount; pageNumber++) {
			if (Thread.currentThread().isInterrupted()) {
				throw new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR,
						"La conversión se interrumpió en la página " + pageNumber);
			}

			List<TextLineDTO> pageLines = ocrMode == OcrMode.ALWAYS
					? List.of()
					: extractDigitalText(document, pageNumber);

			boolean ocrApplied = needsOcr(pageLines, ocrMode);
			if (ocrApplied) {
				log.debug("Applying OCR to page {}/{}", pageNumber, pageCount);
				pageLines = runOcr(renderer, pageNumber, ocrLanguage);
				ocrPages.add(pageNumber);
			}
			allLines.addAll(pageLines);
			progress.accept(pageNumber, pageCount);
		}

		String markdown = markdownRenderer.render(allLines, options);
		ResponseDTO<ConversionResultDTO> response = new ResponseDTO<>();
		response.setContent(new ConversionResultDTO(markdown, pageCount, List.copyOf(ocrPages)));
		return response;
	}

	/**
	 * Extracts the digital text of a single page with PDFBox.
	 *
	 * @param document the loaded PDF
	 * @param pageNumber the page number (1-based)
	 * @return the text lines of the page
	 * @throws IOException if the page cannot be read
	 */
	private static List<TextLineDTO> extractDigitalText(PDDocument document, int pageNumber) throws IOException {
		var stripper = new LineCollectingStripper();
		stripper.setStartPage(pageNumber);
		stripper.setEndPage(pageNumber);
		stripper.getText(document);
		return stripper.getLines();
	}

	/**
	 * Decides whether a page must be processed with OCR.
	 *
	 * @param digitalLines the digital text lines of the page
	 * @param mode the configured OCR mode
	 * @return true if OCR must run
	 */
	private boolean needsOcr(List<TextLineDTO> digitalLines, OcrMode mode) {
		return switch (mode) {
			case NEVER -> false;
			case ALWAYS -> true;
			case AUTO -> countChars(digitalLines) < ocrPropertiesDTO.minTextChars();
		};
	}

	/**
	 * Renders a page as an image and recognizes its text with OCR.
	 *
	 * @param renderer the PDF renderer
	 * @param pageNumber the page number (1-based)
	 * @param language the Tesseract languages
	 * @return the recognized text lines
	 * @throws IOException if the page cannot be rendered
	 */
	private List<TextLineDTO> runOcr(PDFRenderer renderer, int pageNumber, String language) throws IOException {
		int dpi = ocrPropertiesDTO.dpi();
		BufferedImage image = renderer.renderImageWithDPI(pageNumber - 1, (float) dpi, ImageType.GRAY);
		try {
			return ocrEngine.recognize(image, pageNumber, language, dpi);
		} finally {
			image.flush();
		}
	}

	/**
	 * Counts the non-blank characters of the lines.
	 *
	 * @param lines the text lines
	 * @return the number of characters
	 */
	private static int countChars(List<TextLineDTO> lines) {
		return lines.stream().mapToInt(line -> line.text().strip().length()).sum();
	}
}
