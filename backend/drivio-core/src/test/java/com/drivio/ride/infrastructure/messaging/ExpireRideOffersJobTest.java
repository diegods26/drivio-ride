
package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.usecase.RespondToRideOfferService;
import com.drivio.ride.infrastructure.config.RideOfferExpirationProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ExpireRideOffersJobTest {

    private static final String METRIC_PREFIX =
            "drivio.ride.offers.expiration.";

    private static final Duration CLAIM_LEASE =
            Duration.ofSeconds(30);

    private static final Duration FAILURE_BACKOFF =
            Duration.ofSeconds(5);

    private static final int BATCH_SIZE = 25;

    private RideOfferExpirationProperties properties() {
        RideOfferExpirationProperties properties =
                new RideOfferExpirationProperties();

        properties.setBatchSize(BATCH_SIZE);
        properties.setClaimLease(CLAIM_LEASE);
        properties.setFailureBackoff(FAILURE_BACKOFF);

        return properties;
    }

    private TestFixture fixture() {
        RideOfferAttemptRepository repository =
                mock(RideOfferAttemptRepository.class);

        RespondToRideOfferService responseService =
                mock(RespondToRideOfferService.class);

        SimpleMeterRegistry registry = new SimpleMeterRegistry();

        ExpireRideOffersJob job = new ExpireRideOffersJob(
                repository,
                responseService,
                properties(),
                registry
        );

        return new TestFixture(
                repository,
                responseService,
                registry,
                job
        );
    }

    private double counter(
            SimpleMeterRegistry registry,
            String metricName
    ) {
        return registry.get(METRIC_PREFIX + metricName)
                .counter()
                .count();
    }

    @Test
    void shouldUseConfiguredExpirationProperties() {
        TestFixture fixture = fixture();

        when(fixture.repository().claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                any(UUID.class),
                eq(BATCH_SIZE)
        )).thenReturn(List.of());

        fixture.job().expireDueOffers();

        verify(fixture.repository()).claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                any(UUID.class),
                eq(BATCH_SIZE)
        );

        assertEquals(
                1,
                fixture.registry()
                        .get(METRIC_PREFIX + "batch.duration")
                        .timer()
                        .count()
        );
    }

    @Test
    void shouldRecordClaimedAndExpiredOffers() {
        TestFixture fixture = fixture();

        UUID firstAttemptId = UUID.randomUUID();
        UUID secondAttemptId = UUID.randomUUID();

        when(fixture.repository().claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                any(UUID.class),
                eq(BATCH_SIZE)
        )).thenReturn(List.of(firstAttemptId, secondAttemptId));

        when(fixture.responseService().expire(
                any(UUID.class),
                any(UUID.class)
        )).thenReturn(true);

        fixture.job().expireDueOffers();

        assertEquals(2, counter(fixture.registry(), "claimed"));
        assertEquals(2, counter(fixture.registry(), "expired"));
        assertEquals(0, counter(fixture.registry(), "not.applied"));
        assertEquals(0, counter(fixture.registry(), "failures"));
    }

    @Test
    void shouldRecordExpirationNotApplied() {
        TestFixture fixture = fixture();

        UUID attemptId = UUID.randomUUID();

        when(fixture.repository().claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                any(UUID.class),
                eq(BATCH_SIZE)
        )).thenReturn(List.of(attemptId));

        when(fixture.responseService().expire(
                eq(attemptId),
                any(UUID.class)
        )).thenReturn(false);

        fixture.job().expireDueOffers();

        assertEquals(1, counter(fixture.registry(), "claimed"));
        assertEquals(0, counter(fixture.registry(), "expired"));
        assertEquals(1, counter(fixture.registry(), "not.applied"));
        assertEquals(0, counter(fixture.registry(), "failures"));

        verify(fixture.repository(), never()).scheduleExpirationRetry(
                any(UUID.class),
                any(Duration.class),
                any(UUID.class)
        );
    }

    @Test
    void shouldScheduleRetryWhenExpirationProcessingFails() {
        TestFixture fixture = fixture();

        UUID attemptId = UUID.randomUUID();

        when(fixture.repository().claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                any(UUID.class),
                eq(BATCH_SIZE)
        )).thenReturn(List.of(attemptId));

        when(fixture.responseService().expire(
                eq(attemptId),
                any(UUID.class)
        )).thenThrow(new IllegalStateException("Kafka unavailable"));

        when(fixture.repository().scheduleExpirationRetry(
                eq(attemptId),
                eq(FAILURE_BACKOFF),
                any(UUID.class)
        )).thenReturn(true);

        fixture.job().expireDueOffers();

        ArgumentCaptor<UUID> claimTokenCaptor =
                ArgumentCaptor.forClass(UUID.class);

        verify(fixture.repository).claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                claimTokenCaptor.capture(),
                eq(BATCH_SIZE)
        );

        UUID claimToken = claimTokenCaptor.getValue();

        assertNotNull(claimToken);

        verify(fixture.responseService()).expire(attemptId, claimToken);

        verify(fixture.repository()).scheduleExpirationRetry(
                attemptId,
                FAILURE_BACKOFF,
                claimToken
        );

        assertEquals(1, counter(fixture.registry(), "failures"));
        assertEquals(1, counter(fixture.registry(), "retry.scheduled"));
        assertEquals(0, counter(fixture.registry(), "retry.not.scheduled"));
        assertEquals(0, counter(fixture.registry(), "retry.failed"));
    }

    @Test
    void shouldRecordWhenRetryIsNotScheduled() {
        TestFixture fixture = fixture();

        UUID attemptId = UUID.randomUUID();

        when(fixture.repository().claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                any(UUID.class),
                eq(BATCH_SIZE)
        )).thenReturn(List.of(attemptId));

        when(fixture.responseService().expire(
                eq(attemptId),
                any(UUID.class)
        )).thenThrow(new IllegalStateException("Expiration failed"));

        when(fixture.repository().scheduleExpirationRetry(
                eq(attemptId),
                eq(FAILURE_BACKOFF),
                any(UUID.class)
        )).thenReturn(false);

        fixture.job().expireDueOffers();

        assertEquals(1, counter(fixture.registry(), "failures"));
        assertEquals(0, counter(fixture.registry(), "retry.scheduled"));
        assertEquals(1, counter(fixture.registry(), "retry.not.scheduled"));
        assertEquals(0, counter(fixture.registry(), "retry.failed"));
    }

    @Test
    void shouldRecordWhenRetrySchedulingFails() {
        TestFixture fixture = fixture();

        UUID attemptId = UUID.randomUUID();

        when(fixture.repository().claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                any(UUID.class),
                eq(BATCH_SIZE)
        )).thenReturn(List.of(attemptId));

        when(fixture.responseService().expire(
                eq(attemptId),
                any(UUID.class)
        )).thenThrow(new IllegalStateException("Expiration failed"));

        when(fixture.repository().scheduleExpirationRetry(
                eq(attemptId),
                eq(FAILURE_BACKOFF),
                any(UUID.class)
        )).thenThrow(new IllegalStateException("Database unavailable"));

        fixture.job().expireDueOffers();

        assertEquals(1, counter(fixture.registry(), "failures"));
        assertEquals(0, counter(fixture.registry(), "retry.scheduled"));
        assertEquals(0, counter(fixture.registry(), "retry.not.scheduled"));
        assertEquals(1, counter(fixture.registry(), "retry.failed"));
    }

    @Test
    void shouldContinueProcessingOtherOffersWhenOneExpirationFails() {
        TestFixture fixture = fixture();

        UUID failedAttemptId = UUID.randomUUID();
        UUID successfulAttemptId = UUID.randomUUID();

        when(fixture.repository().claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                any(UUID.class),
                eq(BATCH_SIZE)
        )).thenReturn(List.of(failedAttemptId, successfulAttemptId));

        when(fixture.responseService().expire(
                eq(failedAttemptId),
                any(UUID.class)
        )).thenThrow(new IllegalStateException("Kafka unavailable"));

        when(fixture.responseService().expire(
                eq(successfulAttemptId),
                any(UUID.class)
        )).thenReturn(true);

        when(fixture.repository().scheduleExpirationRetry(
                eq(failedAttemptId),
                eq(FAILURE_BACKOFF),
                any(UUID.class)
        )).thenReturn(true);

        fixture.job().expireDueOffers();

        verify(fixture.responseService(), times(1))
                .expire(eq(failedAttemptId), any(UUID.class));

        verify(fixture.responseService(), times(1))
                .expire(eq(successfulAttemptId), any(UUID.class));

        assertEquals(2, counter(fixture.registry(), "claimed"));
        assertEquals(1, counter(fixture.registry(), "expired"));
        assertEquals(1, counter(fixture.registry(), "failures"));
        assertEquals(1, counter(fixture.registry(), "retry.scheduled"));
    }

    @Test
    void shouldRecordBatchDurationWhenClaimFails() {
        TestFixture fixture = fixture();

        when(fixture.repository().claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                any(UUID.class),
                eq(BATCH_SIZE)
        )).thenThrow(new IllegalStateException("Database unavailable"));

        assertThrows(
                IllegalStateException.class,
                () -> fixture.job().expireDueOffers()
        );

        assertEquals(
                1,
                fixture.registry()
                        .get(METRIC_PREFIX + "batch.duration")
                        .timer()
                        .count()
        );

        assertEquals(0, counter(fixture.registry(), "claimed"));
    }

    @Test
    void shouldExposeConservativeDefaultConfiguration() {
        RideOfferExpirationProperties properties =
                new RideOfferExpirationProperties();

        assertEquals(25, properties.getBatchSize());
        assertEquals(Duration.ofSeconds(30), properties.getClaimLease());
        assertEquals(Duration.ofSeconds(5), properties.getFailureBackoff());
    }

    private record TestFixture(
            RideOfferAttemptRepository repository,
            RespondToRideOfferService responseService,
            SimpleMeterRegistry registry,
            ExpireRideOffersJob job
    ) {
    }
}
