
package com.drivio.iam.infrastructure.security.oauth2;

import com.drivio.iam.application.port.out.UserRepository;
import com.drivio.iam.domain.model.User;
import com.drivio.iam.infrastructure.security.DrivioUserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class CurrentUserIdentityResolver {

    private final UserRepository userRepository;

    public CurrentUserIdentityResolver(UserRepository userRepository) {
        this.userRepository = Objects.requireNonNull(userRepository);
    }

    public User resolve(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw invalidGrant();
        }

        Object principal = authentication.getPrincipal();

        if (!(principal instanceof DrivioUserPrincipal drivioPrincipal)) {
            throw invalidGrant();
        }

        User user = userRepository.findById(drivioPrincipal.userId())
                .orElseThrow(CurrentUserIdentityResolver::invalidGrant);

        if (!user.isActive()) {
            throw invalidGrant();
        }

        return user;
    }

    private static OAuth2AuthenticationException invalidGrant() {
        return new OAuth2AuthenticationException(
                new OAuth2Error(
                        OAuth2ErrorCodes.INVALID_GRANT,
                        "The authenticated user is not available",
                        null
                )
        );
    }
}
