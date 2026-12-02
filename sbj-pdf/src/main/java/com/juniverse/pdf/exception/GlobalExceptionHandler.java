package com.juniverse.pdf.exception;

import com.juniverse.pdf.utils.Constants;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.net.URI;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

/**
 * @author Java Universe
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {


	/**
	 * Translates a {@link ServiceException} into a problem-detail response with its own status.
	 *
	 * @param ex the exception thrown by a service
	 * @param request the current HTTP request
	 * @return the error response
	 */
	@ExceptionHandler(ServiceException.class)
	public ResponseEntity<ProblemDetail> handleServiceException(
			ServiceException ex,
			HttpServletRequest request) {

		String trace = getTrace();
		log.error("ServiceException: {}", ex.getMessage());

		ProblemDetail error = ProblemDetail.forStatusAndDetail(
				ex.getStatusCode(), ex.getMessage());
		error.setTitle(ex.getStatusCode().getReasonPhrase());
		error.setType(URI.create(request.getRequestURI()));
		error.setProperty("timestamp", LocalDateTime.now(ZoneOffset.UTC));
		error.setProperty("status", ex.getStatusCode().value());
		error.setProperty("trace", trace);
		error.setProperty("message", ex.getMessage());
		return ResponseEntity.status(ex.getStatusCode()).body(error);
	}

	/**
	 * Translates any unexpected exception into a generic 500 problem-detail response.
	 *
	 * @param ex the unexpected exception
	 * @param request the current HTTP request
	 * @return the error response
	 */
	@ExceptionHandler(Exception.class)
	public ResponseEntity<ProblemDetail> handleException(
			Exception ex,
			HttpServletRequest request) {

		String trace = getTrace();
		log.error("Unexpected error: {}", ex.getMessage());

		ProblemDetail error = ProblemDetail.forStatusAndDetail(
				HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage());
		error.setTitle(HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase());
		error.setType(URI.create(request.getRequestURI()));
		error.setProperty("timestamp", LocalDateTime.now(ZoneOffset.UTC));
		error.setProperty("status", HttpStatus.INTERNAL_SERVER_ERROR.value());
		error.setProperty("trace", trace);
		error.setProperty("message", "An internal server error has occurred");
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
	}
	/**
	 * Gets the trace identifier of the current request.
	 *
	 * @return the trace id from the logging context, or an empty string if none
	 */
	private String getTrace() {
		return Optional.ofNullable(MDC.get(Constants.TRACE_TX))
				.orElse("");
	}
}
