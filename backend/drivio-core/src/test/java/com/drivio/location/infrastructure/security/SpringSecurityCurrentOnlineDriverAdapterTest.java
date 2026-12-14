package com.drivio.location.infrastructure.security;

import com.drivio.driver.application.port.out.DriverRepository;
import com.drivio.driver.domain.exception.DriverAccessDeniedException;
import com.drivio.driver.domain.model.DriverProfile;
import com.drivio.driver.domain.model.DriverStatus;
import com.drivio.driver.domain.model.DriverVehicle;
import com.drivio.driver.domain.model.LicenseVerificationResult;
import com.drivio.driver.domain.model.VehicleCategory;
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

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SpringSecurityCurrentOnlineDriverAdapterTest {

    private static final String DRIVER_EMAIL = "driver@example.com";
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 2);
    private final UUID driverId = UUID.randomUUID();
    private UserRepository userRepository;
    private DriverRepository driverRepository;
    private SpringSecurityCurrentOnlineDriverAdapter adapter;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        driverRepository = mock(DriverRepository.class);
        adapter = new SpringSecurityCurrentOnlineDriverAdapter(
                userRepository,
                driverRepository,
                Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
        );
    }

    @Test
    void shouldResolveOnlyActiveOnlineDriverWithVerifiedLicenseAndVehicle() {
        when(userRepository.findByEmail(new Email(DRIVER_EMAIL)))
                .thenReturn(Optional.of(user(Role.DRIVER, true)));
        when(driverRepository.findProfile(driverId))
                .thenReturn(Optional.of(approvedOnlineProfile(TODAY.plusDays(2))));
        when(driverRepository.findVehicles(driverId)).thenReturn(List.of(activeVehicle()));

        assertThat(adapter.requireCurrentOnlineDriver(DRIVER_EMAIL)).isEqualTo(driverId);
    }

    @Test
    void shouldRejectPassengerIdentity() {
        when(userRepository.findByEmail(new Email(DRIVER_EMAIL)))
                .thenReturn(Optional.of(user(Role.PASSENGER, true)));

        assertThatThrownBy(() -> adapter.requireCurrentOnlineDriver(DRIVER_EMAIL))
                .isInstanceOf(DriverLocationAccessDeniedException.class);
    }

    @Test
    void shouldRejectOfflineDriver() {
        when(userRepository.findByEmail(new Email(DRIVER_EMAIL)))
                .thenReturn(Optional.of(user(Role.DRIVER, true)));
        when(driverRepository.findProfile(driverId))
                .thenReturn(Optional.of(approvedOnlineProfile(TODAY.plusDays(2))
                        .setOnline(false, true, TODAY)));
        when(driverRepository.findVehicles(driverId)).thenReturn(List.of(activeVehicle()));

        assertThatThrownBy(() -> adapter.requireCurrentOnlineDriver(DRIVER_EMAIL))
                .isInstanceOf(DriverLocationAccessDeniedException.class);
    }

    @Test
    void shouldRejectDriverWithExpiredLicense() {
        when(userRepository.findByEmail(new Email(DRIVER_EMAIL)))
                .thenReturn(Optional.of(user(Role.DRIVER, true)));
        when(driverRepository.findProfile(driverId))
                .thenReturn(Optional.of(approvedOnlineProfile(TODAY.minusDays(1))));
        when(driverRepository.findVehicles(driverId)).thenReturn(List.of(activeVehicle()));

        assertThatThrownBy(() -> adapter.requireCurrentOnlineDriver(DRIVER_EMAIL))
                .isInstanceOf(DriverLocationAccessDeniedException.class);
    }

    private User user(Role role, boolean active) {
        Instant now = Instant.now();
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

    private DriverProfile approvedOnlineProfile(LocalDate licenseValidUntil) {
        UUID adminId = UUID.randomUUID();
        Instant now = TODAY.atStartOfDay().toInstant(ZoneOffset.UTC);
        return new DriverProfile(
                driverId,
                DriverStatus.APPROVED,
                true,
                adminId,
                now,
                com.drivio.driver.domain.model.DriverLicenseStatus.VERIFIED,
                licenseValidUntil,
                "AUTHORIZED_PROVIDER",
                "verification-ref-123",
                now,
                now,
                now,
                null,
                null,
                null
        );
    }

    private DriverVehicle activeVehicle() {
        return DriverVehicle.create(
                driverId,
                "ABC1D23",
                "Toyota",
                "Corolla",
                2024,
                VehicleCategory.STANDARD
        ).activate(UUID.randomUUID());
    }
}
