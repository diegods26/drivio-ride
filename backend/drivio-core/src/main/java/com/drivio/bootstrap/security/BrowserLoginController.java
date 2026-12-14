package com.drivio.bootstrap.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Serves the branded browser login page used by the OAuth2 Authorization Code
 * + PKCE flow. Spring Security still processes POST /login.
 */
@Controller
public class BrowserLoginController {

    private final String pageTemplate;

    public BrowserLoginController(
            @Value("classpath:login-page.html") Resource loginPage
    ) {
        try (var input = loginPage.getInputStream()) {
            this.pageTemplate = StreamUtils.copyToString(input, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load the Drivio login page template.", exception);
        }
    }

    @GetMapping(value = "/login", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String login(
            @RequestParam(name = "error", required = false) String error,
            @RequestParam(name = "logout", required = false) String logout,
            CsrfToken csrfToken
    ) {
        String feedback = "";
        if (error != null) {
            feedback = "<p class=\"feedback\" role=\"alert\">E-mail ou senha inválidos. "
                    + "Verifique os dados e tente novamente.</p>";
        } else if (logout != null) {
            feedback = "<p class=\"feedback success\" role=\"status\">"
                    + "Você saiu da sua conta com segurança.</p>";
        }

        return pageTemplate
                .replace("{{CSRF_PARAMETER}}", HtmlUtils.htmlEscape(csrfToken.getParameterName()))
                .replace("{{CSRF_TOKEN}}", HtmlUtils.htmlEscape(csrfToken.getToken()))
                .replace("{{FEEDBACK}}", feedback);
    }
}
