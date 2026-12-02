package com.juniverse.pdf.exception;

import com.juniverse.pdf.utils.Constants;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import jakarta.validation.ConstraintViolationException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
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
		error.setProperty("message", "Ocurrió un error interno del servidor");
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error);
	}
	/**
	 * Translates a failed validation of the controller parameters (annotations such as
	 * {@code @Min} or {@code @NotBlank}) into a 400 response listing each invalid parameter.
	 *
	 * @param ex the validation exception
	 * @param request the current HTTP request
	 * @return the error response
	 */
	@ExceptionHandler(HandlerMethodValidationException.class)
	public ResponseEntity<ProblemDetail> handleHandlerMethodValidation(
			HandlerMethodValidationException ex,
			HttpServletRequest request) {

		Map<String, String> errors = new LinkedHashMap<>();
		ex.getParameterValidationResults().forEach(result -> {
			String name = result.getMethodParameter().getParameterName();
			String key = name != null ? name : "arg" + result.getMethodParameter().getParameterIndex();
			String message = result.getResolvableErrors().stream()
					.map(MessageSourceResolvable::getDefaultMessage)
					.collect(java.util.stream.Collectors.joining("; "));
			errors.put(key, message);
		});
		return badRequest("La validación falló", errors, request);
	}

	/**
	 * Translates a bean-validation failure thrown by a {@code @Validated} bean into a 400 response.
	 *
	 * @param ex the validation exception
	 * @param request the current HTTP request
	 * @return the error response
	 */
	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ProblemDetail> handleConstraintViolation(
			ConstraintViolationException ex,
			HttpServletRequest request) {

		Map<String, String> errors = new LinkedHashMap<>();
		ex.getConstraintViolations().forEach(violation -> errors.put(
				violation.getPropertyPath().toString(), violation.getMessage()));
		return badRequest("La validación falló", errors, request);
	}

	/**
	 * Translates a failed validation of a request body into a 400 response listing each invalid field.
	 *
	 * @param ex the validation exception
	 * @param request the current HTTP request
	 * @return the error response
	 */
	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ProblemDetail> handleMethodArgumentNotValid(
			MethodArgumentNotValidException ex,
			HttpServletRequest request) {

		Map<String, String> errors = new LinkedHashMap<>();
		ex.getBindingResult().getFieldErrors().forEach(error -> errors.put(
				error.getField(), String.valueOf(error.getDefaultMessage())));
		return badRequest("La validación falló", errors, request);
	}

	/**
	 * Translates a missing request parameter or part into a 400 response.
	 *
	 * @param ex the exception thrown when a required parameter or part is absent
	 * @param request the current HTTP request
	 * @return the error response
	 */
	@ExceptionHandler({MissingServletRequestParameterException.class, MissingServletRequestPartException.class})
	public ResponseEntity<ProblemDetail> handleMissingParameter(
			Exception ex,
			HttpServletRequest request) {

		String name = ex instanceof MissingServletRequestParameterException param
				? param.getParameterName()
				: ((MissingServletRequestPartException) ex).getRequestPartName();
		return badRequest("Falta el parámetro obligatorio: " + name, Map.of(name, "es obligatorio"), request);
	}

	/**
	 * Translates a parameter with an invalid type or value (for example an unknown enum constant) into a 400 response.
	 *
	 * @param ex the type mismatch exception
	 * @param request the current HTTP request
	 * @return the error response
	 */
	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ProblemDetail> handleTypeMismatch(
			MethodArgumentTypeMismatchException ex,
			HttpServletRequest request) {

		return badRequest("Valor no válido para el parámetro: " + ex.getName(),
				Map.of(ex.getName(), "valor no válido '" + ex.getValue() + "'"), request);
	}

	/**
	 * Builds a 400 problem-detail response with the invalid parameters.
	 *
	 * @param message the general message
	 * @param errors the error message of each invalid parameter
	 * @param request the current HTTP request
	 * @return the error response
	 */
	private ResponseEntity<ProblemDetail> badRequest(String message, Map<String, String> errors,
			HttpServletRequest request) {

		log.warn("{}: {}", message, errors);
		ProblemDetail error = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, message);
		error.setTitle(HttpStatus.BAD_REQUEST.getReasonPhrase());
		error.setType(URI.create(request.getRequestURI()));
		error.setProperty("timestamp", LocalDateTime.now(ZoneOffset.UTC));
		error.setProperty("status", HttpStatus.BAD_REQUEST.value());
		error.setProperty("trace", getTrace());
		error.setProperty("message", message);
		error.setProperty("errors", errors);
		return ResponseEntity.badRequest().body(error);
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
