
package com.drivio.iam.security.oauth2;

import com.drivio.iam.application.port.out.UserRepository;
import com.drivio.iam.domain.model.Role;
import com.drivio.iam.domain.model.User;
import com.drivio.iam.domain.valueobject.*;
import com.drivio.iam.infrastructure.security.DrivioUserPrincipal;
import com.drivio.iam.infrastructure.security.oauth2.CurrentUserIdentityResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class CurrentUserIdentityResolverTest {

    private UserRepository userRepository;
    private CurrentUserIdentityResolver resolver;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        resolver = new CurrentUserIdentityResolver(userRepository);
    }

    @Test
    void shouldResolveCurrentActiveUserById() {
        User user = createUser(true);

        Authentication authentication = authenticatedUser(user);

        when(userRepository.findById(user.id()))
                .thenReturn(Optional.of(user));

        User result = resolver.resolve(authentication);

        assertThat(result.id()).isEqualTo(user.id());
        assertThat(result.role()).isEqualTo(Role.PASSENGER);
        assertThat(result.isActive()).isTrue();

        verify(userRepository).findById(user.id());
    }

    @Test
    void shouldRejectUserThatDoesNotExist() {
        User user = createUser(true);

        Authentication authentication = authenticatedUser(user);

        when(userRepository.findById(user.id()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> resolver.resolve(authentication))
                .isInstanceOf(OAuth2AuthenticationException.class);

        verify(userRepository).findById(user.id());
    }

    @Test
    void shouldRejectInactiveUser() {
        User user = createUser(false);

        Authentication authentication = authenticatedUser(user);

        when(userRepository.findById(user.id()))
                .thenReturn(Optional.of(user));

        assertThatThrownBy(() -> resolver.resolve(authentication))
                .isInstanceOf(OAuth2AuthenticationException.class);
    }

    @Test
    void shouldRejectUnauthenticatedPrincipal() {
        User user = createUser(true);

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        DrivioUserPrincipal.from(user),
                        null
                );

        assertThatThrownBy(() -> resolver.resolve(authentication))
                .isInstanceOf(OAuth2AuthenticationException.class);

        verifyNoInteractions(userRepository);
    }

    @Test
    void shouldRejectUnexpectedPrincipalType() {
        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        "unexpected-principal",
                        null,
                        java.util.List.of()
                );

        assertThatThrownBy(() -> resolver.resolve(authentication))
                .isInstanceOf(OAuth2AuthenticationException.class);

        verifyNoInteractions(userRepository);
    }

    private Authentication authenticatedUser(User user) {
        DrivioUserPrincipal principal = DrivioUserPrincipal.from(user);

        return new UsernamePasswordAuthenticationToken(
                principal,
                null,
                principal.getAuthorities()
        );
    }

    private User createUser(boolean active) {
        Instant now = Instant.parse("2026-12-23T12:00:00Z");

        return User.restore(
                UserId.generate(),
                new FullName("Test User"),
                new Email("test@example.com"),
                new Cpf("41134746059"),
                new HashedPassword("hashed-password"),
                Role.PASSENGER,
                active,
                now,
                now
        );
    }
}
