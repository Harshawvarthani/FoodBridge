package com.foodbridge.dto.admin;

public record PublicStatsResponse(
    long mealsSaved,
    long activeListings,
    long completedDonations,
    long verifiedNgos
) {}
