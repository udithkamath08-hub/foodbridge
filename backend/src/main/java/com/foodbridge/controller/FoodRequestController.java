package com.foodbridge.controller;

import com.foodbridge.dto.RequestDtos.*;
import com.foodbridge.enums.Role;
import com.foodbridge.entity.User;
import com.foodbridge.service.AuthService;
import com.foodbridge.service.FoodRequestService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/requests")
public class FoodRequestController {

    private final FoodRequestService requestService;
    private final AuthService authService;

    public FoodRequestController(FoodRequestService requestService, AuthService authService) {
        this.requestService = requestService;
        this.authService = authService;
    }

    @PostMapping
    public ResponseEntity<FoodRequestResponse> create(
            Authentication auth,
            @Valid @RequestBody CreateFoodRequest dto
    ) {
        User ngo = authService.getByEmail(auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(requestService.createRequest(ngo, dto));
    }

    @GetMapping
    public ResponseEntity<List<FoodRequestResponse>> listByRole(Authentication auth) {
        User user = authService.getByEmail(auth.getName());
        if (user.getRole() == Role.ADMIN) return ResponseEntity.ok(requestService.getAllRequests());
        if (user.getRole() == Role.DONOR) return ResponseEntity.ok(requestService.getDonorIncomingRequests(user));
        if (user.getRole() == Role.NGO) return ResponseEntity.ok(requestService.getNgoRequests(user));
        return ResponseEntity.ok(List.of());
    }

    @GetMapping("/my")
    public ResponseEntity<List<FoodRequestResponse>> myRequests(Authentication auth) {
        User ngo = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(requestService.getNgoRequests(ngo));
    }

    @GetMapping("/incoming")
    public ResponseEntity<List<FoodRequestResponse>> incomingRequests(Authentication auth) {
        User donor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(requestService.getDonorIncomingRequests(donor));
    }

    @PutMapping("/{id}/accept")
    public ResponseEntity<FoodRequestResponse> accept(@PathVariable Long id, Authentication auth) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(requestService.approveRequest(id, actor));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<FoodRequestResponse> approveAlias(@PathVariable Long id, Authentication auth) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(requestService.approveRequest(id, actor));
    }

    @PutMapping("/{id}/reject")
    public ResponseEntity<FoodRequestResponse> rejectPut(@PathVariable Long id, Authentication auth) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(requestService.rejectRequest(id, actor));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<FoodRequestResponse> rejectPostAlias(@PathVariable Long id, Authentication auth) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(requestService.rejectRequest(id, actor));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<FoodRequestResponse> cancel(@PathVariable Long id, Authentication auth) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(requestService.cancelRequest(id, actor));
    }

    @PostMapping("/{id}/confirm-receipt")
    public ResponseEntity<FoodRequestResponse> confirmReceipt(@PathVariable Long id, Authentication auth) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(requestService.confirmReceipt(id, actor));
    }

    @PostMapping("/{id}/feedback")
    public ResponseEntity<FoodRequestResponse> feedback(
            @PathVariable Long id,
            Authentication auth,
            @Valid @RequestBody FeedbackRequest dto
    ) {
        User ngo = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(requestService.submitFeedback(id, ngo, dto));
    }
}

