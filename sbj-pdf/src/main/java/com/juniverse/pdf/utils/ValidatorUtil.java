package com.juniverse.pdf.utils;

import com.juniverse.pdf.exception.ServiceException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/**
 * @author Java Universe
 */
public final class ValidatorUtil {
	/** Signature every PDF file starts with. */
	private static final byte[] PDF_SIGNATURE = "%PDF-".getBytes(StandardCharsets.US_ASCII);

	/** The PDF specification allows the signature anywhere in the first 1024 bytes. */
	private static final int PDF_SIGNATURE_WINDOW = 1024;

	/** Utility class; it must not be instantiated. */
	private ValidatorUtil() {
	}

	/**
	 * Checks that an uploaded file is really a PDF by looking for the {@code %PDF-} signature
	 * in its first bytes, instead of trusting the file name or the declared content type.
	 *
	 * @param file the uploaded file to check
	 * @throws ServiceException if the file is missing, empty or is not a PDF
	 */
	public static void validatePdf(MultipartFile file) {
		if (Objects.isNull(file) || file.isEmpty()) {
			throw new ServiceException(HttpStatus.BAD_REQUEST, "The file is empty or missing");
		}
		try (InputStream in = file.getInputStream()) {
			byte[] header = in.readNBytes(PDF_SIGNATURE_WINDOW);
			if (indexOf(header, PDF_SIGNATURE) < 0) {
				throw new ServiceException(HttpStatus.BAD_REQUEST, "The file is not a valid PDF");
			}
		} catch (IOException ex) {
			throw new ServiceException(HttpStatus.BAD_REQUEST, "The file could not be read", ex);
		}
	}

	/**
	 * Checks that an uploaded file is really an image by asking the image readers of the JVM
	 * whether any of them recognizes its content, instead of trusting the file name or the
	 * declared content type. The image is not fully decoded.
	 *
	 * @param file the uploaded file to check
	 * @throws ServiceException if the file is missing, empty or is not a supported image
	 */
	public static void validateImageFile(MultipartFile file) {
		if (Objects.isNull(file) || file.isEmpty()) {
			throw new ServiceException(HttpStatus.BAD_REQUEST, "The file is empty or missing");
		}
		try (InputStream in = file.getInputStream();
				ImageInputStream imageStream = ImageIO.createImageInputStream(in)) {
			if (imageStream == null || !ImageIO.getImageReaders(imageStream).hasNext()) {
				throw new ServiceException(HttpStatus.BAD_REQUEST, "The file is not a valid image");
			}
		} catch (IOException ex) {
			throw new ServiceException(HttpStatus.BAD_REQUEST, "The file could not be read", ex);
		}
	}

	/**
	 * Finds the first occurrence of a byte sequence inside another one.
	 *
	 * @param data the bytes to search in
	 * @param pattern the bytes to look for
	 * @return the index of the first occurrence, or -1 if there is none
	 */
	private static int indexOf(byte[] data, byte[] pattern) {
		for (int i = 0; i <= data.length - pattern.length; i++) {
			if (Arrays.equals(data, i, i + pattern.length, pattern, 0, pattern.length)) {
				return i;
			}
		}
		return -1;
	}

	/**
	 * Checks that an image was read correctly.
	 *
	 * @param image the image to check
	 * @throws ServiceException if the image is null
	 */
	public static void validateImage(BufferedImage image) {
		if (Objects.isNull(image)) {
			throw new ServiceException(HttpStatus.BAD_REQUEST, "The image is not valid");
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
	 * @throws ServiceException if the range is outside the document or inverted
	 */
	public static void validatePages(int startPage, int endPage, int totalPages) {
		if (startPage < 1 || endPage > totalPages || startPage > endPage) {
			throw new ServiceException(HttpStatus.BAD_REQUEST, "Invalid page range");
		}
	}
}
