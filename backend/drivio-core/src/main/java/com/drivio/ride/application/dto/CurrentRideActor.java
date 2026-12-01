package com.drivio.ride.application.dto;

import com.drivio.ride.domain.model.RideActorType;

import java.util.UUID;

public record CurrentRideActor(UUID id, RideActorType type) {
}
