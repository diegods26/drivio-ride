package com.drivio.ride.application.port.in;

import com.drivio.ride.application.dto.CompleteRideCommand;
import com.drivio.ride.application.dto.RideView;

import java.util.UUID;

public interface ManageRideLifecycleUseCase {

    RideView acceptRide(UUID rideId);

    RideView markDriverArrived(UUID rideId);

    RideView startRide(UUID rideId);

    RideView completeRide(UUID rideId, CompleteRideCommand command);
}
