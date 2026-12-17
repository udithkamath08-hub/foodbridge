package com.foodbridge.controller;

import com.foodbridge.dto.AuthDtos.NgoSummary;
import com.foodbridge.dto.AuthDtos.VerificationDecisionRequest;
import com.foodbridge.entity.User;
import com.foodbridge.enums.VerificationStatus;
import com.foodbridge.exception.ApiException;
import com.foodbridge.service.AnalyticsService;
import com.foodbridge.service.AuthService;
import com.foodbridge.service.ReadCacheService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * NGO directory. Requires authentication. Administrators receive full organization
 * records (including contact and registration details); every other role receives
 * a redacted public profile with no email, phone, address, or verification documents.
 */
@RestController
@RequestMapping("/api/ngos")
public class NgoController {

    private final AnalyticsService analyticsService;
    private final AuthService authService;
    private final ReadCacheService readCacheService;

    public NgoController(AnalyticsService analyticsService, AuthService authService, ReadCacheService readCacheService) {
        this.analyticsService = analyticsService;
        this.authService = authService;
        this.readCacheService = readCacheService;
    }

    @GetMapping
    public ResponseEntity<List<NgoSummary>> listNgos(Authentication auth) {
        List<NgoSummary> list = readCacheService.getOrLoad("ngos:all", analyticsService::getAllNgos);
        return ResponseEntity.ok(isAdmin(auth) ? list : list.stream().map(NgoSummary::publicView).toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<NgoSummary> getNgo(@PathVariable Long id, Authentication auth) {
        NgoSummary ngo = analyticsService.getNgoById(id);
        return ResponseEntity.ok(isAdmin(auth) ? ngo : ngo.publicView());
    }

    @PutMapping("/{id}/verify")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<NgoSummary> verifyNgo(
            @PathVariable Long id,
            @RequestBody(required = false) VerificationDecisionRequest dto,
            Authentication auth
    ) {
        if (auth == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        User admin = authService.getByEmail(auth.getName());
        VerificationStatus status = (dto != null && dto.status() != null) ? dto.status() : VerificationStatus.VERIFIED;
        return ResponseEntity.ok(analyticsService.verifyNgo(id, status, admin));
    }

    private boolean isAdmin(Authentication auth) {
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
