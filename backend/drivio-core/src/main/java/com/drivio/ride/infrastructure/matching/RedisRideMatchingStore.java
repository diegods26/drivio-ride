package com.drivio.ride.infrastructure.matching;

import com.drivio.ride.application.port.out.RideMatchingStore;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Repository
public class RedisRideMatchingStore implements RideMatchingStore {

    static final String GEO_INDEX_KEY = "drivio:location:{drivers}:geo";
    private static final Duration OFFER_TTL = Duration.ofSeconds(30);
    private static final String FIND_ALL_NEARBY_SCRIPT = """
            return redis.call('GEORADIUS', KEYS[1], ARGV[1], ARGV[2], ARGV[3], 'km', 'ASC')
            """;

    private final StringRedisTemplate redisTemplate;
    private final DefaultRedisScript<List> findAllNearbyScript;
    private final DefaultRedisScript<Boolean> createOfferScript;
    private final DefaultRedisScript<Long> revokeOfferScript;

    public RedisRideMatchingStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.findAllNearbyScript = new DefaultRedisScript<>(FIND_ALL_NEARBY_SCRIPT, List.class);
        this.createOfferScript = new DefaultRedisScript<>("""
                if redis.call('EXISTS', KEYS[1]) == 1 or redis.call('EXISTS', KEYS[2]) == 1 then
                    return 0
                end
                redis.call('SET', KEYS[1], '1', 'EX', ARGV[1])
                redis.call('SET', KEYS[2], ARGV[2], 'EX', ARGV[1])
                redis.call('SADD', KEYS[3], ARGV[3])
                redis.call('EXPIRE', KEYS[3], ARGV[1])
                return 1
                """, Boolean.class);
        this.revokeOfferScript = new DefaultRedisScript<>("""
                redis.call('DEL', KEYS[1], KEYS[2])
                redis.call('SREM', KEYS[3], ARGV[1])
                if redis.call('SCARD', KEYS[3]) == 0 then
                    redis.call('DEL', KEYS[3])
                end
                return 1
                """, Long.class);
    }

    @Override
    public List<UUID> findNearbyDriverIdsWithinRadius(double latitude, double longitude, double radiusKm) {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || !Double.isFinite(radiusKm) || radiusKm <= 0) {
            throw new IllegalArgumentException("Invalid GEO search coordinates or radius");
        }
        List<?> members = redisTemplate.execute(
                findAllNearbyScript,
                List.of(GEO_INDEX_KEY),
                Double.toString(longitude),
                Double.toString(latitude),
                Double.toString(radiusKm)
        );
        if (members == null || members.isEmpty()) return List.of();
        return members.stream().map(Object::toString).map(UUID::fromString).distinct().toList();
    }

    @Override
    public boolean createOffer(UUID rideId, UUID driverId) {
        return Boolean.TRUE.equals(redisTemplate.execute(
                createOfferScript,
                List.of(offerKey(rideId, driverId), rideOfferKey(rideId), driverOffersKey(driverId)),
                Long.toString(OFFER_TTL.toSeconds()),
                driverId.toString(),
                rideId.toString()
        ));
    }

    @Override
    public boolean hasOffer(UUID rideId, UUID driverId) {
        Object offeredDriver = redisTemplate.opsForValue().get(rideOfferKey(rideId));
        return driverId.toString().equals(offeredDriver)
                && Boolean.TRUE.equals(redisTemplate.hasKey(offerKey(rideId, driverId)));
    }

    @Override
    public List<UUID> findOfferRideIds(UUID driverId) {
        java.util.Set<String> rideIds = redisTemplate.opsForSet().members(driverOffersKey(driverId));
        if (rideIds == null) {
            return List.of();
        }
        return rideIds.stream().map(UUID::fromString).toList();
    }

    @Override
    public void revokeOffer(UUID rideId, UUID driverId) {
        redisTemplate.execute(
                revokeOfferScript,
                List.of(offerKey(rideId, driverId), rideOfferKey(rideId), driverOffersKey(driverId)),
                rideId.toString()
        );
    }

    private static String offerKey(UUID rideId, UUID driverId) {
        return "drivio:matching:offer:" + rideId + ":" + driverId;
    }

    private static String rideOfferKey(UUID rideId) {
        return "drivio:matching:ride:" + rideId + ":outstanding";
    }

    private static String driverOffersKey(UUID driverId) {
        return "drivio:matching:driver:" + driverId + ":offers";
    }
}
