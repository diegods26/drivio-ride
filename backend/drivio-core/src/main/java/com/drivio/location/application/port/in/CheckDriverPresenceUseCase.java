package com.drivio.location.application.port.in;

import java.util.UUID;

public interface CheckDriverPresenceUseCase {

    boolean isPresent(UUID driverId);
}