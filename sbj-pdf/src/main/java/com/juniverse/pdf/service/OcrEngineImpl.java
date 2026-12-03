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
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * @author Java Universe
 */
@Service
@AllArgsConstructor
public class OcrEngineImpl implements OcrEngine{
	/** A line box is taller than the font body (ascenders and descenders). */
	private static final float LINE_BOX_TO_FONT_SIZE = 0.75f;

	/** A vertical gap larger than this fraction of the line height marks the end of a paragraph. */
	private static final float PARAGRAPH_GAP_RATIO = 0.8f;

	/** The OCR configuration. */
	private final OcrPropertiesDTO properties;

	/**
	 * Recognizes the text of a page image with Tesseract and groups it into lines.
	 *
	 * @param pageImage the page image
	 * @param pageNumber the page number (1-based)
	 * @param language the Tesseract languages, for example {@code spa+eng}
	 * @param dpi the resolution used to rasterize the image
	 * @return the recognized text lines
	 */
	@Override
	public List<TextLineDTO> recognize(BufferedImage pageImage, int pageNumber, String language, int dpi) {
		List<Word> rawLines;
		try {
			rawLines = createTesseract(language, dpi)
					.getWords(pageImage, TessPageIteratorLevel.RIL_TEXTLINE);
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
			boolean paragraphEnd = i == lines.size() - 1
					|| isParagraphGap(box, lines.get(i + 1).getBoundingBox());
			result.add(new TextLineDTO(
					line.getText().strip(), fontSizePt, false, pageNumber, paragraphEnd));
		}
		return result;
	}

	/**
	 * Creates a Tesseract instance configured for the given language and resolution.
	 *
	 * @param language the Tesseract languages
	 * @param dpi the image resolution
	 * @return the configured instance
	 */
	private Tesseract createTesseract(String language, int dpi) {
		var tesseract = new Tesseract();
		tesseract.setDatapath(resolve(properties.tessdataPath()));
		tesseract.setLanguage(language);
		tesseract.setOcrEngineMode(1);
		tesseract.setPageSegMode(3);
		tesseract.setVariable("user_defined_dpi", String.valueOf(dpi));
		return tesseract;
	}

	/**
	 * Tells whether there is a paragraph break between two lines: the gap to the next line is large or the next
	 * line is higher up (another column).
	 *
	 * @param current the bounds of the current line
	 * @param next the bounds of the next line
	 * @return true if a paragraph break is detected
	 */
	private static boolean isParagraphGap(Rectangle current, Rectangle next) {
		int gap = next.y - (current.y + current.height);
		return gap < 0 || gap > current.height * PARAGRAPH_GAP_RATIO;
	}

	 /**
	  * Resolves the absolute tessdata path, ready for {@code tesseract.setDatapath(...)}.
	  *
	  * @param configuredPath the folder on disk (absolute or relative to the working directory)
	  * @return the absolute normalized path
	  * @throws ServiceException if the folder does not exist
	  */
	 private String resolve(String configuredPath) {
		Path dir = Path.of(configuredPath).toAbsolutePath().normalize();
		if (!Files.isDirectory(dir)) {
			throw new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR,
					"La carpeta tessdata no existe: " + dir
					+ ". Define TESSDATA_PREFIX o ejecuta desde la raíz del proyecto",
					new NoSuchFileException(dir.toString()));
		}
		return dir.toString();
	}
}
