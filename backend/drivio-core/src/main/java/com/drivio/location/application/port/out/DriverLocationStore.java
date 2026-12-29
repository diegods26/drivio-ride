package com.drivio.location.application.port.out;

import com.drivio.location.application.dto.DriverLocationUpdate;

public interface DriverLocationStore {

    boolean save(DriverLocationUpdate location);
}