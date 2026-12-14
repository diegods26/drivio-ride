package com.drivio.notification.infrastructure.messaging;

import com.drivio.notification.application.port.out.NotificationRepository;
import com.drivio.notification.domain.Notification;
import com.drivio.notification.domain.NotificationType;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import tools.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

class RidePassengerNotificationKafkaListenerTest {

    private final NotificationRepository notifications = mock(NotificationRepository.class);
    private final RideRepository rides = mock(RideRepository.class);
    private final RidePassengerNotificationKafkaListener listener =
            new RidePassengerNotificationKafkaListener(new ObjectMapper(), notifications, rides);

    @Test
    void shouldPersistRideAcceptedNotificationUsingEventIdAsIdempotencyKey() {
        UUID eventId = UUID.randomUUID();
        UUID rideId = UUID.randomUUID();
        UUID passengerId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        Ride ride = Ride.request(passengerId, RideCategory.STANDARD,
                new RideRoute(new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64)),
                new FareEstimate(Money.brl("20.00"), 5.0, "TEST"), Instant.parse("2026-12-13T12:00:00Z"))
                .beginMatching(Instant.parse("2026-12-13T12:00:01Z"));
        ride = ride.offerTo(driverId).accept(driverId);
        ride = Ride.restore(rideId, passengerId, driverId, ride.status(), ride.category(), ride.route(),
                ride.fareEstimate(), null, null, ride.createdAt(), ride.updatedAt(), null, null, null, ride.version());
        when(rides.findById(rideId)).thenReturn(Optional.of(ride));
        ConsumerRecord<String, String> record = record(eventId, "RideAccepted", "Ride", rideId.toString(),
                "{\"rideId\":\"" + rideId + "\",\"passengerId\":\"" + passengerId
                        + "\",\"driverId\":\"" + driverId + "\"}");

        listener.onMessage(record);

        verify(notifications).saveIfAbsent(argThat(notification -> notification.id().equals(eventId)
                && notification.recipientId().equals(passengerId)
                && notification.rideId().equals(rideId)
                && notification.type() == NotificationType.RIDE_ACCEPTED));
        verify(rides).findById(rideId);
    }

    @Test
    void shouldNotifyPassengerWhenMatchingIsExhausted() {
        UUID eventId = UUID.randomUUID();
        UUID rideId = UUID.randomUUID();
        UUID passengerId = UUID.randomUUID();
        Ride ride = Ride.request(passengerId, RideCategory.STANDARD,
                new RideRoute(new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64)),
                new FareEstimate(Money.brl("20.00"), 5.0, "TEST"), Instant.parse("2026-12-13T12:00:00Z"));
        ride = Ride.restore(rideId, passengerId, null, ride.status(), ride.category(), ride.route(),
                ride.fareEstimate(), null, null, ride.createdAt(), ride.updatedAt(), null, null, null, ride.version());
        when(rides.findById(rideId)).thenReturn(Optional.of(ride));
        ConsumerRecord<String, String> record = record(eventId, "RideMatchingExhausted", "Ride", rideId.toString(),
                "{\"rideId\":\"" + rideId + "\",\"suggestedCategories\":[\"COMFORT\",\"PREMIUM\"]}");

        listener.onMessage(record);

        verify(notifications).saveIfAbsent(argThat(notification -> notification.id().equals(eventId)
                && notification.recipientId().equals(passengerId)
                && notification.type() == NotificationType.RIDE_MATCHING_EXHAUSTED
                && notification.body().contains("COMFORT") && notification.body().contains("PREMIUM")));
    }

    @Test
    void shouldIgnoreUnrelatedEvents() {
        listener.onMessage(record(UUID.randomUUID(), "RideCompleted", "Ride", UUID.randomUUID().toString(), "{}"));
        verifyNoInteractions(notifications, rides);
    }

    private static ConsumerRecord<String, String> record(UUID eventId, String type,
                                                          String aggregateType, String aggregateId,
                                                          String payload) {
        ConsumerRecord<String, String> record = new ConsumerRecord<>(
                "drivio.domain-events", 0, 0L, "ride", payload);
        record.headers().add(new RecordHeader("event-id", eventId.toString().getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader("event-type", type.getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader("schema-version", "1".getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader("aggregate-type", aggregateType.getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader("aggregate-id", aggregateId.getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader("occurred-at",
                "2026-12-13T12:00:00Z".getBytes(StandardCharsets.UTF_8)));
        return record;
    }
}
