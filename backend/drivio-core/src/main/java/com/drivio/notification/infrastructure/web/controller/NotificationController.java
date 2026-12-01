package com.drivio.notification.infrastructure.web.controller;

import com.drivio.notification.application.dto.NotificationView;
import com.drivio.notification.application.usecase.ManageNotificationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final ManageNotificationService service;

    public NotificationController(ManageNotificationService service) { this.service=service; }

    @GetMapping
    public List<NotificationView> list() { return service.list(); }

    @PutMapping("/{notificationId}/read")
    public NotificationView markRead(@PathVariable UUID notificationId) {
        return service.markRead(notificationId);
    }
}
