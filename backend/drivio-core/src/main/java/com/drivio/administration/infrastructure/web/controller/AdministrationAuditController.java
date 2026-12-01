package com.drivio.administration.infrastructure.web.controller;

import com.drivio.administration.application.dto.AuditEventView;
import com.drivio.administration.application.usecase.ManageAuditService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/audit")
public class AdministrationAuditController {

    private final ManageAuditService service;

    public AdministrationAuditController(ManageAuditService service) {
        this.service = service;
    }

    @GetMapping
    public List<AuditEventView> list() {
        return service.list();
    }
}
