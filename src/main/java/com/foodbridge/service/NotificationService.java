package com.foodbridge.service;

import com.foodbridge.dto.notification.NotificationResponse;
import com.foodbridge.entity.Notification;
import com.foodbridge.entity.User;
import com.foodbridge.exception.ForbiddenException;
import com.foodbridge.exception.ResourceNotFoundException;
import com.foodbridge.repository.NotificationRepository;
import com.foodbridge.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final CurrentUserService currentUserService;

    public NotificationService(
        NotificationRepository notificationRepository,
        CurrentUserService currentUserService
    ) {
        this.notificationRepository = notificationRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public void notify(
        User recipient,
        String type,
        String title,
        String message,
        String referenceType,
        Long referenceId
    ) {
        Notification notification = new Notification();
        notification.setUser(recipient);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setReferenceType(referenceType);
        notification.setReferenceId(referenceId);
        notification.setRead(false);
        notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getMyNotifications() {
        User user = currentUserService.requireCurrentUser();
        List<NotificationResponse> items = notificationRepository
            .findTop30ByUserIdOrderByCreatedAtDesc(user.getId())
            .stream()
            .map(this::toResponse)
            .toList();
        long unreadCount = notificationRepository.countByUserIdAndReadFalse(user.getId());
        return Map.of(
            "unreadCount", unreadCount,
            "items", items
        );
    }

    @Transactional
    public void markAsRead(Long id) {
        User user = currentUserService.requireCurrentUser();
        Notification notification = notificationRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Notification not found."));
        if (!notification.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("You cannot modify another user's notifications.");
        }
        notification.setRead(true);
        notificationRepository.save(notification);
    }

    @Transactional
    public void markAllAsRead() {
        User user = currentUserService.requireCurrentUser();
        List<Notification> items = notificationRepository.findTop30ByUserIdOrderByCreatedAtDesc(user.getId());
        for (Notification item : items) {
            if (!item.isRead()) {
                item.setRead(true);
            }
        }
        notificationRepository.saveAll(items);
    }

    private NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(
            n.getId(),
            n.getType(),
            n.getTitle(),
            n.getMessage(),
            n.getReferenceType(),
            n.getReferenceId(),
            n.isRead(),
            n.getCreatedAt()
        );
    }
}

