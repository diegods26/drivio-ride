package com.drivio.shared.domain.model;

import com.drivio.shared.domain.event.IntegrationEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OutboxMessageTest {
    private static final Instant NOW = Instant.parse("2026-12-04T18:00:00Z");

    @Test
    void shouldCreatePendingMessageReadyImmediately() {
        OutboxMessage message = OutboxMessage.create(event(), NOW);

        assertThat(message.status()).isEqualTo(OutboxStatus.PENDING);
        assertThat(message.attempts()).isZero();
        assertThat(message.nextAttemptAt()).isEqualTo(NOW);
        assertThat(message.publishedAt()).isNull();
        assertThat(message.payloadJson()).isEqualTo("{\"rideId\":\"123\"}");
    }

    @Test
    void shouldMarkPendingMessageAsPublished() {
        OutboxMessage published = OutboxMessage.create(event(), NOW).markPublished(NOW.plusSeconds(2));

        assertThat(published.status()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(published.publishedAt()).isEqualTo(NOW.plusSeconds(2));
    }

    @Test
    void shouldScheduleRetryAndIncrementAttemptCount() {
        OutboxMessage retry = OutboxMessage.create(event(), NOW)
                .scheduleRetry(NOW.plusSeconds(5), "Kafka unavailable");

        assertThat(retry.status()).isEqualTo(OutboxStatus.PENDING);
        assertThat(retry.attempts()).isEqualTo(1);
        assertThat(retry.nextAttemptAt()).isEqualTo(NOW.plusSeconds(5));
        assertThat(retry.lastError()).isEqualTo("Kafka unavailable");
    }

    @Test
    void shouldRejectPublishingTwice() {
        OutboxMessage published = OutboxMessage.create(event(), NOW).markPublished(NOW.plusSeconds(1));

        assertThatThrownBy(() -> published.markPublished(NOW.plusSeconds(2)))
                .isInstanceOf(IllegalStateException.class);
    }

    private IntegrationEvent event() {
        return new IntegrationEvent(UUID.randomUUID(), "RideRequested", 1, "Ride",
                UUID.randomUUID(), NOW, "{\"rideId\":\"123\"}", null, null);
    }
}
