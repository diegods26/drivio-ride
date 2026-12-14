package com.drivio.ride.infrastructure.routing;

import com.drivio.ride.application.port.out.RouteProvider;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.RouteEstimate;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class OsrmRouteProvider implements RouteProvider {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public OsrmRouteProvider(RestClient osrmRestClient, ObjectMapper objectMapper) {
        this.restClient = osrmRestClient;
        this.objectMapper = objectMapper;
    }

    @Override
    public RouteEstimate estimateRoute(Coordinate origin, Coordinate destination) {
        String path = "/route/v1/driving/" + coordinate(origin) + ";" + coordinate(destination)
                + "?overview=full&geometries=polyline&steps=false";
        try {
            String response = restClient.get().uri(path).retrieve().body(String.class);
            JsonNode root = objectMapper.readTree(response);
            if (!"Ok".equals(root.path("code").asString())) {
                throw new RouteProviderException("OSRM could not calculate the requested route");
            }
            JsonNode routes = root.path("routes");
            if (!routes.isArray() || routes.isEmpty()) {
                throw new RouteProviderException("OSRM returned no route for the requested coordinates");
            }
            JsonNode route = routes.get(0);
            return new RouteEstimate(
                    route.path("distance").asDouble(Double.NaN),
                    route.path("duration").asDouble(Double.NaN),
                    route.path("geometry").asString("")
            );
        } catch (RouteProviderException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new RouteProviderException("Unable to obtain route from OSRM", exception);
        }
    }

    private static String coordinate(Coordinate coordinate) {
        // OSRM expects longitude first, unlike our domain Coordinate(latitude, longitude).
        return coordinate.longitude() + "," + coordinate.latitude();
    }
}
