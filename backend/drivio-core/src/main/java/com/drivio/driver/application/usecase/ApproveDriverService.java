package com.drivio.driver.application.usecase;

import com.drivio.driver.application.dto.DriverProfileView;
import com.drivio.driver.application.dto.ManualDriverLicenseReviewCommand;
import com.drivio.driver.application.port.in.ApproveDriverUseCase;
import com.drivio.driver.application.port.out.CurrentAdministratorProvider;
import com.drivio.driver.application.port.out.DriverRepository;
import com.drivio.driver.domain.model.DriverProfile;
import com.drivio.driver.domain.model.DriverVehicle;
import com.drivio.administration.application.port.out.AuditEventRepository;
import com.drivio.administration.domain.AuditAction;
import com.drivio.administration.domain.AuditEvent;
import com.drivio.administration.domain.AuditOutcome;
import com.drivio.administration.domain.AuditTargetType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

@Service
public class ApproveDriverService implements ApproveDriverUseCase {

    private final CurrentAdministratorProvider currentAdministratorProvider;
    private final DriverRepository driverRepository;
        private final Clock clock;
    private final AuditEventRepository auditEventRepository;

    public ApproveDriverService(
            CurrentAdministratorProvider currentAdministratorProvider,
            DriverRepository driverRepository,
            Clock clock
    ) {
        this(currentAdministratorProvider, driverRepository, clock, null);
    }

    @Autowired
    public ApproveDriverService(
            CurrentAdministratorProvider currentAdministratorProvider,
            DriverRepository driverRepository,
            Clock clock,
            AuditEventRepository auditEventRepository
    ) {
        this.currentAdministratorProvider = currentAdministratorProvider;
        this.driverRepository = driverRepository;
        this.clock = clock;
        this.auditEventRepository = auditEventRepository;
    }

    @Override
    @Transactional
    public DriverProfileView approve(UUID driverId) {
                UUID administratorId = currentAdministratorProvider.getCurrentAdministratorId();
        DriverProfile profile = driverRepository.findProfile(driverId)
                .orElseThrow(() -> new IllegalArgumentException("Driver onboarding profile not found"));
        boolean hasActiveVehicle = driverRepository.findVehicles(driverId).stream()
                .anyMatch(DriverVehicle::isActive);
        DriverProfile approved = driverRepository.saveProfile(
                profile.approve(administratorId, hasActiveVehicle, LocalDate.now(clock))
        );
        recordAudit(administratorId, AuditAction.DRIVER_APPROVED,
                AuditTargetType.DRIVER_PROFILE, driverId,
                "driver approval completed");
        return new DriverProfileView(
                approved.driverId(),
                approved.status(),
                approved.licenseStatus(),
                approved.licenseValidUntil(),
                approved.online(),
                true,
                approved.licenseReviewReason()
        );
    }

    @Override
    @Transactional
    public DriverProfileView reviewLicense(
            UUID driverId,
            ManualDriverLicenseReviewCommand command
    ) {
        UUID administratorId = currentAdministratorProvider.getCurrentAdministratorId();
        DriverProfile profile = driverRepository.findProfile(driverId)
                .orElseThrow(() -> new IllegalArgumentException("Driver onboarding profile not found"));
        DriverProfile reviewed = profile.recordManualLicenseReview(
                administratorId,
                command.valid(),
                command.validUntil(),
                command.reason(),
                LocalDate.now(clock)
        );
        DriverProfile saved = driverRepository.saveProfile(reviewed);
        recordAudit(administratorId, AuditAction.DRIVER_LICENSE_REVIEWED,
                AuditTargetType.DRIVER_LICENSE, driverId,
                command.valid() ? "manual license review approved" : "manual license review rejected");
        return new DriverProfileView(
                saved.driverId(),
                saved.status(),
                saved.licenseStatus(),
                saved.licenseValidUntil(),
                saved.online(),
                saved.status() == com.drivio.driver.domain.model.DriverStatus.APPROVED,
                saved.licenseReviewReason()
        );
    }

    private void recordAudit(
            UUID administratorId,
            AuditAction action,
            AuditTargetType targetType,
            UUID targetId,
            String metadata
    ) {
        if (auditEventRepository != null) {
            auditEventRepository.save(AuditEvent.create(
                    administratorId, action, targetType, targetId,
                    AuditOutcome.SUCCESS, metadata
            ));
        }
    }
}