package com.drivio.location.application.port.in;

import com.drivio.location.application.dto.SubmitDriverLocationCommand;

import java.time.Instant;

public interface SubmitDriverLocationUseCase {

    Instant submit(String authenticatedSubject, SubmitDriverLocationCommand command);
}