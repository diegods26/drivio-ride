package com.drivio.administration.infrastructure.web.controller;

import com.drivio.driver.domain.exception.AdministratorAccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AdministrationExceptionHandlerTestController {

    @GetMapping("/test/administrator-access-denied")
    public String administratorAccessDenied() {
        throw new AdministratorAccessDeniedException();
    }
}