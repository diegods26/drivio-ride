
package com.drivio.location.application.usecase;

import com.drivio.location.application.dto.DriverLocationUpdate;
import com.drivio.location.application.dto.SubmitDriverLocationCommand;
import com.drivio.location.application.exception.LocationUpdateRejectedException;
import com.drivio.location.application.port.in.SubmitDriverLocationUseCase;
import com.drivio.location.application.port.out.CurrentOnlineDriverProvider;
import com.drivio.location.application.port.out.DriverLocationRateLimiter;
import com.drivio.location.application.port.out.DriverLocationStore;
import com.drivio.location.domain.model.DriverLocation;
import com.drivio.location.domain.policy.LocationFreshnessPolicy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Service
public class SubmitDriverLocationService implements SubmitDriverLocationUseCase {

    private static final Duration MINIMUM_UPDATE_INTERVAL =
            Duration.ofSeconds(1);

    private final CurrentOnlineDriverProvider currentOnlineDriverProvider;
    private final DriverLocationStore locationStore;
    private final DriverLocationRateLimiter rateLimiter;
    private final LocationFreshnessPolicy freshnessPolicy;
    private final Clock clock;
    private final Duration updateInterval;

    @Autowired
    public SubmitDriverLocationService(
            CurrentOnlineDriverProvider currentOnlineDriverProvider,
            DriverLocationStore locationStore,
            DriverLocationRateLimiter rateLimiter,
            LocationFreshnessPolicy freshnessPolicy,
            Clock clock
    ) {
        this(
                currentOnlineDriverProvider,
                locationStore,
                rateLimiter,
                freshnessPolicy,
                clock,
                MINIMUM_UPDATE_INTERVAL
        );
    }

    SubmitDriverLocationService(
            CurrentOnlineDriverProvider currentOnlineDriverProvider,
            DriverLocationStore locationStore,
            DriverLocationRateLimiter rateLimiter,
            LocationFreshnessPolicy freshnessPolicy,
            Clock clock,
            Duration updateInterval
    ) {
        this.currentOnlineDriverProvider = currentOnlineDriverProvider;
        this.locationStore = locationStore;
        this.rateLimiter = rateLimiter;
        this.freshnessPolicy = freshnessPolicy;
        this.clock = clock;
        this.updateInterval = updateInterval;
    }

    @Override
    public Instant submit(
            String authenticatedSubject,
            SubmitDriverLocationCommand command
    ) {
        Instant now = clock.instant();

        if (!freshnessPolicy.isAcceptable(command.recordedAt(), now)) {
            throw new LocationUpdateRejectedException(
                    "Location timestamp is stale or in the future"
            );
        }

        var driverId =
                currentOnlineDriverProvider.requireCurrentOnlineDriver(
                        authenticatedSubject
                );

        if (!rateLimiter.tryAcquire(driverId, updateInterval)) {
            throw new LocationUpdateRejectedException(
                    "Location update rate exceeded"
            );
        }

        DriverLocation location = new DriverLocation(
                driverId,
                command.latitude(),
                command.longitude(),
                command.speedMetersPerSecond(),
                command.heading(),
                command.recordedAt()
        );

        DriverLocationUpdate update = new DriverLocationUpdate(
                location.driverId(),
                location.latitude(),
                location.longitude(),
                location.speedMetersPerSecond(),
                location.heading(),
                location.recordedAt()
        );

        boolean saved = locationStore.save(update);

        if (!saved) {
            throw new LocationUpdateRejectedException(
                    "Location update is older than the latest stored update"
            );
        }

        return location.recordedAt();
    }
}
