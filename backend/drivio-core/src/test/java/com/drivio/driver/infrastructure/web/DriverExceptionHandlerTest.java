
package com.drivio.driver.infrastructure.web;

import com.drivio.driver.domain.exception.DriverAccessDeniedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DriverExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new TestController())
                .setControllerAdvice(new DriverExceptionHandler())
                .build();
    }

    @Test
    void shouldReturnForbiddenWhenDriverAccessIsDenied() throws Exception {
        mockMvc.perform(get("/test/driver-access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("DRIVER_ACCESS_DENIED"))
                .andExpect(jsonPath("$.message")
                        .value("Driver operation is not authorized"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @RestController
    static class TestController {

        @GetMapping("/test/driver-access-denied")
        String driverAccessDenied() {
            throw new DriverAccessDeniedException();
        }
    }
}
