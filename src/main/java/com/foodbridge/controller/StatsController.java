package com.foodbridge.controller;

import com.foodbridge.dto.admin.PublicStatsResponse;
import com.foodbridge.service.AdminService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final AdminService adminService;

    public StatsController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/public")
    public ResponseEntity<PublicStatsResponse> getPublicStats() {
        return ResponseEntity.ok(adminService.getPublicStats());
    }
}

