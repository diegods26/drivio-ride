package com.drivio.ride.infrastructure.persistence.jpa.entity;

import com.drivio.ride.domain.model.RideOfferStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ride_offer_attempts")
public class RideOfferAttemptJpaEntity {
    @Id
    private UUID id;
    @Column(name = "matching_round_id") private UUID matchingRoundId;
    @Column(name = "ride_id", nullable = false) private UUID rideId;
    @Column(name = "driver_id", nullable = false) private UUID driverId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private RideOfferStatus status;
    @Column(name = "driver_latitude", nullable = false) private double driverLatitude;
    @Column(name = "driver_longitude", nullable = false) private double driverLongitude;
    @Column(name = "pickup_latitude", nullable = false) private double pickupLatitude;
    @Column(name = "pickup_longitude", nullable = false) private double pickupLongitude;
    @Column(name = "destination_latitude", nullable = false) private double destinationLatitude;
    @Column(name = "destination_longitude", nullable = false) private double destinationLongitude;
    @Column(name = "approach_distance_meters", nullable = false) private double approachDistanceMeters;
    @Column(name = "approach_duration_seconds", nullable = false) private double approachDurationSeconds;
    @Column(name = "approach_geometry", nullable = false, columnDefinition = "text") private String approachGeometry;
    @Column(name = "trip_distance_meters", nullable = false) private double tripDistanceMeters;
    @Column(name = "trip_duration_seconds", nullable = false) private double tripDurationSeconds;
    @Column(name = "trip_geometry", nullable = false, columnDefinition = "text") private String tripGeometry;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "delivered_at") private Instant deliveredAt;
    @Column(name = "expires_at") private Instant expiresAt;
    @Column(name = "responded_at") private Instant respondedAt;

    protected RideOfferAttemptJpaEntity() { }

    public RideOfferAttemptJpaEntity(UUID id, UUID matchingRoundId, UUID rideId,
            UUID driverId, RideOfferStatus status,
            double driverLatitude, double driverLongitude, double pickupLatitude, double pickupLongitude,
            double destinationLatitude, double destinationLongitude,
            double approachDistanceMeters, double approachDurationSeconds, String approachGeometry,
            double tripDistanceMeters, double tripDurationSeconds, String tripGeometry,
            Instant createdAt, Instant deliveredAt, Instant expiresAt, Instant respondedAt) {
        this.id = id; this.matchingRoundId = matchingRoundId;
        this.rideId = rideId; this.driverId = driverId; this.status = status;
        this.driverLatitude = driverLatitude; this.driverLongitude = driverLongitude;
        this.pickupLatitude = pickupLatitude; this.pickupLongitude = pickupLongitude;
        this.destinationLatitude = destinationLatitude; this.destinationLongitude = destinationLongitude;
        this.approachDistanceMeters = approachDistanceMeters; this.approachDurationSeconds = approachDurationSeconds;
        this.approachGeometry = approachGeometry; this.tripDistanceMeters = tripDistanceMeters;
        this.tripDurationSeconds = tripDurationSeconds; this.tripGeometry = tripGeometry;
        this.createdAt = createdAt; this.deliveredAt = deliveredAt;
        this.expiresAt = expiresAt; this.respondedAt = respondedAt;
    }

    public UUID getId() { return id; }
    public UUID getMatchingRoundId() { return matchingRoundId; }
    public UUID getRideId() { return rideId; }
    public UUID getDriverId() { return driverId; }
    public RideOfferStatus getStatus() { return status; }
    public double getDriverLatitude() { return driverLatitude; }
    public double getDriverLongitude() { return driverLongitude; }
    public double getPickupLatitude() { return pickupLatitude; }
    public double getPickupLongitude() { return pickupLongitude; }
    public double getDestinationLatitude() { return destinationLatitude; }
    public double getDestinationLongitude() { return destinationLongitude; }
    public double getApproachDistanceMeters() { return approachDistanceMeters; }
    public double getApproachDurationSeconds() { return approachDurationSeconds; }
    public String getApproachGeometry() { return approachGeometry; }
    public double getTripDistanceMeters() { return tripDistanceMeters; }
    public double getTripDurationSeconds() { return tripDurationSeconds; }
    public String getTripGeometry() { return tripGeometry; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getRespondedAt() { return respondedAt; }
}
