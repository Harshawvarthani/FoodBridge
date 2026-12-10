package com.foodbridge.controller;

import com.foodbridge.dto.admin.AdminStatsResponse;
import com.foodbridge.dto.admin.AdminUserResponse;
import com.foodbridge.dto.admin.UserStatusUpdateRequest;
import com.foodbridge.dto.listing.ListingResponse;
import com.foodbridge.entity.enums.UserRole;
import com.foodbridge.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/stats")
    public ResponseEntity<AdminStatsResponse> getStats() {
        return ResponseEntity.ok(adminService.getAdminStats());
    }

    @GetMapping("/users")
    public ResponseEntity<List<AdminUserResponse>> listUsers(
        @RequestParam(required = false) UserRole role
    ) {
        return ResponseEntity.ok(adminService.listUsers(role));
    }

    @PostMapping("/users/{id}/verify")
    public ResponseEntity<AdminUserResponse> verifyUser(
        @PathVariable Long id,
        @Valid @RequestBody UserStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(adminService.setVerified(id, request.value()));
    }

    @PostMapping("/users/{id}/block")
    public ResponseEntity<AdminUserResponse> blockUser(
        @PathVariable Long id,
        @Valid @RequestBody UserStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(adminService.setBlocked(id, request.value()));
    }

    @GetMapping("/listings")
    public ResponseEntity<List<ListingResponse>> getAllListings() {
        return ResponseEntity.ok(adminService.listAllListings());
    }
}

