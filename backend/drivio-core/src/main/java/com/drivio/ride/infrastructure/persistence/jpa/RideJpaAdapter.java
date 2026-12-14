package com.drivio.ride.infrastructure.persistence.jpa;

import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideStatus;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import com.drivio.ride.infrastructure.persistence.jpa.entity.RideJpaEntity;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public class RideJpaAdapter implements RideRepository {

    private static final Set<RideStatus> ACTIVE_STATUSES = Set.of(
            RideStatus.REQUESTED,
            RideStatus.MATCHING,
            RideStatus.ACCEPTED,
            RideStatus.DRIVER_ARRIVED,
            RideStatus.IN_PROGRESS
    );

    private final RideJpaRepository repository;

    public RideJpaAdapter(RideJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Ride> findById(UUID rideId) {
        return repository.findById(rideId).map(RideJpaAdapter::toDomain);
    }

    @Override
    public List<Ride> findHistory(UUID actorId, boolean passenger) {
        List<RideJpaEntity> entities = passenger
                ? repository.findByPassengerIdOrderByCreatedAtDesc(actorId)
                : repository.findByDriverIdOrderByCreatedAtDesc(actorId);
        return entities.stream().map(RideJpaAdapter::toDomain).toList();
    }

    @Override
    public Optional<Ride> findActiveByPassengerId(UUID passengerId) {
        return repository.findFirstByPassengerIdAndStatusInOrderByCreatedAtDesc(
                passengerId, ACTIVE_STATUSES
        ).map(RideJpaAdapter::toDomain);
    }

    @Override
    public Optional<Ride> findActiveByDriverId(UUID driverId) {
        return repository.findFirstByDriverIdAndStatusInOrderByCreatedAtDesc(
                driverId, ACTIVE_STATUSES
        ).map(RideJpaAdapter::toDomain);
    }

    @Override
    public Ride save(Ride ride) {
        return toDomain(repository.save(toEntity(ride)));
    }

    private static RideJpaEntity toEntity(Ride ride) {
        Money estimatedFare = ride.fareEstimate().fare();
        BigDecimal actualFare = ride.actualFare() == null
                ? null : ride.actualFare().amount();
        return new RideJpaEntity(
                ride.id(),
                ride.passengerId(),
                ride.driverId(),
                ride.status(),
                ride.category(),
                ride.route().origin().latitude(),
                ride.route().origin().longitude(),
                ride.route().destination().latitude(),
                ride.route().destination().longitude(),
                estimatedFare.amount(),
                BigDecimal.valueOf(ride.fareEstimate().estimatedDistanceKm()),
                ride.fareEstimate().method(),
                estimatedFare.currency().getCurrencyCode(),
                actualFare,
                ride.cancellationReason(),
                ride.createdAt(),
                ride.updatedAt(),
                ride.driverArrivedAt(),
                ride.startedAt(),
                ride.completedAt(),
                ride.version()
        );
    }

    private static Ride toDomain(RideJpaEntity entity) {
        Money estimatedFare = new Money(
                entity.getEstimatedFare(),
                java.util.Currency.getInstance(entity.getCurrency())
        );
        Money actualFare = entity.getActualFare() == null
                ? null
                : new Money(entity.getActualFare(), java.util.Currency.getInstance(entity.getCurrency()));
        FareEstimate fareEstimate = new FareEstimate(
                estimatedFare,
                entity.getEstimatedDistanceKm().doubleValue(),
                entity.getFareEstimationMethod()
        );
        RideRoute route = new RideRoute(
                new Coordinate(entity.getOriginLatitude(), entity.getOriginLongitude()),
                new Coordinate(entity.getDestinationLatitude(), entity.getDestinationLongitude())
        );
        return Ride.restore(
                entity.getId(),
                entity.getPassengerId(),
                entity.getDriverId(),
                entity.getStatus(),
                entity.getCategory(),
                route,
                fareEstimate,
                actualFare,
                entity.getCancellationReason(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getDriverArrivedAt(),
                entity.getStartedAt(),
                entity.getCompletedAt(),
                entity.getVersion()
        );
    }
}
