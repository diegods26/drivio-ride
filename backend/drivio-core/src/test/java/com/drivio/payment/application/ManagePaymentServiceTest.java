package com.drivio.payment.application;

import com.drivio.payment.application.dto.PaymentView;
import com.drivio.payment.application.dto.ProcessPaymentCommand;
import com.drivio.payment.application.port.out.PaymentRepository;
import com.drivio.payment.application.port.out.SimulatedPaymentGateway;
import com.drivio.payment.application.usecase.ManagePaymentService;
import com.drivio.payment.domain.PaymentStatus;
import com.drivio.ride.application.dto.CurrentRideActor;
import com.drivio.ride.application.port.out.CurrentRideActorProvider;
import com.drivio.ride.application.port.out.RideRepository;
import com.drivio.ride.domain.model.Ride;
import com.drivio.ride.domain.model.RideActorType;
import com.drivio.ride.domain.valueobject.Coordinate;
import com.drivio.ride.domain.valueobject.FareEstimate;
import com.drivio.ride.domain.valueobject.Money;
import com.drivio.ride.domain.valueobject.RideRoute;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ManagePaymentServiceTest {

    private UUID passengerId;
    private UUID driverId;
    private CurrentRideActorProvider actorProvider;
    private RideRepository rideRepository;
    private PaymentRepository paymentRepository;
    private SimulatedPaymentGateway gateway;
    private ManagePaymentService service;

    @BeforeEach
    void setUp() {
        passengerId = UUID.randomUUID();
        driverId = UUID.randomUUID();
        actorProvider = mock(CurrentRideActorProvider.class);
        rideRepository = mock(RideRepository.class);
        paymentRepository = mock(PaymentRepository.class);
        gateway = mock(SimulatedPaymentGateway.class);
        service = new ManagePaymentService(actorProvider, rideRepository, paymentRepository, gateway);
        when(actorProvider.requireCurrentActor())
                .thenReturn(new CurrentRideActor(passengerId, RideActorType.PASSENGER));
        when(paymentRepository.findByRideId(any())).thenReturn(Optional.empty());
    }

    @Test
    void shouldProcessPaymentForCompletedRideOwnedByPassenger() {
        Ride ride = completedRide();
        when(rideRepository.findById(ride.id())).thenReturn(Optional.of(ride));
        when(gateway.charge(ride.actualFare())).thenReturn(true);
        when(paymentRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        PaymentView result = service.process(ride.id(), new ProcessPaymentCommand(true));

        assertThat(result.status()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(result.amount().amount()).isEqualByComparingTo("27.50");
        verify(paymentRepository).save(any());
    }

    @Test
    void shouldRejectPaymentForRideThatIsNotCompleted() {
        Ride ride = Ride.request(
                passengerId,
                new RideRoute(new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64)),
                new FareEstimate(Money.brl("27.50"), 2.0, "TEST_ESTIMATE")
        );
        when(rideRepository.findById(ride.id())).thenReturn(Optional.of(ride));

        assertThatThrownBy(() -> service.process(ride.id(), new ProcessPaymentCommand(true)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("completed");
    }

    @Test
    void shouldRejectSecondPaymentForRide() {
        Ride ride = completedRide();
        when(rideRepository.findById(ride.id())).thenReturn(Optional.of(ride));
        when(paymentRepository.findByRideId(ride.id())).thenReturn(Optional.of(
                com.drivio.payment.domain.Payment.create(
                        ride.id(), passengerId, ride.actualFare(), true
                )
        ));

        assertThatThrownBy(() -> service.process(ride.id(), new ProcessPaymentCommand(true)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already exists");
    }

    private Ride completedRide() {
        return Ride.request(
                passengerId,
                new RideRoute(new Coordinate(-23.55, -46.63), new Coordinate(-23.56, -46.64)),
                new FareEstimate(Money.brl("27.50"), 2.0, "TEST_ESTIMATE")
        ).beginMatching().offerTo(driverId).accept(driverId)
                .markDriverArrived(driverId).start(driverId)
                .complete(driverId, Money.brl("27.50"));
    }
}
