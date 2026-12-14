package com.drivio.ride.application.exception;

public class RideOfferAcknowledgementRejectedException extends RuntimeException {
    private final String errorCode;

    public RideOfferAcknowledgementRejectedException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String errorCode() {
        return errorCode;
    }
}
