
package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.port.out.RideOfferAttemptRepository;
import com.drivio.ride.application.usecase.RespondToRideOfferService;
import com.drivio.ride.infrastructure.config.RideOfferExpirationProperties;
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

    @Test
    void shouldUseConfiguredExpirationProperties() {
        RideOfferAttemptRepository repository =
                mock(RideOfferAttemptRepository.class);

        RespondToRideOfferService responseService =
                mock(RespondToRideOfferService.class);

        ExpireRideOffersJob job = new ExpireRideOffersJob(
                repository,
                responseService,
                properties()
        );

        job.expireDueOffers();

        verify(repository).claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                any(UUID.class),
                eq(BATCH_SIZE)
        );
    }

    @Test
    void shouldScheduleRetryWhenExpirationProcessingFails() {
        RideOfferAttemptRepository repository =
                mock(RideOfferAttemptRepository.class);

        RespondToRideOfferService responseService =
                mock(RespondToRideOfferService.class);

        UUID attemptId = UUID.randomUUID();

        when(repository.claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                any(UUID.class),
                eq(BATCH_SIZE)
        )).thenReturn(List.of(attemptId));

        when(responseService.expire(eq(attemptId), any(UUID.class)))
                .thenThrow(new IllegalStateException("Kafka unavailable"));

        when(repository.scheduleExpirationRetry(
                eq(attemptId),
                eq(FAILURE_BACKOFF),
                any(UUID.class)
        )).thenReturn(true);

        ExpireRideOffersJob job = new ExpireRideOffersJob(
                repository,
                responseService,
                properties()
        );

        job.expireDueOffers();

        ArgumentCaptor<UUID> claimTokenCaptor =
                ArgumentCaptor.forClass(UUID.class);

        verify(repository).claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                claimTokenCaptor.capture(),
                eq(BATCH_SIZE)
        );

        UUID claimToken = claimTokenCaptor.getValue();
        assertNotNull(claimToken);

        verify(responseService).expire(attemptId, claimToken);

        verify(repository).scheduleExpirationRetry(
                attemptId,
                FAILURE_BACKOFF,
                claimToken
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
                eq(CLAIM_LEASE),
                any(UUID.class),
                eq(BATCH_SIZE)
        )).thenReturn(List.of(failedAttemptId, successfulAttemptId));

        when(responseService.expire(eq(failedAttemptId), any(UUID.class)))
                .thenThrow(new IllegalStateException("Kafka unavailable"));

        when(responseService.expire(eq(successfulAttemptId), any(UUID.class)))
                .thenReturn(true);

        when(repository.scheduleExpirationRetry(
                eq(failedAttemptId),
                eq(FAILURE_BACKOFF),
                any(UUID.class)
        )).thenReturn(true);

        ExpireRideOffersJob job = new ExpireRideOffersJob(
                repository,
                responseService,
                properties()
        );

        job.expireDueOffers();

        ArgumentCaptor<UUID> claimTokenCaptor =
                ArgumentCaptor.forClass(UUID.class);

        verify(repository).claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                claimTokenCaptor.capture(),
                eq(BATCH_SIZE)
        );

        UUID claimToken = claimTokenCaptor.getValue();

        verify(responseService).expire(failedAttemptId, claimToken);
        verify(responseService).expire(successfulAttemptId, claimToken);

        verify(repository).scheduleExpirationRetry(
                failedAttemptId,
                FAILURE_BACKOFF,
                claimToken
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
                eq(CLAIM_LEASE),
                any(UUID.class),
                eq(BATCH_SIZE)
        )).thenReturn(List.of(failedAttemptId, successfulAttemptId));

        when(responseService.expire(eq(failedAttemptId), any(UUID.class)))
                .thenThrow(new IllegalStateException("Expiration failed"));

        when(repository.scheduleExpirationRetry(
                eq(failedAttemptId),
                eq(FAILURE_BACKOFF),
                any(UUID.class)
        )).thenThrow(new IllegalStateException("Database unavailable"));

        when(responseService.expire(eq(successfulAttemptId), any(UUID.class)))
                .thenReturn(true);

        ExpireRideOffersJob job = new ExpireRideOffersJob(
                repository,
                responseService,
                properties()
        );

        job.expireDueOffers();

        ArgumentCaptor<UUID> claimTokenCaptor =
                ArgumentCaptor.forClass(UUID.class);

        verify(repository).claimDuePendingAttemptIds(
                eq(CLAIM_LEASE),
                claimTokenCaptor.capture(),
                eq(BATCH_SIZE)
        );

        UUID claimToken = claimTokenCaptor.getValue();

        verify(responseService).expire(failedAttemptId, claimToken);
        verify(responseService).expire(successfulAttemptId, claimToken);

        verify(repository).scheduleExpirationRetry(
                failedAttemptId,
                FAILURE_BACKOFF,
                claimToken
        );
    }

    @Test
    void shouldExposeConservativeDefaultConfiguration() {
        RideOfferExpirationProperties properties =
                new RideOfferExpirationProperties();

        assertEquals(25, properties.getBatchSize());
        assertEquals(Duration.ofSeconds(30), properties.getClaimLease());
        assertEquals(Duration.ofSeconds(5), properties.getFailureBackoff());
    }
}
