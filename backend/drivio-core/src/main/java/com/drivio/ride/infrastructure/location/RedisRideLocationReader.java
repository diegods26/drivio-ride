package com.drivio.ride.infrastructure.location;

import com.drivio.location.application.dto.DriverLocationUpdate;
import com.drivio.location.infrastructure.redis.RedisDriverLocationStore;
import com.drivio.ride.application.port.out.RideLocationReader;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Component
public class RedisRideLocationReader implements RideLocationReader {

    private final StringRedisTemplate redisTemplate;

    public RedisRideLocationReader(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Optional<DriverLocationUpdate> findByDriverId(UUID driverId) {
        String key = RedisDriverLocationStore.snapshotKey(driverId.toString());
        if (!Boolean.TRUE.equals(redisTemplate.hasKey(key))) {
            return Optional.empty();
        }

        Object latitude = redisTemplate.opsForHash().get(key, "latitude");
        Object longitude = redisTemplate.opsForHash().get(key, "longitude");
        Object speed = redisTemplate.opsForHash().get(key, "speed");
        Object heading = redisTemplate.opsForHash().get(key, "heading");
        Object recordedAt = redisTemplate.opsForHash().get(key, "recordedAt");
        if (latitude == null || longitude == null || speed == null
                || heading == null || recordedAt == null) {
            return Optional.empty();
        }

        try {
            return Optional.of(new DriverLocationUpdate(
                    driverId,
                    Double.parseDouble(latitude.toString()),
                    Double.parseDouble(longitude.toString()),
                    Double.parseDouble(speed.toString()),
                    Double.parseDouble(heading.toString()),
                    Instant.parse(recordedAt.toString())
            ));
        } catch (RuntimeException exception) {
            return Optional.empty();
        }
    }
}
