package com.foodbridge.controller;

import com.foodbridge.dto.DashboardDtos.NotificationDto;
import com.foodbridge.entity.User;
import com.foodbridge.service.AuthService;
import com.foodbridge.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final AuthService authService;

    public NotificationController(NotificationService notificationService, AuthService authService) {
        this.notificationService = notificationService;
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> list(Authentication auth) {
        User user = authService.getByEmail(auth.getName());
        List<NotificationDto> items = notificationService.getUserNotifications(user.getId());
        long unread = notificationService.getUnreadCount(user.getId());
        return ResponseEntity.ok(Map.of("items", items, "unreadCount", unread));
    }

    @PostMapping("/mark-all-read")
    public ResponseEntity<Map<String, Boolean>> markAllRead(Authentication auth) {
        User user = authService.getByEmail(auth.getName());
        notificationService.markAllRead(user.getId());
        return ResponseEntity.ok(Map.of("success", true));
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<Map<String, Boolean>> markRead(@PathVariable Long id, Authentication auth) {
        User user = authService.getByEmail(auth.getName());
        notificationService.markOneRead(id, user.getId());
        return ResponseEntity.ok(Map.of("success", true));
    }
}
