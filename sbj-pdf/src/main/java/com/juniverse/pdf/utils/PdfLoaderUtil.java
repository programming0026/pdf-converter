package com.juniverse.pdf.utils;

import com.juniverse.pdf.exception.ServiceException;
import java.io.IOException;
import java.nio.file.Path;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;

/**
 * Loads uploaded PDFs, translating read failures into {@link ServiceException} so the client gets a clear 400
 * instead of an empty successful response.
 *
 * @author Java Universe
 */
public final class PdfLoaderUtil {

	/** Utility class; it must not be instantiated. */
	private PdfLoaderUtil() {
	}

	/**
	 * Loads a PDF that is not expected to be protected with a password.
	 *
	 * @param file the uploaded PDF
	 * @return the loaded document; the caller must close it
	 * @throws ServiceException with status 400 if the PDF is damaged or needs a password
	 */
	public static PDDocument load(MultipartFile file) {
		try {
			return Loader.loadPDF(file.getBytes());
		} catch (InvalidPasswordException ex) {
			throw passwordError(ex);
		} catch (IOException ex) {
			throw readError(ex);
		}
	}

	/**
	 * Loads a PDF stored in a file. The file is read on demand, so a big document is not copied into memory.
	 *
	 * @param file the PDF file
	 * @return the loaded document; the caller must close it
	 * @throws ServiceException with status 400 if the PDF is damaged or needs a password
	 */
	public static PDDocument load(Path file) {
		try {
			return Loader.loadPDF(file.toFile());
		} catch (InvalidPasswordException ex) {
			throw passwordError(ex);
		} catch (IOException ex) {
			throw readError(ex);
		}
	}

	/**
	 * Loads a PDF using the given password.
	 *
	 * @param file the uploaded PDF
	 * @param password the password to open the PDF
	 * @return the loaded document; the caller must close it
	 * @throws ServiceException with status 400 if the PDF is damaged or the password is wrong
	 */
	public static PDDocument load(MultipartFile file, String password) {
		try {
			return Loader.loadPDF(file.getBytes(), password);
		} catch (InvalidPasswordException ex) {
			throw passwordError(ex);
		} catch (IOException ex) {
			throw readError(ex);
		}
	}

	/**
	 * Builds the error for a PDF that needs a password or whose password is wrong.
	 *
	 * @param cause the original exception
	 * @return the exception to throw
	 */
	private static ServiceException passwordError(InvalidPasswordException cause) {
		return new ServiceException(HttpStatus.BAD_REQUEST,
				"El PDF está protegido con contraseña o la contraseña es incorrecta", cause);
	}

	/**
	 * Builds the error for a PDF that cannot be read.
	 *
	 * @param cause the original exception
	 * @return the exception to throw
	 */
	private static ServiceException readError(IOException cause) {
		return new ServiceException(HttpStatus.BAD_REQUEST,
				"No se pudo leer el PDF; el archivo está dañado", cause);
	}
}
