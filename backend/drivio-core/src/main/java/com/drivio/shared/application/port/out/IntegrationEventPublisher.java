package com.drivio.shared.application.port.out;

import com.drivio.shared.domain.event.IntegrationEvent;

/** Application-owned output port. Implementations must persist publication intent, not contact the broker inline. */
public interface IntegrationEventPublisher {
    void publish(IntegrationEvent event);
}
