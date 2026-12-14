
package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.usecase.RespondToRideOfferService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;

class ExpireRideOffersJobTest {

    private static final Instant NOW =
            Instant.parse("2026-12-14T15:00:00Z");

    @Test
    void shouldScheduleRetryWhenExpirationProcessingFails() {
        RideOfferAttemptRepository repository =
                mock(RideOfferAttemptRepository.class);

        RespondToRideOfferService responseService =
                mock(RespondToRideOfferService.class);

        UUID attemptId = UUID.randomUUID();

        when(repository.findDuePendingAttemptIds(NOW, 100))
                .thenReturn(List.of(attemptId));

        when(responseService.expire(attemptId))
                .thenThrow(new IllegalStateException("Kafka unavailable"));

        ExpireRideOffersJob job = new ExpireRideOffersJob(
                repository,
                responseService,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );

        job.expireDueOffers();

        verify(repository).scheduleExpirationRetry(
                attemptId,
                NOW,
                NOW.plusSeconds(5)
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

        when(repository.findDuePendingAttemptIds(NOW, 100))
                .thenReturn(List.of(failedAttemptId, successfulAttemptId));

        when(responseService.expire(failedAttemptId))
                .thenThrow(new IllegalStateException("Kafka unavailable"));

        when(responseService.expire(successfulAttemptId))
                .thenReturn(true);

        when(repository.scheduleExpirationRetry(
                failedAttemptId,
                NOW,
                NOW.plusSeconds(5)
        )).thenReturn(true);

        ExpireRideOffersJob job = new ExpireRideOffersJob(
                repository,
                responseService,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );

        job.expireDueOffers();

        verify(responseService).expire(failedAttemptId);
        verify(responseService).expire(successfulAttemptId);

        verify(repository).scheduleExpirationRetry(
                failedAttemptId,
                NOW,
                NOW.plusSeconds(5)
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

        when(repository.findDuePendingAttemptIds(NOW, 100))
                .thenReturn(List.of(failedAttemptId, successfulAttemptId));

        when(responseService.expire(failedAttemptId))
                .thenThrow(new IllegalStateException("Expiration failed"));

        when(repository.scheduleExpirationRetry(
                failedAttemptId,
                NOW,
                NOW.plusSeconds(5)
        )).thenThrow(new IllegalStateException("Database unavailable"));

        when(responseService.expire(successfulAttemptId))
                .thenReturn(true);

        ExpireRideOffersJob job = new ExpireRideOffersJob(
                repository,
                responseService,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );

        job.expireDueOffers();

        verify(responseService).expire(successfulAttemptId);
    }
}
