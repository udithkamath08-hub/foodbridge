package com.foodbridge.controller;

import com.foodbridge.dto.AuthDtos.UserSummary;
import com.foodbridge.dto.AuthDtos.VerificationDecisionRequest;
import com.foodbridge.dto.ComplaintDtos.ComplaintResponse;
import com.foodbridge.dto.ComplaintDtos.ResolveComplaintRequest;
import com.foodbridge.dto.DashboardDtos.ActivityLogDto;
import com.foodbridge.dto.DashboardDtos.PlatformStats;
import com.foodbridge.dto.DeliveryDtos.AssignVolunteerRequest;
import com.foodbridge.dto.DeliveryDtos.DeliveryResponse;
import com.foodbridge.dto.FoodListingDtos.ListingResponse;
import com.foodbridge.dto.RequestDtos.FoodRequestResponse;
import com.foodbridge.entity.User;
import com.foodbridge.service.*;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AnalyticsService analyticsService;
    private final FoodListingService listingService;
    private final FoodRequestService requestService;
    private final DeliveryService deliveryService;
    private final ComplaintService complaintService;
    private final NotificationService notificationService;
    private final AuthService authService;
    private final ReadCacheService readCacheService;

    public AdminController(
            AnalyticsService analyticsService,
            FoodListingService listingService,
            FoodRequestService requestService,
            DeliveryService deliveryService,
            ComplaintService complaintService,
            NotificationService notificationService,
            AuthService authService,
            ReadCacheService readCacheService
    ) {
        this.analyticsService = analyticsService;
        this.listingService = listingService;
        this.requestService = requestService;
        this.deliveryService = deliveryService;
        this.complaintService = complaintService;
        this.notificationService = notificationService;
        this.authService = authService;
        this.readCacheService = readCacheService;
    }

    @GetMapping("/stats")
    public ResponseEntity<PlatformStats> stats() {
        return ResponseEntity.ok(analyticsService.getPlatformStats());
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserSummary>> users() {
        return ResponseEntity.ok(readCacheService.getOrLoad("admin:users", analyticsService::getAllUsers));
    }

    @PatchMapping("/users/{id}/verification")
    public ResponseEntity<UserSummary> setVerification(
            @PathVariable Long id,
            @Valid @RequestBody VerificationDecisionRequest dto,
            Authentication auth
    ) {
        User admin = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(analyticsService.updateUserVerificationStatus(id, dto.status(), admin));
    }

    @PatchMapping("/users/{id}/status")
    public ResponseEntity<UserSummary> toggleActive(@PathVariable Long id, Authentication auth) {
        User admin = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(analyticsService.toggleActiveUser(id, admin));
    }

    @GetMapping("/listings")
    public ResponseEntity<List<ListingResponse>> allListings() {
        return ResponseEntity.ok(readCacheService.getOrLoad("admin:listings",
                () -> listingService.browseAvailable(null, null, null, null, true)));
    }

    @GetMapping("/requests")
    public ResponseEntity<List<FoodRequestResponse>> allRequests() {
        return ResponseEntity.ok(readCacheService.getOrLoad("admin:requests", requestService::getAllRequests));
    }

    @GetMapping("/deliveries")
    public ResponseEntity<List<DeliveryResponse>> allDeliveries() {
        return ResponseEntity.ok(readCacheService.getOrLoad("admin:deliveries", deliveryService::getAllTasks));
    }

    @PostMapping("/deliveries/{id}/assign")
    public ResponseEntity<DeliveryResponse> assignVolunteer(
            @PathVariable Long id,
            @RequestBody(required = false) AssignVolunteerRequest dto,
            Authentication auth
    ) {
        User admin = authService.getByEmail(auth.getName());
        Long volId = dto != null ? dto.volunteerId() : null;
        return ResponseEntity.ok(deliveryService.assignVolunteer(id, volId, admin));
    }

    @GetMapping("/complaints")
    public ResponseEntity<List<ComplaintResponse>> allComplaints() {
        return ResponseEntity.ok(readCacheService.getOrLoad("admin:complaints", complaintService::getAllComplaints));
    }

    @PatchMapping("/complaints/{id}")
    public ResponseEntity<ComplaintResponse> resolveComplaint(
            @PathVariable Long id,
            @Valid @RequestBody ResolveComplaintRequest dto,
            Authentication auth
    ) {
        User admin = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(complaintService.resolve(id, admin, dto));
    }

    @GetMapping("/activity")
    public ResponseEntity<List<ActivityLogDto>> activity() {
        return ResponseEntity.ok(readCacheService.getOrLoad("admin:activity", notificationService::getRecentActivity));
    }
}
