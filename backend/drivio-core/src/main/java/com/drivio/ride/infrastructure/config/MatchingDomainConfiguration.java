package com.drivio.ride.infrastructure.config;

import com.drivio.ride.domain.service.MatchingStrategyPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class MatchingDomainConfiguration {

    @Bean
    MatchingStrategyPolicy matchingStrategyPolicy() {
        return new MatchingStrategyPolicy();
    }
}
