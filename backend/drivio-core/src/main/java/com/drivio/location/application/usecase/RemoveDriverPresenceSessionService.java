package com.drivio.location.application.usecase;

import com.drivio.location.application.port.in.RemoveDriverPresenceSessionUseCase;
import com.drivio.location.application.port.out.AuthenticatedDriverProvider;
import com.drivio.location.application.port.out.DriverPresenceStore;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
public class RemoveDriverPresenceSessionService
        implements RemoveDriverPresenceSessionUseCase {

    private final AuthenticatedDriverProvider authenticatedDriverProvider;
    private final DriverPresenceStore presenceStore;

    public RemoveDriverPresenceSessionService(
            AuthenticatedDriverProvider authenticatedDriverProvider,
            DriverPresenceStore presenceStore
    ) {
        this.authenticatedDriverProvider =
                Objects.requireNonNull(authenticatedDriverProvider);

        this.presenceStore = Objects.requireNonNull(presenceStore);
    }

    @Override
    public void remove(String authenticatedSubject, String sessionId) {
        var driverId =
                authenticatedDriverProvider.requireAuthenticatedDriver(
                        authenticatedSubject
                );

        presenceStore.remove(driverId, sessionId);
    }
}
