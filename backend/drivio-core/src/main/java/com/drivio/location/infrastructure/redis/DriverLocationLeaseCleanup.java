package com.drivio.location.infrastructure.redis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.dao.DataAccessException;

import java.time.Clock;

@Component
public class DriverLocationLeaseCleanup {

    private static final Logger LOGGER = LoggerFactory.getLogger(DriverLocationLeaseCleanup.class);

    private final RedisDriverLocationStore locationStore;
    private final Clock clock;

    public DriverLocationLeaseCleanup(RedisDriverLocationStore locationStore, Clock clock) {
        this.locationStore = locationStore;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${drivio.location.cleanup-interval:5000}")
    public void removeExpiredGeoMembers() {
        try {
            locationStore.removeExpired(clock.instant());
        } catch (DataAccessException exception) {
            LOGGER.warn("Driver location lease cleanup skipped because Redis is unavailable");
        }
    }
}
