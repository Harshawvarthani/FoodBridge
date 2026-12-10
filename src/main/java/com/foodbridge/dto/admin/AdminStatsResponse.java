package com.foodbridge.dto.admin;

public record AdminStatsResponse(
    long mealsSaved,
    long activeListings,
    long reservedListings,
    long completedDonations,
    long expiredDonations,
    long cancelledDonations,
    long totalDonors,
    long verifiedDonors,
    long totalNgos,
    long verifiedNgos,
    long pendingVerifications
) {}
