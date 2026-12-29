package com.drivio.location.application.port.in;

public interface RegisterDriverPresenceSessionUseCase {

    void register(String authenticatedSubject, String sessionId);
}