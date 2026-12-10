package com.foodbridge.dto.notification;

import java.time.Instant;

public record NotificationResponse(
    Long id,
    String type,
    String title,
    String message,
    String referenceType,
    Long referenceId,
    boolean read,
    Instant createdAt
) {}

