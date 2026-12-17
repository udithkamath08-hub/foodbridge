package com.foodbridge.controller;

import com.foodbridge.dto.DashboardDtos.PlatformStats;
import com.foodbridge.entity.ContactMessage;
import com.foodbridge.enums.FoodCategory;
import com.foodbridge.repository.ContactMessageRepository;
import com.foodbridge.service.AnalyticsService;
import com.foodbridge.service.FoodScienceDatasetService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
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
    private final FoodScienceDatasetService datasetService;
    private final boolean seedEnabled;

    public PublicStatsController(
            AnalyticsService analyticsService,
            ContactMessageRepository contactRepository,
            FoodScienceDatasetService datasetService,
            @Value("${foodbridge.seed.enabled:false}") boolean seedEnabled
    ) {
        this.analyticsService = analyticsService;
        this.contactRepository = contactRepository;
        this.datasetService = datasetService;
        this.seedEnabled = seedEnabled;
    }

    public record ContactFormRequest(
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Email @Size(max = 160) String email,
            @NotBlank @Size(max = 160) String subject,
            @NotBlank @Size(max = 1500) String message
    ) {}

    public record FoodAnalyzeRequest(
            FoodCategory category,
            @DecimalMin("0.1") Double weightKg,
            @Size(max = 1000) String ingredients
    ) {}

    public record DemoAccount(String label, String organization, String email, String password) {}

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of("status", "UP"));
    }

    @GetMapping("/datasets/food-safety")
    public ResponseEntity<List<FoodScienceDatasetService.CategoryProfile>> foodSafetyDatasets() {
        return ResponseEntity.ok(datasetService.getAllProfiles());
    }

    @PostMapping("/datasets/analyze")
    public ResponseEntity<FoodScienceDatasetService.FoodAnalysisResult> analyzeFood(
            @Valid @RequestBody FoodAnalyzeRequest dto
    ) {
        FoodCategory cat = dto.category() != null ? dto.category() : FoodCategory.COOKED_MEALS;
        double weight = dto.weightKg() != null ? dto.weightKg() : 10.0;
        return ResponseEntity.ok(datasetService.analyzeFood(cat, weight, dto.ingredients()));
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
