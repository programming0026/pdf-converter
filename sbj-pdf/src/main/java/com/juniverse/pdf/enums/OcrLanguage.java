package com.juniverse.pdf.enums;

import java.util.List;
import java.util.stream.Collectors;
import lombok.Getter;

/**
 * Languages supported by the OCR. Each one needs its {@code *.traineddata} file in the tessdata folder.
 *
 * @author Java Universe
 */
@Getter
public enum OcrLanguage {
	/** Spanish. */
	SPANISH("spa"),
	/** English. */
	ENGLISH("eng");

	/** The Tesseract code of the language. */
	private final String code;

	OcrLanguage(String code) {
		this.code = code;
	}

	/**
	 * Joins several languages into the format Tesseract expects, for example {@code spa+eng}.
	 *
	 * @param languages the languages, may be null or empty
	 * @return the Tesseract language string, or {@code null} if no language was given
	 */
	public static String toTesseractCode(List<OcrLanguage> languages) {
		if (languages == null || languages.isEmpty()) {
			return null;
		}
		return languages.stream()
				.distinct()
				.map(OcrLanguage::getCode)
				.collect(Collectors.joining("+"));
	}
}
