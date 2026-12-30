package com.drivio.location.infrastructure.security;

import com.drivio.driver.application.port.out.DriverRepository;
import com.drivio.driver.domain.model.DriverProfile;
import com.drivio.driver.domain.model.DriverStatus;
import com.drivio.driver.domain.model.DriverVehicle;
import com.drivio.driver.domain.model.VehicleCategory;
import com.drivio.location.application.port.out.AuthenticatedDriverProvider;
import com.drivio.location.domain.exception.DriverLocationAccessDeniedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class SpringSecurityCurrentOnlineDriverAdapterTest {

    private static final String DRIVER_EMAIL = "driver@example.com";
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 2);

    private final UUID driverId = UUID.randomUUID();

    private AuthenticatedDriverProvider authenticatedDriverProvider;
    private DriverRepository driverRepository;
    private SpringSecurityCurrentOnlineDriverAdapter adapter;

    @BeforeEach
    void setUp() {
        authenticatedDriverProvider = mock(AuthenticatedDriverProvider.class);
        driverRepository = mock(DriverRepository.class);

        adapter = new SpringSecurityCurrentOnlineDriverAdapter(
                authenticatedDriverProvider,
                driverRepository,
                Clock.fixed(
                        TODAY.atStartOfDay().toInstant(ZoneOffset.UTC),
                        ZoneOffset.UTC
                )
        );

        when(authenticatedDriverProvider.requireAuthenticatedDriver(DRIVER_EMAIL))
                .thenReturn(driverId);
    }

    @Test
    void shouldResolveOnlyOnlineDriverWithVerifiedLicenseAndActiveVehicle() {
        when(driverRepository.findProfile(driverId))
                .thenReturn(java.util.Optional.of(approvedOnlineProfile(TODAY.plusDays(2))));
        when(driverRepository.findVehicles(driverId))
                .thenReturn(List.of(activeVehicle()));

        assertThat(adapter.requireCurrentOnlineDriver(DRIVER_EMAIL))
                .isEqualTo(driverId);
    }

    @Test
    void shouldRejectIdentityThatCannotBeResolvedAsDriver() {
        when(authenticatedDriverProvider.requireAuthenticatedDriver(DRIVER_EMAIL))
                .thenThrow(new DriverLocationAccessDeniedException());

        assertThatThrownBy(() ->
                adapter.requireCurrentOnlineDriver(DRIVER_EMAIL))
                .isInstanceOf(DriverLocationAccessDeniedException.class);

        verifyNoInteractions(driverRepository);
    }

    @Test
    void shouldRejectOfflineDriver() {
        when(driverRepository.findProfile(driverId))
                .thenReturn(java.util.Optional.of(
                        approvedOnlineProfile(TODAY.plusDays(2))
                                .setOnline(false, true, TODAY)
                ));
        when(driverRepository.findVehicles(driverId))
                .thenReturn(List.of(activeVehicle()));

        assertThatThrownBy(() ->
                adapter.requireCurrentOnlineDriver(DRIVER_EMAIL))
                .isInstanceOf(DriverLocationAccessDeniedException.class);
    }

    @Test
    void shouldRejectDriverWithExpiredLicense() {
        when(driverRepository.findProfile(driverId))
                .thenReturn(java.util.Optional.of(approvedOnlineProfile(TODAY.minusDays(1))));
        when(driverRepository.findVehicles(driverId))
                .thenReturn(List.of(activeVehicle()));

        assertThatThrownBy(() ->
                adapter.requireCurrentOnlineDriver(DRIVER_EMAIL))
                .isInstanceOf(DriverLocationAccessDeniedException.class);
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
