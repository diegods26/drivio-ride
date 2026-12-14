package com.drivio.location.domain.exception;

public final class DriverLocationAccessDeniedException extends RuntimeException {

    public DriverLocationAccessDeniedException() {
        super("Driver location access denied");
    }
}
