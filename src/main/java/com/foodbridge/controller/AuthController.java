package com.foodbridge.controller;

import com.foodbridge.dto.auth.AuthUserResponse;
import com.foodbridge.dto.auth.LoginRequest;
import com.foodbridge.dto.auth.RegisterDonorRequest;
import com.foodbridge.dto.auth.RegisterNgoRequest;
import com.foodbridge.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of(
            "token", token.getToken(),
            "headerName", token.getHeaderName()
        );
    }

    @PostMapping("/register/donor")
    public ResponseEntity<AuthUserResponse> registerDonor(@Valid @RequestBody RegisterDonorRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerDonor(request));
    }

    @PostMapping("/register/ngo")
    public ResponseEntity<AuthUserResponse> registerNgo(@Valid @RequestBody RegisterNgoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerNgo(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthUserResponse> login(
        @Valid @RequestBody LoginRequest request,
        HttpServletRequest httpRequest,
        HttpServletResponse httpResponse
    ) {
        return ResponseEntity.ok(authService.login(request, httpRequest, httpResponse));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(HttpServletRequest httpRequest) {
        authService.logout(httpRequest);
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthUserResponse> me() {
        return ResponseEntity.ok(authService.getCurrentSession());
    }
}

