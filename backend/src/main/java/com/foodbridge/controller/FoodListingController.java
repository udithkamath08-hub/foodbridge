package com.foodbridge.controller;

import com.foodbridge.dto.DashboardDtos.NgoMatchDto;
import com.foodbridge.dto.FoodListingDtos.*;
import com.foodbridge.dto.RequestDtos.FoodRequestResponse;
import com.foodbridge.entity.User;
import com.foodbridge.enums.DietaryType;
import com.foodbridge.enums.FoodCategory;
import com.foodbridge.enums.Role;
import com.foodbridge.service.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/donations", "/api/listings"})
public class FoodListingController {

    private final FoodListingService listingService;
    private final FoodRequestService requestService;
    private final SmartMatchingService smartMatchingService;
    private final AuthService authService;

    public FoodListingController(
            FoodListingService listingService,
            FoodRequestService requestService,
            SmartMatchingService smartMatchingService,
            AuthService authService
    ) {
        this.listingService = listingService;
        this.requestService = requestService;
        this.smartMatchingService = smartMatchingService;
        this.authService = authService;
    }

    @GetMapping
    public ResponseEntity<List<ListingResponse>> browse(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) FoodCategory category,
            @RequestParam(required = false) DietaryType dietaryType,
            @RequestParam(required = false) String city,
            @RequestParam(defaultValue = "false") boolean includeAll
    ) {
        return ResponseEntity.ok(listingService.browseAvailable(q, category, dietaryType, city, includeAll));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ListingResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(listingService.getById(id));
    }

    @GetMapping("/{id}/matches")
    public ResponseEntity<List<NgoMatchDto>> smartMatches(@PathVariable Long id) {
        return ResponseEntity.ok(smartMatchingService.matchNgosForListing(id));
    }

    @GetMapping("/{id}/requests")
    public ResponseEntity<List<FoodRequestResponse>> listingDistribution(
            @PathVariable Long id,
            Authentication auth
    ) {
        User actor = auth != null ? authService.getByEmail(auth.getName()) : null;
        ListingResponse listing = listingService.getById(id);
        boolean isPrivilegedViewer = actor != null && (actor.getRole() == Role.ADMIN
                || (listing.donorUserId() != null && listing.donorUserId().equals(actor.getId())));

        List<FoodRequestResponse> items = requestService.getRequestsForDonation(id).stream()
                .map(r -> {
                    if (isPrivilegedViewer) return r;
                    if (actor != null && actor.getRole() == Role.NGO && r.ngoId() != null) {
                        var summary = authService.toUserSummary(actor);
                        if (r.ngoId().equals(summary.profileId())) return r;
                    }
                    return r.publicSummary();
                })
                .toList();
        return ResponseEntity.ok(items);
    }

    @GetMapping("/my")
    public ResponseEntity<List<ListingResponse>> myListings(Authentication auth) {
        User donor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(listingService.getDonorListings(donor));
    }

    @PostMapping
    public ResponseEntity<ListingResponse> create(
            Authentication auth,
            @Valid @RequestBody CreateListingRequest request
    ) {
        User donor = authService.getByEmail(auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(listingService.createListing(donor, request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ListingResponse> update(
            @PathVariable Long id,
            Authentication auth,
            @Valid @RequestBody UpdateListingRequest request
    ) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(listingService.updateListing(id, actor, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ListingResponse> delete(@PathVariable Long id, Authentication auth) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(listingService.cancelListing(id, actor));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ListingResponse> cancel(@PathVariable Long id, Authentication auth) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(listingService.cancelListing(id, actor));
    }
}

