package com.drivio.rating.infrastructure.web.controller;

import com.drivio.rating.application.dto.CreateRideRatingCommand;
import com.drivio.rating.application.dto.RideRatingView;
import com.drivio.rating.application.usecase.ManageRideRatingService;
import com.drivio.rating.infrastructure.web.dto.CreateRideRatingRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ratings")
public class RatingController {
    private final ManageRideRatingService service;

    public RatingController(ManageRideRatingService service) { this.service = service; }

    @PostMapping("/rides/{rideId}")
    public ResponseEntity<RideRatingView> create(
            @PathVariable UUID rideId,
            @Valid @RequestBody CreateRideRatingRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(
                rideId, new CreateRideRatingCommand(request.score(), request.comment())
        ));
    }

    @GetMapping("/users/{targetId}")
    public List<RideRatingView> listForTarget(@PathVariable UUID targetId) {
        return service.listForTarget(targetId);
    }
}
