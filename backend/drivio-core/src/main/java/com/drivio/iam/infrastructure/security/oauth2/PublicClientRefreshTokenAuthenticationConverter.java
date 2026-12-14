package com.drivio.iam.infrastructure.security.oauth2;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationConverter;

import java.util.Map;

/**
 * Extracts the public mobile client identity for refresh-token requests.
 *
 * The dedicated authentication provider recognizes the internal marker and skips
 * the default public-client PKCE verifier check for this grant only. Authorization
 * Code requests continue through Spring Authorization Server's default converter
 * and provider, where PKCE remains mandatory.
 */
public final class PublicClientRefreshTokenAuthenticationConverter implements AuthenticationConverter {

    static final String REFRESH_TOKEN_GRANT_MARKER = "drivio_public_client_refresh_token_grant";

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

        return new OAuth2ClientAuthenticationToken(
                clientId,
                ClientAuthenticationMethod.NONE,
                null,
                Map.of(REFRESH_TOKEN_GRANT_MARKER, refreshToken)
        );
    }
}
