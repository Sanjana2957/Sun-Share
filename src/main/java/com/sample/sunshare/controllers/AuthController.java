
package com.sample.sunshare.controllers;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.sample.sunshare.dto.AccountCreationRequest;
import com.sample.sunshare.models.User;
import com.sample.sunshare.services.AuthService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(
            @RequestBody User user) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authService.register(user));
    }

    @PostMapping("/community-members")
    @PreAuthorize("hasRole('MEMBER')")
    public ResponseEntity<Map<String, Object>> createCommunityMember(
            @Valid @RequestBody AccountCreationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                authService.createRoleAccount(
                        request.name(), request.email(), request.password(), "MEMBER"));
    }

    @PostMapping("/coordinators")
    @PreAuthorize("hasRole('COORDINATOR')")
    public ResponseEntity<Map<String, Object>> createCoordinator(
            @Valid @RequestBody AccountCreationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                authService.createRoleAccount(
                        request.name(), request.email(), request.password(), "COORDINATOR"));
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(
            @RequestBody Map<String, String> request) {

        return ResponseEntity.ok(
                authService.login(
                        request.get("email"),
                        request.get("password")
                )
        );
    }
}
