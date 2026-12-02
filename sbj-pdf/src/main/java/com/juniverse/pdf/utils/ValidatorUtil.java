package com.juniverse.pdf.utils;

import com.juniverse.pdf.exception.ServiceException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.http.HttpStatus;

import java.awt.image.BufferedImage;
import java.util.Objects;

public final class ValidatorUtil {
	private ValidatorUtil() {
	}

	public static void validateImage(BufferedImage image) {
		if (Objects.isNull(image)) {
			throw new IllegalArgumentException("The image is not valid");
		}
	}

	public static void validateDocument(PDDocument document) {
		if (document.isEncrypted() && !document.getCurrentAccessPermission().canExtractContent()) {
			throw new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR, "The PDF does not allow content extraction");
		}
	}

	public static void validatePages(int startPage, int endPage, int totalPages) {
		if (startPage < 1 || endPage > totalPages || startPage > endPage) {
			throw new IllegalArgumentException("Invalid page range.");
		}
	}
}
