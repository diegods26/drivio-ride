package com.drivio.payment.infrastructure.web.controller;

import com.drivio.payment.application.dto.PaymentView;
import com.drivio.payment.application.dto.ProcessPaymentCommand;
import com.drivio.payment.application.usecase.ManagePaymentService;
import com.drivio.payment.infrastructure.web.dto.ProcessPaymentRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final ManagePaymentService managePaymentService;

    public PaymentController(ManagePaymentService managePaymentService) {
        this.managePaymentService = managePaymentService;
    }

    @PostMapping("/rides/{rideId}")
    public ResponseEntity<PaymentView> process(
            @PathVariable UUID rideId,
            @Valid @RequestBody ProcessPaymentRequest request
    ) {
        PaymentView payment = managePaymentService.process(
                rideId, new ProcessPaymentCommand(request.simulatedSuccess())
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(payment);
    }

    @GetMapping("/rides/{rideId}")
    public PaymentView get(@PathVariable UUID rideId) {
        return managePaymentService.get(rideId);
    }
}
