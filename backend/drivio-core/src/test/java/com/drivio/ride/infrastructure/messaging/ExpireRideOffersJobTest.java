
package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.usecase.RespondToRideOfferService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ExpireRideOffersJobTest {

    private static final Instant NOW =
            Instant.parse("2026-12-14T15:00:00Z");

    private static final Instant LEASE_UNTIL =
            NOW.plusSeconds(30);

    private static final Instant RETRY_AT =
            NOW.plusSeconds(5);

    @Test
    void shouldScheduleRetryWhenExpirationProcessingFails() {
        RideOfferAttemptRepository repository =
                mock(RideOfferAttemptRepository.class);

        RespondToRideOfferService responseService =
                mock(RespondToRideOfferService.class);

        UUID attemptId = UUID.randomUUID();

        when(repository.claimDuePendingAttemptIds(
                eq(NOW),
                eq(LEASE_UNTIL),
                any(UUID.class),
                eq(100)
        )).thenReturn(List.of(attemptId));

        when(responseService.expire(attemptId))
                .thenThrow(new IllegalStateException("Kafka unavailable"));

        when(repository.scheduleExpirationRetry(
                eq(attemptId),
                eq(NOW),
                eq(RETRY_AT),
                any(UUID.class)
        )).thenReturn(true);

        ExpireRideOffersJob job = new ExpireRideOffersJob(
                repository,
                responseService,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );

        job.expireDueOffers();

        ArgumentCaptor<UUID> claimTokenCaptor =
                ArgumentCaptor.forClass(UUID.class);

        verify(repository).claimDuePendingAttemptIds(
                eq(NOW),
                eq(LEASE_UNTIL),
                claimTokenCaptor.capture(),
                eq(100)
        );

        verify(repository).scheduleExpirationRetry(
                attemptId,
                NOW,
                RETRY_AT,
                claimTokenCaptor.getValue()
        );
    }

    @Test
    void shouldContinueProcessingOtherOffersWhenOneExpirationFails() {
        RideOfferAttemptRepository repository =
                mock(RideOfferAttemptRepository.class);

        RespondToRideOfferService responseService =
                mock(RespondToRideOfferService.class);

        UUID failedAttemptId = UUID.randomUUID();
        UUID successfulAttemptId = UUID.randomUUID();

        when(repository.claimDuePendingAttemptIds(
                eq(NOW),
                eq(LEASE_UNTIL),
                any(UUID.class),
                eq(100)
        )).thenReturn(List.of(failedAttemptId, successfulAttemptId));

        when(responseService.expire(failedAttemptId))
                .thenThrow(new IllegalStateException("Kafka unavailable"));

        when(responseService.expire(successfulAttemptId))
                .thenReturn(true);

        when(repository.scheduleExpirationRetry(
                eq(failedAttemptId),
                eq(NOW),
                eq(RETRY_AT),
                any(UUID.class)
        )).thenReturn(true);

        ExpireRideOffersJob job = new ExpireRideOffersJob(
                repository,
                responseService,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );

        job.expireDueOffers();

        verify(responseService).expire(failedAttemptId);
        verify(responseService).expire(successfulAttemptId);

        ArgumentCaptor<UUID> claimTokenCaptor =
                ArgumentCaptor.forClass(UUID.class);

        verify(repository).claimDuePendingAttemptIds(
                eq(NOW),
                eq(LEASE_UNTIL),
                claimTokenCaptor.capture(),
                eq(100)
        );

        verify(repository).scheduleExpirationRetry(
                failedAttemptId,
                NOW,
                RETRY_AT,
                claimTokenCaptor.getValue()
        );
    }

    @Test
    void shouldNotStopBatchWhenSchedulingExpirationRetryAlsoFails() {
        RideOfferAttemptRepository repository =
                mock(RideOfferAttemptRepository.class);

        RespondToRideOfferService responseService =
                mock(RespondToRideOfferService.class);

        UUID failedAttemptId = UUID.randomUUID();
        UUID successfulAttemptId = UUID.randomUUID();

        when(repository.claimDuePendingAttemptIds(
                eq(NOW),
                eq(LEASE_UNTIL),
                any(UUID.class),
                eq(100)
        )).thenReturn(List.of(failedAttemptId, successfulAttemptId));

        when(responseService.expire(failedAttemptId))
                .thenThrow(new IllegalStateException("Expiration failed"));

        when(repository.scheduleExpirationRetry(
                eq(failedAttemptId),
                eq(NOW),
                eq(RETRY_AT),
                any(UUID.class)
        )).thenThrow(new IllegalStateException("Database unavailable"));

        when(responseService.expire(successfulAttemptId))
                .thenReturn(true);

        ExpireRideOffersJob job = new ExpireRideOffersJob(
                repository,
                responseService,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );

        job.expireDueOffers();

        verify(responseService).expire(failedAttemptId);
        verify(responseService).expire(successfulAttemptId);

        ArgumentCaptor<UUID> claimTokenCaptor =
                ArgumentCaptor.forClass(UUID.class);

        verify(repository).claimDuePendingAttemptIds(
                eq(NOW),
                eq(LEASE_UNTIL),
                claimTokenCaptor.capture(),
                eq(100)
        );

        verify(repository).scheduleExpirationRetry(
                failedAttemptId,
                NOW,
                RETRY_AT,
                claimTokenCaptor.getValue()
        );
    }
}
