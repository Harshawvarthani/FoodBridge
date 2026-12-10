package com.foodbridge;

import com.foodbridge.dto.request.CreateFoodRequestDto;
import com.foodbridge.dto.request.FoodRequestResponse;
import com.foodbridge.entity.DonorProfile;
import com.foodbridge.entity.FoodListing;
import com.foodbridge.entity.FoodRequest;
import com.foodbridge.entity.NgoProfile;
import com.foodbridge.entity.User;
import com.foodbridge.entity.enums.*;
import com.foodbridge.repository.*;
import com.foodbridge.security.FoodBridgeUserDetails;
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
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class DoubleApprovalTests {

    @Autowired private UserRepository userRepository;
    @Autowired private DonorProfileRepository donorProfileRepository;
    @Autowired private NgoProfileRepository ngoProfileRepository;
    @Autowired private FoodListingRepository listingRepository;
    @Autowired private FoodRequestRepository requestRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private RequestService requestService;

    private User donor;
    private User ngo1;
    private User ngo2;
    private FoodListing listing;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        requestRepository.deleteAll();
        listingRepository.deleteAll();
        donorProfileRepository.deleteAll();
        ngoProfileRepository.deleteAll();
        userRepository.deleteAll();
        SecurityContextHolder.clearContext();

        donor = createUser("donor@lock.com", UserRole.DONOR, true);
        DonorProfile dp = new DonorProfile();
        dp.setUser(donor);
        dp.setDonorType(DonorType.RESTAURANT);
        dp.setOrganizationName("Lock Test Bistro");
        dp.setAddress("100 Market St");
        dp.setCity("Bengaluru");
        donorProfileRepository.save(dp);

        ngo1 = createNgo("ngo1@lock.com", "NGO One", "REG-LOCK-1");
        ngo2 = createNgo("ngo2@lock.com", "NGO Two", "REG-LOCK-2");

        listing = new FoodListing();
        listing.setDonor(donor);
        listing.setTitle("Surplus Lunch Boxes");
        listing.setDescription("50 freshly packed meals");
        listing.setCategory(FoodCategory.COOKED_MEALS);
        listing.setDietaryType(DietaryType.VEG);
        listing.setQuantity(50);
        listing.setUnit("boxes");
        listing.setServingsEstimate(50);
        listing.setPreparedAt(Instant.now().minus(30, ChronoUnit.MINUTES));
        listing.setExpiresAt(Instant.now().plus(4, ChronoUnit.HOURS));
        listing.setPickupAddress("100 Market St");
        listing.setCity("Bengaluru");
        listing.setStatus(ListingStatus.AVAILABLE);
        listing = listingRepository.save(listing);
    }

    @Test
    void approvingOneRequest_automaticallyRejectsOtherPendingRequests() {
        authenticate(ngo1);
        FoodRequestResponse req1 = requestService.createRequest(listing.getId(), new CreateFoodRequestDto("NGO 1"));

        authenticate(ngo2);
        FoodRequestResponse req2 = requestService.createRequest(listing.getId(), new CreateFoodRequestDto("NGO 2"));

        authenticate(donor);
        requestService.approveRequest(req1.id());

        FoodListing updatedListing = listingRepository.findById(listing.getId()).orElseThrow();
        FoodRequest r1 = requestRepository.findById(req1.id()).orElseThrow();
        FoodRequest r2 = requestRepository.findById(req2.id()).orElseThrow();

        assertEquals(ListingStatus.RESERVED, updatedListing.getStatus());
        assertEquals(RequestStatus.APPROVED, r1.getStatus());
        assertNotNull(r1.getPickupCode());
        assertEquals(6, r1.getPickupCode().length());
        assertEquals(RequestStatus.REJECTED, r2.getStatus());
    }

    @Test
    void concurrentDoubleApproval_allowsOnlySingleWinner() throws Exception {
        authenticate(ngo1);
        Long req1Id = requestService.createRequest(listing.getId(), null).id();

        authenticate(ngo2);
        Long req2Id = requestService.createRequest(listing.getId(), null).id();
        SecurityContextHolder.clearContext();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger(0);
        AtomicInteger failures = new AtomicInteger(0);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Void> task1 = createApprovalTask(req1Id, ready, go, successes, failures);
            Callable<Void> task2 = createApprovalTask(req2Id, ready, go, successes, failures);

            Future<Void> f1 = pool.submit(task1);
            Future<Void> f2 = pool.submit(task2);

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            go.countDown();

            f1.get(10, TimeUnit.SECONDS);
            f2.get(10, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
            SecurityContextHolder.clearContext();
        }

        assertEquals(1, successes.get(), "Exactly one approval must succeed");
        assertEquals(1, failures.get(), "Second concurrent approval must fail");

        List<FoodRequest> approved = requestRepository.findByListingIdAndStatus(
            listing.getId(), RequestStatus.APPROVED
        );
        assertEquals(1, approved.size(), "Only one request may be APPROVED");
        assertEquals(ListingStatus.RESERVED, listingRepository.findById(listing.getId()).orElseThrow().getStatus());
    }

    private Callable<Void> createApprovalTask(
        Long requestId,
        CountDownLatch ready,
        CountDownLatch go,
        AtomicInteger successes,
        AtomicInteger failures
    ) {
        return () -> {
            try {
                authenticate(donor);
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                requestService.approveRequest(requestId);
                successes.incrementAndGet();
            } catch (Exception ex) {
                failures.incrementAndGet();
            } finally {
                SecurityContextHolder.clearContext();
            }
            return null;
        };
    }

    private User createNgo(String email, String orgName, String reg) {
        User u = createUser(email, UserRole.NGO, true);
        NgoProfile np = new NgoProfile();
        np.setUser(u);
        np.setOrganizationName(orgName);
        np.setRegistrationNumber(reg);
        np.setAddress("10 NGO Lane");
        np.setCity("Bengaluru");
        np.setContactPerson(orgName);
        ngoProfileRepository.save(np);
        return u;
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

    private void authenticate(User user) {
        FoodBridgeUserDetails details = new FoodBridgeUserDetails(user);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities())
        );
    }
}

