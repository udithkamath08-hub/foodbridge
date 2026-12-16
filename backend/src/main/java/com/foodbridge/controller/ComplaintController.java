package com.foodbridge.controller;

import com.foodbridge.dto.ComplaintDtos.*;
import com.foodbridge.entity.User;
import com.foodbridge.service.AuthService;
import com.foodbridge.service.ComplaintService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/complaints")
public class ComplaintController {

    private final ComplaintService complaintService;
    private final AuthService authService;

    public ComplaintController(ComplaintService complaintService, AuthService authService) {
        this.complaintService = complaintService;
        this.authService = authService;
    }

    @PostMapping
    public ResponseEntity<ComplaintResponse> submit(
            Authentication auth,
            @Valid @RequestBody CreateComplaintRequest dto
    ) {
        User user = authService.getByEmail(auth.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(complaintService.submit(user, dto));
    }

    @GetMapping("/my")
    public ResponseEntity<List<ComplaintResponse>> myComplaints(Authentication auth) {
        User user = authService.getByEmail(auth.getName());
        return ResponseEntity.ok(complaintService.getMyComplaints(user.getId()));
    }
}
