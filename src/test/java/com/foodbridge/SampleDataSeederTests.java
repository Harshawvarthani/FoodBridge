package com.foodbridge;

import com.foodbridge.repository.FoodListingRepository;
import com.foodbridge.repository.FoodRequestRepository;
import com.foodbridge.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "foodbridge.seed.enabled=true")
class SampleDataSeederTests {

    @Autowired private UserRepository userRepository;
    @Autowired private FoodListingRepository listingRepository;
    @Autowired private FoodRequestRepository requestRepository;

    @Test
    void seeder_populatesDemoUsersListingsAndRequests() {
        assertTrue(userRepository.findByEmailIgnoreCase("admin@foodbridge.org").isPresent());
        assertTrue(userRepository.findByEmailIgnoreCase("bistro@foodbridge.org").isPresent());
        assertTrue(userRepository.findByEmailIgnoreCase("hopekitchen@foodbridge.org").isPresent());
        assertTrue(listingRepository.count() >= 7);
        assertTrue(requestRepository.count() >= 4);
    }
}

