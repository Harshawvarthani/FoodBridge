package com.foodbridge.dto.request;

import com.foodbridge.entity.enums.ListingStatus;
import com.foodbridge.entity.enums.RequestStatus;

import java.time.Instant;

public record FoodRequestResponse(
    Long id,
    Long listingId,
    String listingTitle,
    ListingStatus listingStatus,
    Instant listingExpiresAt,
    String pickupAddress,
    String city,
    Integer quantity,
    String unit,
    Long donorId,
    String donorName,
    String donorPhone,
    Long ngoId,
    String ngoName,
    String ngoOrganization,
    String ngoPhone,
    boolean ngoVerified,
    RequestStatus status,
    String note,
    String pickupCode,
    Instant approvedAt,
    Instant completedAt,
    Instant createdAt
) {}

