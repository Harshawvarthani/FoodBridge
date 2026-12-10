package com.foodbridge.repository;

import com.foodbridge.entity.NgoProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface NgoProfileRepository extends JpaRepository<NgoProfile, Long> {
    Optional<NgoProfile> findByUserId(Long userId);
    boolean existsByRegistrationNumberIgnoreCase(String registrationNumber);
}

