package com.foodbridge.service;

import com.foodbridge.dto.auth.AuthUserResponse;
import com.foodbridge.dto.auth.LoginRequest;
import com.foodbridge.dto.auth.RegisterDonorRequest;
import com.foodbridge.dto.auth.RegisterNgoRequest;
import com.foodbridge.entity.DonorProfile;
import com.foodbridge.entity.NgoProfile;
import com.foodbridge.entity.User;
import com.foodbridge.entity.enums.DonorType;
import com.foodbridge.entity.enums.UserRole;
import com.foodbridge.exception.BadRequestException;
import com.foodbridge.exception.ConflictException;
import com.foodbridge.exception.ForbiddenException;
import com.foodbridge.repository.DonorProfileRepository;
import com.foodbridge.repository.NgoProfileRepository;
import com.foodbridge.repository.UserRepository;
import com.foodbridge.security.CurrentUserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final DonorProfileRepository donorProfileRepository;
    private final NgoProfileRepository ngoProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final CurrentUserService currentUserService;
    private final HttpSessionSecurityContextRepository securityContextRepository =
        new HttpSessionSecurityContextRepository();

    public AuthService(
        UserRepository userRepository,
        DonorProfileRepository donorProfileRepository,
        NgoProfileRepository ngoProfileRepository,
        PasswordEncoder passwordEncoder,
        AuthenticationManager authenticationManager,
        CurrentUserService currentUserService
    ) {
        this.userRepository = userRepository;
        this.donorProfileRepository = donorProfileRepository;
        this.ngoProfileRepository = ngoProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public AuthUserResponse registerDonor(RegisterDonorRequest req) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists.");
        }
        if (req.donorType() == DonorType.RESTAURANT
            && (req.organizationName() == null || req.organizationName().isBlank())) {
            throw new BadRequestException("Restaurant / business name is required for restaurant donors.");
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone().trim());
        user.setRole(UserRole.DONOR);
        user.setVerified(false);
        user.setBlocked(false);
        user = userRepository.save(user);

        DonorProfile profile = new DonorProfile();
        profile.setUser(user);
        profile.setDonorType(req.donorType());
        profile.setOrganizationName(
            req.organizationName() != null && !req.organizationName().isBlank()
                ? req.organizationName().trim()
                : req.fullName().trim()
        );
        profile.setAddress(req.address().trim());
        profile.setCity(req.city().trim());
        profile.setLicenseNumber(req.licenseNumber() != null ? req.licenseNumber().trim() : null);
        donorProfileRepository.save(profile);

        return toResponse(user, profile, null);
    }

    @Transactional
    public AuthUserResponse registerNgo(RegisterNgoRequest req) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("An account with this email already exists.");
        }
        String regNum = req.registrationNumber().trim();
        if (ngoProfileRepository.existsByRegistrationNumberIgnoreCase(regNum)) {
            throw new ConflictException("An NGO with this registration number is already registered.");
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone().trim());
        user.setRole(UserRole.NGO);
        user.setVerified(false);
        user.setBlocked(false);
        user = userRepository.save(user);

        NgoProfile profile = new NgoProfile();
        profile.setUser(user);
        profile.setOrganizationName(req.organizationName().trim());
        profile.setRegistrationNumber(regNum);
        profile.setAddress(req.address().trim());
        profile.setCity(req.city().trim());
        profile.setContactPerson(req.contactPerson().trim());
        profile.setCapacityPerDay(req.capacityPerDay());
        ngoProfileRepository.save(profile);

        return toResponse(user, null, profile);
    }

    public AuthUserResponse login(
        LoginRequest req,
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        try {
            Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.email().trim().toLowerCase(), req.password())
            );
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, request, response);

            User user = userRepository.findByEmailIgnoreCase(req.email().trim())
                .orElseThrow(() -> new BadRequestException("Invalid email or password."));
            return buildUserResponse(user);
        } catch (DisabledException | LockedException ex) {
            throw new ForbiddenException("Your account has been blocked by an administrator.");
        }
    }

    public void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }

    @Transactional(readOnly = true)
    public AuthUserResponse getCurrentSession() {
        return currentUserService.getOptionalCurrentUser()
            .filter(user -> !user.isBlocked())
            .map(this::buildUserResponse)
            .orElseGet(AuthUserResponse::anonymous);
    }

    private AuthUserResponse buildUserResponse(User user) {
        DonorProfile donorProfile = user.getRole() == UserRole.DONOR
            ? donorProfileRepository.findByUserId(user.getId()).orElse(null)
            : null;
        NgoProfile ngoProfile = user.getRole() == UserRole.NGO
            ? ngoProfileRepository.findByUserId(user.getId()).orElse(null)
            : null;
        return toResponse(user, donorProfile, ngoProfile);
    }

    private AuthUserResponse toResponse(User user, DonorProfile donor, NgoProfile ngo) {
        String orgName = null;
        DonorType donorType = null;
        String city = null;
        String address = null;
        String regNumber = null;

        if (donor != null) {
            orgName = donor.getOrganizationName();
            donorType = donor.getDonorType();
            city = donor.getCity();
            address = donor.getAddress();
        } else if (ngo != null) {
            orgName = ngo.getOrganizationName();
            city = ngo.getCity();
            address = ngo.getAddress();
            regNumber = ngo.getRegistrationNumber();
        }

        return new AuthUserResponse(
            true,
            user.getId(),
            user.getEmail(),
            user.getFullName(),
            user.getPhone(),
            user.getRole(),
            user.isVerified(),
            user.isBlocked(),
            orgName,
            donorType,
            city,
            address,
            regNumber
        );
    }
}

