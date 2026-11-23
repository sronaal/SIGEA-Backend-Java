package com.sigea.common.exception;

import java.time.Instant;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.sigea.common.response.ApiError;

/**
 * Central error contract (Req 7): every handled failure becomes an {@link ApiError}. Extending
 * {@link ResponseEntityExceptionHandler} keeps framework client errors at their true 4xx status.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    public static final String VALIDATION_ERROR = "VALIDATION_ERROR";
    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";
    public static final String FILE_TOO_LARGE = "FILE_TOO_LARGE";

    private static final String VALIDATION_FALLBACK_MESSAGE = "Request validation failed.";
    private static final String INTERNAL_ERROR_MESSAGE = "An unexpected error occurred. Please try again later.";

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return build(HttpStatus.BAD_REQUEST, VALIDATION_ERROR, validationMessage(exception), headers, request);
    }

    /**
     * Rebuilds every framework client error as {@link ApiError} while preserving the response headers the
     * framework supplied (RFC 9110: {@code Allow} for 405, {@code Accept} for 415, etc.).
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        return build(status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR,
                status != null ? status.name() : INTERNAL_ERROR,
                status != null ? status.getReasonPhrase() : INTERNAL_ERROR_MESSAGE, headers, request);
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Object> handleApiException(ApiException exception, WebRequest request) {
        return build(exception.getStatus(), exception.getErrorCode(), exception.getMessage(), HttpHeaders.EMPTY,
                request);
    }

    /**
     * The container rejects an upload that exceeds the configured multipart limits before the
     * controller runs; the client still deserves the central contract, as a 400 rather than the
     * framework 413.
     */
    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(
            MaxUploadSizeExceededException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return build(HttpStatus.BAD_REQUEST, FILE_TOO_LARGE,
                "The uploaded file exceeds the maximum allowed size of 10 MB.", headers, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception exception, WebRequest request) {
        log.error("Unhandled exception handling {}", request.getDescription(true), exception);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, INTERNAL_ERROR, INTERNAL_ERROR_MESSAGE, HttpHeaders.EMPTY, request);
    }

    private String validationMessage(MethodArgumentNotValidException exception) {
        String joined = exception.getBindingResult().getFieldErrors().stream()
                .map(this::describeFieldError)
                .distinct()
                .sorted()
                .collect(Collectors.joining("; "));
        return joined.isEmpty() ? VALIDATION_FALLBACK_MESSAGE : joined;
    }

    private String describeFieldError(FieldError fieldError) {
        return fieldError.getField() + ": " + fieldError.getDefaultMessage();
    }

    private ResponseEntity<Object> build(
            HttpStatus status, String error, String message, HttpHeaders headers, WebRequest request) {
        String uri = request instanceof ServletWebRequest servletRequest
                ? servletRequest.getRequest().getRequestURI()
                : request.getDescription(false);
        return new ResponseEntity<>(new ApiError(Instant.now(), status.value(), error, message, uri), headers, status);
    }

}
