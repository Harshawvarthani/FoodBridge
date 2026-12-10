package com.foodbridge.controller;

import com.foodbridge.dto.request.CollectPickupRequest;
import com.foodbridge.dto.request.CreateFoodRequestDto;
import com.foodbridge.dto.request.FoodRequestResponse;
import com.foodbridge.service.RequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class RequestController {

    private final RequestService requestService;

    public RequestController(RequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping("/api/ngo/listings/{listingId}/requests")
    @PreAuthorize("hasRole('NGO')")
    public ResponseEntity<FoodRequestResponse> createRequest(
        @PathVariable Long listingId,
        @Valid @RequestBody(required = false) CreateFoodRequestDto body
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(requestService.createRequest(listingId, body));
    }

    @GetMapping("/api/ngo/requests")
    @PreAuthorize("hasRole('NGO')")
    public ResponseEntity<List<FoodRequestResponse>> getMyRequests() {
        return ResponseEntity.ok(requestService.getMyRequests());
    }

    @PostMapping("/api/ngo/requests/{requestId}/cancel")
    @PreAuthorize("hasRole('NGO')")
    public ResponseEntity<FoodRequestResponse> cancelRequest(@PathVariable Long requestId) {
        return ResponseEntity.ok(requestService.cancelRequest(requestId));
    }

    @GetMapping("/api/donor/listings/{listingId}/requests")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<List<FoodRequestResponse>> getListingRequests(@PathVariable Long listingId) {
        return ResponseEntity.ok(requestService.getRequestsForListing(listingId));
    }

    @PostMapping("/api/donor/requests/{requestId}/approve")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<FoodRequestResponse> approveRequest(@PathVariable Long requestId) {
        return ResponseEntity.ok(requestService.approveRequest(requestId));
    }

    @PostMapping("/api/donor/requests/{requestId}/reject")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<FoodRequestResponse> rejectRequest(@PathVariable Long requestId) {
        return ResponseEntity.ok(requestService.rejectRequest(requestId));
    }

    @PostMapping("/api/donor/listings/{listingId}/collect")
    @PreAuthorize("hasRole('DONOR')")
    public ResponseEntity<FoodRequestResponse> confirmPickup(
        @PathVariable Long listingId,
        @Valid @RequestBody CollectPickupRequest request
    ) {
        return ResponseEntity.ok(requestService.confirmPickup(listingId, request));
    }
}

