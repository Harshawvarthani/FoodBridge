package com.foodbridge.service;

import com.foodbridge.dto.request.CollectPickupRequest;
import com.foodbridge.dto.request.CreateFoodRequestDto;
import com.foodbridge.dto.request.FoodRequestResponse;
import com.foodbridge.entity.FoodListing;
import com.foodbridge.entity.FoodRequest;
import com.foodbridge.entity.NgoProfile;
import com.foodbridge.entity.User;
import com.foodbridge.entity.enums.ListingStatus;
import com.foodbridge.entity.enums.RequestStatus;
import com.foodbridge.entity.enums.UserRole;
import com.foodbridge.exception.*;
import com.foodbridge.repository.FoodListingRepository;
import com.foodbridge.repository.FoodRequestRepository;
import com.foodbridge.repository.NgoProfileRepository;
import com.foodbridge.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;

@Service
public class RequestService {

    private static final String CODE_CHARS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final FoodRequestRepository requestRepository;
    private final FoodListingRepository listingRepository;
    private final NgoProfileRepository ngoProfileRepository;
    private final CurrentUserService currentUserService;
    private final ListingExpiryService listingExpiryService;
    private final NotificationService notificationService;

    public RequestService(
        FoodRequestRepository requestRepository,
        FoodListingRepository listingRepository,
        NgoProfileRepository ngoProfileRepository,
        CurrentUserService currentUserService,
        ListingExpiryService listingExpiryService,
        NotificationService notificationService
    ) {
        this.requestRepository = requestRepository;
        this.listingRepository = listingRepository;
        this.ngoProfileRepository = ngoProfileRepository;
        this.currentUserService = currentUserService;
        this.listingExpiryService = listingExpiryService;
        this.notificationService = notificationService;
    }

    @Transactional(noRollbackFor = ListingExpiredException.class)
    public FoodRequestResponse createRequest(Long listingId, CreateFoodRequestDto dto) {
        User ngo = currentUserService.requireCurrentUser();
        if (ngo.getRole() != UserRole.NGO) {
            throw new ForbiddenException("Only NGOs can request food listings.");
        }
        if (!ngo.isVerified()) {
            throw new ForbiddenException("Only verified NGOs can request food. Your account is pending admin verification.");
        }

        FoodListing listing = listingRepository.findByIdForUpdate(listingId)
            .orElseThrow(() -> new ResourceNotFoundException("Food listing not found."));

        Instant now = Instant.now();
        if (listingExpiryService.expireIfOverdueInTx(listing, now)) {
            throw new ListingExpiredException("This food listing has already expired.");
        }
        if (listing.getStatus() != ListingStatus.AVAILABLE) {
            throw new ConflictException("This food listing is no longer available.");
        }

        boolean alreadyActive = requestRepository.existsByListingIdAndNgoIdAndStatusIn(
            listingId, ngo.getId(), List.of(RequestStatus.PENDING, RequestStatus.APPROVED)
        );
        if (alreadyActive) {
            throw new ConflictException("You already have an active request for this listing.");
        }

        FoodRequest foodRequest = new FoodRequest();
        foodRequest.setListing(listing);
        foodRequest.setNgo(ngo);
        foodRequest.setStatus(RequestStatus.PENDING);
        foodRequest.setNote(dto != null && dto.note() != null ? dto.note().trim() : null);
        foodRequest = requestRepository.save(foodRequest);

        String ngoOrg = resolveNgoOrg(ngo);
        notificationService.notify(
            listing.getDonor(),
            "REQUEST_CREATED",
            "New food request received",
            ngoOrg + " requested \"" + listing.getTitle() + "\".",
            "LISTING",
            listing.getId()
        );

        return toResponse(foodRequest, true);
    }

