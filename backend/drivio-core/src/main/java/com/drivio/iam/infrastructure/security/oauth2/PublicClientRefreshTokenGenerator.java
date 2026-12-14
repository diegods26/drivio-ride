package com.drivio.iam.infrastructure.security.oauth2;

import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;

/**
 * Issues high-entropy opaque refresh tokens to registered public clients.
 *
 * Spring Authorization Server intentionally does not issue refresh tokens to public
 * clients by default. This generator changes only that issuance policy; token
 * persistence, validation, expiration and rotation remain responsibilities of the
 * Authorization Server's standard authorization grant providers.
 */
public final class PublicClientRefreshTokenGenerator implements OAuth2TokenGenerator<OAuth2Token> {

    private static final int TOKEN_ENTROPY_BYTES = 64;

    private final SecureRandom secureRandom;
    private final Clock clock;

    public PublicClientRefreshTokenGenerator(SecureRandom secureRandom, Clock clock) {
        this.secureRandom = Objects.requireNonNull(secureRandom, "secureRandom must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    @Override
    public OAuth2Token generate(OAuth2TokenContext context) {
        if (!OAuth2TokenType.REFRESH_TOKEN.equals(context.getTokenType())) {
            return null;
        }

        RegisteredClient registeredClient = context.getRegisteredClient();
        if (registeredClient == null || !registeredClient.getClientAuthenticationMethods()
                .contains(ClientAuthenticationMethod.NONE)) {
            return null;
        }

        byte[] randomBytes = new byte[TOKEN_ENTROPY_BYTES];
        secureRandom.nextBytes(randomBytes);

        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plus(
                registeredClient.getTokenSettings().getRefreshTokenTimeToLive()
        );
        String tokenValue = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        return new OAuth2RefreshToken(tokenValue, issuedAt, expiresAt);
    }
}
