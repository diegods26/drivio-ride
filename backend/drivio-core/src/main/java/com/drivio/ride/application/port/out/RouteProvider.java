package com.drivio.ride.application.port.out;

import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.RouteEstimate;

/** Port for obtaining road distance, estimated duration and route geometry. */
public interface RouteProvider {

    RouteEstimate estimateRoute(Coordinate origin, Coordinate destination);
}
