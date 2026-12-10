package com.foodbridge.service;

import com.foodbridge.entity.FoodListing;
import com.foodbridge.entity.FoodRequest;
import com.foodbridge.entity.enums.ListingStatus;
import com.foodbridge.entity.enums.RequestStatus;
import com.foodbridge.repository.FoodListingRepository;
import com.foodbridge.repository.FoodRequestRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class ListingExpiryService {

    private static final List<ListingStatus> EXPIRABLE_STATUSES = List.of(
        ListingStatus.AVAILABLE,
        ListingStatus.RESERVED
    );

    private static final List<RequestStatus> OPEN_REQUEST_STATUSES = List.of(
        RequestStatus.PENDING,
        RequestStatus.APPROVED
    );

    private final FoodListingRepository listingRepository;
    private final FoodRequestRepository requestRepository;
    private final NotificationService notificationService;

    public ListingExpiryService(
        FoodListingRepository listingRepository,
        FoodRequestRepository requestRepository,
        NotificationService notificationService
    ) {
        this.listingRepository = listingRepository;
        this.requestRepository = requestRepository;
        this.notificationService = notificationService;
    }

    /**
     * Runs every minute to mark overdue AVAILABLE/RESERVED listings as EXPIRED.
     */
    @Scheduled(fixedRate = 60000)
    @Transactional
    public int expireOverdueListings() {
        Instant now = Instant.now();
        List<FoodListing> overdue = listingRepository.findByStatusInAndExpiresAtLessThanEqual(
            EXPIRABLE_STATUSES, now
        );
        int count = 0;
        for (FoodListing listing : overdue) {
            FoodListing locked = listingRepository.findByIdForUpdate(listing.getId()).orElse(null);
            if (locked != null && expireIfOverdueInTx(locked, now)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Checks expiry on an already-loaded/locked listing inside an active transaction.
     */
    public boolean expireIfOverdueInTx(FoodListing listing, Instant now) {
        if (!EXPIRABLE_STATUSES.contains(listing.getStatus())) {
            return false;
        }
        if (listing.getExpiresAt().isAfter(now)) {
            return false;
        }

        listing.setStatus(ListingStatus.EXPIRED);
        listingRepository.save(listing);

        List<FoodRequest> openRequests = requestRepository.findByListingIdAndStatusIn(
            listing.getId(), OPEN_REQUEST_STATUSES
        );
        for (FoodRequest req : openRequests) {
            req.setStatus(RequestStatus.REJECTED);
            notificationService.notify(
                req.getNgo(),
                "LISTING_EXPIRED",
                "Listing expired",
                "Food listing \"" + listing.getTitle() + "\" expired before pickup.",
                "LISTING",
                listing.getId()
            );
        }
        if (!openRequests.isEmpty()) {
            requestRepository.saveAll(openRequests);
        }

        notificationService.notify(
            listing.getDonor(),
            "LISTING_EXPIRED",
            "Food listing expired",
            "Your listing \"" + listing.getTitle() + "\" reached its expiry time.",
            "LISTING",
            listing.getId()
        );
        return true;
    }
}

