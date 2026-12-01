package com.drivio.administration.application.port.out;

import com.drivio.administration.domain.AuditEvent;

import java.util.List;

public interface AuditEventRepository {
    AuditEvent save(AuditEvent event);
    List<AuditEvent> findRecent(int limit);
}
