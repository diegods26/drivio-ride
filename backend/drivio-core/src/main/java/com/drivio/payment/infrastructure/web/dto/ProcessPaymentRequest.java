package com.drivio.payment.infrastructure.web.dto;

import jakarta.validation.constraints.NotNull;

public record ProcessPaymentRequest(@NotNull Boolean simulatedSuccess) {
}
