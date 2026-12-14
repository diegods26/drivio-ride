package com.drivio.shared.infrastructure.messaging.kafka;

import com.drivio.shared.domain.model.OutboxMessage;
import com.drivio.shared.domain.model.OutboxStatus;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KafkaOutboxMessagePublisherTest {
    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);

    @Test
    void shouldPublishPayloadUsingAggregateAsKeyAndEventMetadataAsHeaders() throws Exception {
        Instant occurredAt = Instant.parse("2026-12-08T15:00:00Z");
        UUID eventId = UUID.randomUUID();
        UUID aggregateId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        OutboxMessage message = OutboxMessage.restore(eventId, "RideRequested", 1, "Ride",
                aggregateId, occurredAt, "{\"rideId\":\"" + aggregateId + "\"}",
                correlationId, null, occurredAt, OutboxStatus.PENDING, 0, occurredAt,
                null, null);
        when(kafkaTemplate.send(any(ProducerRecord.class)))
                .thenReturn(CompletableFuture.completedFuture(null));
        KafkaOutboxMessagePublisher publisher = new KafkaOutboxMessagePublisher(
                kafkaTemplate, "drivio.domain-events");

        publisher.publish(message).get();

        ArgumentCaptor<ProducerRecord<String, String>> captor = ArgumentCaptor.forClass(ProducerRecord.class);
        verify(kafkaTemplate).send(captor.capture());
        ProducerRecord<String, String> record = captor.getValue();
        assertThat(record.topic()).isEqualTo("drivio.domain-events");
        assertThat(record.key()).isEqualTo(aggregateId.toString());
        assertThat(record.value()).isEqualTo(message.payloadJson());
        assertThat(new String(record.headers().lastHeader("event-id").value(), java.nio.charset.StandardCharsets.UTF_8))
                .isEqualTo(eventId.toString());
        assertThat(new String(record.headers().lastHeader("event-type").value(), java.nio.charset.StandardCharsets.UTF_8))
                .isEqualTo("RideRequested");
        assertThat(new String(record.headers().lastHeader("correlation-id").value(), java.nio.charset.StandardCharsets.UTF_8))
                .isEqualTo(correlationId.toString());
    }
}
