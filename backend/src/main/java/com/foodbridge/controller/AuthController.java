package com.foodbridge.controller;

import com.foodbridge.dto.AuthDtos.*;
import com.foodbridge.entity.User;
import com.foodbridge.exception.ApiException;
import com.foodbridge.security.AttemptLimiter;
import com.foodbridge.service.AuthService;
import com.foodbridge.service.VerificationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final int MAX_LOGIN_FAILURES = 5;
    private static final Duration LOCK_WINDOW = Duration.ofMinutes(15);

    private final AuthService authService;
    private final AttemptLimiter attemptLimiter;
    private final VerificationService verificationService;

    public AuthController(
            AuthService authService,
            AttemptLimiter attemptLimiter,
            VerificationService verificationService
    ) {
        this.authService = authService;
        this.attemptLimiter = attemptLimiter;
        this.verificationService = verificationService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        String key = "login:" + request.email().trim().toLowerCase() + "|" + http.getRemoteAddr();
        attemptLimiter.assertNotBlocked(key, MAX_LOGIN_FAILURES, LOCK_WINDOW,
                "Too many failed sign-in attempts. Please try again in 15 minutes.");
        try {
            AuthResponse response = authService.login(request);
            attemptLimiter.reset(key);
            return ResponseEntity.ok(response);
        } catch (ApiException ex) {
            if (ex.getStatus() == HttpStatus.UNAUTHORIZED) {
                attemptLimiter.recordFailure(key, LOCK_WINDOW);
            }
            throw ex;
        }
    }

    @GetMapping("/me")
    public ResponseEntity<UserSummary> me(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = authService.getByEmail(authentication.getName());
        return ResponseEntity.ok(authService.toUserSummary(user));
    }

    @GetMapping("/verification/status")
    public ResponseEntity<VerificationService.VerificationStatusDto> verificationStatus(Authentication authentication) {
        User user = authService.getByEmail(authentication.getName());
        return ResponseEntity.ok(verificationService.getStatus(user));
    }

    @PostMapping("/verification/send")
    public ResponseEntity<VerificationService.SendOtpResponse> sendOtp(
            @Valid @RequestBody SendOtpRequest request,
            Authentication authentication
    ) {
        User user = authService.getByEmail(authentication.getName());
        return ResponseEntity.ok(verificationService.sendOtp(user, request.channel()));
    }

    @PostMapping("/verification/verify")
    public ResponseEntity<UserSummary> verifyOtp(
            @Valid @RequestBody VerifyOtpRequest request,
            Authentication authentication
    ) {
        User user = authService.getByEmail(authentication.getName());
        return ResponseEntity.ok(verificationService.verifyOtp(user, request.channel(), request.code()));
    }
}
