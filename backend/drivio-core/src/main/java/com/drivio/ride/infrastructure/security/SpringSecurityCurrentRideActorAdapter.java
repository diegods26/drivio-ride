package com.drivio.ride.infrastructure.security;

import com.drivio.iam.application.port.out.UserRepository;
import com.drivio.iam.domain.exception.InvalidEmailException;
import com.drivio.iam.domain.model.Role;
import com.drivio.iam.domain.model.User;
import com.drivio.iam.domain.valueobject.Email;
import com.drivio.ride.application.dto.CurrentRideActor;
import com.drivio.ride.application.port.out.CurrentRideActorProvider;
import com.drivio.ride.application.exception.RideAccessDeniedException;
import com.drivio.ride.domain.model.RideActorType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class SpringSecurityCurrentRideActorAdapter implements CurrentRideActorProvider {

    private final UserRepository userRepository;

    public SpringSecurityCurrentRideActorAdapter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public CurrentRideActor requireCurrentActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new RideAccessDeniedException();
        }

        Email email;
        try {
            email = new Email(authentication.getName());
        } catch (InvalidEmailException | NullPointerException exception) {
            throw new RideAccessDeniedException();
        }

        User user = userRepository.findByEmail(email)
                .filter(User::isActive)
                .orElseThrow(RideAccessDeniedException::new);
        RideActorType actorType = switch (user.role()) {
            case PASSENGER -> RideActorType.PASSENGER;
            case DRIVER -> RideActorType.DRIVER;
            case ADMIN -> RideActorType.ADMIN;
        };
        return new CurrentRideActor(user.id().value(), actorType);
    }
}
