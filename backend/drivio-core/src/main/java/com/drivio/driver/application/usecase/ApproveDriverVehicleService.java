package com.drivio.driver.application.usecase;

import com.drivio.driver.application.dto.DriverVehicleView;
import com.drivio.driver.application.port.in.ApproveDriverVehicleUseCase;
import com.drivio.driver.application.port.out.CurrentAdministratorProvider;
import com.drivio.driver.application.port.out.DriverRepository;
import com.drivio.driver.domain.model.DriverVehicle;
import com.drivio.administration.application.port.out.AuditEventRepository;
import com.drivio.administration.domain.AuditAction;
import com.drivio.administration.domain.AuditEvent;
import com.drivio.administration.domain.AuditOutcome;
import com.drivio.administration.domain.AuditTargetType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ApproveDriverVehicleService implements ApproveDriverVehicleUseCase {

    private final CurrentAdministratorProvider currentAdministratorProvider;
    private final DriverRepository driverRepository;
    private final AuditEventRepository auditEventRepository;

    public ApproveDriverVehicleService(
            CurrentAdministratorProvider currentAdministratorProvider,
            DriverRepository driverRepository
    ) {
        this(currentAdministratorProvider, driverRepository, null);
    }

    @Autowired
    public ApproveDriverVehicleService(
            CurrentAdministratorProvider currentAdministratorProvider,
            DriverRepository driverRepository,
            AuditEventRepository auditEventRepository
    ) {
        this.currentAdministratorProvider = currentAdministratorProvider;
        this.driverRepository = driverRepository;
        this.auditEventRepository = auditEventRepository;
    }

    @Override
    @Transactional
    public DriverVehicleView approve(UUID vehicleId) {
        UUID administratorId = currentAdministratorProvider.getCurrentAdministratorId();
        DriverVehicle vehicle = driverRepository.findVehicleById(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("Vehicle not found"));
        DriverVehicle activeVehicle = driverRepository.saveVehicle(vehicle.activate(administratorId));
        if (auditEventRepository != null) {
            auditEventRepository.save(AuditEvent.create(
                    administratorId, AuditAction.DRIVER_VEHICLE_APPROVED,
                    AuditTargetType.DRIVER_VEHICLE, vehicleId,
                    AuditOutcome.SUCCESS, "vehicle approval completed"
            ));
        }
        return new DriverVehicleView(
                activeVehicle.id(),
                activeVehicle.plate(),
                activeVehicle.make(),
                activeVehicle.model(),
                activeVehicle.year(),
                activeVehicle.category(),
                activeVehicle.isActive()
        );
    }
}