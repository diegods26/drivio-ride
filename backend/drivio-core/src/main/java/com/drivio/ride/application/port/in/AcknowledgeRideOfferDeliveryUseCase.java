package com.drivio.ride.application.port.in;

import com.drivio.ride.application.dto.OfferDeliveryAcknowledgementResult;

import java.util.UUID;

/** Records a driver-device acknowledgement; the server owns the delivery timestamp. */
public interface AcknowledgeRideOfferDeliveryUseCase {
    OfferDeliveryAcknowledgementResult acknowledge(UUID offerAttemptId, UUID authenticatedDriverId);
}
