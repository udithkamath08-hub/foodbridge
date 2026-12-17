package com.foodbridge.dto;

import com.foodbridge.enums.*;

import com.foodbridge.entity.*;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class DeliveryDtos {

    public record CreateAssignmentRequest(
            Long requestId,
            Long volunteerId, // null => auto-assign best available volunteer
            @Size(max = 500) String notes
    ) {}

    public record AssignVolunteerRequest(
            Long volunteerId // null => automatic assignment of best available volunteer
    ) {}

    public record UpdateDeliveryStatusRequest(
            DeliveryStatus status,
            @Size(max = 20) String handoverCode,
            @Size(max = 512) String qrToken,
            @Size(max = 1000) String deliveryNotes
    ) {}

    public record DeliveryResponse(
            Long id, // Delivery ID (also used for /api/deliveries/{id})
            Long assignmentId, // VolunteerAssignment ID (used for /api/assignments/{id})
            Long requestId,
            Long listingId,
            String listingTitle,
            String listingCategory,
            String storageNotes,
            String allergens,
            Integer servings,
            LocalDateTime listingPreparedAt,
            LocalDateTime listingExpiresAt,
            String donorOrganization,
            String donorPhone,
            String ngoOrganization,
            String ngoPhone,
            Long volunteerId,
            Long volunteerUserId,
            String volunteerName,
            String volunteerPhone,
            AssignmentStatus assignmentStatus,
            DeliveryStatus status,
            String trackingStatus,
            String pickupAddress,
            String dropoffAddress,
            String city,
            Double pickupLatitude,
            Double pickupLongitude,
            Double dropoffLatitude,
            Double dropoffLongitude,
            Double estimatedDistanceKm,
            String deliveryNotes,
            String handoverCodeHint,
            String qrVerificationToken,
            String qrCodeUrl,
            LocalDateTime assignedAt,
            LocalDateTime pickedUpAt,
            LocalDateTime deliveredAt,
            LocalDateTime confirmedAt,
            LocalDateTime createdAt
    ) {
        public static DeliveryResponse from(Delivery d, boolean includeCode) {
            return from(d, includeCode, null, null, null, null);
        }

        public static DeliveryResponse from(
                Delivery d,
                boolean includeCode,
                Double pickupLat,
                Double pickupLng,
                Double dropoffLat,
                Double dropoffLng
        ) {
            VolunteerAssignment va = d.getAssignment();
            DonationRequest req = va.getRequest();
            FoodDonation donation = req.getDonation();
            Donor donor = donation.getDonor();
            NGO ngo = req.getNgo();
            Volunteer vol = va.getVolunteer();
            String qrToken = d.getQrVerificationToken() != null
                    ? d.getQrVerificationToken()
                    : "FB-REQ-" + req.getId() + "-" + (req.getHandoverCode() != null ? req.getHandoverCode() : "0000");

            return new DeliveryResponse(
                    d.getId(),
                    va.getId(),
                    req.getId(),
                    donation.getId(),
                    donation.getTitle(),
                    donation.getCategory().name(),
                    donation.getStorageNotes(),
                    donation.getAllergens(),
                    req.getRequestedServings(),
                    donation.getPreparedAt(),
                    donation.getExpiresAt(),
                    donor.getOrganizationName(),
                    donor.getUser().getPhone(),
                    ngo.getOrganizationName(),
                    ngo.getUser().getPhone(),
                    vol != null ? vol.getId() : null,
                    vol != null ? vol.getUser().getId() : null,
                    vol != null ? vol.getUser().getFullName() : null,
                    vol != null ? vol.getUser().getPhone() : null,
                    va.getStatus(),
                    d.getStatus(),
                    RequestDtos.FoodRequestResponse.mapTrackingStatus(req.getStatus()),
                    d.getPickupAddress(),
                    d.getDropoffAddress(),
                    d.getCity(),
                    pickupLat != null ? pickupLat : donation.getLatitude(),
                    pickupLng != null ? pickupLng : donation.getLongitude(),
                    dropoffLat,
                    dropoffLng,
                    d.getEstimatedDistanceKm(),
                    d.getDeliveryNotes(),
                    includeCode ? req.getHandoverCode() : null,
                    includeCode ? qrToken : null,
                    includeCode ? "/api/qr/request/" + req.getId() : null,
                    va.getAssignedAt(),
                    d.getPickedUpAt(),
                    d.getDeliveredAt(),
                    d.getConfirmedAt(),
                    d.getCreatedAt()
            );
        }
    }
}

