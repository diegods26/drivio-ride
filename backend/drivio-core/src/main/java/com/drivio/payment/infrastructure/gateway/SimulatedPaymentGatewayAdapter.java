package com.drivio.payment.infrastructure.gateway;

import com.drivio.payment.application.port.out.SimulatedPaymentGateway;
import com.drivio.ride.domain.valueobject.Money;
import org.springframework.stereotype.Component;

@Component
public class SimulatedPaymentGatewayAdapter implements SimulatedPaymentGateway {

    @Override
    public boolean charge(Money amount) {
        return true;
    }
}