    @Transactional(noRollbackFor = ListingExpiredException.class)
    public FoodRequestResponse approveRequest(Long requestId) {
        User donor = currentUserService.requireCurrentUser();
        if (donor.getRole() != UserRole.DONOR) {
            throw new ForbiddenException("Only donors can approve food requests.");
        }

        FoodRequest target = requestRepository.findById(requestId)
            .orElseThrow(() -> new ResourceNotFoundException("Food request not found."));

        FoodListing listing = listingRepository.findByIdForUpdate(target.getListing().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Food listing not found."));

        if (!listing.getDonor().getId().equals(donor.getId())) {
            throw new ForbiddenException("You can only approve requests for your own listings.");
        }

        Instant now = Instant.now();
        if (listingExpiryService.expireIfOverdueInTx(listing, now)) {
            throw new ListingExpiredException("Cannot approve request because this listing has expired.");
        }

        if (listing.getStatus() != ListingStatus.AVAILABLE) {
            throw new ConflictException("This listing already has an approved request or is no longer available.");
        }
        if (target.getStatus() != RequestStatus.PENDING) {
            throw new ConflictException("Only PENDING requests can be approved.");
        }

        String pickupCode = generatePickupCode();
        target.setStatus(RequestStatus.APPROVED);
        target.setPickupCode(pickupCode);
        target.setApprovedAt(now);
        requestRepository.save(target);

        listing.setStatus(ListingStatus.RESERVED);
        listingRepository.save(listing);

        // Automatically reject all other pending requests for this listing
        List<FoodRequest> others = requestRepository.findByListingIdAndStatus(
            listing.getId(), RequestStatus.PENDING
        );
        for (FoodRequest other : others) {
            if (!other.getId().equals(target.getId())) {
                other.setStatus(RequestStatus.REJECTED);
                notificationService.notify(
                    other.getNgo(),
                    "REQUEST_REJECTED",
                    "Request not selected",
                    "Another NGO was approved for \"" + listing.getTitle() + "\".",
                    "REQUEST",
                    other.getId()
                );
            }
        }
        if (!others.isEmpty()) {
            requestRepository.saveAll(others);
        }

        notificationService.notify(
            target.getNgo(),
            "REQUEST_APPROVED",
            "Request approved!",
            "Your request for \"" + listing.getTitle() + "\" was approved. Pickup code: " + pickupCode,
            "REQUEST",
            target.getId()
        );

        return toResponse(target, false);
    }

    @Transactional
    public FoodRequestResponse rejectRequest(Long requestId) {
        User donor = currentUserService.requireCurrentUser();
        FoodRequest target = requestRepository.findById(requestId)
            .orElseThrow(() -> new ResourceNotFoundException("Food request not found."));

        FoodListing listing = listingRepository.findByIdForUpdate(target.getListing().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Food listing not found."));

        if (!listing.getDonor().getId().equals(donor.getId())) {
            throw new ForbiddenException("You can only reject requests for your own listings.");
        }
        if (target.getStatus() != RequestStatus.PENDING) {
            throw new ConflictException("Only PENDING requests can be rejected.");
        }

        target.setStatus(RequestStatus.REJECTED);
        requestRepository.save(target);

        notificationService.notify(
            target.getNgo(),
            "REQUEST_REJECTED",
            "Request rejected",
            "Your request for \"" + listing.getTitle() + "\" was declined by the donor.",
            "REQUEST",
            target.getId()
        );

        return toResponse(target, false);
    }

    @Transactional(noRollbackFor = ListingExpiredException.class)
    public FoodRequestResponse cancelRequest(Long requestId) {
        User ngo = currentUserService.requireCurrentUser();
        if (ngo.getRole() != UserRole.NGO) {
            throw new ForbiddenException("Only NGOs can cancel food requests.");
        }

        FoodRequest target = requestRepository.findById(requestId)
            .orElseThrow(() -> new ResourceNotFoundException("Food request not found."));

        if (!target.getNgo().getId().equals(ngo.getId())) {
            throw new ForbiddenException("You can only cancel your own requests.");
        }
        if (target.getStatus() != RequestStatus.PENDING && target.getStatus() != RequestStatus.APPROVED) {
            throw new ConflictException("Only PENDING or APPROVED requests can be cancelled.");
        }

        FoodListing listing = listingRepository.findByIdForUpdate(target.getListing().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Food listing not found."));

        boolean wasApproved = target.getStatus() == RequestStatus.APPROVED;
        target.setStatus(RequestStatus.CANCELLED);
        target.setPickupCode(null);
        requestRepository.save(target);

        Instant now = Instant.now();
        if (wasApproved && listing.getStatus() == ListingStatus.RESERVED) {
            if (listing.getExpiresAt().isAfter(now)) {
                listing.setStatus(ListingStatus.AVAILABLE);
                listingRepository.save(listing);
            } else {
                listingExpiryService.expireIfOverdueInTx(listing, now);
            }
        }

        String ngoOrg = resolveNgoOrg(ngo);
        notificationService.notify(
            listing.getDonor(),
            "REQUEST_CANCELLED",
            "Request cancelled",
            ngoOrg + " cancelled their request for \"" + listing.getTitle() + "\".",
            "LISTING",
            listing.getId()
        );

        return toResponse(target, true);
    }

    @Transactional(noRollbackFor = ListingExpiredException.class)
    public FoodRequestResponse confirmPickup(Long listingId, CollectPickupRequest dto) {
        User donor = currentUserService.requireCurrentUser();
        if (donor.getRole() != UserRole.DONOR) {
            throw new ForbiddenException("Only donors can confirm pickup.");
        }

        FoodListing listing = listingRepository.findByIdForUpdate(listingId)
            .orElseThrow(() -> new ResourceNotFoundException("Food listing not found."));

        if (!listing.getDonor().getId().equals(donor.getId())) {
            throw new ForbiddenException("You can only confirm pickup for your own listings.");
        }

        Instant now = Instant.now();
        if (listingExpiryService.expireIfOverdueInTx(listing, now)) {
            throw new ListingExpiredException("This listing expired before pickup confirmation.");
        }

        if (listing.getStatus() != ListingStatus.RESERVED) {
            throw new ConflictException("Listing must be RESERVED before confirming pickup.");
        }

        List<FoodRequest> approvedList = requestRepository.findByListingIdAndStatus(
            listingId, RequestStatus.APPROVED
        );
        if (approvedList.isEmpty()) {
            throw new ConflictException("No approved request found for this listing.");
        }
        FoodRequest approved = approvedList.get(0);

        String entered = dto.pickupCode().trim();
        if (approved.getPickupCode() == null || !approved.getPickupCode().equalsIgnoreCase(entered)) {
            throw new BadRequestException("Invalid pickup code. Please check the code provided by the NGO.");
        }

        listing.setStatus(ListingStatus.COLLECTED);
        listingRepository.save(listing);

        approved.setStatus(RequestStatus.COMPLETED);
        approved.setCompletedAt(now);
        requestRepository.save(approved);

        notificationService.notify(
            approved.getNgo(),
            "PICKUP_COMPLETED",
            "Pickup confirmed",
            "Donation \"" + listing.getTitle() + "\" has been marked as collected. Thank you!",
            "REQUEST",
            approved.getId()
        );

        return toResponse(approved, false);
    }

    @Transactional(readOnly = true)
    public List<FoodRequestResponse> getMyRequests() {
        User ngo = currentUserService.requireCurrentUser();
        return requestRepository.findByNgoIdOrderByCreatedAtDesc(ngo.getId())
            .stream()
            .map(r -> toResponse(r, true))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<FoodRequestResponse> getRequestsForListing(Long listingId) {
        User donor = currentUserService.requireCurrentUser();
        FoodListing listing = listingRepository.findById(listingId)
            .orElseThrow(() -> new ResourceNotFoundException("Food listing not found."));
        if (!listing.getDonor().getId().equals(donor.getId()) && donor.getRole() != UserRole.ADMIN) {
            throw new ForbiddenException("You can only view requests for your own listings.");
        }
        return requestRepository.findByListingIdOrderByCreatedAtDesc(listingId)
            .stream()
            .map(r -> toResponse(r, false))
            .toList();
    }

    private FoodRequestResponse toResponse(FoodRequest r, boolean includePickupCode) {
        FoodListing l = r.getListing();
        User ngo = r.getNgo();
        String ngoOrg = resolveNgoOrg(ngo);
        String visibleCode = includePickupCode
            && (r.getStatus() == RequestStatus.APPROVED || r.getStatus() == RequestStatus.COMPLETED)
            ? r.getPickupCode()
            : null;

        return new FoodRequestResponse(
            r.getId(),
            l.getId(),
            l.getTitle(),
            l.getStatus(),
            l.getExpiresAt(),
            l.getPickupAddress(),
            l.getCity(),
            l.getQuantity(),
            l.getUnit(),
            l.getDonor().getId(),
            l.getDonor().getFullName(),
            l.getDonor().getPhone(),
            ngo.getId(),
            ngo.getFullName(),
            ngoOrg,
            ngo.getPhone(),
            ngo.isVerified(),
            r.getStatus(),
            r.getNote(),
            visibleCode,
            r.getApprovedAt(),
            r.getCompletedAt(),
            r.getCreatedAt()
        );
    }

    private String resolveNgoOrg(User ngo) {
        return ngoProfileRepository.findByUserId(ngo.getId())
            .map(NgoProfile::getOrganizationName)
            .orElse(ngo.getFullName());
    }

    private String generatePickupCode() {
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }
}

