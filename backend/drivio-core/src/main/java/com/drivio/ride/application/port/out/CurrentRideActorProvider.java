package com.drivio.ride.application.port.out;

import com.drivio.ride.application.dto.CurrentRideActor;

public interface CurrentRideActorProvider {

    CurrentRideActor requireCurrentActor();
}
