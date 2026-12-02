package com.juniverse.pdf.utils;

import com.juniverse.pdf.exception.ServiceException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.http.HttpStatus;

import java.awt.image.BufferedImage;
import java.util.Objects;

/**
 * @author Java Universe
 */
public final class ValidatorUtil {
	/** Utility class; it must not be instantiated. */
	private ValidatorUtil() {
	}

	/**
	 * Checks that an image was read correctly.
	 *
	 * @param image the image to check
	 * @throws IllegalArgumentException if the image is null
	 */
	public static void validateImage(BufferedImage image) {
		if (Objects.isNull(image)) {
			throw new IllegalArgumentException("The image is not valid");
		}
	}

	/**
	 * Checks that the content of a PDF may be extracted.
	 *
	 * @param document the document to check
	 * @throws ServiceException if the PDF is encrypted and forbids content extraction
	 */
	public static void validateDocument(PDDocument document) {
		if (document.isEncrypted() && !document.getCurrentAccessPermission().canExtractContent()) {
			throw new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR, "The PDF does not allow content extraction");
		}
	}

	/**
	 * Checks that a page range is valid.
	 *
	 * @param startPage first page (1-based)
	 * @param endPage last page (inclusive)
	 * @param totalPages number of pages in the document
	 * @throws IllegalArgumentException if the range is outside the document or inverted
	 */
	public static void validatePages(int startPage, int endPage, int totalPages) {
		if (startPage < 1 || endPage > totalPages || startPage > endPage) {
			throw new IllegalArgumentException("Invalid page range.");
		}
	}
}
