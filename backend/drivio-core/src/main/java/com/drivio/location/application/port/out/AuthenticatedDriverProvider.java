package com.drivio.location.application.port.out;

import java.util.UUID;

public interface AuthenticatedDriverProvider {

    UUID requireAuthenticatedDriver(String authenticatedSubject);
}