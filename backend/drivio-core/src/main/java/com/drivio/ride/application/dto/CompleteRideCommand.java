package com.drivio.ride.application.dto;

import java.math.BigDecimal;

public record CompleteRideCommand(BigDecimal finalFare) {
}
