package com.drivio.ride.infrastructure.websocket;

import com.drivio.ride.application.dto.DriverRideOfferMessage;
import com.drivio.ride.application.port.out.RideOfferDeliveryGateway;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.stereotype.Component;

/** Routes an offer to the authenticated driver's private STOMP user queue. */
@Component
public class SpringRideOfferDeliveryGateway implements RideOfferDeliveryGateway {

    public static final String DRIVER_OFFER_DESTINATION = "/queue/driver-offers";

    private final SimpMessagingTemplate messagingTemplate;
    private final SimpUserRegistry userRegistry;

    public SpringRideOfferDeliveryGateway(
            SimpMessagingTemplate messagingTemplate,
            SimpUserRegistry userRegistry
    ) {
        this.messagingTemplate = messagingTemplate;
        this.userRegistry = userRegistry;
    }

    @Override
    public boolean sendToDriver(String principalName, DriverRideOfferMessage message) {
        if (principalName == null || principalName.isBlank()) return false;
        SimpUser user = userRegistry.getUser(principalName);
        if (user == null || user.getSessions().isEmpty()) return false;

        messagingTemplate.convertAndSendToUser(
                principalName, DRIVER_OFFER_DESTINATION, message);
        return true;
    }
}
