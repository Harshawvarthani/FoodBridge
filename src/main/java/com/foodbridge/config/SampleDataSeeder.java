package com.foodbridge.config;

import com.foodbridge.entity.*;
import com.foodbridge.entity.enums.*;
import com.foodbridge.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Component
@ConditionalOnProperty(name = "foodbridge.seed.enabled", havingValue = "true", matchIfMissing = true)
public class SampleDataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final DonorProfileRepository donorProfileRepository;
    private final NgoProfileRepository ngoProfileRepository;
    private final FoodListingRepository listingRepository;
    private final FoodRequestRepository requestRepository;
    private final NotificationRepository notificationRepository;
    private final PasswordEncoder passwordEncoder;

    public SampleDataSeeder(
        UserRepository userRepository,
        DonorProfileRepository donorProfileRepository,
        NgoProfileRepository ngoProfileRepository,
        FoodListingRepository listingRepository,
        FoodRequestRepository requestRepository,
        NotificationRepository notificationRepository,
        PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.donorProfileRepository = donorProfileRepository;
        this.ngoProfileRepository = ngoProfileRepository;
        this.listingRepository = listingRepository;
        this.requestRepository = requestRepository;
        this.notificationRepository = notificationRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        // 1. Admin
        User admin = createUser("admin@foodbridge.org", "Admin@1234", "Priya Nair", "+91-98000-00001", UserRole.ADMIN, true);

        // 2. Donors
        User bistro = createUser("bistro@foodbridge.org", "Donor@1234", "Chef Vikram Rao", "+91-98000-10001", UserRole.DONOR, true);
        createDonorProfile(bistro, DonorType.RESTAURANT, "GreenLeaf Bistro & Bakery", "42 MG Road, Indiranagar", "Bengaluru", "FSSAI-BLR-8821");

        User individualDonor = createUser("ananya@foodbridge.org", "Donor@1234", "Ananya Sharma", "+91-98000-10002", UserRole.DONOR, true);
        createDonorProfile(individualDonor, DonorType.INDIVIDUAL, "Ananya Family Kitchen", "18 Koramangala 4th Block", "Bengaluru", null);

        // 3. NGOs
        User hopeNgo = createUser("hopekitchen@foodbridge.org", "Ngo@1234", "Rohan Deshmukh", "+91-98000-20001", UserRole.NGO, true);
        createNgoProfile(hopeNgo, "Hope Community Kitchen", "NGO-KA-2019-441", "75 Ulsoor Lake Road", "Bengaluru", "Rohan Deshmukh", 350);

        User sevaNgo = createUser("sevatrust@foodbridge.org", "Ngo@1234", "Meera Krishnan", "+91-98000-20002", UserRole.NGO, true);
        createNgoProfile(sevaNgo, "Seva Anna Trust", "NGO-KA-2021-718", "12 Jayanagar 3rd Block", "Bengaluru", "Meera Krishnan", 250);

        User pendingNgo = createUser("newcare@foodbridge.org", "Ngo@1234", "Arjun Verma", "+91-98000-20003", UserRole.NGO, false);
        createNgoProfile(pendingNgo, "NewCare Relief Foundation", "NGO-MH-2026-099", "90 Bandra West", "Mumbai", "Arjun Verma", 150);

        Instant now = Instant.now();

        // 4. Food Listings
        FoodListing urgentMeals = createListing(
            bistro,
            "Fresh Vegetable Pulao & Dal Trays",
            "Prepared for today's corporate lunch buffet; untouched, hygienically packed in insulated foil trays.",
            FoodCategory.COOKED_MEALS,
            DietaryType.VEG,
            45, "meals", 45,
            now.minus(90, ChronoUnit.MINUTES),
            now.plus(75, ChronoUnit.MINUTES),
            "42 MG Road, Indiranagar (Service Gate)",
            "Bengaluru",
            ListingStatus.AVAILABLE
        );

        FoodListing bakeryBox = createListing(
            bistro,
            "Assorted Whole-Wheat Breads & Croissants",
            "End-of-day artisan bakery loaves, multigrain rolls, and croissants sealed in food-grade paper bags.",
            FoodCategory.BAKERY,
            DietaryType.VEG,
            24, "packs", 48,
            now.minus(3, ChronoUnit.HOURS),
            now.plus(5, ChronoUnit.HOURS),
            "42 MG Road, Indiranagar",
            "Bengaluru",
            ListingStatus.AVAILABLE
        );

        FoodListing chickenBiryani = createListing(
            individualDonor,
            "Surplus Event Chicken Biryani & Raita",
            "Family function surplus packed cleanly into 30 individual sealed meal boxes. Stored warm.",
            FoodCategory.COOKED_MEALS,
            DietaryType.NON_VEG,
            30, "boxes", 30,
            now.minus(1, ChronoUnit.HOURS),
            now.plus(3, ChronoUnit.HOURS),
            "18 Koramangala 4th Block",
            "Bengaluru",
            ListingStatus.AVAILABLE
        );

        FoodListing produceCrate = createListing(
            bistro,
            "Organic Bananas, Apples & Bell Peppers",
            "Fresh surplus produce crates from morning kitchen prep. Crisp and ready for distribution.",
            FoodCategory.PRODUCE,
            DietaryType.VEG,
            18, "kg", 60,
            now.minus(4, ChronoUnit.HOURS),
            now.plus(14, ChronoUnit.HOURS),
            "42 MG Road, Indiranagar",
            "Bengaluru",
            ListingStatus.AVAILABLE
        );

        FoodListing reservedListing = createListing(
            individualDonor,
            "Festive Sweet Boxes & Dry Snacks",
            "Sealed mithai and roasted snack packs from a community gathering.",
            FoodCategory.PACKAGED,
            DietaryType.VEG,
            25, "boxes", 50,
            now.minus(2, ChronoUnit.HOURS),
            now.plus(4, ChronoUnit.HOURS),
            "18 Koramangala 4th Block",
            "Bengaluru",
            ListingStatus.RESERVED
        );

        FoodListing collectedListing1 = createListing(
            bistro,
            "Evening Sambar Rice & Curd Meal Packs",
            "Delivered to Hope Community Kitchen shelter dinner service.",
            FoodCategory.COOKED_MEALS,
            DietaryType.VEG,
            80, "meals", 80,
            now.minus(10, ChronoUnit.HOURS),
            now.minus(4, ChronoUnit.HOURS),
            "42 MG Road, Indiranagar",
            "Bengaluru",
            ListingStatus.COLLECTED
        );

        FoodListing collectedListing2 = createListing(
            individualDonor,
            "Breakfast Idli & Chutney Containers",
            "Morning community breakfast rescued before expiry.",
            FoodCategory.COOKED_MEALS,
            DietaryType.VEG,
            40, "meals", 40,
            now.minus(26, ChronoUnit.HOURS),
            now.minus(20, ChronoUnit.HOURS),
            "18 Koramangala 4th Block",
            "Bengaluru",
            ListingStatus.COLLECTED
        );

        createListing(
            bistro,
            "Afternoon Fruit Salad Bowls",
            "Unclaimed chilled fruit cups that passed their safe window.",
            FoodCategory.PRODUCE,
            DietaryType.VEG,
            15, "bowls", 15,
            now.minus(12, ChronoUnit.HOURS),
            now.minus(2, ChronoUnit.HOURS),
            "42 MG Road, Indiranagar",
            "Bengaluru",
            ListingStatus.EXPIRED
        );

        // 5. Requests
        FoodRequest pendingReq = new FoodRequest();
        pendingReq.setListing(urgentMeals);
        pendingReq.setNgo(sevaNgo);
        pendingReq.setStatus(RequestStatus.PENDING);
        pendingReq.setNote("Our van is 15 minutes away and can pick up all 45 meals immediately.");
        requestRepository.save(pendingReq);

        FoodRequest approvedReq = new FoodRequest();
        approvedReq.setListing(reservedListing);
        approvedReq.setNgo(hopeNgo);
        approvedReq.setStatus(RequestStatus.APPROVED);
        approvedReq.setNote("Will distribute at our Indiranagar evening shelter.");
        approvedReq.setPickupCode("FB7429");
        approvedReq.setApprovedAt(now.minus(25, ChronoUnit.MINUTES));
        requestRepository.save(approvedReq);

        FoodRequest completedReq1 = new FoodRequest();
        completedReq1.setListing(collectedListing1);
        completedReq1.setNgo(hopeNgo);
        completedReq1.setStatus(RequestStatus.COMPLETED);
        completedReq1.setPickupCode("HK9182");
        completedReq1.setApprovedAt(now.minus(8, ChronoUnit.HOURS));
        completedReq1.setCompletedAt(now.minus(7, ChronoUnit.HOURS));
        requestRepository.save(completedReq1);

        FoodRequest completedReq2 = new FoodRequest();
        completedReq2.setListing(collectedListing2);
        completedReq2.setNgo(sevaNgo);
        completedReq2.setStatus(RequestStatus.COMPLETED);
        completedReq2.setPickupCode("SV3044");
        completedReq2.setApprovedAt(now.minus(24, ChronoUnit.HOURS));
        completedReq2.setCompletedAt(now.minus(22, ChronoUnit.HOURS));
        requestRepository.save(completedReq2);

        // 6. Notifications
        saveNotification(bistro, "REQUEST_CREATED", "New food request received",
            "Seva Anna Trust requested \"Fresh Vegetable Pulao & Dal Trays\".", "LISTING", urgentMeals.getId());
        saveNotification(hopeNgo, "REQUEST_APPROVED", "Pickup approved!",
            "Your request for \"Festive Sweet Boxes & Dry Snacks\" was approved. Pickup code: FB7429", "REQUEST", approvedReq.getId());
        saveNotification(admin, "ACCOUNT_PENDING", "NGO awaiting verification",
            "NewCare Relief Foundation registered and is awaiting verification.", "USER", pendingNgo.getId());
    }

    private User createUser(String email, String rawPassword, String fullName, String phone, UserRole role, boolean verified) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode(rawPassword));
        u.setFullName(fullName);
        u.setPhone(phone);
        u.setRole(role);
        u.setVerified(verified);
        u.setBlocked(false);
        return userRepository.save(u);
    }

    private void createDonorProfile(User user, DonorType type, String org, String address, String city, String license) {
        DonorProfile p = new DonorProfile();
        p.setUser(user);
        p.setDonorType(type);
        p.setOrganizationName(org);
        p.setAddress(address);
        p.setCity(city);
        p.setLicenseNumber(license);
        donorProfileRepository.save(p);
    }

    private void createNgoProfile(User user, String org, String regNum, String address, String city, String contact, int cap) {
        NgoProfile p = new NgoProfile();
        p.setUser(user);
        p.setOrganizationName(org);
        p.setRegistrationNumber(regNum);
        p.setAddress(address);
        p.setCity(city);
        p.setContactPerson(contact);
        p.setCapacityPerDay(cap);
        ngoProfileRepository.save(p);
    }

    private FoodListing createListing(
        User donor,
        String title,
        String description,
        FoodCategory category,
        DietaryType dietaryType,
        int quantity,
        String unit,
        int servings,
        Instant preparedAt,
        Instant expiresAt,
        String pickupAddress,
        String city,
        ListingStatus status
    ) {
        FoodListing l = new FoodListing();
        l.setDonor(donor);
        l.setTitle(title);
        l.setDescription(description);
        l.setCategory(category);
        l.setDietaryType(dietaryType);
        l.setQuantity(quantity);
        l.setUnit(unit);
        l.setServingsEstimate(servings);
        l.setPreparedAt(preparedAt);
        l.setExpiresAt(expiresAt);
        l.setPickupAddress(pickupAddress);
        l.setCity(city);
        l.setStatus(status);
        return listingRepository.save(l);
    }

    private void saveNotification(User recipient, String type, String title, String message, String refType, Long refId) {
        Notification n = new Notification();
        n.setUser(recipient);
        n.setType(type);
        n.setTitle(title);
        n.setMessage(message);
        n.setReferenceType(refType);
        n.setReferenceId(refId);
        n.setRead(false);
        notificationRepository.save(n);
    }
}
