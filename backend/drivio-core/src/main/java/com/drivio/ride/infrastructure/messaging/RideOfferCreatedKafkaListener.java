package com.drivio.ride.infrastructure.messaging;

import com.drivio.ride.application.port.in.DeliverRideOfferUseCase;
import tools.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Consumes the RideOfferCreated event from the shared domain-events topic. */
@Component
@ConditionalOnProperty(prefix = "drivio.messaging.ride-offers", name = "consumer-enabled",
        havingValue = "true")
public class RideOfferCreatedKafkaListener {

    private static final Logger log = LoggerFactory.getLogger(RideOfferCreatedKafkaListener.class);
    private static final String EVENT_TYPE = "RideOfferCreated";
    private static final String AGGREGATE_TYPE = "RideOfferAttempt";

    private final ObjectMapper objectMapper;
    private final DeliverRideOfferUseCase deliverRideOfferUseCase;

    public RideOfferCreatedKafkaListener(
            ObjectMapper objectMapper,
            DeliverRideOfferUseCase deliverRideOfferUseCase
    ) {
        this.objectMapper = objectMapper;
        this.deliverRideOfferUseCase = deliverRideOfferUseCase;
    }

    @KafkaListener(
            topics = "${drivio.messaging.outbox.topic:drivio.domain-events}",
            groupId = "${drivio.messaging.ride-offers.consumer-group:drivio-ride-offer-delivery}"
    )
    public void onMessage(ConsumerRecord<String, String> record) {
        String eventType = header(record, "event-type");
        if (!EVENT_TYPE.equals(eventType)) return;

        String schemaVersion = header(record, "schema-version");
        if (!"1".equals(schemaVersion)) {
            throw new IllegalArgumentException("RideOfferCreated event has an unsupported schema version");
        }
        String aggregateType = header(record, "aggregate-type");
        if (!AGGREGATE_TYPE.equals(aggregateType)) {
            throw new IllegalArgumentException("RideOfferCreated event has an invalid aggregate type");
        }

        RideOfferCreatedPayload payload = readPayload(record.value());
        String aggregateId = header(record, "aggregate-id");
        if (aggregateId == null || !aggregateId.equals(payload.offerAttemptId().toString())) {
            throw new IllegalArgumentException("RideOfferCreated aggregate id does not match its payload");
        }

        boolean dispatched = deliverRideOfferUseCase.deliver(
                payload.offerAttemptId(), payload.rideId(), payload.matchingRoundId(), payload.driverId());
        if (!dispatched) {
            log.debug("Offer {} was not dispatched immediately; durable retry will pick it up if still pending",
                    payload.offerAttemptId());
        }
    }

    private RideOfferCreatedPayload readPayload(String json) {
        final RideOfferCreatedPayload payload;
        try {
            payload = objectMapper.readValue(json, RideOfferCreatedPayload.class);
        } catch (Exception exception) {
            throw new IllegalArgumentException("RideOfferCreated payload is not valid JSON", exception);
        }
        if (payload.offerAttemptId() == null || payload.rideId() == null
                || payload.matchingRoundId() == null || payload.driverId() == null) {
            throw new IllegalArgumentException("RideOfferCreated payload is missing required identifiers");
        }
        return payload;
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }

    private record RideOfferCreatedPayload(UUID offerAttemptId, UUID rideId, UUID matchingRoundId,
                                           UUID driverId, String createdAt) {
    }
}
