package com.drivio.iam.infrastructure.web.exception;

import com.drivio.driver.domain.exception.AdministratorAccessDeniedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new UnexpectedFailureController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldReturnSafeGenericResponseWhenUnexpectedExceptionOccurs() throws Exception {
        String responseBody = mockMvc.perform(get("/test/unexpected-error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message")
                        .value("An unexpected error occurred. Please try again later."))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(responseBody).doesNotContain("Sensitive database detail");
        assertThat(responseBody).doesNotContain("password");
    }

    @Test
    void shouldReturnBadRequestForMalformedJsonWithoutExposingParserDetails() throws Exception {
        String responseBody = mockMvc.perform(post("/test/malformed-json")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ invalid json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
                .andExpect(jsonPath("$.message")
                        .value("The request body is invalid or malformed."))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(responseBody).doesNotContain("JSON parse error");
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

    @RestController
    static class UnexpectedFailureController {

        @GetMapping("/test/unexpected-error")
        String fail() {
            throw new IllegalStateException("Sensitive database detail: password=secret");
        }

        @PostMapping("/test/malformed-json")
        void malformedJson(@RequestBody Payload payload) {
        }

        @GetMapping("/test/administrator-access-denied")
        String administratorAccessDenied() {
            throw new AdministratorAccessDeniedException();
        }
    }

    record Payload(String value) {
    }
}
