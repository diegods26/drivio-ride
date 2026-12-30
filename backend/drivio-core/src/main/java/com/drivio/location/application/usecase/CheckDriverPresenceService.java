package com.drivio.location.application.usecase;

import com.drivio.location.application.port.in.CheckDriverPresenceUseCase;
import com.drivio.location.application.port.out.DriverPresenceStore;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

@Service
public class CheckDriverPresenceService
        implements CheckDriverPresenceUseCase {

    private final DriverPresenceStore presenceStore;
    private final Clock clock;

    public CheckDriverPresenceService(
            DriverPresenceStore presenceStore,
            Clock clock
    ) {
        this.presenceStore = Objects.requireNonNull(presenceStore);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public boolean isPresent(UUID driverId) {
        Objects.requireNonNull(driverId, "Driver id is required");

        return presenceStore.hasActiveSession(
                driverId,
                clock.instant()
        );
    }
}
