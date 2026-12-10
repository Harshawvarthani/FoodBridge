package com.foodbridge.dto.admin;

import jakarta.validation.constraints.NotNull;

public record UserStatusUpdateRequest(
    @NotNull(message = "Status value is required")
    Boolean value
) {}

