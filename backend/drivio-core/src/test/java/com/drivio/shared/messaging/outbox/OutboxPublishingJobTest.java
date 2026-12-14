package com.drivio.shared.messaging.outbox;

import com.drivio.shared.application.port.out.OutboxMessageRepository;
import com.drivio.shared.domain.model.OutboxMessage;
import com.drivio.shared.domain.model.OutboxStatus;
import com.drivio.shared.infrastructure.messaging.kafka.KafkaOutboxMessagePublisher;
import com.drivio.shared.infrastructure.messaging.outbox.OutboxPublishingJob;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.SendResult;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OutboxPublishingJobTest {

    private static final Instant NOW = Instant.parse("2026-12-14T12:00:00Z");

    @Test
    void shouldUseOneSharedDeadlineForAllSendsInTheClaimedBatch() throws Exception {
        OutboxMessageRepository repository = mock(OutboxMessageRepository.class);
        KafkaOutboxMessagePublisher publisher = mock(KafkaOutboxMessagePublisher.class);
        OutboxMessage first = pendingMessage();
        OutboxMessage second = pendingMessage();
        when(repository.claimReadyToPublish(any(), any(), eq(50), any()))
                .thenReturn(List.of(first, second));

        List<Long> observedTimeouts = new ArrayList<>();
        when(publisher.publish(first)).thenReturn(new RecordingTimeoutFuture(observedTimeouts, 30));
        when(publisher.publish(second)).thenReturn(new RecordingTimeoutFuture(observedTimeouts));

        OutboxPublishingJob job = new OutboxPublishingJob(
                repository, publisher, Clock.fixed(NOW, ZoneOffset.UTC),
                50, Duration.ofSeconds(30), Duration.ofSeconds(2), Duration.ofMinutes(5));

        job.publishPendingMessages();

        assertThat(observedTimeouts).hasSize(2);
        assertThat(observedTimeouts.get(1)).isLessThan(observedTimeouts.get(0));
        verify(repository, times(2)).scheduleRetry(any(), any(), any(), contains("TimeoutException"));
        verify(repository, never()).markPublished(any(), any(), any());
    }

    @Test
    void shouldMarkSuccessfullyPublishedMessageOnlyWhenItsSendCompletes() {
        OutboxMessageRepository repository = mock(OutboxMessageRepository.class);
        KafkaOutboxMessagePublisher publisher = mock(KafkaOutboxMessagePublisher.class);
        OutboxMessage message = pendingMessage();
        when(repository.claimReadyToPublish(any(), any(), eq(50), any())).thenReturn(List.of(message));
        when(publisher.publish(message)).thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));
        when(repository.markPublished(eq(message.eventId()), any(), any())).thenReturn(true);

        OutboxPublishingJob job = new OutboxPublishingJob(
                repository, publisher, Clock.fixed(NOW, ZoneOffset.UTC),
                50, Duration.ofSeconds(30), Duration.ofSeconds(2), Duration.ofMinutes(5));

        job.publishPendingMessages();

        verify(repository).markPublished(eq(message.eventId()), any(), eq(NOW));
        verify(repository, never()).scheduleRetry(any(), any(), any(), any());
    }

    private static OutboxMessage pendingMessage() {
        UUID aggregateId = UUID.randomUUID();
        return OutboxMessage.restore(UUID.randomUUID(), "RideRequested", 1, "Ride", aggregateId,
                NOW, "{}", null, null, NOW, OutboxStatus.PENDING, 0, NOW, null, null);
    }

    private static final class RecordingTimeoutFuture extends CompletableFuture<SendResult<String, String>> {
        private final List<Long> observedTimeouts;
        private final long delayMillis;

        private RecordingTimeoutFuture(List<Long> observedTimeouts) {
            this(observedTimeouts, 0);
        }

        private RecordingTimeoutFuture(List<Long> observedTimeouts, long delayMillis) {
            this.observedTimeouts = observedTimeouts;
            this.delayMillis = delayMillis;
        }

        @Override
        public SendResult<String, String> get(long timeout, TimeUnit unit)
                throws InterruptedException, TimeoutException {
            observedTimeouts.add(unit.toMillis(timeout));
            if (delayMillis > 0) Thread.sleep(delayMillis);
            throw new TimeoutException("Simulated send timeout");
        }
    }

    @Test
    void shouldContinueBatchWhenSchedulingRetryFailsForOneMessage() {
        OutboxMessageRepository repository =
                mock(OutboxMessageRepository.class);

        KafkaOutboxMessagePublisher publisher =
                mock(KafkaOutboxMessagePublisher.class);

        OutboxMessage failedMessage = pendingMessage();
        OutboxMessage successfulMessage = pendingMessage();

        UUID workerId = UUID.randomUUID();

        when(repository.claimReadyToPublish(any(), any(), eq(50), any()))
                .thenReturn(List.of(failedMessage, successfulMessage));

        when(publisher.publish(failedMessage))
                .thenReturn(CompletableFuture.failedFuture(
                        new IllegalStateException("Kafka unavailable")));

        when(publisher.publish(successfulMessage))
                .thenReturn(CompletableFuture.completedFuture(
                        mock(SendResult.class)));

        when(repository.scheduleRetry(
                eq(failedMessage.eventId()),
                any(),
                any(),
                any()
        )).thenThrow(new IllegalStateException("Database temporarily unavailable"));

        when(repository.markPublished(
                eq(successfulMessage.eventId()),
                any(),
                any()
        )).thenReturn(true);

        OutboxPublishingJob job = new OutboxPublishingJob(
                repository,
                publisher,
                Clock.fixed(NOW, ZoneOffset.UTC),
                50,
                Duration.ofSeconds(30),
                Duration.ofSeconds(2),
                Duration.ofMinutes(5)
        );

        job.publishPendingMessages();

        verify(repository).scheduleRetry(
                eq(failedMessage.eventId()),
                any(),
                any(),
                contains("IllegalStateException")
        );

        verify(repository).markPublished(
                eq(successfulMessage.eventId()),
                any(),
                any()
        );
    }

}
