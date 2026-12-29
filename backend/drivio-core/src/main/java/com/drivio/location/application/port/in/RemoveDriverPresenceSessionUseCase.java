package com.drivio.location.application.port.in;

public interface RemoveDriverPresenceSessionUseCase {

    void remove(String authenticatedSubject, String sessionId);
}