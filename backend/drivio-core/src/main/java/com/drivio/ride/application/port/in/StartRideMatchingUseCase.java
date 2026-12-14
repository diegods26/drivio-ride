package com.drivio.ride.application.port.in;

import com.drivio.ride.domain.model.Ride;

/** Starts or resumes asynchronous matching for a persisted ride. */
public interface StartRideMatchingUseCase {
    Ride startMatching(Ride ride);
}
