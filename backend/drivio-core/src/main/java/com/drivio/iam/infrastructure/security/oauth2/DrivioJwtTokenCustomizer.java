
package com.drivio.iam.infrastructure.security.oauth2;

import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class DrivioJwtTokenCustomizer
        implements OAuth2TokenCustomizer<JwtEncodingContext> {

    private static final String API_AUDIENCE = "drivio-api";

    private final CurrentUserIdentityResolver identityResolver;

    public DrivioJwtTokenCustomizer(
            CurrentUserIdentityResolver identityResolver
    ) {
        this.identityResolver = Objects.requireNonNull(identityResolver);
    }

    @Override
    public void customize(JwtEncodingContext context) {

        // Nosso contrato de identidade se aplica somente ao access token.
        // Não devemos aplicar essas claims ao ID token.
        if (!OAuth2TokenType.ACCESS_TOKEN.equals(context.getTokenType())) {
            return;
        }

        var user = identityResolver.resolve(context.getPrincipal());

        context.getClaims()
                .subject(user.id().value().toString())
                .audience(List.of(API_AUDIENCE))
                .claim("roles", List.of(user.role().name()));
    }
}
