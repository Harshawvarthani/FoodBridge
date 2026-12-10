package com.foodbridge.controller;

import com.foodbridge.dto.listing.CreateListingRequest;
import com.foodbridge.dto.listing.ListingDetailResponse;
import com.foodbridge.dto.listing.ListingResponse;
import com.foodbridge.entity.enums.DietaryType;
import com.foodbridge.entity.enums.FoodCategory;
import com.foodbridge.entity.enums.ListingStatus;
import com.foodbridge.service.ListingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class ListingController {

    private final ListingService listingService;

    public ListingController(ListingService listingService) {
        this.listingService = listingService;
    }

    @GetMapping("/api/listings")
    public ResponseEntity<List<ListingResponse>> browseListings(
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String city,
        @RequestParam(required = false) FoodCategory category,
        @RequestParam(required = false) DietaryType dietaryType,
        @RequestParam(required = false) Boolean urgentOnly
    ) {
        return ResponseEntity.ok(
            listingService.browseAvailableListings(q, city, category, dietaryType, urgentOnly)
        );
    }

    @GetMapping("/api/listings/{id}")
    public ResponseEntity<ListingDetailResponse> getListingDetails(@PathVariable Long id) {
        return ResponseEntity.ok(listingService.getListingDetails(id));
    }

    @GetMapping("/api/donor/listings")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<List<ListingResponse>> getMyListings(
        @RequestParam(required = false) ListingStatus status
    ) {
        return ResponseEntity.ok(listingService.getMyListings(status));
    }

    @PostMapping("/api/donor/listings")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<ListingResponse> createListing(@Valid @RequestBody CreateListingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(listingService.createListing(request));
    }

    @PutMapping("/api/donor/listings/{id}")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<ListingResponse> updateListing(
        @PathVariable Long id,
        @Valid @RequestBody CreateListingRequest request
    ) {
        return ResponseEntity.ok(listingService.updateListing(id, request));
    }

    @PostMapping("/api/donor/listings/{id}/cancel")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<ListingResponse> cancelListing(@PathVariable Long id) {
        return ResponseEntity.ok(listingService.cancelListing(id));
    }
}

