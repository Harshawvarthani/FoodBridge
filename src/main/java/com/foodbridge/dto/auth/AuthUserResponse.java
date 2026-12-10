package com.foodbridge.dto.auth;

import com.foodbridge.entity.enums.DonorType;
import com.foodbridge.entity.enums.UserRole;

public record AuthUserResponse(
    boolean authenticated,
    Long id,
    String email,
    String fullName,
    String phone,
    UserRole role,
    boolean verified,
    boolean blocked,
    String organizationName,
    DonorType donorType,
    String city,
    String address,
    String registrationNumber
) {
    public static AuthUserResponse anonymous() {
        return new AuthUserResponse(false, null, null, null, null, null, false, false, null, null, null, null, null);
    }
}

