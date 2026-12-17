package com.foodbridge.controller;

import com.foodbridge.enums.*;

import com.foodbridge.dto.FoodListingDtos.ListingResponse;
import com.foodbridge.dto.RequestDtos.FoodRequestResponse;
import com.foodbridge.dto.DeliveryDtos.DeliveryResponse;
import com.foodbridge.entity.*;
import com.foodbridge.service.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final AuthService authService;
    private final FoodListingService listingService;
    private final FoodRequestService requestService;
    private final DeliveryService deliveryService;
    private final AnalyticsService analyticsService;
    private final NotificationService notificationService;
    private final ReadCacheService readCacheService;

    public DashboardController(
            AuthService authService,
            FoodListingService listingService,
            FoodRequestService requestService,
            DeliveryService deliveryService,
            AnalyticsService analyticsService,
            NotificationService notificationService,
            ReadCacheService readCacheService
    ) {
        this.authService = authService;
        this.listingService = listingService;
        this.requestService = requestService;
        this.deliveryService = deliveryService;
        this.analyticsService = analyticsService;
        this.notificationService = notificationService;
        this.readCacheService = readCacheService;
    }

    @GetMapping("/donor")
    @PreAuthorize("hasAnyRole('DONOR','ADMIN')")
    public ResponseEntity<Map<String, Object>> donorDashboard(Authentication auth) {
        User user = authService.getByEmail(auth.getName());
        List<ListingResponse> donations = user.getRole() == Role.ADMIN
                ? listingService.browseAvailable(null, null, null, null, true)
                : listingService.getDonorListings(user);
        List<FoodRequestResponse> incoming = user.getRole() == Role.ADMIN
                ? requestService.getAllRequests()
                : requestService.getDonorIncomingRequests(user);

        long servingsShared = donations.stream().mapToLong(d -> d.totalServings() - d.remainingServings()).sum();
        long activeDonations = donations.stream().filter(d -> d.status() == ListingStatus.AVAILABLE || d.status() == ListingStatus.PARTIALLY_CLAIMED).count();
        long pendingRequests = incoming.stream().filter(r -> r.status() == RequestStatus.PENDING).count();
        long completedHandovers = incoming.stream().filter(r -> r.status() == RequestStatus.DELIVERED || r.status() == RequestStatus.COMPLETED).count();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("profile", authService.toUserSummary(user));
        payload.put("servingsShared", servingsShared);
        payload.put("activeDonations", activeDonations);
        payload.put("totalDonations", donations.size());
        payload.put("pendingRequests", pendingRequests);
        payload.put("completedHandovers", completedHandovers);
        payload.put("recentDonations", donations.stream().limit(5).toList());
        payload.put("incomingRequests", incoming);
        return ResponseEntity.ok(payload);
    }

    @GetMapping("/ngo")
    @PreAuthorize("hasAnyRole('NGO','ADMIN')")
    public ResponseEntity<Map<String, Object>> ngoDashboard(Authentication auth) {
        User user = authService.getByEmail(auth.getName());
        List<FoodRequestResponse> requests = user.getRole() == Role.ADMIN
                ? requestService.getAllRequests()
                : requestService.getNgoRequests(user);
        List<ListingResponse> nearby = listingService.browseAvailable(null, null, null, user.getCity(), false);

        long servingsSecured = requests.stream()
                .filter(r -> r.status() != RequestStatus.REJECTED && r.status() != RequestStatus.CANCELLED)
                .mapToLong(FoodRequestResponse::requestedServings).sum();
        long activeRequests = requests.stream()
                .filter(r -> List.of(RequestStatus.PENDING, RequestStatus.APPROVED, RequestStatus.VOLUNTEER_ASSIGNED, RequestStatus.PICKED_UP).contains(r.status()))
                .count();
        long completedDeliveries = requests.stream()
                .filter(r -> r.status() == RequestStatus.DELIVERED || r.status() == RequestStatus.COMPLETED)
                .count();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("profile", authService.toUserSummary(user));
        payload.put("servingsSecured", servingsSecured);
        payload.put("activeRequests", activeRequests);
        payload.put("completedDeliveries", completedDeliveries);
        payload.put("nearbyDonations", nearby.stream().limit(6).toList());
        payload.put("requests", requests);
        return ResponseEntity.ok(payload);
    }

    @GetMapping("/volunteer")
    @PreAuthorize("hasAnyRole('VOLUNTEER','ADMIN')")
    public ResponseEntity<Map<String, Object>> volunteerDashboard(Authentication auth) {
        User user = authService.getByEmail(auth.getName());
        List<DeliveryResponse> open = deliveryService.getOpenTasks(null);
        List<DeliveryResponse> mine = user.getRole() == Role.ADMIN
                ? deliveryService.getAllTasks()
                : deliveryService.getVolunteerTasks(user);

        long activeRuns = mine.stream().filter(d -> d.status() != DeliveryStatus.DELIVERED && d.status() != DeliveryStatus.CANCELLED).count();
        long completedDeliveries = mine.stream().filter(d -> d.status() == DeliveryStatus.DELIVERED).count();
        long mealsDelivered = mine.stream().filter(d -> d.status() == DeliveryStatus.DELIVERED).mapToLong(DeliveryResponse::servings).sum();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("profile", authService.toUserSummary(user));
        payload.put("openAssignmentsCount", open.size());
        payload.put("activeRuns", activeRuns);
        payload.put("completedDeliveries", completedDeliveries);
        payload.put("mealsDelivered", mealsDelivered);
        payload.put("openAssignments", open);
        payload.put("myAssignments", mine);
        payload.put("leaderboard", deliveryService.getLeaderboard());
        return ResponseEntity.ok(payload);
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> adminDashboard() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("stats", analyticsService.getPlatformStats());
        payload.put("recentActivity", readCacheService.getOrLoad("admin:activity", notificationService::getRecentActivity));
        return ResponseEntity.ok(payload);
    }
}

