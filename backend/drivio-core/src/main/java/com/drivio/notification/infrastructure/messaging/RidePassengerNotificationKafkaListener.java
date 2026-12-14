package com.drivio.notification.infrastructure.messaging;

import com.drivio.notification.application.port.out.NotificationRepository;
import com.drivio.notification.domain.Notification;
import com.drivio.notification.domain.NotificationType;
import com.drivio.ride.application.port.out.RideRepository;
import tools.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Persists passenger-facing ride notifications idempotently from durable integration events. */
@Component
@ConditionalOnProperty(prefix = "drivio.messaging.notifications", name = "consumer-enabled",
        havingValue = "true")
public class RidePassengerNotificationKafkaListener {

    private static final String RIDE_ACCEPTED = "RideAccepted";
    private static final String MATCHING_EXHAUSTED = "RideMatchingExhausted";

    private final ObjectMapper objectMapper;
    private final NotificationRepository notifications;
    private final RideRepository rides;

    public RidePassengerNotificationKafkaListener(ObjectMapper objectMapper,
                                                    NotificationRepository notifications,
                                                    RideRepository rides) {
        this.objectMapper = objectMapper;
        this.notifications = notifications;
        this.rides = rides;
    }

    @KafkaListener(topics = "${drivio.messaging.outbox.topic:drivio.domain-events}",
            groupId = "${drivio.messaging.notifications.consumer-group:drivio-passenger-notifications}")
    public void onMessage(ConsumerRecord<String, String> record) {
        String eventType = header(record, "event-type");
        if (!RIDE_ACCEPTED.equals(eventType) && !MATCHING_EXHAUSTED.equals(eventType)) return;
        if (!"1".equals(header(record, "schema-version"))) {
            throw new IllegalArgumentException("Passenger notification event has an unsupported schema version");
        }
        UUID eventId = parseUuid(header(record, "event-id"), "event-id");
        Payload payload;
        try {
            payload = objectMapper.readValue(record.value(), Payload.class);
        } catch (Exception exception) {
            throw new IllegalArgumentException("Passenger notification payload is invalid", exception);
        }
        UUID rideId = payload.rideId();
        if (rideId == null) throw new IllegalArgumentException("Passenger notification payload is missing rideId");

        String aggregateType = header(record, "aggregate-type");
        String aggregateId = header(record, "aggregate-id");
        if (!"Ride".equals(aggregateType) || !rideId.toString().equals(aggregateId)) {
            throw new IllegalArgumentException("Passenger notification aggregate does not match its payload");
        }
        var ride = rides.findById(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Ride for passenger notification was not found"));

        if (RIDE_ACCEPTED.equals(eventType)) {
            UUID passengerId = parseUuid(payload.passengerId(), "passengerId");
            UUID driverId = parseUuid(payload.driverId(), "driverId");
            if (!ride.passengerId().equals(passengerId) || !driverId.equals(ride.driverId())) {
                throw new IllegalArgumentException("RideAccepted payload does not match the persisted ride assignment");
            }
            persist(eventId, passengerId, rideId, NotificationType.RIDE_ACCEPTED,
                    "Motorista encontrado", "Um motorista aceitou sua corrida.", occurredAt(record));
            return;
        }

        List<String> alternatives = payload.suggestedCategories() == null
                ? List.of() : payload.suggestedCategories().stream().distinct().limit(3).toList();
        String body = alternatives.isEmpty()
                ? "Não encontramos motoristas disponíveis no momento. Tente novamente mais tarde."
                : "Não encontramos motoristas disponíveis. Você pode tentar: " + String.join(", ", alternatives) + ".";
        persist(eventId, ride.passengerId(), rideId, NotificationType.RIDE_MATCHING_EXHAUSTED,
                "Nenhum motorista disponível", body, occurredAt(record));
    }

    private void persist(UUID eventId, UUID passengerId, UUID rideId, NotificationType type,
                         String title, String body, Instant createdAt) {
        notifications.saveIfAbsent(Notification.create(eventId, passengerId, type,
                title, body, rideId, createdAt));
    }

    private static Instant occurredAt(ConsumerRecord<String, String> record) {
        String value = header(record, "occurred-at");
        return value == null ? Instant.ofEpochMilli(record.timestamp()) : Instant.parse(value);
    }

    private static UUID parseUuid(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing " + field);
        return UUID.fromString(value);
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }

    private record Payload(UUID rideId, String passengerId, String driverId,
                           List<String> suggestedCategories) { }
}
