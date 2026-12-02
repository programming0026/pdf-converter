package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.ConversionOptionsDTO;
import com.juniverse.pdf.dto.ConversionResultDTO;
import com.juniverse.pdf.dto.OcrPropertiesDTO;
import com.juniverse.pdf.dto.ResponseDTO;
import com.juniverse.pdf.dto.TextLineDTO;
import com.juniverse.pdf.exception.ServiceException;
import com.juniverse.pdf.enums.OcrMode;
import com.juniverse.pdf.utils.ValidatorUtil;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.apache.pdfbox.Loader;
import org.springframework.web.multipart.MultipartFile;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
@AllArgsConstructor
@Slf4j
public class PdfToMarkdownConverterImpl implements PdfToMarkdownConverter{
	private final OcrEngine ocrEngine;
	private final OcrPropertiesDTO ocrPropertiesDTO;
	private final MarkdownRenderer markdownRenderer;

	/** Convierte un PDF en memoria (endpoint síncrono). */
	@Override
	public ResponseDTO<ConversionResultDTO> convert(MultipartFile file, ConversionOptionsDTO options) throws IOException {
		try (PDDocument document = Loader.loadPDF(file.getBytes())){
			return convert(document, options);
		}
	}

	private ResponseDTO<ConversionResultDTO> convert(PDDocument document, ConversionOptionsDTO options) throws IOException {
		ValidatorUtil.validateDocument(document);

		int pageCount = document.getNumberOfPages();
		var renderer = new PDFRenderer(document);
		List<TextLineDTO> allLines = new ArrayList<>();
		List<Integer> ocrPages = new ArrayList<>();

		for (int pageNumber = 1; pageNumber <= pageCount; pageNumber++) {
			if (Thread.currentThread().isInterrupted()) {
				throw new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR, String.valueOf(pageNumber));
			}

			List<TextLineDTO> pageLines = options.ocrMode() == OcrMode.ALWAYS
					? List.of()
					: extractDigitalText(document, pageNumber);

			boolean ocrApplied = needsOcr(pageLines, options.ocrMode());
			if (ocrApplied) {
				log.debug("Aplicando OCR a la página {}/{}", pageNumber, pageCount);
				pageLines = runOcr(renderer, pageNumber, options.ocrLanguage());
				ocrPages.add(pageNumber);
			}
			allLines.addAll(pageLines);
		}

		String markdown = markdownRenderer.render(allLines, options);
		ResponseDTO<ConversionResultDTO> response = new ResponseDTO<>();
		response.setContent(new ConversionResultDTO(markdown, pageCount, List.copyOf(ocrPages)));
		return response;
	}

	/** Extrae el texto digital de una sola página con PDFBox. */
	private static List<TextLineDTO> extractDigitalText(PDDocument document, int pageNumber) throws IOException {
		var stripper = new LineCollectingStripper();
		stripper.setStartPage(pageNumber);
		stripper.setEndPage(pageNumber);
		stripper.getText(document);
		return stripper.getLines();
	}

	private boolean needsOcr(List<TextLineDTO> digitalLines, OcrMode mode) {
		return switch (mode) {
			case NEVER -> false;
			case ALWAYS -> true;
			case AUTO -> countChars(digitalLines) < ocrPropertiesDTO.minTextChars();
		};
	}

	private List<TextLineDTO> runOcr(PDFRenderer renderer, int pageNumber, String language) throws IOException {
		int dpi = ocrPropertiesDTO.dpi();
		BufferedImage image = renderer.renderImageWithDPI(pageNumber - 1, (float) dpi, ImageType.GRAY);
		try {
			return ocrEngine.recognize(image, pageNumber, language, dpi);
		} finally {
			image.flush();
		}
	}

	private static int countChars(List<TextLineDTO> lines) {
		return lines.stream().mapToInt(line -> line.text().strip().length()).sum();
	}
}
