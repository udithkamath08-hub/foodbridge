package com.foodbridge.controller;

import com.foodbridge.dto.DeliveryDtos.CreateAssignmentRequest;
import com.foodbridge.dto.DeliveryDtos.DeliveryResponse;
import com.foodbridge.enums.Role;
import com.foodbridge.entity.User;
import com.foodbridge.service.AuthService;
import com.foodbridge.service.DeliveryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/assignments")
public class AssignmentController {

    private final DeliveryService deliveryService;
    private final AuthService authService;

    public AssignmentController(DeliveryService deliveryService, AuthService authService) {
        this.deliveryService = deliveryService;
        this.authService = authService;
    }

    @PostMapping
    public ResponseEntity<DeliveryResponse> createAssignment(
            @Valid @RequestBody CreateAssignmentRequest dto,
            Authentication auth
    ) {
        User actor = authService.getByEmail(auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(deliveryService.createAssignment(dto, actor));
    }

    @GetMapping
    public ResponseEntity<List<DeliveryResponse>> listAssignments(
            @RequestParam(required = false) String city,
            @RequestParam(required = false, defaultValue = "false") boolean mine,
            Authentication auth
    ) {
        User actor = authService.getByEmail(auth.getName());
        if (actor.getRole() == Role.ADMIN && !mine) {
            return ResponseEntity.ok(deliveryService.getAllTasks());
        }
        if (mine && actor.getRole() == Role.VOLUNTEER) {
            return ResponseEntity.ok(deliveryService.getVolunteerTasks(actor));
        }
        return ResponseEntity.ok(deliveryService.getOpenTasks(city));
    }

    @PutMapping("/{id}/accept")
    public ResponseEntity<DeliveryResponse> acceptAssignment(
            @PathVariable Long id,
            Authentication auth
    ) {
        User volunteer = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(deliveryService.acceptAssignment(id, volunteer));
    }
}

