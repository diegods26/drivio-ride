package com.drivio.bootstrap.security;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.web.csrf.DefaultCsrfToken;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BrowserLoginControllerTest {

    private BrowserLoginController createController() {
        return new BrowserLoginController(new ClassPathResource("login-page.html"));
    }

    @Test
    void shouldRenderBrandedLoginPageWithCsrfToken() {
        var controller = createController();
        var csrfToken = new DefaultCsrfToken("_csrf", "_csrf", "csrf-token-value");

        String page = controller.login(null, null, csrfToken);

        assertTrue(page.contains("<title>Entrar | Drivio Driver</title>"));
        assertTrue(page.contains("name=\"_csrf\" value=\"csrf-token-value\""));
        assertTrue(page.contains("name=\"username\""));
        assertTrue(page.contains("name=\"password\""));
        assertTrue(page.contains("action=\"/login\""));
    }

    @Test
    void shouldShowGenericMessageAfterInvalidCredentials() {
        var controller = createController();
        var csrfToken = new DefaultCsrfToken("_csrf", "_csrf", "csrf-token-value");

        String page = controller.login("true", null, csrfToken);

        assertTrue(page.contains("E-mail ou senha inválidos."));
        assertFalse(page.contains(">true<"));
    }

    @Test
    void shouldShowConfirmationAfterLogout() {
        var controller = createController();
        var csrfToken = new DefaultCsrfToken("_csrf", "_csrf", "csrf-token-value");

        String page = controller.login(null, "true", csrfToken);

        assertTrue(page.contains("Você saiu da sua conta com segurança."));
    }
}
