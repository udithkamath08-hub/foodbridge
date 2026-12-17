package com.foodbridge.service;

import com.foodbridge.dto.DashboardDtos.ActivityLogDto;
import com.foodbridge.dto.DashboardDtos.NotificationDto;
import com.foodbridge.entity.ActivityLog;
import com.foodbridge.entity.Notification;
import com.foodbridge.entity.User;
import com.foodbridge.repository.ActivityLogRepository;
import com.foodbridge.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final ActivityLogRepository activityLogRepository;
    private final AlertDispatchService alertDispatchService;

    public NotificationService(
            NotificationRepository notificationRepository,
            ActivityLogRepository activityLogRepository,
            AlertDispatchService alertDispatchService
    ) {
        this.notificationRepository = notificationRepository;
        this.activityLogRepository = activityLogRepository;
        this.alertDispatchService = alertDispatchService;
    }

    @Transactional
    public void notifyUser(User user, String title, String message, String type) {
        if (user == null) return;
        String resolvedType = type != null ? type : "INFO";
        Notification n = new Notification();
        n.setUser(user);
        n.setTitle(title);
        n.setMessage(message);
        n.setType(resolvedType);
        n.setReadFlag(false);
        notificationRepository.save(n);

        // Dispatch real Email & SMS alerts asynchronously for important events when providers are configured
        if ("ACTION".equals(resolvedType) || "WARNING".equals(resolvedType) || "SUCCESS".equals(resolvedType)) {
            alertDispatchService.sendEmailAsync(user.getEmail(), user.getFullName(), "FoodBridge: " + title, message);
            if ("ACTION".equals(resolvedType) || "WARNING".equals(resolvedType)) {
                alertDispatchService.sendSmsAsync(user.getPhone(), "FoodBridge Alert — " + title + ": " + message);
            }
        }
    }

    @Transactional
    public void logActivity(User actor, String action, String details) {
        ActivityLog log = new ActivityLog();
        log.setActorName(actor != null ? actor.getFullName() : "System");
        log.setActorRole(actor != null ? actor.getRole().name() : "SYSTEM");
        log.setAction(action);
        log.setDetails(details);
        activityLogRepository.save(log);
    }

    public List<NotificationDto> getUserNotifications(Long userId) {
        return notificationRepository.findTop30ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(n -> new NotificationDto(n.getId(), n.getTitle(), n.getMessage(), n.getType(), n.isReadFlag(), n.getCreatedAt()))
                .toList();
    }

    public long getUnreadCount(Long userId) {
        return notificationRepository.countByUserIdAndReadFlagFalse(userId);
    }

    @Transactional
    public void markAllRead(Long userId) {
        List<Notification> items = notificationRepository.findTop30ByUserIdOrderByCreatedAtDesc(userId);
        items.forEach(n -> n.setReadFlag(true));
        notificationRepository.saveAll(items);
    }

    @Transactional
    public void markOneRead(Long notificationId, Long userId) {
        notificationRepository.findById(notificationId).ifPresent(n -> {
            if (n.getUser().getId().equals(userId)) {
                n.setReadFlag(true);
                notificationRepository.save(n);
            }
        });
    }

    public List<ActivityLogDto> getRecentActivity() {
        return activityLogRepository.findTop40ByOrderByCreatedAtDesc().stream()
                .map(a -> new ActivityLogDto(a.getId(), a.getActorName(), a.getActorRole(), a.getAction(), a.getDetails(), a.getCreatedAt()))
                .toList();
    }
}
