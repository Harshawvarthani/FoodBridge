package com.foodbridge.service;

import com.foodbridge.dto.listing.CreateListingRequest;
import com.foodbridge.dto.listing.ListingDetailResponse;
import com.foodbridge.dto.listing.ListingResponse;
import com.foodbridge.dto.request.FoodRequestResponse;
import com.foodbridge.entity.DonorProfile;
import com.foodbridge.entity.FoodListing;
import com.foodbridge.entity.FoodRequest;
import com.foodbridge.entity.User;
import com.foodbridge.entity.enums.*;
import com.foodbridge.exception.BadRequestException;
import com.foodbridge.exception.ConflictException;
import com.foodbridge.exception.ForbiddenException;
import com.foodbridge.exception.ResourceNotFoundException;
import com.foodbridge.repository.DonorProfileRepository;
import com.foodbridge.repository.FoodListingRepository;
import com.foodbridge.repository.FoodRequestRepository;
import com.foodbridge.security.CurrentUserService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class ListingService {

    private final FoodListingRepository listingRepository;
    private final DonorProfileRepository donorProfileRepository;
    private final FoodRequestRepository requestRepository;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;

    public ListingService(
        FoodListingRepository listingRepository,
        DonorProfileRepository donorProfileRepository,
        FoodRequestRepository requestRepository,
        CurrentUserService currentUserService,
        NotificationService notificationService
    ) {
        this.listingRepository = listingRepository;
        this.donorProfileRepository = donorProfileRepository;
        this.requestRepository = requestRepository;
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
    }

    @Transactional
    public ListingResponse createListing(CreateListingRequest req) {
        User donor = currentUserService.requireCurrentUser();
        if (donor.getRole() != UserRole.DONOR) {
            throw new ForbiddenException("Only donors can create food listings.");
        }

        Instant now = Instant.now();
        validateListingTimes(req.preparedAt(), req.expiresAt(), now);

        FoodListing listing = new FoodListing();
        listing.setDonor(donor);
        applyListingFields(listing, req);
        listing.setStatus(ListingStatus.AVAILABLE);
        listing = listingRepository.save(listing);

        return toResponse(listing);
    }

    @Transactional
    public ListingResponse updateListing(Long id, CreateListingRequest req) {
        User donor = currentUserService.requireCurrentUser();
        FoodListing listing = listingRepository.findByIdForUpdate(id)
            .orElseThrow(() -> new ResourceNotFoundException("Food listing not found."));

        if (!listing.getDonor().getId().equals(donor.getId())) {
            throw new ForbiddenException("You can only edit your own food listings.");
        }
        if (listing.getStatus() != ListingStatus.AVAILABLE) {
            throw new ConflictException("Only AVAILABLE listings can be edited.");
        }

        Instant now = Instant.now();
        validateListingTimes(req.preparedAt(), req.expiresAt(), now);

        applyListingFields(listing, req);
        listing = listingRepository.save(listing);
        return toResponse(listing);
    }

    @Transactional
    public ListingResponse cancelListing(Long id) {
        User donor = currentUserService.requireCurrentUser();
        FoodListing listing = listingRepository.findByIdForUpdate(id)
            .orElseThrow(() -> new ResourceNotFoundException("Food listing not found."));

        if (!listing.getDonor().getId().equals(donor.getId())) {
            throw new ForbiddenException("You can only cancel your own food listings.");
        }
        if (listing.getStatus() != ListingStatus.AVAILABLE && listing.getStatus() != ListingStatus.RESERVED) {
            throw new ConflictException("Listing cannot be cancelled in its current status: " + listing.getStatus());
        }

        listing.setStatus(ListingStatus.CANCELLED);
        listingRepository.save(listing);

        List<FoodRequest> openRequests = requestRepository.findByListingIdAndStatusIn(
            listing.getId(), List.of(RequestStatus.PENDING, RequestStatus.APPROVED)
        );
        for (FoodRequest req : openRequests) {
            req.setStatus(RequestStatus.REJECTED);
            notificationService.notify(
                req.getNgo(),
                "LISTING_CANCELLED",
                "Listing cancelled by donor",
                "Food listing \"" + listing.getTitle() + "\" was cancelled by the donor.",
                "LISTING",
                listing.getId()
            );
        }
        if (!openRequests.isEmpty()) {
            requestRepository.saveAll(openRequests);
        }

        return toResponse(listing);
    }

    @Transactional(readOnly = true)
    public List<ListingResponse> getMyListings(ListingStatus status) {
        User donor = currentUserService.requireCurrentUser();
        List<FoodListing> listings = listingRepository.findByDonorIdOrderByCreatedAtDesc(donor.getId());
        return listings.stream()
            .filter(l -> status == null || l.getStatus() == status)
            .map(this::toResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<ListingResponse> browseAvailableListings(
        String q,
        String city,
        FoodCategory category,
        DietaryType dietaryType,
        Boolean urgentOnly
    ) {
        Instant now = Instant.now();
        Instant urgentCutoff = now.plus(2, ChronoUnit.HOURS);

        Specification<FoodListing> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), ListingStatus.AVAILABLE));
            predicates.add(cb.greaterThan(root.get("expiresAt"), now));

            if (q != null && !q.isBlank()) {
                String pattern = "%" + q.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("title")), pattern),
                    cb.like(cb.lower(root.get("description")), pattern),
                    cb.like(cb.lower(root.get("city")), pattern),
                    cb.like(cb.lower(root.get("pickupAddress")), pattern)
                ));
            }
            if (city != null && !city.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("city")), "%" + city.trim().toLowerCase() + "%"));
            }
            if (category != null) {
                predicates.add(cb.equal(root.get("category"), category));
            }
            if (dietaryType != null) {
                predicates.add(cb.equal(root.get("dietaryType"), dietaryType));
            }
            if (Boolean.TRUE.equals(urgentOnly)) {
                predicates.add(cb.lessThanOrEqualTo(root.get("expiresAt"), urgentCutoff));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return listingRepository.findAll(spec, Sort.by(Sort.Direction.ASC, "expiresAt"))
            .stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public ListingDetailResponse getListingDetails(Long id) {
        FoodListing listing = listingRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Food listing not found."));

        FoodRequestResponse myRequest = null;
        User current = currentUserService.getOptionalCurrentUser().orElse(null);
        if (current != null && current.getRole() == UserRole.NGO) {
            List<FoodRequest> requests = requestRepository.findByListingIdOrderByCreatedAtDesc(id);
            myRequest = requests.stream()
                .filter(r -> r.getNgo().getId().equals(current.getId()))
                .findFirst()
                .map(r -> toRequestResponse(r, listing))
                .orElse(null);
        }

        return new ListingDetailResponse(toResponse(listing), myRequest);
    }

    public ListingResponse toResponse(FoodListing listing) {
        User donor = listing.getDonor();
        DonorProfile profile = donorProfileRepository.findByUserId(donor.getId()).orElse(null);
        String donorOrg = profile != null ? profile.getOrganizationName() : donor.getFullName();
        long pendingCount = requestRepository.countByListingIdAndStatus(listing.getId(), RequestStatus.PENDING);

        return new ListingResponse(
            listing.getId(),
            donor.getId(),
            donor.getFullName(),
            donorOrg,
            donor.isVerified(),
            listing.getTitle(),
            listing.getDescription(),
            listing.getCategory(),
            listing.getDietaryType(),
            listing.getQuantity(),
            listing.getUnit(),
            listing.getServingsEstimate(),
            listing.getPreparedAt(),
            listing.getExpiresAt(),
            listing.getPickupAddress(),
            listing.getCity(),
            listing.getImagePath(),
            listing.getStatus(),
            pendingCount,
            listing.getCreatedAt(),
            listing.getUpdatedAt()
        );
    }

    private FoodRequestResponse toRequestResponse(FoodRequest r, FoodListing l) {
        User ngo = r.getNgo();
        String visibleCode = (r.getStatus() == RequestStatus.APPROVED || r.getStatus() == RequestStatus.COMPLETED)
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
            null,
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

    private void applyListingFields(FoodListing listing, CreateListingRequest req) {
        listing.setTitle(req.title().trim());
        listing.setDescription(req.description().trim());
        listing.setCategory(req.category());
        listing.setDietaryType(req.dietaryType());
        listing.setQuantity(req.quantity());
        listing.setUnit(req.unit().trim());
        listing.setServingsEstimate(req.servingsEstimate() != null ? req.servingsEstimate() : req.quantity());
        listing.setPreparedAt(req.preparedAt());
        listing.setExpiresAt(req.expiresAt());
        listing.setPickupAddress(req.pickupAddress().trim());
        listing.setCity(req.city().trim());
        if (req.imagePath() != null && !req.imagePath().isBlank()) {
            listing.setImagePath(req.imagePath().trim());
        }
    }

    private void validateListingTimes(Instant preparedAt, Instant expiresAt, Instant now) {
        if (!expiresAt.isAfter(now)) {
            throw new BadRequestException("Expiry time must be in the future.");
        }
        if (preparedAt.isAfter(expiresAt)) {
            throw new BadRequestException("Prepared time cannot be after expiry time.");
        }
    }
}

