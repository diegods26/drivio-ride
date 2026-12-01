package com.drivio.ride.application.port.in;

import com.drivio.ride.application.dto.CancelRideCommand;
import com.drivio.ride.application.dto.RequestRideCommand;
import com.drivio.ride.application.dto.RideView;

import java.util.List;
import java.util.UUID;

public interface ManageRidesUseCase {

    RideView requestRide(RequestRideCommand command);

    RideView getRide(UUID rideId);

    List<RideView> getRideHistory();

    RideView cancelRide(UUID rideId, CancelRideCommand command);
}
