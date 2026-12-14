package com.drivio.iam.infrastructure.security.oauth2;

import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2ClientAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

import java.util.Objects;

/**
 * Authenticates a public client specifically for the refresh-token grant.
 *
 * The default PublicClientAuthenticationProvider validates code_verifier, which is
 * correct for the authorization-code grant but is not part of a refresh-token
 * request. This provider handles only requests marked by the dedicated converter;
 * all other public-client requests continue through Spring's default provider.
 */
public final class PublicClientRefreshTokenAuthenticationProvider implements AuthenticationProvider {

    private final RegisteredClientRepository registeredClientRepository;
    private final OAuth2AuthorizationService authorizationService;

    public PublicClientRefreshTokenAuthenticationProvider(
            RegisteredClientRepository registeredClientRepository,
            OAuth2AuthorizationService authorizationService
    ) {
        this.registeredClientRepository = Objects.requireNonNull(
                registeredClientRepository, "registeredClientRepository must not be null"
        );
        this.authorizationService = Objects.requireNonNull(
                authorizationService, "authorizationService must not be null"
        );
    }

    @Override
    public Authentication authenticate(Authentication authentication) {
        if (!(authentication instanceof OAuth2ClientAuthenticationToken clientAuthentication)) {
            return null;
        }

        if (!ClientAuthenticationMethod.NONE.equals(clientAuthentication.getClientAuthenticationMethod())) {
            return null;
        }

        Object refreshTokenParameter = clientAuthentication.getAdditionalParameters()
                .get(PublicClientRefreshTokenAuthenticationConverter.REFRESH_TOKEN_GRANT_MARKER);
        if (!(refreshTokenParameter instanceof String refreshToken) || refreshToken.isBlank()) {
            return null;
        }

        String clientId = clientAuthentication.getPrincipal().toString();
        RegisteredClient registeredClient = registeredClientRepository.findByClientId(clientId);
        if (registeredClient == null
                || !registeredClient.getClientAuthenticationMethods().contains(ClientAuthenticationMethod.NONE)
                || !registeredClient.getAuthorizationGrantTypes().contains(AuthorizationGrantType.REFRESH_TOKEN)) {
            throw invalidClient();
        }

        OAuth2Authorization authorization = authorizationService.findByToken(
                refreshToken, OAuth2TokenType.REFRESH_TOKEN
        );

        // Unknown/expired tokens are handled by the standard refresh-token grant provider
        // as invalid_grant. A known token bound to another client is rejected here.
        if (authorization != null && !registeredClient.getId().equals(authorization.getRegisteredClientId())) {
            throw invalidGrant();
        }

        return new OAuth2ClientAuthenticationToken(
                registeredClient, ClientAuthenticationMethod.NONE, null
        );
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return OAuth2ClientAuthenticationToken.class.isAssignableFrom(authentication);
    }

    private static OAuth2AuthenticationException invalidClient() {
        return new OAuth2AuthenticationException(
                new OAuth2Error(
                        OAuth2ErrorCodes.INVALID_CLIENT,
                        "Client authentication failed",
                        null
                )
        );
    }

    private static OAuth2AuthenticationException invalidGrant() {
        return new OAuth2AuthenticationException(
                new OAuth2Error(
                        OAuth2ErrorCodes.INVALID_GRANT,
                        "Refresh token is not valid for this client",
                        null
                )
        );
    }
}
