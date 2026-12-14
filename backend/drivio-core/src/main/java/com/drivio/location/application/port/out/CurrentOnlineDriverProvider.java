package com.drivio.location.application.port.out;

import java.util.UUID;

public interface CurrentOnlineDriverProvider {

    UUID requireCurrentOnlineDriver(String authenticatedSubject);
}