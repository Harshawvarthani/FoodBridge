package com.foodbridge.dto.listing;

import com.foodbridge.entity.enums.DietaryType;
import com.foodbridge.entity.enums.FoodCategory;
import com.foodbridge.entity.enums.ListingStatus;

import java.time.Instant;

public record ListingResponse(
    Long id,
    Long donorId,
    String donorName,
    String donorOrganization,
    boolean donorVerified,
    String title,
    String description,
    FoodCategory category,
    DietaryType dietaryType,
    Integer quantity,
    String unit,
    Integer servingsEstimate,
    Instant preparedAt,
    Instant expiresAt,
    String pickupAddress,
    String city,
    String imagePath,
    ListingStatus status,
    long pendingRequestsCount,
    Instant createdAt,
    Instant updatedAt
) {}

