package com.foodbridge.repository;

import com.foodbridge.entity.User;
import com.foodbridge.entity.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    List<User> findByRoleOrderByCreatedAtDesc(UserRole role);
    List<User> findByRoleInOrderByCreatedAtDesc(List<UserRole> roles);
    long countByRole(UserRole role);
    long countByRoleAndVerifiedTrue(UserRole role);
}

