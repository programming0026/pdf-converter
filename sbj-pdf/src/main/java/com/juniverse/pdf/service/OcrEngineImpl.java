package com.juniverse.pdf.service;

import com.juniverse.pdf.dto.OcrPropertiesDTO;
import com.juniverse.pdf.dto.TextLineDTO;
import com.juniverse.pdf.exception.ServiceException;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import net.sourceforge.tess4j.ITessAPI.TessPageIteratorLevel;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.Word;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
@AllArgsConstructor
public class OcrEngineImpl implements OcrEngine{
	/** La caja de una línea es más alta que el cuerpo de la fuente (ascendentes y descendentes). */
	private static final float LINE_BOX_TO_FONT_SIZE = 0.75f;

	/** Un hueco vertical mayor que esta fracción de la altura de línea indica fin de párrafo. */
	private static final float PARAGRAPH_GAP_RATIO = 0.8f;

	private final OcrPropertiesDTO properties;

	@Override
	public List<TextLineDTO> recognize(BufferedImage pageImage, int pageNumber, String language, int dpi) {
		List<Word> rawLines;
		try {
			rawLines = createTesseract(language, dpi).getWords(pageImage, TessPageIteratorLevel.RIL_TEXTLINE);
		} catch (UnsatisfiedLinkError | NoClassDefFoundError e) {
			throw new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR,
					"No se pudo cargar libtesseract. Instala tesseract-ocr en el sistema", e);
		}

		List<Word> lines = rawLines.stream()
				.filter(w -> w.getText() != null && !w.getText().isBlank())
				.filter(w -> w.getConfidence() >= properties.minConfidence())
				.toList();

		List<TextLineDTO> result = new ArrayList<>(lines.size());
		for (int i = 0; i < lines.size(); i++) {
			Word line = lines.get(i);
			Rectangle box = line.getBoundingBox();
			float fontSizePt = box.height * 72f / dpi * LINE_BOX_TO_FONT_SIZE;
			boolean paragraphEnd = i == lines.size() - 1 || isParagraphGap(box, lines.get(i + 1).getBoundingBox());
			result.add(new TextLineDTO(line.getText().strip(), fontSizePt, false, pageNumber, paragraphEnd));
		}
		return result;
	}

	private Tesseract createTesseract(String language, int dpi) {
		var tesseract = new Tesseract();
		tesseract.setDatapath(resolve(properties.tessdataPath()));
		tesseract.setLanguage(language);
		tesseract.setOcrEngineMode(1);
		tesseract.setPageSegMode(3);
		tesseract.setVariable("user_defined_dpi", String.valueOf(dpi));
		return tesseract;
	}

	/** Hay salto de párrafo si el hueco hasta la siguiente línea es grande o la siguiente está más arriba (otra columna). */
	private static boolean isParagraphGap(Rectangle current, Rectangle next) {
		int gap = next.y - (current.y + current.height);
		return gap < 0 || gap > current.height * PARAGRAPH_GAP_RATIO;
	}

	/**
	 * Devuelve la ruta absoluta de tessdata lista para {@code tesseract.setDatapath(...)}.
	 *
	 * @param configuredPath carpeta en disco (absoluta o relativa al directorio de trabajo)
	 * @throws UncheckedIOException si la carpeta no existe
	 */
	 private String resolve(String configuredPath) {
		Path dir = Path.of(configuredPath).toAbsolutePath().normalize();
		if (!Files.isDirectory(dir)) {
			throw new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR, "The tessdata folder does not exist: " + dir
					+ ". Set TESSDATA_PREFIX or run from the project root",
					new NoSuchFileException(dir.toString()));
		}
		return dir.toString();
	}
}
