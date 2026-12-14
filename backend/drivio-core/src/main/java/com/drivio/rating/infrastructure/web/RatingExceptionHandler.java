package com.drivio.rating.infrastructure.web;

import com.drivio.iam.infrastructure.web.response.ErrorResponse;
import com.drivio.rating.infrastructure.web.controller.RatingController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice(basePackageClasses = RatingController.class)
public class RatingExceptionHandler {
    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<ErrorResponse> accessDenied() {
        return response(HttpStatus.FORBIDDEN, "RATING_ACCESS_DENIED", "Rating access denied");
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> conflict() {
        return response(HttpStatus.CONFLICT, "RATING_STATE_CONFLICT", "Rating operation is not allowed");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> invalid() {
        return response(HttpStatus.BAD_REQUEST, "INVALID_RATING_INPUT", "Rating input is invalid");
    }

    private ResponseEntity<ErrorResponse> response(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(status.value(), code, message, Instant.now()));
    }
}
