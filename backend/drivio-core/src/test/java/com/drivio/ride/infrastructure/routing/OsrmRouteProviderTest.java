package com.drivio.ride.infrastructure.routing;

import com.drivio.ride.domain.valueobject.Coordinate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OsrmRouteProviderTest {

    private MockRestServiceServer server;
    private OsrmRouteProvider provider;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://osrm.test");
        server = MockRestServiceServer.bindTo(builder).build();
        provider = new OsrmRouteProvider(builder.build(), JsonMapper.builder().build());
    }

    @AfterEach
    void verifyRequests() {
        server.verify();
    }

    @Test
    void shouldRequestRouteWithLongitudeBeforeLatitudeAndMapResponse() {
        server.expect(requestTo(
                        "http://osrm.test/route/v1/driving/-46.6333,-23.5505;-46.65,-23.56?overview=full&geometries=polyline&steps=false"
                ))
                .andRespond(withSuccess("""
                        {"code":"Ok","routes":[{"distance":1250.5,"duration":240.0,"geometry":"encoded-polyline"}]}
                        """, MediaType.APPLICATION_JSON));

        var estimate = provider.estimateRoute(
                new Coordinate(-23.5505, -46.6333),
                new Coordinate(-23.5600, -46.6500)
        );

        assertEquals(1250.5, estimate.distanceMeters());
        assertEquals(240.0, estimate.durationSeconds());
        assertEquals("encoded-polyline", estimate.encodedGeometry());
    }

    @Test
    void shouldRejectWhenOsrmDoesNotFindARoute() {
        server.expect(requestTo("http://osrm.test/route/v1/driving/0.0,0.0;1.0,1.0?overview=full&geometries=polyline&steps=false"))
                .andRespond(withSuccess("""
                        {"code":"NoRoute","routes":[]}
                        """, MediaType.APPLICATION_JSON));

        assertThrows(RouteProviderException.class, () -> provider.estimateRoute(
                new Coordinate(0, 0), new Coordinate(1, 1)
        ));
    }
}
