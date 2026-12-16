package com.foodbridge.dto;

import com.foodbridge.enums.*;

import com.foodbridge.entity.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class RequestDtos {

    public record CreateFoodRequest(
            @NotNull(message = "Donation ID is required") Long listingId,
            @NotNull(message = "Requested servings is required") @Min(1) @Max(5000) Integer requestedServings,
            boolean needsVolunteer,
            @NotBlank(message = "Dropoff address is required") @Size(max = 300) String dropoffAddress,
            @Size(max = 100) String dropoffCity,
            @Size(max = 1000) String notes
    ) {}

    public record FeedbackRequest(
            @NotNull @Min(1) @Max(5) Integer rating,
            @Size(max = 1000) String feedback
    ) {}

    public record FoodRequestResponse(
            Long id,
            Long listingId,
            Long donationId,
            String listingTitle,
            String listingCategory,
            String listingImageUrl,
            String pickupAddress,
            String pickupCity,
            String pickupWindow,
            LocalDateTime listingExpiresAt,
            Long donorId,
            String donorOrganization,
            String donorPhone,
            Long ngoId,
            String ngoName,
            String ngoOrganization,
            String ngoPhone,
            boolean ngoVerified,
            Integer requestedServings,
            boolean needsVolunteer,
            String dropoffAddress,
            String dropoffCity,
            String notes,
            RequestStatus status,
            String trackingStatus,
            String handoverCode,
            String qrVerificationToken,
            String qrCodeUrl,
            Integer rating,
            String feedback,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public static String mapTrackingStatus(RequestStatus status) {
            if (status == null) return "AVAILABLE";
            return switch (status) {
                case PENDING -> "REQUESTED";
                case APPROVED -> "ACCEPTED";
                case VOLUNTEER_ASSIGNED -> "PICKUP_PENDING";
                case PICKED_UP -> "PICKED_UP";
                case DELIVERED -> "DELIVERED";
                case COMPLETED -> "COMPLETED";
                case REJECTED, CANCELLED -> "CANCELLED";
            };
        }

        public static FoodRequestResponse from(DonationRequest r) {
            FoodDonation d = r.getDonation();
            Donor donor = d.getDonor();
            NGO ngo = r.getNgo();
            String qrToken = "FB-REQ-" + r.getId() + "-" + (r.getHandoverCode() != null ? r.getHandoverCode() : "0000");
            return new FoodRequestResponse(
                    r.getId(),
                    d.getId(),
                    d.getId(),
                    d.getTitle(),
                    d.getCategory().name(),
                    d.getImageUrl(),
                    d.getPickupAddress(),
                    d.getCity(),
                    d.getPickupWindow(),
                    d.getExpiresAt(),
                    donor.getId(),
                    donor.getOrganizationName(),
                    donor.getUser().getPhone(),
                    ngo.getId(),
                    ngo.getUser().getFullName(),
                    ngo.getOrganizationName(),
                    ngo.getUser().getPhone(),
                    ngo.isVerified(),
                    r.getRequestedServings(),
                    r.isNeedsVolunteer(),
                    r.getDropoffAddress(),
                    r.getDropoffCity(),
                    r.getNotes(),
                    r.getStatus(),
                    mapTrackingStatus(r.getStatus()),
                    r.getHandoverCode(),
                    qrToken,
                    "/api/qr/request/" + r.getId(),
                    r.getRating(),
                    r.getFeedbackComment(),
                    r.getCreatedAt(),
                    r.getUpdatedAt()
            );
        }

        /** Strips handover secrets and private phone/address PII for public distribution views. */
        public FoodRequestResponse publicSummary() {
            return new FoodRequestResponse(
                    id, listingId, donationId, listingTitle, listingCategory, listingImageUrl,
                    pickupAddress, pickupCity, pickupWindow, listingExpiresAt,
                    donorId, donorOrganization, null,
                    ngoId, null, ngoOrganization, null, ngoVerified,
                    requestedServings, needsVolunteer, null, dropoffCity, null,
                    status, trackingStatus,
                    null, null, null,
                    rating, feedback, createdAt, updatedAt
            );
        }
    }
}

