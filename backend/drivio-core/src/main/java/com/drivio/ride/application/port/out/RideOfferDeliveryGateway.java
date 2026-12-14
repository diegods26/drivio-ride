package com.drivio.ride.application.port.out;

import com.drivio.ride.application.dto.DriverRideOfferMessage;

/** Sends an offer through the private real-time channel; true means a live user session was found and send was accepted. */
public interface RideOfferDeliveryGateway {
    boolean sendToDriver(String principalName, DriverRideOfferMessage message);
}
