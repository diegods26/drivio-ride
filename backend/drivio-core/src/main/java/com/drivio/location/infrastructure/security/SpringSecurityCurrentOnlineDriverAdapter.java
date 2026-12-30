package com.drivio.location.infrastructure.security;

import com.drivio.driver.application.port.out.DriverRepository;
import com.drivio.driver.domain.model.DriverVehicle;
import com.drivio.location.application.port.out.AuthenticatedDriverProvider;
import com.drivio.location.application.port.out.CurrentOnlineDriverProvider;
import com.drivio.location.domain.exception.DriverLocationAccessDeniedException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

@Component
public class SpringSecurityCurrentOnlineDriverAdapter
        implements CurrentOnlineDriverProvider {

    private final AuthenticatedDriverProvider authenticatedDriverProvider;
    private final DriverRepository driverRepository;
    private final Clock clock;

    public SpringSecurityCurrentOnlineDriverAdapter(
            AuthenticatedDriverProvider authenticatedDriverProvider,
            DriverRepository driverRepository,
            Clock clock
    ) {
        this.authenticatedDriverProvider = authenticatedDriverProvider;
        this.driverRepository = driverRepository;
        this.clock = clock;
    }

    @Override
    public UUID requireCurrentOnlineDriver(String authenticatedSubject) {
        UUID driverId = authenticatedDriverProvider
                .requireAuthenticatedDriver(authenticatedSubject);

        var profile = driverRepository.findProfile(driverId)
                .orElseThrow(DriverLocationAccessDeniedException::new);

        boolean hasActiveVehicle = driverRepository.findVehicles(driverId).stream()
                .anyMatch(DriverVehicle::isActive);

        if (!profile.online()
                || !profile.canGoOnline(hasActiveVehicle, LocalDate.now(clock))) {
            throw new DriverLocationAccessDeniedException();
        }

        return driverId;
    }
}
