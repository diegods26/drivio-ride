package com.drivio.ride.infrastructure.config;

import com.drivio.ride.domain.service.FareCalculator;
import com.drivio.ride.domain.valueobject.Money;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;

@Configuration(proxyBeanMethods = false)
public class RideDomainConfiguration {

    @Bean
    FareCalculator fareCalculator() {
        return new FareCalculator(
                Money.brl("5.00"),
                Money.brl("2.50"),
                new BigDecimal("1.25")
        );
    }
}
