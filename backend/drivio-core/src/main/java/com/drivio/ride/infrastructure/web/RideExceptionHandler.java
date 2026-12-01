package com.drivio.ride.infrastructure.web;

import com.drivio.iam.infrastructure.web.response.ErrorResponse;
import com.drivio.ride.application.exception.RideAccessDeniedException;
import com.drivio.ride.infrastructure.web.controller.RideController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice(basePackageClasses = RideController.class)
public class RideExceptionHandler {

    @ExceptionHandler({SecurityException.class, RideAccessDeniedException.class})
    public ResponseEntity<ErrorResponse> handleAccessDenied() {
        return response(HttpStatus.FORBIDDEN, "RIDE_ACCESS_DENIED", "Ride access denied");
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleStateConflict() {
        return response(HttpStatus.CONFLICT, "RIDE_STATE_CONFLICT", "Ride operation is not allowed in the current state");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleInvalidInput() {
        return response(HttpStatus.BAD_REQUEST, "INVALID_RIDE_INPUT", "Ride input is invalid");
    }

    private static ResponseEntity<ErrorResponse> response(
            HttpStatus status,
            String code,
            String message
    ) {
        ErrorResponse response = new ErrorResponse(
                status.value(), code, message, Instant.now()
        );
        return ResponseEntity.status(status).body(response);
    }
}
