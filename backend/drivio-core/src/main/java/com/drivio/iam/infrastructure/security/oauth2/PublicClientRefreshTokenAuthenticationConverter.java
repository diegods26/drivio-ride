package com.drivio.iam.infrastructure.security.oauth2;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationConverter;

/**
 * Extracts the public mobile client identity for refresh-token requests.
 *
 * Returns a dedicated token type, so the refresh-token provider can never be
 * triggered by request parameters of another grant type. Authorization Code
 * requests keep using Spring's default converter, where PKCE is mandatory.
 */
public final class PublicClientRefreshTokenAuthenticationConverter implements AuthenticationConverter {

    private static final String REFRESH_TOKEN_GRANT = "refresh_token";
    private static final String CLIENT_ID_PARAMETER = "client_id";
    private static final String REFRESH_TOKEN_PARAMETER = "refresh_token";

    @Override
    public Authentication convert(HttpServletRequest request) {
        if (!REFRESH_TOKEN_GRANT.equals(request.getParameter("grant_type"))) {
            return null;
        }

        String clientId = request.getParameter(CLIENT_ID_PARAMETER);
        String refreshToken = request.getParameter(REFRESH_TOKEN_PARAMETER);
        if (clientId == null || clientId.isBlank() || refreshToken == null || refreshToken.isBlank()) {
            return null;
        }

        return new PublicClientRefreshTokenAuthenticationToken(clientId, refreshToken);
    }
}