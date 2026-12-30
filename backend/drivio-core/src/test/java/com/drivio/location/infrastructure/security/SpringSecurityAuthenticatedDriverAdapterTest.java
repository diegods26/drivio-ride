package com.drivio.location.infrastructure.security;

import com.drivio.iam.application.port.out.UserRepository;
import com.drivio.iam.domain.model.Role;
import com.drivio.iam.domain.model.User;
import com.drivio.iam.domain.valueobject.Cpf;
import com.drivio.iam.domain.valueobject.Email;
import com.drivio.iam.domain.valueobject.FullName;
import com.drivio.iam.domain.valueobject.HashedPassword;
import com.drivio.iam.domain.valueobject.UserId;
import com.drivio.location.domain.exception.DriverLocationAccessDeniedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class SpringSecurityAuthenticatedDriverAdapterTest {

    private static final String DRIVER_EMAIL = "driver@example.com";

    private final UUID driverId = UUID.randomUUID();

    private UserRepository userRepository;
    private SpringSecurityAuthenticatedDriverAdapter adapter;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        adapter = new SpringSecurityAuthenticatedDriverAdapter(userRepository);
    }

    @Test
    void shouldResolveActiveDriverIdentity() {
        when(userRepository.findByEmail(new Email(DRIVER_EMAIL)))
                .thenReturn(Optional.of(user(Role.DRIVER, true)));

        assertThat(adapter.requireAuthenticatedDriver(DRIVER_EMAIL))
                .isEqualTo(driverId);
    }

    @Test
    void shouldRejectPassengerIdentity() {
        when(userRepository.findByEmail(new Email(DRIVER_EMAIL)))
                .thenReturn(Optional.of(user(Role.PASSENGER, true)));

        assertThatThrownBy(() ->
                adapter.requireAuthenticatedDriver(DRIVER_EMAIL))
                .isInstanceOf(DriverLocationAccessDeniedException.class);
    }

    @Test
    void shouldRejectInactiveDriver() {
        when(userRepository.findByEmail(new Email(DRIVER_EMAIL)))
                .thenReturn(Optional.of(user(Role.DRIVER, false)));

        assertThatThrownBy(() ->
                adapter.requireAuthenticatedDriver(DRIVER_EMAIL))
                .isInstanceOf(DriverLocationAccessDeniedException.class);
    }

    @Test
    void shouldRejectUnknownUser() {
        when(userRepository.findByEmail(new Email(DRIVER_EMAIL)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                adapter.requireAuthenticatedDriver(DRIVER_EMAIL))
                .isInstanceOf(DriverLocationAccessDeniedException.class);
    }

    @Test
    void shouldRejectInvalidEmail() {
        assertThatThrownBy(() ->
                adapter.requireAuthenticatedDriver("invalid-email"))
                .isInstanceOf(DriverLocationAccessDeniedException.class);

        verifyNoInteractions(userRepository);
    }

    @Test
    void shouldRejectNullSubject() {
        assertThatThrownBy(() ->
                adapter.requireAuthenticatedDriver(null))
                .isInstanceOf(DriverLocationAccessDeniedException.class);

        verifyNoInteractions(userRepository);
    }

    private User user(Role role, boolean active) {
        Instant now = Instant.parse("2026-12-29T12:00:00Z");

        return User.restore(
                new UserId(driverId),
                new FullName("Test Account"),
                new Email(DRIVER_EMAIL),
                new Cpf("41134746059"),
                new HashedPassword("encoded-password"),
                role,
                active,
                now,
                now
        );
    }
}
