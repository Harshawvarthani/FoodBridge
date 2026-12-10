package com.foodbridge.service;

import com.foodbridge.dto.admin.AdminStatsResponse;
import com.foodbridge.dto.admin.AdminUserResponse;
import com.foodbridge.dto.admin.PublicStatsResponse;
import com.foodbridge.dto.listing.ListingResponse;
import com.foodbridge.entity.DonorProfile;
import com.foodbridge.entity.NgoProfile;
import com.foodbridge.entity.User;
import com.foodbridge.entity.enums.DonorType;
import com.foodbridge.entity.enums.ListingStatus;
import com.foodbridge.entity.enums.UserRole;
import com.foodbridge.exception.BadRequestException;
import com.foodbridge.exception.ResourceNotFoundException;
import com.foodbridge.repository.DonorProfileRepository;
import com.foodbridge.repository.FoodListingRepository;
import com.foodbridge.repository.NgoProfileRepository;
import com.foodbridge.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final DonorProfileRepository donorProfileRepository;
    private final NgoProfileRepository ngoProfileRepository;
    private final FoodListingRepository listingRepository;
    private final ListingService listingService;
    private final NotificationService notificationService;

    public AdminService(
        UserRepository userRepository,
        DonorProfileRepository donorProfileRepository,
        NgoProfileRepository ngoProfileRepository,
        FoodListingRepository listingRepository,
        ListingService listingService,
        NotificationService notificationService
    ) {
        this.userRepository = userRepository;
        this.donorProfileRepository = donorProfileRepository;
        this.ngoProfileRepository = ngoProfileRepository;
        this.listingRepository = listingRepository;
        this.listingService = listingService;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public PublicStatsResponse getPublicStats() {
        long mealsSaved = listingRepository.sumServingsByStatus(ListingStatus.COLLECTED);
        long activeListings = listingRepository.countByStatus(ListingStatus.AVAILABLE);
        long completed = listingRepository.countByStatus(ListingStatus.COLLECTED);
        long verifiedNgos = userRepository.countByRoleAndVerifiedTrue(UserRole.NGO);
        return new PublicStatsResponse(mealsSaved, activeListings, completed, verifiedNgos);
    }

    @Transactional(readOnly = true)
    public AdminStatsResponse getAdminStats() {
        long mealsSaved = listingRepository.sumServingsByStatus(ListingStatus.COLLECTED);
        long activeListings = listingRepository.countByStatus(ListingStatus.AVAILABLE);
        long reservedListings = listingRepository.countByStatus(ListingStatus.RESERVED);
        long completedDonations = listingRepository.countByStatus(ListingStatus.COLLECTED);
        long expiredDonations = listingRepository.countByStatus(ListingStatus.EXPIRED);
        long cancelledDonations = listingRepository.countByStatus(ListingStatus.CANCELLED);

        long totalDonors = userRepository.countByRole(UserRole.DONOR);
        long verifiedDonors = userRepository.countByRoleAndVerifiedTrue(UserRole.DONOR);
        long totalNgos = userRepository.countByRole(UserRole.NGO);
        long verifiedNgos = userRepository.countByRoleAndVerifiedTrue(UserRole.NGO);
        long pendingVerifications = (totalDonors - verifiedDonors) + (totalNgos - verifiedNgos);

        return new AdminStatsResponse(
            mealsSaved,
            activeListings,
            reservedListings,
            completedDonations,
            expiredDonations,
            cancelledDonations,
            totalDonors,
            verifiedDonors,
            totalNgos,
            verifiedNgos,
            pendingVerifications
        );
    }

    @Transactional(readOnly = true)
    public List<AdminUserResponse> listUsers(UserRole role) {
        List<User> users;
        if (role != null) {
            if (role == UserRole.ADMIN) {
                throw new BadRequestException("Cannot query admin accounts here.");
            }
            users = userRepository.findByRoleOrderByCreatedAtDesc(role);
        } else {
            users = userRepository.findByRoleInOrderByCreatedAtDesc(List.of(UserRole.NGO, UserRole.DONOR));
        }

        return users.stream().map(this::toAdminUserResponse).toList();
    }

    @Transactional
    public AdminUserResponse setVerified(Long userId, boolean verified) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (user.getRole() == UserRole.ADMIN) {
            throw new BadRequestException("Admin accounts cannot be modified here.");
        }

        user.setVerified(verified);
        user = userRepository.save(user);

        notificationService.notify(
            user,
            "ACCOUNT_VERIFICATION",
            verified ? "Account verified" : "Verification revoked",
            verified
                ? "Your FoodBridge account has been verified by an administrator."
                : "Your FoodBridge account verification has been revoked.",
            "USER",
            user.getId()
        );

        return toAdminUserResponse(user);
    }

    @Transactional
    public AdminUserResponse setBlocked(Long userId, boolean blocked) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (user.getRole() == UserRole.ADMIN) {
            throw new BadRequestException("Admin accounts cannot be blocked.");
        }

        user.setBlocked(blocked);
        user = userRepository.save(user);

        notificationService.notify(
            user,
            "ACCOUNT_STATUS",
            blocked ? "Account blocked" : "Account unblocked",
            blocked
                ? "Your FoodBridge account has been blocked by an administrator."
                : "Your FoodBridge account has been unblocked.",
            "USER",
            user.getId()
        );

        return toAdminUserResponse(user);
    }

    @Transactional(readOnly = true)
    public List<ListingResponse> listAllListings() {
        return listingRepository.findAllByOrderByCreatedAtDesc()
            .stream()
            .map(listingService::toResponse)
            .toList();
    }

    private AdminUserResponse toAdminUserResponse(User user) {
        String orgName = null;
        String regNumber = null;
        DonorType donorType = null;
        String city = null;
        String address = null;

        if (user.getRole() == UserRole.DONOR) {
            DonorProfile dp = donorProfileRepository.findByUserId(user.getId()).orElse(null);
            if (dp != null) {
                orgName = dp.getOrganizationName();
                donorType = dp.getDonorType();
                city = dp.getCity();
                address = dp.getAddress();
            }
        } else if (user.getRole() == UserRole.NGO) {
            NgoProfile np = ngoProfileRepository.findByUserId(user.getId()).orElse(null);
            if (np != null) {
                orgName = np.getOrganizationName();
                regNumber = np.getRegistrationNumber();
                city = np.getCity();
                address = np.getAddress();
            }
        }

        return new AdminUserResponse(
            user.getId(),
            user.getEmail(),
            user.getFullName(),
            user.getPhone(),
            user.getRole(),
            user.isVerified(),
            user.isBlocked(),
            orgName,
            regNumber,
            donorType,
            city,
            address,
            user.getCreatedAt()
        );
    }
}

