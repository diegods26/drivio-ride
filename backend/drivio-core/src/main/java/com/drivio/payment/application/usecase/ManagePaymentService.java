package com.drivio.payment.application.usecase;

import com.drivio.payment.application.dto.PaymentView;
import com.drivio.payment.application.dto.ProcessPaymentCommand;
import com.drivio.payment.application.port.out.PaymentRepository;
import com.drivio.payment.application.port.out.SimulatedPaymentGateway;
import com.drivio.payment.domain.Payment;
import com.drivio.ride.application.dto.CurrentRideActor;
import com.drivio.ride.application.port.out.CurrentRideActorProvider;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideActorType;
import com.drivio.ride.domain.model.RideStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ManagePaymentService {

    private final CurrentRideActorProvider actorProvider;
    private final RideRepository rideRepository;
    private final PaymentRepository paymentRepository;
    private final SimulatedPaymentGateway gateway;

    public ManagePaymentService(
            CurrentRideActorProvider actorProvider,
            RideRepository rideRepository,
            PaymentRepository paymentRepository,
            SimulatedPaymentGateway gateway
    ) {
        this.actorProvider = actorProvider;
        this.rideRepository = rideRepository;
        this.paymentRepository = paymentRepository;
        this.gateway = gateway;
    }

    @Transactional(readOnly = true)
    public PaymentView get(UUID rideId) {
        CurrentRideActor actor = actorProvider.requireCurrentActor();
        if (actor.type() != RideActorType.PASSENGER) {
            throw new SecurityException("Only passengers can read ride payments");
        }
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Ride not found"));
        if (!ride.passengerId().equals(actor.id())) {
            throw new SecurityException("Only the ride passenger can read payment");
        }
        com.drivio.payment.domain.Payment payment = paymentRepository.findByRideId(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Payment not found"));
        return toView(payment);
    }

    @Transactional
    public PaymentView process(UUID rideId, ProcessPaymentCommand command) {
        CurrentRideActor actor = actorProvider.requireCurrentActor();
        if (actor.type() != RideActorType.PASSENGER) {
            throw new SecurityException("Only passengers can process ride payments");
        }
        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Ride not found"));
        if (!ride.passengerId().equals(actor.id())) {
            throw new SecurityException("Only the ride passenger can process payment");
        }
        if (ride.status() != RideStatus.COMPLETED) {
            throw new IllegalStateException("Payment is allowed only for a completed ride");
        }
        if (ride.actualFare() == null) {
            throw new IllegalStateException("Completed ride has no final fare");
        }
        if (paymentRepository.findByRideId(rideId).isPresent()) {
            throw new IllegalStateException("Payment already exists for this ride");
        }

        boolean success = command.simulatedSuccess() && gateway.charge(ride.actualFare());
        Payment payment = paymentRepository.save(Payment.create(
                rideId, actor.id(), ride.actualFare(), success
        ));
        return toView(payment);
    }

    private static PaymentView toView(com.drivio.payment.domain.Payment payment) {
        return new PaymentView(
                payment.id(), payment.rideId(), payment.passengerId(),
                payment.amount(), payment.status(), payment.createdAt()
        );
    }
}
