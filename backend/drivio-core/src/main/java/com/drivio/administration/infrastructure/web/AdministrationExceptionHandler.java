
package com.drivio.administration.infrastructure.web;

import com.drivio.administration.infrastructure.web.controller.AdministrationAuditController;
import com.drivio.driver.domain.exception.AdministratorAccessDeniedException;
import com.drivio.iam.infrastructure.web.response.ErrorResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackageClasses = AdministrationAuditController.class)
public class AdministrationExceptionHandler {

    @ExceptionHandler(AdministratorAccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAdministratorAccessDenied() {
        ErrorResponse response = new ErrorResponse(
                HttpStatus.FORBIDDEN.value(),
                "ADMINISTRATOR_ACCESS_DENIED",
                "Administrator operation is not authorized.",
                Instant.now()
        );

        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }
}
