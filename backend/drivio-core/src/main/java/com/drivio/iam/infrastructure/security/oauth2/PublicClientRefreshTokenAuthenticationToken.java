package com.drivio.iam.infrastructure.security.oauth2;

import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;

import java.util.Map;

final class PublicClientRefreshTokenAuthenticationToken extends OAuth2ClientAuthenticationToken {

    PublicClientRefreshTokenAuthenticationToken(String clientId, String refreshToken) {
        super(clientId, ClientAuthenticationMethod.NONE, null,
                Map.of(OAuth2ParameterNames.REFRESH_TOKEN, refreshToken));
    }
}