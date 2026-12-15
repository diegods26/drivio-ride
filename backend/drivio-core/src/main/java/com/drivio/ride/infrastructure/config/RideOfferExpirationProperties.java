
package com.drivio.ride.infrastructure.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Component
@Validated
@ConfigurationProperties(prefix = "drivio.messaging.ride-offers.expiration")
public class RideOfferExpirationProperties {

    @Min(1)
    private int batchSize = 25;

    @NotNull
    private Duration claimLease = Duration.ofSeconds(30);

    @NotNull
    private Duration failureBackoff = Duration.ofSeconds(5);

    public int getBatchSize() {
        return batchSize;
    }

    public void setBatchSize(int batchSize) {
        this.batchSize = batchSize;
    }

    public Duration getClaimLease() {
        return claimLease;
    }

    public void setClaimLease(Duration claimLease) {
        this.claimLease = claimLease;
    }

    public Duration getFailureBackoff() {
        return failureBackoff;
    }

    public void setFailureBackoff(Duration failureBackoff) {
        this.failureBackoff = failureBackoff;
    }

    @AssertTrue(message = "Claim lease must be positive")
    public boolean isClaimLeasePositive() {
        return claimLease != null
                && !claimLease.isZero()
                && !claimLease.isNegative();
    }

    @AssertTrue(message = "Failure backoff must be positive")
    public boolean isFailureBackoffPositive() {
        return failureBackoff != null
                && !failureBackoff.isZero()
                && !failureBackoff.isNegative();
    }
}
