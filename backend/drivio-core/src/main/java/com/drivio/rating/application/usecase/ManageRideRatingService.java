package com.drivio.rating.application.usecase;

import com.drivio.rating.application.dto.CreateRideRatingCommand;
import com.drivio.rating.application.dto.RideRatingView;
import com.drivio.rating.application.port.out.RideRatingRepository;
import com.drivio.rating.domain.RatingActor;
import com.drivio.rating.domain.RideRating;
import com.drivio.ride.application.dto.CurrentRideActor;
import com.drivio.ride.application.port.out.CurrentRideActorProvider;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideActorType;
import com.drivio.ride.domain.model.RideStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ManageRideRatingService {

    private final CurrentRideActorProvider actorProvider;
    private final RideRepository rideRepository;
    private final RideRatingRepository ratingRepository;

    public ManageRideRatingService(
            CurrentRideActorProvider actorProvider,
            RideRepository rideRepository,
            RideRatingRepository ratingRepository
    ) {
        this.actorProvider = actorProvider;
        this.rideRepository = rideRepository;
        this.ratingRepository = ratingRepository;
    }

    @Transactional
    public RideRatingView create(UUID rideId, CreateRideRatingCommand command) {
        CurrentRideActor actor = actorProvider.requireCurrentActor();
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Ride not found"));
        if (ride.status() != RideStatus.COMPLETED) {
            throw new IllegalStateException("Ride rating is allowed only after the ride is completed");
        }

        RatingActor ratingActor;
        UUID targetId;
        if (actor.type() == RideActorType.PASSENGER && ride.passengerId().equals(actor.id())) {
            ratingActor = RatingActor.PASSENGER;
            targetId = ride.driverId();
        } else if (actor.type() == RideActorType.DRIVER && ride.driverId() != null && ride.driverId().equals(actor.id())) {
            ratingActor = RatingActor.DRIVER;
            targetId = ride.passengerId();
        } else {
            throw new SecurityException("Only ride participants can submit ratings");
        }
        if (ratingRepository.findByRideIdAndAuthorId(rideId, actor.id()).isPresent()) {
            throw new IllegalStateException("Participant already rated this ride");
        }
        RideRating rating = ratingRepository.save(RideRating.create(
                rideId, actor.id(), targetId, ratingActor, command.score(), command.comment()
        ));
        return toView(rating);
    }

    @Transactional(readOnly = true)
    public List<RideRatingView> listForTarget(UUID targetId) {
        UUID actorId = actorProvider.requireCurrentActor().id();
        if (!actorId.equals(targetId)) {
            throw new SecurityException("Only the target participant can list their ratings");
        }
        return ratingRepository.findByTargetId(targetId).stream()
                .map(ManageRideRatingService::toView).toList();
    }

    private static RideRatingView toView(RideRating rating) {
        return new RideRatingView(
                rating.id(), rating.rideId(), rating.authorId(), rating.targetId(),
                rating.actor(), rating.score(), rating.comment(), rating.createdAt()
        );
    }
}
