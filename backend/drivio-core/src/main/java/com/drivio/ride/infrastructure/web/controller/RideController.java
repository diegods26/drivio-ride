package com.drivio.ride.infrastructure.web.controller;

import com.drivio.ride.application.dto.CancelRideCommand;
import com.drivio.ride.application.dto.RequestRideCommand;
import com.drivio.ride.application.dto.RideView;
import com.drivio.ride.application.dto.CompleteRideCommand;
import com.drivio.ride.application.port.in.ManageRidesUseCase;
import com.drivio.ride.application.port.in.TrackRideLocationUseCase;
import com.drivio.ride.application.port.in.ManageRideLifecycleUseCase;
import com.drivio.ride.application.dto.RideLocationView;
import com.drivio.ride.infrastructure.web.dto.CancelRideRequest;
import com.drivio.ride.infrastructure.web.dto.CompleteRideRequest;
import com.drivio.ride.infrastructure.web.dto.RequestRideRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/rides")
public class RideController {

    private final ManageRidesUseCase manageRidesUseCase;
    private final TrackRideLocationUseCase trackRideLocationUseCase;
    private final ManageRideLifecycleUseCase lifecycleUseCase;

    public RideController(
            ManageRidesUseCase manageRidesUseCase,
            TrackRideLocationUseCase trackRideLocationUseCase,
            ManageRideLifecycleUseCase lifecycleUseCase
    ) {
        this.manageRidesUseCase = manageRidesUseCase;
        this.trackRideLocationUseCase = trackRideLocationUseCase;
        this.lifecycleUseCase = lifecycleUseCase;
    }

    @PostMapping
    public ResponseEntity<RideView> requestRide(
            @Valid @RequestBody RequestRideRequest request
    ) {
        RideView ride = manageRidesUseCase.requestRide(new RequestRideCommand(
                request.originLatitude(),
                request.originLongitude(),
                request.destinationLatitude(),
                request.destinationLongitude(),
                request.category()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(ride);
    }

    @GetMapping("/{rideId}")
    public RideView getRide(@PathVariable UUID rideId) {
        return manageRidesUseCase.getRide(rideId);
    }

    @GetMapping("/offers")
    public List<RideView> getOffers() {
        return lifecycleUseCase.getOffers();
    }

    @GetMapping
    public List<RideView> getRideHistory() {
        return manageRidesUseCase.getRideHistory();
    }

    @GetMapping("/{rideId}/location")
    public RideLocationView getRideLocation(@PathVariable UUID rideId) {
        return trackRideLocationUseCase.getCurrentLocation(rideId);
    }

    @PutMapping("/{rideId}/acceptance")
    public RideView acceptRide(@PathVariable UUID rideId) {
        return lifecycleUseCase.acceptRide(rideId);
    }

    @PutMapping("/{rideId}/arrival")
    public RideView markDriverArrived(@PathVariable UUID rideId) {
        return lifecycleUseCase.markDriverArrived(rideId);
    }

    @PutMapping("/{rideId}/start")
    public RideView startRide(@PathVariable UUID rideId) {
        return lifecycleUseCase.startRide(rideId);
    }

    @PutMapping("/{rideId}/completion")
    public RideView completeRide(
            @PathVariable UUID rideId,
            @Valid @RequestBody CompleteRideRequest request
    ) {
        return lifecycleUseCase.completeRide(
                rideId,
                new CompleteRideCommand(request.finalFare())
        );
    }

    @PutMapping("/{rideId}/cancellation")
    public RideView cancelRide(
            @PathVariable UUID rideId,
            @Valid @RequestBody CancelRideRequest request
    ) {
        return manageRidesUseCase.cancelRide(rideId, new CancelRideCommand(request.reason()));
    }
}
