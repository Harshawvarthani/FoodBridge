package com.foodbridge.dto.listing;

import com.foodbridge.dto.request.FoodRequestResponse;

public record ListingDetailResponse(
    ListingResponse listing,
    FoodRequestResponse myRequest
) {}

