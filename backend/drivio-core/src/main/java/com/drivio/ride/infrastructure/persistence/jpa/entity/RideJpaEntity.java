package com.drivio.ride.infrastructure.persistence.jpa.entity;

import com.drivio.ride.domain.model.RideStatus;
import com.drivio.ride.domain.model.RideCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rides")
public class RideJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "passenger_id", nullable = false)
    private UUID passengerId;

    @Column(name = "driver_id")
    private UUID driverId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private RideStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 20)
    private RideCategory category;

    @Column(name = "origin_latitude", nullable = false)
    private double originLatitude;

    @Column(name = "origin_longitude", nullable = false)
    private double originLongitude;

    @Column(name = "destination_latitude", nullable = false)
    private double destinationLatitude;

    @Column(name = "destination_longitude", nullable = false)
    private double destinationLongitude;

    @Column(name = "estimated_fare", nullable = false, precision = 12, scale = 2)
    private BigDecimal estimatedFare;

    @Column(name = "estimated_distance_km", nullable = false, precision = 10, scale = 3)
    private BigDecimal estimatedDistanceKm;

    @Column(name = "fare_estimation_method", nullable = false, length = 40)
    private String fareEstimationMethod;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "actual_fare", precision = 12, scale = 2)
    private BigDecimal actualFare;

    @Column(name = "cancellation_reason", length = 200)
    private String cancellationReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "driver_arrived_at")
    private Instant driverArrivedAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected RideJpaEntity() {
    }

    public RideJpaEntity(
            UUID id,
            UUID passengerId,
            UUID driverId,
            RideStatus status,
            RideCategory category,
            double originLatitude,
            double originLongitude,
            double destinationLatitude,
            double destinationLongitude,
            BigDecimal estimatedFare,
            BigDecimal estimatedDistanceKm,
            String fareEstimationMethod,
            String currency,
            BigDecimal actualFare,
            String cancellationReason,
            Instant createdAt,
            Instant updatedAt,
            Instant driverArrivedAt,
            Instant startedAt,
            Instant completedAt,
            long version
    ) {
        this.id = id;
        this.passengerId = passengerId;
        this.driverId = driverId;
        this.status = status;
        this.category = category;
        this.originLatitude = originLatitude;
        this.originLongitude = originLongitude;
        this.destinationLatitude = destinationLatitude;
        this.destinationLongitude = destinationLongitude;
        this.estimatedFare = estimatedFare;
        this.estimatedDistanceKm = estimatedDistanceKm;
        this.fareEstimationMethod = fareEstimationMethod;
        this.currency = currency;
        this.actualFare = actualFare;
        this.cancellationReason = cancellationReason;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.driverArrivedAt = driverArrivedAt;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
        this.version = version;
    }

    public UUID getId() { return id; }
    public UUID getPassengerId() { return passengerId; }
    public UUID getDriverId() { return driverId; }
    public RideStatus getStatus() { return status; }
    public RideCategory getCategory() { return category; }
    public double getOriginLatitude() { return originLatitude; }
    public double getOriginLongitude() { return originLongitude; }
    public double getDestinationLatitude() { return destinationLatitude; }
    public double getDestinationLongitude() { return destinationLongitude; }
    public BigDecimal getEstimatedFare() { return estimatedFare; }
    public BigDecimal getEstimatedDistanceKm() { return estimatedDistanceKm; }
    public String getFareEstimationMethod() { return fareEstimationMethod; }
    public String getCurrency() { return currency; }
    public BigDecimal getActualFare() { return actualFare; }
    public String getCancellationReason() { return cancellationReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getDriverArrivedAt() { return driverArrivedAt; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public long getVersion() { return version; }
}
