package com.foodbridge.controller;

import com.foodbridge.dto.DashboardDtos.VolunteerLeaderboardEntry;
import com.foodbridge.dto.DeliveryDtos.*;
import com.foodbridge.entity.User;
import com.foodbridge.service.AuthService;
import com.foodbridge.service.DeliveryService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/deliveries")
public class DeliveryController {

    private final DeliveryService deliveryService;
    private final AuthService authService;
    private final com.foodbridge.service.ReadCacheService readCacheService;

    public DeliveryController(
            DeliveryService deliveryService,
            AuthService authService,
            com.foodbridge.service.ReadCacheService readCacheService
    ) {
        this.deliveryService = deliveryService;
        this.authService = authService;
        this.readCacheService = readCacheService;
    }

    @GetMapping("/open")
    public ResponseEntity<List<DeliveryResponse>> openTasks(@RequestParam(required = false) String city) {
        return ResponseEntity.ok(deliveryService.getOpenTasks(city));
    }

    @GetMapping("/my")
    public ResponseEntity<List<DeliveryResponse>> myTasks(Authentication auth) {
        User volunteer = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(deliveryService.getVolunteerTasks(volunteer));
    }

    @GetMapping("/my/optimized-route")
    public ResponseEntity<OptimizedRouteResponse> myOptimizedRoute(
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            Authentication auth
    ) {
        User volunteer = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(deliveryService.getOptimizedVolunteerRoute(volunteer, lat, lng));
    }

    @GetMapping("/by-request/{requestId}")
    public ResponseEntity<DeliveryResponse> getByRequestId(@PathVariable Long requestId, Authentication auth) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(deliveryService.getByRequestId(requestId, actor));
    }

    @PutMapping("/{id}/location")
    public ResponseEntity<DeliveryResponse> updateLiveLocation(
            @PathVariable Long id,
            @Valid @RequestBody UpdateLocationRequest dto,
            Authentication auth
    ) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(deliveryService.updateLiveLocation(id, actor, dto));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DeliveryResponse> getById(@PathVariable Long id, Authentication auth) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(deliveryService.getById(id, actor));
    }

    @PostMapping("/{id}/claim")
    public ResponseEntity<DeliveryResponse> claim(@PathVariable Long id, Authentication auth) {
        User volunteer = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(deliveryService.acceptAssignment(id, volunteer));
    }

    @PostMapping("/{id}/auto-assign")
    public ResponseEntity<DeliveryResponse> autoAssign(@PathVariable Long id, Authentication auth) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(deliveryService.assignVolunteer(id, null, actor));
    }

    @PutMapping("/{id}/pickup")
    public ResponseEntity<DeliveryResponse> markPickup(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) UpdateDeliveryStatusRequest dto,
            Authentication auth
    ) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(deliveryService.markPickup(id, actor, dto));
    }

    @PutMapping("/{id}/confirm")
    public ResponseEntity<DeliveryResponse> confirmDelivery(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) UpdateDeliveryStatusRequest dto,
            Authentication auth
    ) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(deliveryService.confirmDelivery(id, actor, dto));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<DeliveryResponse> updateStatus(
            @PathVariable Long id,
            Authentication auth,
            @Valid @RequestBody UpdateDeliveryStatusRequest dto
    ) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(deliveryService.updateStatus(id, actor, dto));
    }

    @GetMapping("/leaderboard")
    public ResponseEntity<List<VolunteerLeaderboardEntry>> leaderboard() {
        return ResponseEntity.ok(readCacheService.getOrLoad("deliveries:leaderboard", deliveryService::getLeaderboard));
    }
}
