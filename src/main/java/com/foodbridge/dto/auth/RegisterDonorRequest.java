package com.foodbridge.dto.auth;

import com.foodbridge.entity.enums.DonorType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterDonorRequest(
    @NotBlank(message = "Full name is required")
    @Size(max = 120, message = "Full name must be at most 120 characters")
    String fullName,

    @NotBlank(message = "Email is required")
    @Email(message = "Please provide a valid email address")
    @Size(max = 150)
    String email,

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters")
    String password,

    @NotBlank(message = "Phone number is required")
    @Size(max = 30, message = "Phone number is too long")
    String phone,

    @NotNull(message = "Donor type is required")
    DonorType donorType,

    @Size(max = 160)
    String organizationName,

    @NotBlank(message = "Address is required")
    @Size(max = 255)
    String address,

    @NotBlank(message = "City is required")
    @Size(max = 100)
    String city,

    @Size(max = 80)
    String licenseNumber
) {}

