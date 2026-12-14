package com.drivio.shared.infrastructure.messaging.kafka;

import com.drivio.shared.domain.model.OutboxMessage;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import org.springframework.kafka.support.SendResult;

/** Publishes persisted outbox envelopes. Delivery is at-least-once; consumers must deduplicate by eventId. */
@Component
public class KafkaOutboxMessagePublisher {
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final String topic;

    public KafkaOutboxMessagePublisher(
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${drivio.messaging.outbox.topic:drivio.domain-events}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
        if (topic == null || topic.isBlank()) throw new IllegalArgumentException("Kafka topic is required");
    }

    public CompletableFuture<SendResult<String, String>> publish(OutboxMessage message) {
        ProducerRecord<String, String> record = new ProducerRecord<>(
                topic, null, message.occurredAt().toEpochMilli(),
                message.aggregateId().toString(), message.payloadJson());
        addHeader(record, "event-id", message.eventId().toString());
        addHeader(record, "event-type", message.eventType());
        addHeader(record, "schema-version", Integer.toString(message.schemaVersion()));
        addHeader(record, "aggregate-type", message.aggregateType());
        addHeader(record, "aggregate-id", message.aggregateId().toString());
        addHeader(record, "occurred-at", message.occurredAt().toString());
        if (message.correlationId() != null) addHeader(record, "correlation-id", message.correlationId().toString());
        if (message.causationId() != null) addHeader(record, "causation-id", message.causationId().toString());

        return kafkaTemplate.send(record);
    }

    private static void addHeader(ProducerRecord<String, String> record, String name, String value) {
        record.headers().add(new RecordHeader(name, value.getBytes(StandardCharsets.UTF_8)));
    }
}
