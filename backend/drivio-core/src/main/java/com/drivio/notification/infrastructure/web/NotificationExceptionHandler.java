package com.drivio.notification.infrastructure.web;

import com.drivio.iam.infrastructure.web.response.ErrorResponse;
import com.drivio.notification.infrastructure.web.controller.NotificationController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice(basePackageClasses = NotificationController.class)
public class NotificationExceptionHandler {
    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<ErrorResponse> accessDenied() {
        return response(HttpStatus.FORBIDDEN, "NOTIFICATION_ACCESS_DENIED", "Notification access denied");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> invalid() {
        return response(HttpStatus.BAD_REQUEST, "INVALID_NOTIFICATION_INPUT", "Notification input is invalid");
    }

    private ResponseEntity<ErrorResponse> response(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(status.value(), code, message, Instant.now()));
    }
}
