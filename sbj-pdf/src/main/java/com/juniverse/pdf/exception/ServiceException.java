package com.juniverse.pdf.exception;

import lombok.Getter;
import lombok.ToString;
import org.springframework.http.HttpStatus;
import java.io.Serial;

/**
 * @author Java Universe
 */
@Getter
@ToString
public class ServiceException extends RuntimeException{
	/** The Constant serialVersionUID. */
	@Serial
	private static final long serialVersionUID = 1L;

	/** The status code. */
	private final HttpStatus statusCode;

	/**
	 * Instantiates a new service exception.
	 *
	 * @param status the status
	 * @param message the message
	 */
	public ServiceException(HttpStatus status, String message) {
		super(message);
		this.statusCode = status;
	}

	/**
	 * Instantiates a new service exception.
	 *
	 * @param status the status
	 * @param message the message
	 * @param cause the cause
	 */
	public ServiceException(HttpStatus status, String message, Throwable cause) {
		super(message, cause);
		this.statusCode = status;
	}

	/**
	 * Instantiates a new service exception.
	 *
	 * @param status the status
	 * @param cause the cause
	 */
	public ServiceException(HttpStatus status, Throwable cause) {
		super(cause);
		this.statusCode = status;
	}
}

