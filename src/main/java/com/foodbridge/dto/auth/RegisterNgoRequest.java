package com.foodbridge.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterNgoRequest(
    @NotBlank(message = "Full name is required")
    @Size(max = 120)
    String fullName,

    @NotBlank(message = "Email is required")
    @Email(message = "Please provide a valid email address")
    @Size(max = 150)
    String email,

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters")
    String password,

    @NotBlank(message = "Phone number is required")
    @Size(max = 30)
    String phone,

    @NotBlank(message = "Organization name is required")
    @Size(max = 160)
    String organizationName,

    @NotBlank(message = "Registration number is required")
    @Size(max = 100)
    String registrationNumber,

    @NotBlank(message = "Address is required")
    @Size(max = 255)
    String address,

    @NotBlank(message = "City is required")
    @Size(max = 100)
    String city,

    @NotBlank(message = "Contact person is required")
    @Size(max = 120)
    String contactPerson,

    @Min(value = 1, message = "Daily capacity must be positive")
    Integer capacityPerDay
) {}

