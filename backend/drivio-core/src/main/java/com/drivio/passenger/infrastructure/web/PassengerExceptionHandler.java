package com.drivio.passenger.infrastructure.web;

import com.drivio.iam.infrastructure.web.response.ErrorResponse;
import com.drivio.passenger.domain.exception.PassengerAccessDeniedException;
import com.drivio.passenger.infrastructure.web.controller.PassengerProfileController;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice(basePackageClasses = PassengerProfileController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class PassengerExceptionHandler {

    @ExceptionHandler(PassengerAccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied() {
        ErrorResponse response = new ErrorResponse(
                HttpStatus.FORBIDDEN.value(),
                "PASSENGER_ACCESS_DENIED",
                "Passenger access denied",
                Instant.now()
        );
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }
}