package com.drivio.ride.application.exception;

public final class RideAccessDeniedException extends RuntimeException {

    public RideAccessDeniedException() {
        super("Ride access denied");
    }
}
