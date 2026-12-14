package com.drivio.bootstrap.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthorizationServerIntegrationTest {

    private static final String PASSENGER_CLIENT_ID = "drivio-passenger-mobile";
    private static final String DRIVER_CLIENT_ID = "drivio-driver-mobile";
    private static final String PASSENGER_REDIRECT_URI = "drivio-passenger://oauth/callback";
    private static final String DRIVER_REDIRECT_URI = "drivio-driver://oauth/callback";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldRenderBrowserLoginPageForAuthorizationCodeFlow() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .content().contentTypeCompatibleWith("text/html"));
    }

    @Test
    void shouldReturnStandardJsonWhenApiRequestIsUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/passengers/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"))
                .andExpect(jsonPath("$.message")
                        .value("Authentication is required to access this resource."));
    }

    @Test
    @WithMockUser(username = "passenger@example.com", roles = "PASSENGER")
    void shouldReturnStandardJsonWhenUserDoesNotHaveRequiredRole() throws Exception {
        mockMvc.perform(get("/api/v1/admin/audit"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"))
                .andExpect(jsonPath("$.message")
                        .value("You do not have permission to perform this action."));
    }

    @Test
    void shouldRedirectUnauthenticatedAuthorizationRequestToLoginPage() throws Exception {
        PkceChallenge pkce = createPkceChallenge();

        mockMvc.perform(get("/oauth2/authorize")
                        .header("Accept", "text/html")
                        .queryParam("response_type", "code")
                        .queryParam("client_id", PASSENGER_CLIENT_ID)
                        .queryParam("redirect_uri", PASSENGER_REDIRECT_URI)
                        .queryParam("scope", "api.read")
                        .queryParam("state", "browser-login-state")
                        .queryParam("code_challenge", pkce.challenge())
                        .queryParam("code_challenge_method", "S256"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    @WithMockUser(username = "passenger@example.com", roles = "PASSENGER")
    void shouldAuthorizePassengerWithPkceAndIssueRefreshToken() throws Exception {
        PkceChallenge pkce = createPkceChallenge();
        String authorizationCode = authorize(PASSENGER_CLIENT_ID, PASSENGER_REDIRECT_URI, pkce, "passenger-state");

        MvcResult tokenResult = mockMvc.perform(post("/oauth2/token")
                        .param("grant_type", "authorization_code")
                        .param("client_id", PASSENGER_CLIENT_ID)
                        .param("redirect_uri", PASSENGER_REDIRECT_URI)
                        .param("code", authorizationCode)
                        .param("code_verifier", pkce.verifier()))
                .andExpect(status().isOk())
                .andReturn();

        String tokenResponse = tokenResult.getResponse().getContentAsString();
        assertThat(tokenResponse).contains("\"access_token\"");
        assertThat(tokenResponse).contains("\"refresh_token\"");
        int expiresIn = extractJsonInteger(tokenResponse, "expires_in");
        assertThat(expiresIn).isBetween(1, 900);
    }

    @Test
    @WithMockUser(username = "passenger@example.com", roles = "PASSENGER")
    void shouldRejectAuthorizationCodeExchangeWithoutPkceVerifier() throws Exception {
        PkceChallenge pkce = createPkceChallenge();
        String authorizationCode = authorize(
                PASSENGER_CLIENT_ID, PASSENGER_REDIRECT_URI, pkce, "missing-verifier-state"
        );

        mockMvc.perform(post("/oauth2/token")
                        .param("grant_type", "authorization_code")
                        .param("client_id", PASSENGER_CLIENT_ID)
                        .param("redirect_uri", PASSENGER_REDIRECT_URI)
                        .param("code", authorizationCode))
                .andExpect(status().is4xxClientError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    @WithMockUser(username = "driver@example.com", roles = "DRIVER")
    void shouldAuthorizeDriverUsingItsOwnRedirectUri() throws Exception {
        PkceChallenge pkce = createPkceChallenge();

        mockMvc.perform(get("/oauth2/authorize")
                        .queryParam("response_type", "code")
                        .queryParam("client_id", DRIVER_CLIENT_ID)
                        .queryParam("redirect_uri", DRIVER_REDIRECT_URI)
                        .queryParam("scope", "api.read")
                        .queryParam("state", "driver-state")
                        .queryParam("code_challenge", pkce.challenge())
                        .queryParam("code_challenge_method", "S256"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern(DRIVER_REDIRECT_URI + "?code=*&state=driver-state"));
    }

    @Test
    @WithMockUser(username = "driver@example.com", roles = "DRIVER")
    void shouldIssueRefreshTokenToDriverPublicClient() throws Exception {
        PkceChallenge pkce = createPkceChallenge();
        String authorizationCode = authorize(DRIVER_CLIENT_ID, DRIVER_REDIRECT_URI, pkce, "driver-refresh-state");

        String tokenResponse = mockMvc.perform(post("/oauth2/token")
                        .param("grant_type", "authorization_code")
                        .param("client_id", DRIVER_CLIENT_ID)
                        .param("redirect_uri", DRIVER_REDIRECT_URI)
                        .param("code", authorizationCode)
                        .param("code_verifier", pkce.verifier()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(extractJsonString(tokenResponse, "refresh_token")).isNotBlank();
    }

    @Test
    @WithMockUser(username = "passenger@example.com", roles = "PASSENGER")
    void shouldRejectRefreshTokenUsedByDifferentMobileClient() throws Exception {
        PkceChallenge pkce = createPkceChallenge();
        String authorizationCode = authorize(PASSENGER_CLIENT_ID, PASSENGER_REDIRECT_URI, pkce, "cross-client-state");

        String tokenResponse = mockMvc.perform(post("/oauth2/token")
                        .param("grant_type", "authorization_code")
                        .param("client_id", PASSENGER_CLIENT_ID)
                        .param("redirect_uri", PASSENGER_REDIRECT_URI)
                        .param("code", authorizationCode)
                        .param("code_verifier", pkce.verifier()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String passengerRefreshToken = extractJsonString(tokenResponse, "refresh_token");
        assertThat(passengerRefreshToken).isNotBlank();

        mockMvc.perform(post("/oauth2/token")
                        .param("grant_type", "refresh_token")
                        .param("client_id", DRIVER_CLIENT_ID)
                        .param("refresh_token", passengerRefreshToken))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser(username = "passenger@example.com", roles = "PASSENGER")
    void shouldRotateRefreshTokenAndRejectItsReuse() throws Exception {
        PkceChallenge pkce = createPkceChallenge();
        String authorizationCode = authorize(PASSENGER_CLIENT_ID, PASSENGER_REDIRECT_URI, pkce, "rotation-state");

        String initialTokenResponse = mockMvc.perform(post("/oauth2/token")
                        .param("grant_type", "authorization_code")
                        .param("client_id", PASSENGER_CLIENT_ID)
                        .param("redirect_uri", PASSENGER_REDIRECT_URI)
                        .param("code", authorizationCode)
                        .param("code_verifier", pkce.verifier()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String originalRefreshToken = extractJsonString(initialTokenResponse, "refresh_token");
        assertThat(originalRefreshToken).isNotBlank();

        String refreshedResponse = mockMvc.perform(post("/oauth2/token")
                        .param("grant_type", "refresh_token")
                        .param("client_id", PASSENGER_CLIENT_ID)
                        .param("refresh_token", originalRefreshToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String rotatedRefreshToken = extractJsonString(refreshedResponse, "refresh_token");
        assertThat(rotatedRefreshToken).isNotBlank().isNotEqualTo(originalRefreshToken);

        mockMvc.perform(post("/oauth2/token")
                        .param("grant_type", "refresh_token")
                        .param("client_id", PASSENGER_CLIENT_ID)
                        .param("refresh_token", originalRefreshToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "passenger@example.com", roles = "PASSENGER")
    void shouldRejectRedirectUriRegisteredForAnotherMobileApplication() throws Exception {
        PkceChallenge pkce = createPkceChallenge();

        mockMvc.perform(get("/oauth2/authorize")
                        .queryParam("response_type", "code")
                        .queryParam("client_id", PASSENGER_CLIENT_ID)
                        .queryParam("redirect_uri", DRIVER_REDIRECT_URI)
                        .queryParam("scope", "api.read")
                        .queryParam("state", "invalid-redirect")
                        .queryParam("code_challenge", pkce.challenge())
                        .queryParam("code_challenge_method", "S256"))
                .andExpect(status().is4xxClientError());
    }

    private String authorize(String clientId, String redirectUri, PkceChallenge pkce, String state) throws Exception {
        MvcResult result = mockMvc.perform(get("/oauth2/authorize")
                        .queryParam("response_type", "code")
                        .queryParam("client_id", clientId)
                        .queryParam("redirect_uri", redirectUri)
                        .queryParam("scope", "api.read")
                        .queryParam("state", state)
                        .queryParam("code_challenge", pkce.challenge())
                        .queryParam("code_challenge_method", "S256"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern(redirectUri + "?code=*&state=" + state))
                .andReturn();

        String location = result.getResponse().getHeader("Location");
        assertThat(location).isNotNull();
        String authorizationCode = extractQueryParameter(URI.create(location).getRawQuery(), "code");
        assertThat(authorizationCode).isNotBlank();
        assertThat(extractQueryParameter(URI.create(location).getRawQuery(), "state")).isEqualTo(state);
        return authorizationCode;
    }

    private static PkceChallenge createPkceChallenge() throws Exception {
        byte[] randomBytes = new byte[32];
        new SecureRandom().nextBytes(randomBytes);
        String verifier = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        return new PkceChallenge(verifier, challenge);
    }

    private static String extractQueryParameter(String query, String parameter) {
        for (String pair : query.split("&")) {
            String[] keyValue = pair.split("=", 2);
            if (keyValue.length == 2 && keyValue[0].equals(parameter)) {
                return URLDecoder.decode(keyValue[1], StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private static String extractJsonString(String json, String property) {
        String marker = "\"" + property + "\":\"";
        int start = json.indexOf(marker);
        if (start < 0) {
            return null;
        }
        start += marker.length();
        int end = json.indexOf('"', start);
        return end < 0 ? null : json.substring(start, end);
    }

    private static int extractJsonInteger(String json, String property) {
        String marker = "\"" + property + "\":";
        int start = json.indexOf(marker);
        if (start < 0) {
            throw new AssertionError("JSON property not found: " + property);
        }
        start += marker.length();
        int end = start;
        while (end < json.length() && Character.isDigit(json.charAt(end))) {
            end++;
        }
        if (end == start) {
            throw new AssertionError("JSON property is not an integer: " + property);
        }
        return Integer.parseInt(json.substring(start, end));
    }

    private record PkceChallenge(String verifier, String challenge) { }
}
