package com.drivio.payment.application.port.out;

import com.drivio.ride.domain.valueobject.Money;

public interface SimulatedPaymentGateway {

    boolean charge(Money amount);
}
