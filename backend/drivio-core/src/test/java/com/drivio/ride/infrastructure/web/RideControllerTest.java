package com.drivio.ride.infrastructure.web;

import com.drivio.bootstrap.security.SecurityConfig;
import com.drivio.ride.application.dto.RideView;
import com.drivio.ride.application.dto.RequestRideCommand;
import com.drivio.ride.application.port.in.ManageRidesUseCase;
import com.drivio.ride.application.port.in.TrackRideLocationUseCase;
import com.drivio.ride.application.port.in.ManageRideLifecycleUseCase;
import com.drivio.ride.domain.model.RideStatus;
import com.drivio.ride.domain.model.RideCategory;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.infrastructure.web.controller.RideController;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.drivio.bootstrap.security.ApiAuthenticationEntryPoint;
import com.drivio.bootstrap.security.ApiAccessDeniedHandler;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RideController.class)
@Import({
        SecurityConfig.class,
        RideExceptionHandler.class,
        ApiAuthenticationEntryPoint.class,
        ApiAccessDeniedHandler.class
})
class RideControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ManageRidesUseCase manageRidesUseCase;

    @MockitoBean
    private TrackRideLocationUseCase trackRideLocationUseCase;

    @MockitoBean
    private ManageRideLifecycleUseCase lifecycleUseCase;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void shouldRequestRideForAuthenticatedPassenger() throws Exception {
        UUID passengerId = UUID.randomUUID();
        UUID rideId = UUID.randomUUID();
        when(manageRidesUseCase.requestRide(any())).thenReturn(new RideView(
                rideId,
                passengerId,
                null,
                RideStatus.REQUESTED,
                -23.5505,
                -46.6333,
                -23.5610,
                -46.6550,
                new FareEstimate(Money.brl("25.50"), 8.2, "TEST_ESTIMATE"),
                null,
                Instant.now(),
                Instant.now(),
                null,
                null,
                null,
                RideCategory.COMFORT
        ));

        mockMvc.perform(post("/api/v1/rides")
                        .with(user("passenger@example.com").roles("PASSENGER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"originLatitude":-23.5505,"originLongitude":-46.6333,
                                "destinationLatitude":-23.5610,"destinationLongitude":-46.6550,
                                "category":"COMFORT"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(rideId.toString()))
                .andExpect(jsonPath("$.status").value("REQUESTED"))
                .andExpect(jsonPath("$.category").value("COMFORT"));

        ArgumentCaptor<RequestRideCommand> commandCaptor = ArgumentCaptor.forClass(RequestRideCommand.class);
        verify(manageRidesUseCase).requestRide(commandCaptor.capture());
        org.assertj.core.api.Assertions.assertThat(commandCaptor.getValue().category())
                .isEqualTo(RideCategory.COMFORT);
    }

    @Test
    void shouldRejectInvalidCoordinatesBeforeCallingApplication() throws Exception {
        mockMvc.perform(post("/api/v1/rides")
                        .with(user("passenger@example.com").roles("PASSENGER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"originLatitude":91,"originLongitude":0,
                                "destinationLatitude":0,"destinationLongitude":0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        verifyNoInteractions(manageRidesUseCase);
    }

    @Test
    void shouldAllowAssignedDriverToAcceptRide() throws Exception {
        UUID rideId = UUID.randomUUID();
        when(lifecycleUseCase.acceptRide(rideId)).thenReturn(new RideView(
                rideId,
                UUID.randomUUID(),
                UUID.randomUUID(),
                RideStatus.ACCEPTED,
                -23.5505,
                -46.6333,
                -23.5610,
                -46.6550,
                new FareEstimate(Money.brl("25.50"), 8.2, "TEST_ESTIMATE"),
                null,
                Instant.now(),
                Instant.now(),
                null,
                null,
                null
        ));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/v1/rides/{rideId}/acceptance", rideId)
                        .with(user("driver@example.com").roles("DRIVER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        verify(lifecycleUseCase).acceptRide(rideId);
    }

    @Test
    void shouldRejectCompletionWithNegativeFare() throws Exception {
        UUID rideId = UUID.randomUUID();

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/v1/rides/{rideId}/completion", rideId)
                        .with(user("driver@example.com").roles("DRIVER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"finalFare\":-1.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        verifyNoInteractions(lifecycleUseCase);
    }

    @Test
    void shouldRequireAuthenticationForRideRequest() throws Exception {
        mockMvc.perform(post("/api/v1/rides")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"originLatitude":-23.5505,"originLongitude":-46.6333,
                                "destinationLatitude":-23.5610,"destinationLongitude":-46.6550}
                                """))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(manageRidesUseCase);
    }
}
