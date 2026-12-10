package com.foodbridge;

import com.foodbridge.entity.DonorProfile;
import com.foodbridge.entity.FoodListing;
import com.foodbridge.entity.NgoProfile;
import com.foodbridge.entity.User;
import com.foodbridge.entity.enums.*;
import com.foodbridge.repository.*;
import com.foodbridge.security.FoodBridgeUserDetails;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class SecurityAndPermissionsTests {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private DonorProfileRepository donorProfileRepository;
    @Autowired private NgoProfileRepository ngoProfileRepository;
    @Autowired private FoodListingRepository listingRepository;
    @Autowired private FoodRequestRepository requestRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;

    private User donorA;
    private User donorB;
    private User unverifiedNgo;
    private User verifiedNgo;
    private User admin;
    private FoodListing donorAListing;

    @BeforeEach
    void setUp() {
        if (mockMvc == null) {
            mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        }

        notificationRepository.deleteAll();
        requestRepository.deleteAll();
        listingRepository.deleteAll();
        donorProfileRepository.deleteAll();
        ngoProfileRepository.deleteAll();
        userRepository.deleteAll();

        donorA = createDonor("donora@test.com", "Kitchen A");
        donorB = createDonor("donorb@test.com", "Kitchen B");
        unverifiedNgo = createNgo("pendingngo@test.com", "Pending NGO", "REG-P1", false);
        verifiedNgo = createNgo("verifiedngo@test.com", "Verified NGO", "REG-V1", true);
        admin = createUser("admin@test.com", UserRole.ADMIN, true, false);

        donorAListing = new FoodListing();
        donorAListing.setDonor(donorA);
        donorAListing.setTitle("Donor A Surplus");
        donorAListing.setDescription("Fresh meals");
        donorAListing.setCategory(FoodCategory.COOKED_MEALS);
        donorAListing.setDietaryType(DietaryType.VEG);
        donorAListing.setQuantity(15);
        donorAListing.setUnit("meals");
        donorAListing.setServingsEstimate(15);
        donorAListing.setPreparedAt(Instant.now().minus(1, ChronoUnit.HOURS));
        donorAListing.setExpiresAt(Instant.now().plus(3, ChronoUnit.HOURS));
        donorAListing.setPickupAddress("10 A Street");
        donorAListing.setCity("Bengaluru");
        donorAListing.setStatus(ListingStatus.AVAILABLE);
        donorAListing = listingRepository.save(donorAListing);
    }

    private Cookie fetchXsrfCookie() throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf"))
            .andExpect(status().isOk())
            .andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        if (xsrfCookie == null) {
            String setCookie = csrfResult.getResponse().getHeader("Set-Cookie");
            org.junit.jupiter.api.Assertions.assertNotNull(
                setCookie,
                "Set-Cookie missing! headers=" + csrfResult.getResponse().getHeaderNames()
                    + ", cookies=" + java.util.Arrays.toString(csrfResult.getResponse().getCookies())
                    + ", body=" + csrfResult.getResponse().getContentAsString()
            );
            String tokenVal = setCookie.split(";")[0].split("=", 2)[1];
            xsrfCookie = new Cookie("XSRF-TOKEN", tokenVal);
        }
        return xsrfCookie;
    }

    @Test
    void csrfProtection_blocksPostWithoutTokenAndAllowsWithXsrfCookieHeader() throws Exception {
        String loginJson = "{\"email\":\"donora@test.com\",\"password\":\"Secret@123\"}";

        // Without CSRF token -> 403
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson))
            .andExpect(status().isForbidden());

        // Fetch CSRF cookie first, then send X-XSRF-TOKEN header -> 200
        Cookie xsrfCookie = fetchXsrfCookie();

        mockMvc.perform(post("/api/auth/login")
                .cookie(xsrfCookie)
                .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("DONOR"));
    }

    @Test
    void unverifiedNgo_cannotRequestFood() throws Exception {
        Cookie xsrf = fetchXsrfCookie();
        mockMvc.perform(post("/api/ngo/listings/" + donorAListing.getId() + "/requests")
                .with(user(new FoodBridgeUserDetails(unverifiedNgo)))
                .cookie(xsrf)
                .header("X-XSRF-TOKEN", xsrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\":\"Please\"}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void verifiedNgo_canRequestFood_butCannotAccessDonorOrAdminEndpoints() throws Exception {
        Cookie xsrf = fetchXsrfCookie();
        mockMvc.perform(post("/api/ngo/listings/" + donorAListing.getId() + "/requests")
                .with(user(new FoodBridgeUserDetails(verifiedNgo)))
                .cookie(xsrf)
                .header("X-XSRF-TOKEN", xsrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"note\":\"Ready to collect\"}"))
            .andExpect(status().isCreated());

        mockMvc.perform(get("/api/donor/listings")
                .with(user(new FoodBridgeUserDetails(verifiedNgo))))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/stats")
                .with(user(new FoodBridgeUserDetails(verifiedNgo))))
            .andExpect(status().isForbidden());
    }

    @Test
    void donorB_cannotModifyOrCancelDonorAListing() throws Exception {
        Cookie xsrf = fetchXsrfCookie();
        mockMvc.perform(post("/api/donor/listings/" + donorAListing.getId() + "/cancel")
                .with(user(new FoodBridgeUserDetails(donorB)))
                .cookie(xsrf)
                .header("X-XSRF-TOKEN", xsrf.getValue()))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/donor/listings/" + donorAListing.getId() + "/requests")
                .with(user(new FoodBridgeUserDetails(donorB))))
            .andExpect(status().isForbidden());
    }

    @Test
    void adminOnly_canVerifyNgoAndViewStats() throws Exception {
        Cookie xsrf = fetchXsrfCookie();
        mockMvc.perform(post("/api/admin/users/" + unverifiedNgo.getId() + "/verify")
                .with(user(new FoodBridgeUserDetails(donorA)))
                .cookie(xsrf)
                .header("X-XSRF-TOKEN", xsrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"value\":true}"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/admin/users/" + unverifiedNgo.getId() + "/verify")
                .with(user(new FoodBridgeUserDetails(admin)))
                .cookie(xsrf)
                .header("X-XSRF-TOKEN", xsrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"value\":true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.verified").value(true));
    }

    private User createDonor(String email, String org) {
        User u = createUser(email, UserRole.DONOR, true, false);
        DonorProfile dp = new DonorProfile();
        dp.setUser(u);
        dp.setDonorType(DonorType.RESTAURANT);
        dp.setOrganizationName(org);
        dp.setAddress("10 St");
        dp.setCity("Bengaluru");
        donorProfileRepository.save(dp);
        return u;
    }

    private User createNgo(String email, String org, String reg, boolean verified) {
        User u = createUser(email, UserRole.NGO, verified, false);
        NgoProfile np = new NgoProfile();
        np.setUser(u);
        np.setOrganizationName(org);
        np.setRegistrationNumber(reg);
        np.setAddress("20 Aid St");
        np.setCity("Bengaluru");
        np.setContactPerson(org);
        ngoProfileRepository.save(np);
        return u;
    }

    private User createUser(String email, UserRole role, boolean verified, boolean blocked) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("Secret@123"));
        u.setFullName(email);
        u.setPhone("9999999999");
        u.setRole(role);
        u.setVerified(verified);
        u.setBlocked(blocked);
        return userRepository.save(u);
    }
}
