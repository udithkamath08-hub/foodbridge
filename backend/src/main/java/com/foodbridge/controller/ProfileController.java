package com.foodbridge.controller;

import com.foodbridge.dto.AuthDtos.UpdateProfileRequest;
import com.foodbridge.dto.AuthDtos.UserSummary;
import com.foodbridge.entity.User;
import com.foodbridge.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final AuthService authService;

    public ProfileController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<UserSummary> getProfile(Authentication auth) {
        return ResponseEntity.ok(authService.toUserSummary(authService.getByEmail(auth.getName())));
    }

    @PutMapping
    public ResponseEntity<UserSummary> updateProfile(
            Authentication auth,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        User user = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(authService.updateProfile(user, request));
    }
}
