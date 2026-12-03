package com.juniverse.pdf.exception;

import com.juniverse.pdf.utils.Constants;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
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
		if (ex.getStatusCode().is5xxServerError()) {
			log.error("ServiceException: {}", ex.getMessage(), ex);
		} else {
			log.warn("ServiceException: {}", ex.getMessage());
		}

		ProblemDetail error = ProblemDetail.forStatusAndDetail(
				ex.getStatusCode(), ex.getMessage());
		error.setTitle(ex.getStatusCode().getReasonPhrase());
		error.setType(URI.create(request.getRequestURI()));
		error.setProperty("timestamp", LocalDateTime.now(ZoneOffset.UTC));
		error.setProperty("status", ex.getStatusCode().value());
		error.setProperty("trace", trace);
		error.setProperty("message", ex.getMessage());
		return ResponseEntity.status(ex.getStatusCode())
				.contentType(MediaType.APPLICATION_PROBLEM_JSON).body(error);
	}

	/**
	 * Translates the standard Spring MVC errors that carry their own status (405 method not allowed,
	 * 415 unsupported media type, 406 not acceptable, 404 not found) so they are not reported as 500.
	 *
	 * @param ex the Spring MVC exception, which always implements {@link ErrorResponse}
	 * @param request the current HTTP request
	 * @return the error response, with the headers the exception requires (for example {@code Allow})
	 */
	@ExceptionHandler({HttpRequestMethodNotSupportedException.class, HttpMediaTypeNotSupportedException.class,
			HttpMediaTypeNotAcceptableException.class, NoResourceFoundException.class})
	public ResponseEntity<ProblemDetail> handleFrameworkError(
			Exception ex,
			HttpServletRequest request) {

		ErrorResponse errorResponse = (ErrorResponse) ex;
		log.warn("{}: {}", ex.getClass().getSimpleName(), ex.getMessage());
		ResponseEntity<ProblemDetail> response = problem(errorResponse.getStatusCode(),
				errorResponse.getBody().getDetail(), request);
		return ResponseEntity.status(response.getStatusCode())
				.headers(errorResponse.getHeaders())
				.contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.body(response.getBody());
	}

	/**
	 * Translates an upload that exceeds the configured multipart limit into a 413 response.
	 *
	 * @param ex the exception thrown by the multipart resolver
	 * @param request the current HTTP request
	 * @return the error response
	 */
	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ProblemDetail> handleMaxUploadSize(
			MaxUploadSizeExceededException ex,
			HttpServletRequest request) {

		log.warn("Upload too large: {}", ex.getMessage());
		return problem(HttpStatus.CONTENT_TOO_LARGE, "El archivo supera el tamaño máximo permitido", request);
	}

	/**
	 * Builds a problem-detail response with the given status.
	 *
	 * @param status the HTTP status
	 * @param message the message for the client
	 * @param request the current HTTP request
	 * @return the error response
	 */
	private ResponseEntity<ProblemDetail> problem(HttpStatusCode status, String message,
			HttpServletRequest request) {

		ProblemDetail error = ProblemDetail.forStatusAndDetail(status, message);
		error.setTitle(HttpStatus.valueOf(status.value()).getReasonPhrase());
		error.setType(URI.create(request.getRequestURI()));
		error.setProperty("timestamp", LocalDateTime.now(ZoneOffset.UTC));
		error.setProperty("status", status.value());
		error.setProperty("trace", getTrace());
		error.setProperty("message", message);
		return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(error);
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
		log.error("Unexpected error: {}", ex.getMessage(), ex);

		ProblemDetail error = ProblemDetail.forStatusAndDetail(
				HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage());
		error.setTitle(HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase());
		error.setType(URI.create(request.getRequestURI()));
		error.setProperty("timestamp", LocalDateTime.now(ZoneOffset.UTC));
		error.setProperty("status", HttpStatus.INTERNAL_SERVER_ERROR.value());
		error.setProperty("trace", trace);
		error.setProperty("message", "Ocurrió un error interno del servidor");
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.contentType(MediaType.APPLICATION_PROBLEM_JSON).body(error);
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
	 * Translates a parameter with an invalid type or value (for example an unknown enum constant)
	 * into a 400 response.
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
		return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_PROBLEM_JSON).body(error);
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
