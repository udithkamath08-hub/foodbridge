package com.foodbridge.dto;

import com.foodbridge.enums.*;

import com.foodbridge.entity.*;
import jakarta.validation.constraints.*;

import java.time.LocalDateTime;

public class FoodListingDtos {

    public record CreateListingRequest(
            @NotBlank(message = "Food name/title is required") @Size(max = 160) String title,
            @NotBlank(message = "Description is required") @Size(max = 1500) String description,
            @NotNull(message = "Category is required") FoodCategory category,
            @NotNull(message = "Dietary type is required") DietaryType dietaryType,
            String ingredients,
            String allergens,
            @NotNull(message = "Servings count is required") @Min(1) @Max(5000) Integer totalServings,
            @NotNull(message = "Estimated weight (kg) is required") @DecimalMin("0.2") Double estimatedWeightKg,
            String quantityLabel,
            @NotBlank(message = "Pickup location is required") String pickupAddress,
            @NotBlank(message = "City is required") String city,
            Double latitude,
            Double longitude,
            String pickupWindow,
            String storageNotes,
            String imageUrl,
            LocalDateTime preparedAt,
            @NotNull(message = "Safe consumption deadline is required") LocalDateTime expiresAt
    ) {}

    public record UpdateListingRequest(
            @Size(max = 160) String title,
            @Size(max = 1500) String description,
            FoodCategory category,
            DietaryType dietaryType,
            @Size(max = 1000) String ingredients,
            @Size(max = 500) String allergens,
            @Min(1) @Max(5000) Integer totalServings,
            @DecimalMin("0.2") Double estimatedWeightKg,
            @Size(max = 120) String quantityLabel,
            @Size(max = 300) String pickupAddress,
            @Size(max = 100) String city,
            Double latitude,
            Double longitude,
            @Size(max = 120) String pickupWindow,
            @Size(max = 500) String storageNotes,
            @Size(max = 500) String imageUrl,
            LocalDateTime preparedAt,
            LocalDateTime expiresAt,
            ListingStatus status
    ) {}

    public record ListingResponse(
            Long id,
            Long donorId,
            Long donorUserId,
            String donorName,
            String donorOrganization,
            String donorOrgType,
            String donorPhone,
            boolean donorVerified,
            String title,
            String description,
            FoodCategory category,
            DietaryType dietaryType,
            String ingredients,
            String allergens,
            Integer totalServings,
            Integer remainingServings,
            Double estimatedWeightKg,
            String quantityLabel,
            String pickupAddress,
            String city,
            Double latitude,
            Double longitude,
            String pickupWindow,
            String storageNotes,
            String imageUrl,
            LocalDateTime preparedAt,
            LocalDateTime expiresAt,
            ListingStatus status,
            String qrCodeUrl,
            LocalDateTime createdAt
    ) {
        public static ListingResponse from(FoodDonation f) {
            Donor donor = f.getDonor();
            User u = donor.getUser();
            return new ListingResponse(
                    f.getId(),
                    donor.getId(),
                    u.getId(),
                    u.getFullName(),
                    donor.getOrganizationName(),
                    donor.getDonorType(),
                    u.getPhone(),
                    donor.isVerified(),
                    f.getTitle(),
                    f.getDescription(),
                    f.getCategory(),
                    f.getDietaryType(),
                    f.getIngredients(),
                    f.getAllergens(),
                    f.getTotalServings(),
                    f.getRemainingServings(),
                    f.getEstimatedWeightKg(),
                    f.getQuantityLabel(),
                    f.getPickupAddress(),
                    f.getCity(),
                    f.getLatitude(),
                    f.getLongitude(),
                    f.getPickupWindow(),
                    f.getStorageNotes(),
                    f.getImageUrl(),
                    f.getPreparedAt(),
                    f.getExpiresAt(),
                    f.getStatus(),
                    "/api/qr/listing/" + f.getId(),
                    f.getCreatedAt()
            );
        }
    }
}

