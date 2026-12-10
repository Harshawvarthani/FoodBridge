package com.foodbridge.repository;

import com.foodbridge.entity.FoodRequest;
import com.foodbridge.entity.enums.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface FoodRequestRepository extends JpaRepository<FoodRequest, Long> {

    List<FoodRequest> findByListingIdOrderByCreatedAtDesc(Long listingId);

    List<FoodRequest> findByListingIdAndStatus(Long listingId, RequestStatus status);

    List<FoodRequest> findByListingIdAndStatusIn(Long listingId, Collection<RequestStatus> statuses);

    List<FoodRequest> findByNgoIdOrderByCreatedAtDesc(Long ngoId);

    Optional<FoodRequest> findByListingIdAndNgoIdAndStatusIn(
        Long listingId, Long ngoId, Collection<RequestStatus> statuses
    );

    boolean existsByListingIdAndNgoIdAndStatusIn(
        Long listingId, Long ngoId, Collection<RequestStatus> statuses
    );

    @Query("SELECT COUNT(r) FROM FoodRequest r WHERE r.listing.id = :listingId AND r.status = :status")
    long countByListingIdAndStatus(@Param("listingId") Long listingId, @Param("status") RequestStatus status);
}

