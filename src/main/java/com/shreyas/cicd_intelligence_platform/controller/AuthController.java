package com.shreyas.cicd_intelligence_platform.controller;

import com.shreyas.cicd_intelligence_platform.dto.AuthResponse;
import com.shreyas.cicd_intelligence_platform.dto.LoginRequest;
import com.shreyas.cicd_intelligence_platform.entity.User;
import com.shreyas.cicd_intelligence_platform.service.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(
            @RequestParam String username,
            @RequestParam String password,
            @RequestParam(defaultValue = "DEVELOPER") User.Role role) {
        return ResponseEntity.ok(
                authService.register(username, password, role));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }
}