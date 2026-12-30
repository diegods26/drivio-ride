package com.drivio.location.infrastructure.security;

import com.drivio.iam.application.port.out.UserRepository;
import com.drivio.iam.domain.exception.InvalidEmailException;
import com.drivio.iam.domain.model.Role;
import com.drivio.iam.domain.model.User;
import com.drivio.iam.domain.valueobject.Email;
import com.drivio.location.application.port.out.AuthenticatedDriverProvider;
import com.drivio.location.domain.exception.DriverLocationAccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class SpringSecurityAuthenticatedDriverAdapter
        implements AuthenticatedDriverProvider {

    private final UserRepository userRepository;

    public SpringSecurityAuthenticatedDriverAdapter(
            UserRepository userRepository
    ) {
        this.userRepository = userRepository;
    }

    @Override
    public UUID requireAuthenticatedDriver(String authenticatedSubject) {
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

        return user.id().value();
    }
}
