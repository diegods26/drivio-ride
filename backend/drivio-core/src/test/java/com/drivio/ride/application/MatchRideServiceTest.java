package com.drivio.ride.application;

import com.drivio.driver.application.port.out.DriverRepository;
import com.drivio.driver.domain.model.DriverLicenseStatus;
import com.drivio.driver.domain.model.DriverProfile;
import com.drivio.driver.domain.model.DriverStatus;
import com.drivio.driver.domain.model.DriverVehicle;
import com.drivio.driver.domain.model.VehicleCategory;
import com.drivio.ride.application.port.out.RideMatchingStore;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.application.usecase.MatchRideService;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.service.FareCalculator;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.RideRoute;
import org.junit.jupiter.api.Test;

import com.drivio.ride.domain.valueobject.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MatchRideServiceTest {

    private final RideRepository rideRepository = mock(RideRepository.class);
    private final DriverRepository driverRepository = mock(DriverRepository.class);
    private final RideMatchingStore matchingStore = mock(RideMatchingStore.class);

    @Test
    void shouldCreateOfferForNearestEligibleOnlineDriver() {
        UUID rideId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        Ride ride = rideRequest(rideId);
        DriverProfile profile = approvedOnlineProfile(driverId);

        when(matchingStore.findNearbyDriverIds(-23.5505, -46.6333, 5.0, 10)).thenReturn(List.of(driverId));
        when(driverRepository.findProfile(driverId)).thenReturn(Optional.of(profile));
        when(driverRepository.findVehicles(driverId)).thenReturn(List.of(activeVehicle(driverId)));
        when(matchingStore.createOffer(rideId, driverId)).thenReturn(true);
        when(rideRepository.save(org.mockito.ArgumentMatchers.any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MatchRideService service = new MatchRideService(rideRepository, driverRepository, matchingStore);
        Ride matched = service.match(ride);

        assertThat(matched.status()).isEqualTo(com.drivio.ride.domain.model.RideStatus.MATCHING);
        assertThat(matched.driverId()).isEqualTo(driverId);
        verify(matchingStore).createOffer(rideId, driverId);
    }

    @Test
    void shouldLeaveRideMatchingWhenNoEligibleDriverExists() {
        UUID rideId = UUID.randomUUID();
        Ride ride = rideRequest(rideId);

        when(matchingStore.findNearbyDriverIds(-23.5505, -46.6333, 5.0, 10)).thenReturn(List.of());
        when(rideRepository.save(org.mockito.ArgumentMatchers.any(Ride.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MatchRideService service = new MatchRideService(rideRepository, driverRepository, matchingStore);
        Ride matched = service.match(ride);

        assertThat(matched.status()).isEqualTo(com.drivio.ride.domain.model.RideStatus.MATCHING);
        assertThat(matched.driverId()).isNull();
    }

    private Ride rideRequest(UUID rideId) {
        RideRoute route = new RideRoute(
                new Coordinate(-23.5505, -46.6333),
                new Coordinate(-23.5629, -46.6544)
        );
        FareCalculator calculator = new FareCalculator(
                Money.brl("5.00"), Money.brl("2.50"), new BigDecimal("1.25")
        );
        return Ride.restore(
                rideId,
                UUID.randomUUID(),
                null,
                com.drivio.ride.domain.model.RideStatus.REQUESTED,
                route,
                calculator.estimate(route),
                null,
                null,
                Instant.parse("2026-12-01T10:00:00Z"),
                Instant.parse("2026-12-01T10:00:00Z"),
                0
        );
    }

    private DriverProfile approvedOnlineProfile(UUID driverId) {
        return new DriverProfile(
                driverId,
                DriverStatus.APPROVED,
                true,
                UUID.randomUUID(),
                Instant.parse("2026-12-01T10:00:00Z"),
                DriverLicenseStatus.VERIFIED,
                java.time.LocalDate.of(2027, 1, 1),
                "provider",
                "license-ref",
                Instant.parse("2026-12-01T10:00:00Z"),
                Instant.parse("2026-12-01T10:00:00Z"),
                Instant.parse("2026-12-01T10:00:00Z"),
                null,
                null,
                null
        );
    }

    private DriverVehicle activeVehicle(UUID driverId) {
        return new DriverVehicle(
                UUID.randomUUID(), driverId, "ABC1D23", "Toyota", "Corolla",
                2025, VehicleCategory.STANDARD,
                true, UUID.randomUUID(), Instant.parse("2026-12-01T10:00:00Z")
        );
    }
}
