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
import java.util.Base64;
import java.util.Objects;

/**
 * @author Java Universe
 */
public final class ValidatorUtil {
	/** Signature every PDF file starts with. */
	private static final byte[] PDF_SIGNATURE = "%PDF-".getBytes(StandardCharsets.US_ASCII);

	/** The PDF specification allows the signature anywhere in the first 1024 bytes. */
	private static final int PDF_SIGNATURE_WINDOW = 1024;

	/** Pages can only be rotated in steps of this many degrees. */
	private static final int PAGE_ROTATION_STEP = 90;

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
			throw new ServiceException(HttpStatus.BAD_REQUEST, "El archivo está vacío o no se recibió");
		}
		try (InputStream in = file.getInputStream()) {
			byte[] header = in.readNBytes(PDF_SIGNATURE_WINDOW);
			if (indexOf(header, PDF_SIGNATURE) < 0) {
				throw new ServiceException(HttpStatus.BAD_REQUEST, "El archivo no es un PDF válido");
			}
		} catch (IOException ex) {
			throw new ServiceException(HttpStatus.BAD_REQUEST, "No se pudo leer el archivo", ex);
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
			throw new ServiceException(HttpStatus.BAD_REQUEST, "El archivo está vacío o no se recibió");
		}
		try (InputStream in = file.getInputStream();
				ImageInputStream imageStream = ImageIO.createImageInputStream(in)) {
			if (imageStream == null || !ImageIO.getImageReaders(imageStream).hasNext()) {
				throw new ServiceException(HttpStatus.BAD_REQUEST,
						"El archivo no es una imagen válida");
			}
		} catch (IOException ex) {
			throw new ServiceException(HttpStatus.BAD_REQUEST, "No se pudo leer el archivo", ex);
		}
	}

	/**
	 * Decodes a Base64 value sent by the client (for example a password).
	 *
	 * @param value the Base64 text
	 * @return the decoded text, read as UTF-8
	 * @throws ServiceException if the value is not valid Base64
	 */
	public static String decodeBase64(String value) {
		try {
			return new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
		} catch (IllegalArgumentException ex) {
			throw new ServiceException(HttpStatus.BAD_REQUEST,
					"El valor debe estar codificado en Base64", ex);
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
			throw new ServiceException(HttpStatus.BAD_REQUEST, "La imagen no es válida");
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
			throw new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR,
					"El PDF no permite extraer su contenido");
		}
	}

	/**
	 * Checks that the document does not have more pages than the limit, because rendering is done page by page and
	 * a huge document would keep a worker busy for too long.
	 *
	 * @param document the document to check
	 * @param maxPages the maximum number of pages allowed
	 * @throws ServiceException with status 400 if the document has more pages than the limit
	 */
	public static void validatePageCount(PDDocument document, int maxPages) {
		int pages = document.getNumberOfPages();
		if (pages > maxPages) {
			throw new ServiceException(HttpStatus.BAD_REQUEST,
					"El PDF tiene " + pages + " páginas; el máximo permitido es " + maxPages);
		}
	}

	/**
	 * Checks that a rotation can be applied to a page: the PDF specification only allows multiples of 90
	 * degrees, so any other value would produce an invalid document.
	 *
	 * @param degrees the rotation in degrees
	 * @throws ServiceException with status 400 if the rotation is not a multiple of 90
	 */
	public static void validatePageRotation(int degrees) {
		if (degrees % PAGE_ROTATION_STEP != 0) {
			throw new ServiceException(HttpStatus.BAD_REQUEST,
					"La rotación de las páginas debe ser múltiplo de 90 grados");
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
			throw new ServiceException(HttpStatus.BAD_REQUEST, "Rango de páginas no válido");
		}
	}
}
