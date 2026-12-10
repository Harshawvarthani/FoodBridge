package com.foodbridge.dto.request;

import jakarta.validation.constraints.Size;

public record CreateFoodRequestDto(
    @Size(max = 500, message = "Note must be at most 500 characters")
    String note
) {}

