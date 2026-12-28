
package com.drivio.driver.infrastructure.security;

import com.drivio.driver.application.port.out.CurrentAdministratorProvider;
import com.drivio.driver.domain.exception.AdministratorAccessDeniedException;
import com.drivio.iam.application.port.out.UserRepository;
import com.drivio.iam.domain.model.Role;
import com.drivio.iam.domain.model.User;
import com.drivio.iam.domain.valueobject.Email;
import com.drivio.iam.domain.valueobject.UserId;
import com.drivio.iam.domain.exception.InvalidEmailException;
import com.drivio.iam.infrastructure.security.DrivioUserPrincipal;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class SpringSecurityCurrentAdministratorAdapter
        implements CurrentAdministratorProvider {

    private final UserRepository userRepository;

    public SpringSecurityCurrentAdministratorAdapter(
            UserRepository userRepository
    ) {
        this.userRepository = userRepository;
    }

    @Override
    public UUID getCurrentAdministratorId() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new AdministratorAccessDeniedException();
        }

        User user = resolveAuthenticatedUser(authentication);

        if (!user.isActive() || user.role() != Role.ADMIN) {
            throw new AdministratorAccessDeniedException();
        }

        return user.id().value();
    }

    private User resolveAuthenticatedUser(Authentication authentication) {
        Object principal = authentication.getPrincipal();

        if (principal instanceof Jwt jwt) {
            try {
                UserId userId = new UserId(
                        UUID.fromString(jwt.getSubject())
                );

                return userRepository.findById(userId)
                        .orElseThrow(AdministratorAccessDeniedException::new);

            } catch (IllegalArgumentException exception) {
                throw new AdministratorAccessDeniedException();
            }
        }

        if (principal instanceof DrivioUserPrincipal drivioPrincipal) {
            return userRepository.findById(drivioPrincipal.userId())
                    .orElseThrow(AdministratorAccessDeniedException::new);
        }

        try {
            Email email = new Email(authentication.getName());

            return userRepository.findByEmail(email)
                    .orElseThrow(AdministratorAccessDeniedException::new);

        } catch (InvalidEmailException exception) {
            throw new AdministratorAccessDeniedException();
        }
    }
}
