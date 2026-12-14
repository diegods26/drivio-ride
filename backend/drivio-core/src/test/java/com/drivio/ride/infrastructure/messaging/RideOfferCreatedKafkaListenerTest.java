package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.port.in.DeliverRideOfferUseCase;
import tools.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.mockito.Mockito.*;

class RideOfferCreatedKafkaListenerTest {

    private final DeliverRideOfferUseCase deliver = mock(DeliverRideOfferUseCase.class);
    private final RideOfferCreatedKafkaListener listener =
            new RideOfferCreatedKafkaListener(new ObjectMapper(), deliver);

    @Test
    void shouldDispatchOnlyRideOfferCreatedEventsAndValidateAggregateIdentity() {
        UUID attemptId = UUID.randomUUID();
        UUID rideId = UUID.randomUUID();
        UUID matchingRoundId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        String payload = """
                {"offerAttemptId":"%s","rideId":"%s","matchingRoundId":"%s","driverId":"%s","createdAt":"2026-12-12T12:00:00Z"}
                """.formatted(attemptId, rideId, matchingRoundId, driverId);
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                "drivio.domain-events", 0, 1L, attemptId.toString(), payload);
        record.headers().add(new RecordHeader("event-type", bytes("RideOfferCreated")));
        record.headers().add(new RecordHeader("aggregate-type", bytes("RideOfferAttempt")));
        record.headers().add(new RecordHeader("schema-version", bytes("1")));
        record.headers().add(new RecordHeader("aggregate-id", bytes(attemptId.toString())));

        listener.onMessage(record);

        verify(deliver).deliver(attemptId, rideId, matchingRoundId, driverId);
    }

    @Test
    void shouldIgnoreUnrelatedDomainEvents() {
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                "drivio.domain-events", 0, 2L, "aggregate", "{}");
        record.headers().add(new RecordHeader("event-type", bytes("UserRegistered")));

        listener.onMessage(record);

        verifyNoInteractions(deliver);
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
