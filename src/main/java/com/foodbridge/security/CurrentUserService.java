package com.foodbridge.security;

import com.foodbridge.entity.User;
import com.foodbridge.exception.ForbiddenException;
import com.foodbridge.exception.ResourceNotFoundException;
import com.foodbridge.repository.UserRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class CurrentUserService {

    private final UserRepository userRepository;

    public CurrentUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Optional<User> getOptionalCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof FoodBridgeUserDetails details) {
            return userRepository.findById(details.getId());
        }
        return userRepository.findByEmailIgnoreCase(auth.getName());
    }

    public User requireCurrentUser() {
        User user = getOptionalCurrentUser()
            .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
        if (user.isBlocked()) {
            throw new ForbiddenException("Your account has been blocked by an administrator.");
        }
        return user;
    }
}

