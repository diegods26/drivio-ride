package com.drivio.payment.infrastructure.web;

import com.drivio.iam.infrastructure.web.response.ErrorResponse;
import com.drivio.payment.infrastructure.web.controller.PaymentController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice(basePackageClasses = PaymentController.class)
public class PaymentExceptionHandler {

    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied() {
        return response(HttpStatus.FORBIDDEN, "PAYMENT_ACCESS_DENIED", "Payment access denied");
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleConflict() {
        return response(HttpStatus.CONFLICT, "PAYMENT_STATE_CONFLICT", "Payment operation is not allowed in the current state");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleInvalidInput() {
        return response(HttpStatus.BAD_REQUEST, "INVALID_PAYMENT_INPUT", "Payment input is invalid");
    }

    private ResponseEntity<ErrorResponse> response(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(status.value(), code, message, Instant.now()));
    }
}
