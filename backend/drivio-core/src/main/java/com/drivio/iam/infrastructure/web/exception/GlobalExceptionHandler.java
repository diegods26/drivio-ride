package com.drivio.iam.infrastructure.web.exception;

import com.drivio.driver.domain.exception.AdministratorAccessDeniedException;
import com.drivio.iam.domain.exception.CpfAlreadyExistsException;
import com.drivio.iam.domain.exception.EmailAlreadyExistsException;
import com.drivio.iam.domain.exception.InvalidCpfException;
import com.drivio.iam.domain.exception.InvalidEmailException;
import com.drivio.iam.domain.exception.InvalidPasswordException;
import com.drivio.iam.infrastructure.web.response.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String INTERNAL_ERROR_MESSAGE =
            "An unexpected error occurred. Please try again later.";

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(
            MethodArgumentNotValidException exception
    ) {
        String message = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .findFirst()
                .orElse("Invalid request");

        return response(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ResponseEntity<ErrorResponse> handleEmailAlreadyExists(
            EmailAlreadyExistsException exception
    ) {
        return response(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", "Email already exists");
    }

    @ExceptionHandler(CpfAlreadyExistsException.class)
    public ResponseEntity<ErrorResponse> handleCpfAlreadyExists(
            CpfAlreadyExistsException exception
    ) {
        return response(HttpStatus.CONFLICT, "CPF_ALREADY_EXISTS", "CPF already exists");
    }

    @ExceptionHandler(InvalidCpfException.class)
    public ResponseEntity<ErrorResponse> handleInvalidCpf(InvalidCpfException exception) {
        return response(HttpStatus.BAD_REQUEST, "INVALID_CPF", exception.getMessage());
    }

    @ExceptionHandler(InvalidEmailException.class)
    public ResponseEntity<ErrorResponse> handleInvalidEmail(InvalidEmailException exception) {
        return response(HttpStatus.BAD_REQUEST, "INVALID_EMAIL", exception.getMessage());
    }

    @ExceptionHandler(InvalidPasswordException.class)
    public ResponseEntity<ErrorResponse> handleInvalidPassword(InvalidPasswordException exception) {
        return response(HttpStatus.BAD_REQUEST, "INVALID_PASSWORD", exception.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleMalformedRequest(HttpMessageNotReadableException exception) {
        return response(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "The request body is invalid or malformed.");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingRequestParameter(
            MissingServletRequestParameterException exception
    ) {
        return response(HttpStatus.BAD_REQUEST, "MISSING_REQUEST_PARAMETER", "A required request parameter is missing.");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRequestParameter(
            MethodArgumentTypeMismatchException exception
    ) {
        return response(HttpStatus.BAD_REQUEST, "INVALID_REQUEST_PARAMETER", "A request parameter has an invalid value.");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotAllowed(HttpRequestMethodNotSupportedException exception) {
        return response(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "The HTTP method is not supported for this resource.");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleUnsupportedMediaType(HttpMediaTypeNotSupportedException exception) {
        return response(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "The request content type is not supported.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleResourceNotFound(NoResourceFoundException exception) {
        return response(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "The requested resource was not found.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpectedException(Exception exception) {
        LOGGER.error("Unhandled exception while processing HTTP request", exception);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", INTERNAL_ERROR_MESSAGE);
    }

    @ExceptionHandler(AdministratorAccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAdministratorAccessDenied(
            AdministratorAccessDeniedException exception
    ) {
        return response(
                HttpStatus.FORBIDDEN,
                "ADMINISTRATOR_ACCESS_DENIED",
                "Administrator operation is not authorized."
        );
    }

    private ResponseEntity<ErrorResponse> response(HttpStatus status, String code, String message) {
        ErrorResponse error = new ErrorResponse(status.value(), code, message, Instant.now());
        return ResponseEntity.status(status).body(error);
    }
}
