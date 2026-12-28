package com.drivio.administration.infrastructure.web;

import com.drivio.administration.infrastructure.web.controller.AdministrationExceptionHandlerTestController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdministrationExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(
                        new AdministrationExceptionHandlerTestController()
                )
                .setControllerAdvice(new AdministrationExceptionHandler())
                .build();
    }

    @Test
    void shouldReturnForbiddenWhenAdministratorAccessIsDenied() throws Exception {
        mockMvc.perform(get("/test/administrator-access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code")
                        .value("ADMINISTRATOR_ACCESS_DENIED"))
                .andExpect(jsonPath("$.message")
                        .value("Administrator operation is not authorized."))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }
}