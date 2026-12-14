package com.drivio.ride.infrastructure.routing;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "drivio.routing.osrm")
public record OsrmProperties(String baseUrl, Duration connectTimeout, Duration readTimeout) {

    public OsrmProperties {
        baseUrl = baseUrl == null || baseUrl.isBlank() ? "http://localhost:5000" : baseUrl;
        connectTimeout = connectTimeout == null ? Duration.ofSeconds(2) : connectTimeout;
        readTimeout = readTimeout == null ? Duration.ofSeconds(3) : readTimeout;
        if (connectTimeout.isNegative() || connectTimeout.isZero()) {
            throw new IllegalArgumentException("OSRM connect timeout must be positive");
        }
        if (readTimeout.isNegative() || readTimeout.isZero()) {
            throw new IllegalArgumentException("OSRM read timeout must be positive");
        }
    }
}
