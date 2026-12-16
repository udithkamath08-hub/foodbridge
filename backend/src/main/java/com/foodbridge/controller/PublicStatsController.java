package com.foodbridge.controller;

import com.foodbridge.dto.DashboardDtos.PlatformStats;
import com.foodbridge.entity.ContactMessage;
import com.foodbridge.repository.ContactMessageRepository;
import com.foodbridge.service.AnalyticsService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class PublicStatsController {

    private final AnalyticsService analyticsService;
    private final ContactMessageRepository contactRepository;
    private final boolean seedEnabled;

    public PublicStatsController(
            AnalyticsService analyticsService,
            ContactMessageRepository contactRepository,
            @Value("${foodbridge.seed.enabled:false}") boolean seedEnabled
    ) {
        this.analyticsService = analyticsService;
        this.contactRepository = contactRepository;
        this.seedEnabled = seedEnabled;
    }

    public record ContactFormRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Email @Size(max = 160) String email,
            @NotBlank @Size(max = 160) String subject,
            @NotBlank @Size(max = 1500) String message
    ) {}

    public record DemoAccount(String label, String organization, String email, String password) {}

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP"));
    }

    @GetMapping("/stats")
    public ResponseEntity<PlatformStats> stats() {
        return ResponseEntity.ok(analyticsService.getPlatformStats());
    }

    /**
     * Development-only convenience: returns the seeded sample logins ONLY when
     * foodbridge.seed.enabled=true. In production the list is always empty, so no
     * credentials are ever shipped to browsers.
     */
    @GetMapping("/demo-accounts")
    public ResponseEntity<List<DemoAccount>> demoAccounts() {
        if (!seedEnabled) {
            return ResponseEntity.ok(List.of());
        }
        return ResponseEntity.ok(List.of(
                new DemoAccount("Donor", "Saffron Courtyard", "donor@foodbridge.org", "Donor@123"),
                new DemoAccount("NGO", "HopeHarvest Kitchen", "ngo@foodbridge.org", "Ngo@123"),
                new DemoAccount("Volunteer", "Aarav Menon", "volunteer@foodbridge.org", "Volunteer@123"),
                new DemoAccount("Admin", "FoodBridge HQ", "admin@foodbridge.org", "Admin@123")
        ));
    }

    @PostMapping("/contact")
    public ResponseEntity<Map<String, Object>> submitContact(@Valid @RequestBody ContactFormRequest dto) {
        ContactMessage m = new ContactMessage();
        m.setName(dto.name().trim());
        m.setEmail(dto.email().trim());
        m.setSubject(dto.subject().trim());
        m.setMessage(dto.message().trim());
        ContactMessage saved = contactRepository.save(m);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "id", saved.getId(),
                "message", "Thank you for contacting FoodBridge! Our team will respond shortly."
        ));
    }
}
