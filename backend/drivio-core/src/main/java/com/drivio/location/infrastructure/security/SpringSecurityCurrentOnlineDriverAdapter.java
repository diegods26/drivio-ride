package com.drivio.location.infrastructure.security;

import com.drivio.driver.application.port.out.DriverRepository;
import com.drivio.driver.domain.model.DriverVehicle;
import com.drivio.iam.application.port.out.UserRepository;
import com.drivio.iam.domain.exception.InvalidEmailException;
import com.drivio.iam.domain.model.Role;
import com.drivio.iam.domain.model.User;
import com.drivio.iam.domain.valueobject.Email;
import com.drivio.location.application.port.out.CurrentOnlineDriverProvider;
import com.drivio.location.domain.exception.DriverLocationAccessDeniedException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

@Component
public class SpringSecurityCurrentOnlineDriverAdapter implements CurrentOnlineDriverProvider {

    private final UserRepository userRepository;
    private final DriverRepository driverRepository;
    private final Clock clock;

    public SpringSecurityCurrentOnlineDriverAdapter(
            UserRepository userRepository,
            DriverRepository driverRepository,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.driverRepository = driverRepository;
        this.clock = clock;
    }

    @Override
    public UUID requireCurrentOnlineDriver(String authenticatedSubject) {
        Email email;
        try {
            email = new Email(authenticatedSubject);
        } catch (InvalidEmailException | NullPointerException exception) {
            throw new DriverLocationAccessDeniedException();
        }
        User user = userRepository.findByEmail(email)
                .filter(User::isActive)
                .filter(candidate -> candidate.role() == Role.DRIVER)
                .orElseThrow(DriverLocationAccessDeniedException::new);
        UUID driverId = user.id().value();
        var profile = driverRepository.findProfile(driverId)
                .orElseThrow(DriverLocationAccessDeniedException::new);
        boolean hasActiveVehicle = driverRepository.findVehicles(driverId).stream()
                .anyMatch(DriverVehicle::isActive);
        if (!profile.online() || !profile.canGoOnline(hasActiveVehicle, LocalDate.now(clock))) {
            throw new DriverLocationAccessDeniedException();
        }
        return driverId;
    }
}
