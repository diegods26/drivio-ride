package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.port.in.ContinueRideMatchingUseCase;
import tools.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Consumes matching-round starts and completed-offer responses to continue sequential discovery. */
@Component
@ConditionalOnProperty(prefix = "drivio.messaging.matching", name = "consumer-enabled",
        havingValue = "true")
public class RideMatchingKafkaListener {

    private static final String ROUND_STARTED = "RideMatchingRoundStarted";
    private static final String OFFER_RESPONSE_RECORDED = "RideOfferResponseRecorded";
    private final ObjectMapper objectMapper;
    private final ContinueRideMatchingUseCase continueMatching;

    public RideMatchingKafkaListener(ObjectMapper objectMapper,
                                     ContinueRideMatchingUseCase continueMatching) {
        this.objectMapper = objectMapper;
        this.continueMatching = continueMatching;
    }

    @KafkaListener(
            topics = "${drivio.messaging.outbox.topic:drivio.domain-events}",
            groupId = "${drivio.messaging.matching.consumer-group:drivio-ride-matching}"
    )
    public void onMessage(ConsumerRecord<String, String> record) {
        String eventType = header(record, "event-type");
        if (!ROUND_STARTED.equals(eventType) && !OFFER_RESPONSE_RECORDED.equals(eventType)) return;
        if (!"1".equals(header(record, "schema-version"))) {
            throw new IllegalArgumentException("Matching event has an unsupported schema version");
        }
        String aggregateType = header(record, "aggregate-type");
        String aggregateId = header(record, "aggregate-id");
        MatchingEventPayload payload;
        try {
            payload = objectMapper.readValue(record.value(), MatchingEventPayload.class);
        } catch (Exception exception) {
            throw new IllegalArgumentException("Matching event payload is not valid JSON", exception);
        }
        if (payload.rideId() == null || payload.matchingRoundId() == null) {
            throw new IllegalArgumentException("Matching event payload is missing required identifiers");
        }
        if (ROUND_STARTED.equals(eventType)) {
            if (!"Ride".equals(aggregateType) || !payload.rideId().toString().equals(aggregateId)) {
                throw new IllegalArgumentException("RideMatchingRoundStarted aggregate does not match its payload");
            }
        } else if (!"RideOfferAttempt".equals(aggregateType)
                || payload.offerAttemptId() == null
                || !payload.offerAttemptId().toString().equals(aggregateId)) {
            throw new IllegalArgumentException("RideOfferResponseRecorded aggregate does not match its payload");
        }
        continueMatching.continueMatching(payload.rideId(), payload.matchingRoundId());
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }

    private record MatchingEventPayload(UUID rideId, UUID matchingRoundId, UUID offerAttemptId) { }
}
