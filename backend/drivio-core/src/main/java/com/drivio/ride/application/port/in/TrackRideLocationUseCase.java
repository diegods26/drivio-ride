package com.drivio.ride.application.port.in;

import com.drivio.ride.application.dto.RideLocationView;

import java.util.UUID;

public interface TrackRideLocationUseCase {

    RideLocationView getCurrentLocation(UUID rideId);
}
