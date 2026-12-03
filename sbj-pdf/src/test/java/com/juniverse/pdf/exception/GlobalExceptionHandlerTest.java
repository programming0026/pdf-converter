package com.juniverse.pdf.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.juniverse.pdf.utils.Constants;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.FieldError;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/**
 * Tests of {@link GlobalExceptionHandler}.
 *
 * @author Java Universe
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/pdf/demo");

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> errorsOf(ProblemDetail detail) {
        return (Map<String, String>) detail.getProperties().get("errors");
    }

    private static void assertCommon(ResponseEntity<ProblemDetail> response, HttpStatus status) {
        assertEquals(status, response.getStatusCode());
        ProblemDetail body = response.getBody();
        assertNotNull(body);
        assertEquals(status.value(), body.getStatus());
        assertEquals(status.getReasonPhrase(), body.getTitle());
        assertEquals("/api/pdf/demo", body.getType().toString());
        assertNotNull(body.getProperties().get("timestamp"));
        assertEquals(status.value(), body.getProperties().get("status"));
    }

    @Test
    void serviceExceptionKeepsItsOwnStatusAndMessage() {
        MDC.put(Constants.TRACE_TX, "trace-1");

        ResponseEntity<ProblemDetail> response =
                handler.handleServiceException(new ServiceException(HttpStatus.BAD_REQUEST, "bad file"), request);

        assertCommon(response, HttpStatus.BAD_REQUEST);
        ProblemDetail body = response.getBody();
        assertEquals("bad file", body.getDetail());
        assertEquals("bad file", body.getProperties().get("message"));
        assertEquals("trace-1", body.getProperties().get("trace"));
    }

    @Test
    void traceIsEmptyWhenThereIsNoTraceInTheContext() {
        ResponseEntity<ProblemDetail> response =
                handler.handleServiceException(new ServiceException(HttpStatus.CONFLICT, "x"), request);

        assertEquals("", response.getBody().getProperties().get("trace"));
    }

    @Test
    void unexpectedExceptionBecomesAGeneric500() {
        ResponseEntity<ProblemDetail> response = handler.handleException(new IllegalStateException("secret detail"), request);

        assertCommon(response, HttpStatus.INTERNAL_SERVER_ERROR);
        assertEquals("Ocurrió un error interno del servidor", response.getBody().getProperties().get("message"));
    }

    @Test
    void handlerMethodValidationListsEachInvalidParameter() {
        MethodParameter named = mock(MethodParameter.class);
        when(named.getParameterName()).thenReturn("start");
        MethodParameter unnamed = mock(MethodParameter.class);
        when(unnamed.getParameterName()).thenReturn(null);
        when(unnamed.getParameterIndex()).thenReturn(2);

        ParameterValidationResult first = mock(ParameterValidationResult.class);
        when(first.getMethodParameter()).thenReturn(named);
        when(first.getResolvableErrors()).thenReturn(List.of(
                new DefaultMessageSourceResolvable(new String[] {"a"}, null, "debe ser al menos 1"),
                new DefaultMessageSourceResolvable(new String[] {"b"}, null, "no puede ser nulo")));
        ParameterValidationResult second = mock(ParameterValidationResult.class);
        when(second.getMethodParameter()).thenReturn(unnamed);
        when(second.getResolvableErrors()).thenReturn(List.of(
                new DefaultMessageSourceResolvable(new String[] {"c"}, null, "invalido")));

        HandlerMethodValidationException ex = mock(HandlerMethodValidationException.class);
        when(ex.getParameterValidationResults()).thenReturn(List.of(first, second));

        ResponseEntity<ProblemDetail> response = handler.handleHandlerMethodValidation(ex, request);

        assertCommon(response, HttpStatus.BAD_REQUEST);
        assertEquals("La validación falló", response.getBody().getDetail());
        Map<String, String> errors = errorsOf(response.getBody());
        assertEquals("debe ser al menos 1; no puede ser nulo", errors.get("start"));
        assertEquals("invalido", errors.get("arg2"));
    }

    /** Bean used to produce real constraint violations. */
    static class Sample {
        @NotBlank(message = "no puede estar vacío")
        String name = "";
    }

    @Test
    void constraintViolationListsEachProperty() {
        var violations = Validation.buildDefaultValidatorFactory().getValidator().validate(new Sample());

        ResponseEntity<ProblemDetail> response =
                handler.handleConstraintViolation(new ConstraintViolationException(violations), request);

        assertCommon(response, HttpStatus.BAD_REQUEST);
        assertEquals("no puede estar vacío", errorsOf(response.getBody()).get("name"));
    }

    @Test
    void methodArgumentNotValidListsEachField() {
        BindingResult bindingResult = mock(BindingResult.class);
        when(bindingResult.getFieldErrors()).thenReturn(List.of(
                new FieldError("obj", "email", "formato inválido"),
                new FieldError("obj", "age", null, false, null, null, null)));
        MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
        when(ex.getBindingResult()).thenReturn(bindingResult);

        ResponseEntity<ProblemDetail> response = handler.handleMethodArgumentNotValid(ex, request);

        assertCommon(response, HttpStatus.BAD_REQUEST);
        Map<String, String> errors = errorsOf(response.getBody());
        assertEquals("formato inválido", errors.get("email"));
        assertEquals("null", errors.get("age"));
    }

    @Test
    void missingRequestParameterNamesTheParameter() {
        ResponseEntity<ProblemDetail> response = handler.handleMissingParameter(
                new MissingServletRequestParameterException("angle", "String"), request);

        assertCommon(response, HttpStatus.BAD_REQUEST);
        assertEquals("Falta el parámetro obligatorio: angle", response.getBody().getDetail());
        assertEquals("es obligatorio", errorsOf(response.getBody()).get("angle"));
    }

    @Test
    void missingRequestPartNamesThePart() {
        ResponseEntity<ProblemDetail> response = handler.handleMissingParameter(
                new MissingServletRequestPartException("file"), request);

        assertCommon(response, HttpStatus.BAD_REQUEST);
        assertEquals("Falta el parámetro obligatorio: file", response.getBody().getDetail());
        assertTrue(errorsOf(response.getBody()).containsKey("file"));
    }

    @Test
    void typeMismatchNamesTheParameterAndTheValue() {
        MethodArgumentTypeMismatchException ex = mock(MethodArgumentTypeMismatchException.class);
        when(ex.getName()).thenReturn("angle");
        when(ex.getValue()).thenReturn("DEGREE_1");

        ResponseEntity<ProblemDetail> response = handler.handleTypeMismatch(ex, request);

        assertCommon(response, HttpStatus.BAD_REQUEST);
        assertEquals("Valor no válido para el parámetro: angle", response.getBody().getDetail());
        assertEquals("valor no válido 'DEGREE_1'", errorsOf(response.getBody()).get("angle"));
    }

    @Test
    void methodNotAllowedKeepsItsStatusAndAllowHeader() {
        var ex = new org.springframework.web.HttpRequestMethodNotSupportedException("GET", List.of("POST"));

        ResponseEntity<ProblemDetail> response = handler.handleFrameworkError(ex, request);

        assertCommon(response, HttpStatus.METHOD_NOT_ALLOWED);
        assertEquals(List.of("POST"), response.getHeaders().getAllow().stream().map(Object::toString).toList());
    }

    @Test
    void unsupportedMediaTypeKeepsItsStatus() {
        var ex = new org.springframework.web.HttpMediaTypeNotSupportedException(
                org.springframework.http.MediaType.TEXT_PLAIN,
                List.of(org.springframework.http.MediaType.MULTIPART_FORM_DATA));

        ResponseEntity<ProblemDetail> response = handler.handleFrameworkError(ex, request);

        assertCommon(response, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    void unknownResourceIsA404() {
        var ex = new org.springframework.web.servlet.resource.NoResourceFoundException(
                org.springframework.http.HttpMethod.GET, "/nope", "nope");

        assertCommon(handler.handleFrameworkError(ex, request), HttpStatus.NOT_FOUND);
    }

    @Test
    void uploadAboveTheLimitIsA413() {
        ResponseEntity<ProblemDetail> response = handler.handleMaxUploadSize(
                new org.springframework.web.multipart.MaxUploadSizeExceededException(100), request);

        assertCommon(response, HttpStatus.CONTENT_TOO_LARGE);
        assertEquals("El archivo supera el tamaño máximo permitido", response.getBody().getDetail());
    }

    @Test
    void errorResponsesUseTheProblemJsonContentType() {
        var serviceError = handler.handleServiceException(new ServiceException(HttpStatus.BAD_REQUEST, "x"), request);
        var serverError = handler.handleException(new IllegalStateException("boom"), request);
        var validationError = handler.handleMissingParameter(
                new MissingServletRequestParameterException("angle", "String"), request);

        for (ResponseEntity<ProblemDetail> response : List.of(serviceError, serverError, validationError)) {
            assertEquals(org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON,
                    response.getHeaders().getContentType());
        }
    }

    @Test
    void aServerSideServiceExceptionKeepsItsStatus() {
        ResponseEntity<ProblemDetail> response = handler.handleServiceException(
                new ServiceException(HttpStatus.INTERNAL_SERVER_ERROR, "no se pudo", new java.io.IOException("io")), request);

        assertCommon(response, HttpStatus.INTERNAL_SERVER_ERROR);
        assertEquals("no se pudo", response.getBody().getDetail());
    }
}
