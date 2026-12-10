package com.foodbridge.repository;

import com.foodbridge.entity.FoodListing;
import com.foodbridge.entity.enums.ListingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface FoodListingRepository extends JpaRepository<FoodListing, Long>, JpaSpecificationExecutor<FoodListing> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM FoodListing l WHERE l.id = :id")
    Optional<FoodListing> findByIdForUpdate(@Param("id") Long id);

    List<FoodListing> findByDonorIdOrderByCreatedAtDesc(Long donorId);

    List<FoodListing> findAllByOrderByCreatedAtDesc();

    List<FoodListing> findByStatusInAndExpiresAtLessThanEqual(List<ListingStatus> statuses, Instant cutoff);

    long countByStatus(ListingStatus status);

    @Query("SELECT COALESCE(SUM(l.servingsEstimate), 0) FROM FoodListing l WHERE l.status = :status")
    long sumServingsByStatus(@Param("status") ListingStatus status);
}

