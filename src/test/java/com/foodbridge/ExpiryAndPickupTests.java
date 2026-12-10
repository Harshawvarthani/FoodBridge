package com.foodbridge;

import com.foodbridge.dto.listing.CreateListingRequest;
import com.foodbridge.dto.request.CollectPickupRequest;
import com.foodbridge.dto.request.CreateFoodRequestDto;
import com.foodbridge.dto.request.FoodRequestResponse;
import com.foodbridge.entity.DonorProfile;
import com.foodbridge.entity.FoodListing;
import com.foodbridge.entity.FoodRequest;
import com.foodbridge.entity.NgoProfile;
import com.foodbridge.entity.User;
import com.foodbridge.entity.enums.*;
import com.foodbridge.exception.BadRequestException;
import com.foodbridge.exception.ListingExpiredException;
import com.foodbridge.repository.*;
import com.foodbridge.security.FoodBridgeUserDetails;
import com.foodbridge.service.ListingExpiryService;
import com.foodbridge.service.ListingService;
import com.foodbridge.service.RequestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class ExpiryAndPickupTests {

    @Autowired private UserRepository userRepository;
    @Autowired private DonorProfileRepository donorProfileRepository;
    @Autowired private NgoProfileRepository ngoProfileRepository;
    @Autowired private FoodListingRepository listingRepository;
    @Autowired private FoodRequestRepository requestRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private ListingService listingService;
    @Autowired private RequestService requestService;
    @Autowired private ListingExpiryService expiryService;

    private User donor;
    private User verifiedNgo;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        requestRepository.deleteAll();
        listingRepository.deleteAll();
        donorProfileRepository.deleteAll();
        ngoProfileRepository.deleteAll();
        userRepository.deleteAll();
        SecurityContextHolder.clearContext();

        donor = createUser("donor@test.com", UserRole.DONOR, true);
        DonorProfile dp = new DonorProfile();
        dp.setUser(donor);
        dp.setDonorType(DonorType.RESTAURANT);
        dp.setOrganizationName("Test Kitchen");
        dp.setAddress("12 Main St");
        dp.setCity("Bengaluru");
        donorProfileRepository.save(dp);

        verifiedNgo = createUser("ngo@test.com", UserRole.NGO, true);
        NgoProfile np = new NgoProfile();
        np.setUser(verifiedNgo);
        np.setOrganizationName("Test Relief NGO");
        np.setRegistrationNumber("REG-1001");
        np.setAddress("88 Aid Rd");
        np.setCity("Bengaluru");
        np.setContactPerson("Asha");
        ngoProfileRepository.save(np);
    }

    @Test
    void createListing_rejectsPastExpiry() {
        authenticate(donor);
        CreateListingRequest req = new CreateListingRequest(
            "Past Meal",
            "Already expired",
            FoodCategory.COOKED_MEALS,
            DietaryType.VEG,
            10, "meals", 10,
            Instant.now().minus(2, ChronoUnit.HOURS),
            Instant.now().minus(5, ChronoUnit.MINUTES),
            "12 Main St",
            "Bengaluru",
            null
        );

        assertThrows(BadRequestException.class, () -> listingService.createListing(req));
    }

    @Test
    void scheduler_marksOverdueListingExpiredAndRejectsOpenRequests() {
        FoodListing listing = persistListing(
            "Overdue Bread", Instant.now().minus(1, ChronoUnit.MINUTES), ListingStatus.AVAILABLE
        );
        FoodRequest pending = persistRequest(listing, verifiedNgo, RequestStatus.PENDING, null);

        int expiredCount = expiryService.expireOverdueListings();

        assertEquals(1, expiredCount);
        FoodListing updatedListing = listingRepository.findById(listing.getId()).orElseThrow();
        FoodRequest updatedRequest = requestRepository.findById(pending.getId()).orElseThrow();
        assertEquals(ListingStatus.EXPIRED, updatedListing.getStatus());
        assertEquals(RequestStatus.REJECTED, updatedRequest.getStatus());
    }

    @Test
    void apiCheck_marksListingExpiredWhenNgoRequestsOverdueListing() {
        FoodListing listing = persistListing(
            "Late Pasta", Instant.now().minus(30, ChronoUnit.SECONDS), ListingStatus.AVAILABLE
        );

        authenticate(verifiedNgo);
        assertThrows(ListingExpiredException.class,
            () -> requestService.createRequest(listing.getId(), new CreateFoodRequestDto("On the way")));

        FoodListing updated = listingRepository.findById(listing.getId()).orElseThrow();
        assertEquals(ListingStatus.EXPIRED, updated.getStatus());
    }

    @Test
    void apiCheck_marksListingExpiredWhenDonorApprovesOverdueListing() {
        FoodListing listing = persistListing(
            "Late Soup", Instant.now().minus(10, ChronoUnit.SECONDS), ListingStatus.AVAILABLE
        );
        FoodRequest req = persistRequest(listing, verifiedNgo, RequestStatus.PENDING, null);

        authenticate(donor);
        assertThrows(ListingExpiredException.class, () -> requestService.approveRequest(req.getId()));

        assertEquals(ListingStatus.EXPIRED, listingRepository.findById(listing.getId()).orElseThrow().getStatus());
        assertEquals(RequestStatus.REJECTED, requestRepository.findById(req.getId()).orElseThrow().getStatus());
    }

    @Test
    void cancelApprovedRequestBeforeExpiry_restoresListingToAvailable() {
        FoodListing listing = persistListing(
            "Fresh Rice", Instant.now().plus(2, ChronoUnit.HOURS), ListingStatus.AVAILABLE
        );

        authenticate(verifiedNgo);
        FoodRequestResponse created = requestService.createRequest(listing.getId(), new CreateFoodRequestDto("Need 20 meals"));

        authenticate(donor);
        requestService.approveRequest(created.id());
        assertEquals(ListingStatus.RESERVED, listingRepository.findById(listing.getId()).orElseThrow().getStatus());

        authenticate(verifiedNgo);
        FoodRequestResponse cancelled = requestService.cancelRequest(created.id());
        assertEquals(RequestStatus.CANCELLED, cancelled.status());
        assertEquals(ListingStatus.AVAILABLE, listingRepository.findById(listing.getId()).orElseThrow().getStatus());
    }

    @Test
    void confirmPickup_validatesPickupCodeAndCompletesDonation() {
        FoodListing listing = persistListing(
            "Hot Curry Trays", Instant.now().plus(3, ChronoUnit.HOURS), ListingStatus.AVAILABLE
        );

        authenticate(verifiedNgo);
        FoodRequestResponse req = requestService.createRequest(listing.getId(), null);

        authenticate(donor);
        requestService.approveRequest(req.id());

        authenticate(verifiedNgo);
        String pickupCode = requestService.getMyRequests().get(0).pickupCode();
        assertNotNull(pickupCode);

        authenticate(donor);
        assertThrows(BadRequestException.class,
            () -> requestService.confirmPickup(listing.getId(), new CollectPickupRequest("WRONG1")));

        FoodRequestResponse completed = requestService.confirmPickup(
            listing.getId(), new CollectPickupRequest(pickupCode)
        );
        assertEquals(RequestStatus.COMPLETED, completed.status());
        assertEquals(ListingStatus.COLLECTED, listingRepository.findById(listing.getId()).orElseThrow().getStatus());
    }

    private User createUser(String email, UserRole role, boolean verified) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("Secret@123"));
        u.setFullName(email);
        u.setPhone("9999999999");
        u.setRole(role);
        u.setVerified(verified);
        u.setBlocked(false);
        return userRepository.save(u);
    }

    private FoodListing persistListing(String title, Instant expiresAt, ListingStatus status) {
        FoodListing l = new FoodListing();
        l.setDonor(donor);
        l.setTitle(title);
        l.setDescription("Fresh surplus food");
        l.setCategory(FoodCategory.COOKED_MEALS);
        l.setDietaryType(DietaryType.VEG);
        l.setQuantity(20);
        l.setUnit("meals");
        l.setServingsEstimate(20);
        l.setPreparedAt(Instant.now().minus(1, ChronoUnit.HOURS));
        l.setExpiresAt(expiresAt);
        l.setPickupAddress("12 Main St");
        l.setCity("Bengaluru");
        l.setStatus(status);
        return listingRepository.save(l);
    }

    private FoodRequest persistRequest(FoodListing listing, User ngo, RequestStatus status, String code) {
        FoodRequest r = new FoodRequest();
        r.setListing(listing);
        r.setNgo(ngo);
        r.setStatus(status);
        r.setPickupCode(code);
        return requestRepository.save(r);
    }

    private void authenticate(User user) {
        FoodBridgeUserDetails details = new FoodBridgeUserDetails(user);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities())
        );
    }
}

