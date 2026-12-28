
package com.drivio.iam.security.oauth2;

import com.drivio.iam.domain.model.Role;
import com.drivio.iam.domain.model.User;
import com.drivio.iam.domain.valueobject.Cpf;
import com.drivio.iam.domain.valueobject.Email;
import com.drivio.iam.domain.valueobject.FullName;
import com.drivio.iam.domain.valueobject.HashedPassword;
import com.drivio.iam.infrastructure.security.DrivioUserPrincipal;
import com.drivio.iam.infrastructure.security.oauth2.CurrentUserIdentityResolver;
import com.drivio.iam.infrastructure.security.oauth2.DrivioJwtTokenCustomizer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class DrivioJwtTokenCustomizerTest {

    private CurrentUserIdentityResolver identityResolver;
    private DrivioJwtTokenCustomizer customizer;

    private JwtEncodingContext context;
    private JwtClaimsSet.Builder claims;

    @BeforeEach
    void setUp() {
        identityResolver = mock(CurrentUserIdentityResolver.class);

        customizer = new DrivioJwtTokenCustomizer(identityResolver);

        context = mock(JwtEncodingContext.class);
        claims = mock(JwtClaimsSet.Builder.class);

        when(context.getClaims()).thenReturn(claims);

        when(claims.subject(anyString())).thenReturn(claims);
        when(claims.audience(anyList())).thenReturn(claims);
        when(claims.claim(anyString(), any())).thenReturn(claims);
    }

    @Test
    void shouldAddIdentityClaimsToAccessToken() {
        User user = createUser(Role.PASSENGER);
        Authentication authentication = authenticatedUser(user);

        when(context.getTokenType())
                .thenReturn(OAuth2TokenType.ACCESS_TOKEN);

        when(context.getPrincipal())
                .thenReturn(authentication);

        when(identityResolver.resolve(authentication))
                .thenReturn(user);

        customizer.customize(context);

        verify(claims).subject(user.id().value().toString());

        verify(claims).audience(List.of("drivio-api"));

        verify(claims).claim("roles", List.of("PASSENGER"));
    }

    @Test
    void shouldUseCurrentUserRoleInAccessToken() {
        User user = createUser(Role.DRIVER);
        Authentication authentication = authenticatedUser(user);

        when(context.getTokenType())
                .thenReturn(OAuth2TokenType.ACCESS_TOKEN);

        when(context.getPrincipal())
                .thenReturn(authentication);

        when(identityResolver.resolve(authentication))
                .thenReturn(user);

        customizer.customize(context);

        verify(claims).subject(user.id().value().toString());

        verify(claims).claim("roles", List.of("DRIVER"));
    }

    @Test
    void shouldNotCustomizeNonAccessToken() {
        when(context.getTokenType())
                .thenReturn(new OAuth2TokenType("id_token"));

        customizer.customize(context);

        verifyNoInteractions(identityResolver);
        verifyNoInteractions(claims);
    }

    @Test
    void shouldPreserveIdentityWhenGeneratingAccessTokenFromRefreshGrant() {
        User user = createUser(Role.DRIVER);
        Authentication authentication = authenticatedUser(user);

        when(context.getTokenType())
                .thenReturn(OAuth2TokenType.ACCESS_TOKEN);

        when(context.getAuthorizationGrantType())
                .thenReturn(AuthorizationGrantType.REFRESH_TOKEN);

        when(context.getPrincipal())
                .thenReturn(authentication);

        when(identityResolver.resolve(authentication))
                .thenReturn(user);

        customizer.customize(context);

        verify(identityResolver).resolve(authentication);

        verify(claims).subject(user.id().value().toString());

        verify(claims).audience(List.of("drivio-api"));

        verify(claims).claim("roles", List.of("DRIVER"));
    }

    private Authentication authenticatedUser(User user) {
        DrivioUserPrincipal principal = DrivioUserPrincipal.from(user);

        return new UsernamePasswordAuthenticationToken(
                principal,
                null,
                principal.getAuthorities()
        );
    }

    private User createUser(Role role) {
        FullName name = new FullName("Test User");
        Email email = new Email("test@example.com");
        Cpf cpf = new Cpf("41134746059");
        HashedPassword password = new HashedPassword("hashed-password");

        if (role == Role.DRIVER) {
            return User.createDriver(name, email, cpf, password);
        }

        return User.create(name, email, cpf, password);
    }
}
