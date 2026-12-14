package com.drivio.ride.application;

import com.drivio.ride.application.exception.RideOfferAcknowledgementRejectedException;
import com.drivio.ride.application.usecase.AcknowledgeRideOfferDeliveryService;
import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.domain.model.RideOfferAttempt;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.RouteEstimate;
import com.drivio.ride.domain.valueobject.RideRouteSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class AcknowledgeRideOfferDeliveryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-12T12:00:00Z");
    private final RideOfferAttemptRepository repository = mock(RideOfferAttemptRepository.class);
    private final UUID driverId = UUID.randomUUID();
    private RideOfferAttempt pending;
    private AcknowledgeRideOfferDeliveryService service;

    @BeforeEach
    void setUp() {
        UUID rideId = UUID.randomUUID();
        UUID roundId = UUID.randomUUID();
        RideRouteSnapshot snapshot = new RideRouteSnapshot(
                driverId,
                new Coordinate(-23.55, -46.63),
                new Coordinate(-23.56, -46.64),
                new Coordinate(-23.57, -46.65),
                new RouteEstimate(1_000, 200, "approach"),
                new RouteEstimate(4_000, 800, "trip"),
                NOW
        );
        pending = RideOfferAttempt.create(roundId, rideId, snapshot, NOW);
        service = new AcknowledgeRideOfferDeliveryService(
                repository, Clock.fixed(NOW.plusSeconds(2), ZoneOffset.UTC));
    }

    @Test
    void shouldStartTenSecondWindowWhenAssignedDriverAcknowledgesDelivery() {
        RideOfferAttempt delivered = pending.markDelivered(NOW.plusSeconds(2));
        when(repository.findById(pending.id())).thenReturn(Optional.of(pending), Optional.of(delivered));
        when(repository.markDeliveredIfPendingAndUndelivered(
                pending.id(), driverId, NOW.plusSeconds(2), NOW.plusSeconds(12))).thenReturn(true);

        var result = service.acknowledge(pending.id(), driverId);

        assertThat(result.offerAttemptId()).isEqualTo(pending.id());
        assertThat(result.deliveredAt()).isEqualTo(NOW.plusSeconds(2));
        assertThat(result.expiresAt()).isEqualTo(NOW.plusSeconds(12));
        verify(repository).markDeliveredIfPendingAndUndelivered(
                pending.id(), driverId, NOW.plusSeconds(2), NOW.plusSeconds(12));
    }

    @Test
    void shouldReturnOriginalDeadlineForDuplicateAcknowledgement() {
        RideOfferAttempt delivered = pending.markDelivered(NOW.plusSeconds(1));
        when(repository.findById(pending.id())).thenReturn(Optional.of(delivered));

        var result = service.acknowledge(pending.id(), driverId);

        assertThat(result.deliveredAt()).isEqualTo(NOW.plusSeconds(1));
        assertThat(result.expiresAt()).isEqualTo(NOW.plusSeconds(11));
        verify(repository, never()).markDeliveredIfPendingAndUndelivered(
                any(), any(), any(), any());
    }


    @Test
    void shouldKeepAcknowledgementIdempotentAfterOfferHasBeenAccepted() {
        RideOfferAttempt accepted = pending.markDelivered(NOW.plusSeconds(1))
                .accept(NOW.plusSeconds(2));
        when(repository.findById(pending.id())).thenReturn(Optional.of(accepted));

        var result = service.acknowledge(pending.id(), driverId);

        assertThat(result.deliveredAt()).isEqualTo(NOW.plusSeconds(1));
        assertThat(result.expiresAt()).isEqualTo(NOW.plusSeconds(11));
        verify(repository, never()).markDeliveredIfPendingAndUndelivered(
                any(), any(), any(), any());
    }

    @Test
    void shouldRejectAcknowledgementFromAnotherDriver() {
        when(repository.findById(pending.id())).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.acknowledge(pending.id(), UUID.randomUUID()))
                .isInstanceOf(RideOfferAcknowledgementRejectedException.class)
                .hasMessageContaining("another driver");
        verify(repository, never()).markDeliveredIfPendingAndUndelivered(
                any(), any(), any(), any());
    }

    @Test
    void shouldUseDeadlinePersistedByConcurrentAcknowledgement() {
        RideOfferAttempt deliveredByOtherRequest = pending.markDelivered(NOW.plusSeconds(1));
        when(repository.findById(pending.id()))
                .thenReturn(Optional.of(pending), Optional.of(deliveredByOtherRequest));
        when(repository.markDeliveredIfPendingAndUndelivered(
                any(), any(), any(), any())).thenReturn(false);

        var result = service.acknowledge(pending.id(), driverId);

        assertThat(result.deliveredAt()).isEqualTo(NOW.plusSeconds(1));
        assertThat(result.expiresAt()).isEqualTo(NOW.plusSeconds(11));
    }
}
