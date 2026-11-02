package com.drivio.location.infrastructure.redis;

import com.drivio.location.domain.policy.LocationFreshnessPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Duration;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class RedisDriverLocationConfiguration {

    @Bean
    LocationFreshnessPolicy locationFreshnessPolicy(
            @Value("${drivio.location.maximum-age:15s}") Duration maximumAge,
            @Value("${drivio.location.maximum-future-skew:5s}") Duration maximumFutureSkew
    ) {
        return new LocationFreshnessPolicy(maximumAge, maximumFutureSkew);
    }
}
