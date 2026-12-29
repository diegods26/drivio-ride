package com.drivio.location.application.port.in;

public interface HeartbeatDriverPresenceSessionUseCase {

    boolean heartbeat(String authenticatedSubject, String sessionId);
}