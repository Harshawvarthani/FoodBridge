package com.foodbridge.dto.listing;

import com.foodbridge.entity.enums.DietaryType;
import com.foodbridge.entity.enums.FoodCategory;
import jakarta.validation.constraints.*;

import java.time.Instant;

public record CreateListingRequest(
    @NotBlank(message = "Title is required")
    @Size(max = 150, message = "Title must be at most 150 characters")
    String title,

    @NotBlank(message = "Description is required")
    @Size(max = 2000, message = "Description must be at most 2000 characters")
    String description,

    @NotNull(message = "Category is required")
    FoodCategory category,

    @NotNull(message = "Dietary type (VEG / NON_VEG) is required")
    DietaryType dietaryType,

    @NotNull(message = "Quantity is required")
    @Min(value = 1, message = "Quantity must be at least 1")
    @Max(value = 100000, message = "Quantity is too large")
    Integer quantity,

    @NotBlank(message = "Unit is required")
    @Size(max = 40, message = "Unit must be at most 40 characters")
    String unit,

    @Min(value = 1, message = "Estimated servings must be at least 1")
    @Max(value = 100000, message = "Estimated servings is too large")
    Integer servingsEstimate,

    @NotNull(message = "Prepared time is required")
    Instant preparedAt,

    @NotNull(message = "Expiry time is required")
    Instant expiresAt,

    @NotBlank(message = "Pickup address is required")
    @Size(max = 255, message = "Pickup address must be at most 255 characters")
    String pickupAddress,

    @NotBlank(message = "City is required")
    @Size(max = 100, message = "City must be at most 100 characters")
    String city,

    @Size(max = 255)
    String imagePath
) {}

