package com.foodbridge.dto.admin;

import com.foodbridge.entity.enums.DonorType;
import com.foodbridge.entity.enums.UserRole;

import java.time.Instant;

public record AdminUserResponse(
    Long id,
    String email,
    String fullName,
    String phone,
    UserRole role,
    boolean verified,
    boolean blocked,
    String organizationName,
    String registrationNumber,
    DonorType donorType,
    String city,
    String address,
    Instant createdAt
) {}

