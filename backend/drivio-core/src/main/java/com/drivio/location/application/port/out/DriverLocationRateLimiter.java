package com.drivio.location.application.port.out;

import java.time.Duration;
import java.util.UUID;

public interface DriverLocationRateLimiter {

    boolean tryAcquire(UUID driverId, Duration minimumInterval);
}
