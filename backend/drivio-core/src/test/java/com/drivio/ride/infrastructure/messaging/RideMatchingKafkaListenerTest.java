package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.port.in.ContinueRideMatchingUseCase;
import tools.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class RideMatchingKafkaListenerTest {

    private final ContinueRideMatchingUseCase continuation = mock(ContinueRideMatchingUseCase.class);
    private final RideMatchingKafkaListener listener =
            new RideMatchingKafkaListener(new ObjectMapper(), continuation);

    @Test
    void shouldContinueMatchingWhenRoundStarts() {
        UUID rideId = UUID.randomUUID();
        UUID roundId = UUID.randomUUID();
        ConsumerRecord<String, String> record = record("RideMatchingRoundStarted", "Ride", rideId.toString(),
                "{\"rideId\":\"" + rideId + "\",\"matchingRoundId\":\"" + roundId + "\"}");

        listener.onMessage(record);

        verify(continuation).continueMatching(rideId, roundId);
    }

    @Test
    void shouldContinueMatchingWhenOfferWasDeclinedOrExpired() {
        UUID rideId = UUID.randomUUID();
        UUID roundId = UUID.randomUUID();
        UUID attemptId = UUID.randomUUID();
        ConsumerRecord<String, String> record = record("RideOfferResponseRecorded", "RideOfferAttempt",
                attemptId.toString(), "{\"rideId\":\"" + rideId + "\",\"matchingRoundId\":\""
                        + roundId + "\",\"offerAttemptId\":\"" + attemptId + "\"}");

        listener.onMessage(record);

        verify(continuation).continueMatching(rideId, roundId);
    }

    private static ConsumerRecord<String, String> record(String eventType, String aggregateType,
                                                          String aggregateId, String payload) {
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                "drivio.domain-events", 0, 0L, "aggregate", payload);
        record.headers().add(new RecordHeader("event-type", eventType.getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader("schema-version", "1".getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader("aggregate-type", aggregateType.getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader("aggregate-id", aggregateId.getBytes(StandardCharsets.UTF_8)));
        return record;
    }
}
