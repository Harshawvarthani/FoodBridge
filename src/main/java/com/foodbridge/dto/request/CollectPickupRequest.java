package com.foodbridge.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CollectPickupRequest(
    @NotBlank(message = "Pickup code is required")
    @Size(max = 12, message = "Pickup code is invalid")
    String pickupCode
) {}

