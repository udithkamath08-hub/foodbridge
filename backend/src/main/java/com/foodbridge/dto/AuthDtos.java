package com.foodbridge.dto;

import com.foodbridge.enums.*;

import com.foodbridge.entity.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class AuthDtos {

    public record RegisterRequest(
            @NotBlank(message = "Full name is required") @Size(max = 120) String fullName,
            @NotBlank(message = "Email is required") @Email(message = "Valid email is required") @Size(max = 160) String email,
            @NotBlank(message = "Password is required") @Size(min = 6, max = 128, message = "Password must be 6-128 characters") String password,
            @NotNull(message = "Role is required") Role role,
            @Size(max = 160) String organizationName,
            @Size(max = 100) String organizationType,
            @Size(max = 80) String registrationNumber,
            @Size(max = 1000) String verificationDetails,
            @Size(max = 300) String preferredCategories,
            @jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(100000) Integer dailyCapacityServings,
            @Size(max = 80) String vehicleType,
            @Size(max = 40) String phone,
            @Size(max = 300) String address,
            @Size(max = 100) String city
    ) {}

    public record LoginRequest(
            @NotBlank(message = "Email is required") @Email @Size(max = 160) String email,
            @NotBlank(message = "Password is required") @Size(max = 128) String password
    ) {}

    public record UpdateProfileRequest(
            @Size(max = 120) String fullName,
            @Size(max = 160) String organizationName,
            @Size(max = 100) String organizationType,
            @Size(max = 80) String registrationNumber,
            @Size(max = 1000) String verificationDetails,
            AvailabilityStatus availabilityStatus,
            @Size(max = 300) String preferredCategories,
            @jakarta.validation.constraints.Min(1) @jakarta.validation.constraints.Max(100000) Integer dailyCapacityServings,
            Boolean acceptingDonations,
            @Size(max = 80) String vehicleType,
            @Size(max = 40) String phone,
            @Size(max = 300) String address,
            @Size(max = 100) String city
    ) {}

    public record VerificationDecisionRequest(
            @NotNull VerificationStatus status
    ) {}

    public record SendOtpRequest(
            @NotBlank(message = "Channel is required (EMAIL or SMS)") @Size(max = 16) String channel
    ) {}

    public record VerifyOtpRequest(
            @NotBlank(message = "Channel is required (EMAIL or SMS)") @Size(max = 16) String channel,
            @NotBlank(message = "6-digit verification code is required") @Size(min = 6, max = 6) String code
    ) {}

    public record NgoSummary(
            Long id,
            Long userId,
            String fullName,
            String email,
            String organizationName,
            String organizationType,
            String registrationNumber,
            String verificationDetails,
            VerificationStatus verificationStatus,
            String preferredCategories,
            Integer dailyCapacityServings,
            boolean acceptingDonations,
            String phone,
            String address,
            String city,
            boolean verified,
            boolean active,
            LocalDateTime createdAt
    ) {
        public static NgoSummary from(NGO ngo) {
            User u = ngo.getUser();
            return new NgoSummary(
                    ngo.getId(), u.getId(), u.getFullName(), u.getEmail(),
                    ngo.getOrganizationName(), ngo.getOrganizationType(),
                    ngo.getRegistrationNumber(), ngo.getVerificationDetails(),
                    ngo.getVerificationStatus(), ngo.getPreferredCategories(),
                    ngo.getDailyCapacityServings(), ngo.isAcceptingDonations(),
                    u.getPhone(), u.getAddress(), u.getCity(),
                    ngo.isVerified(), u.isActive(), ngo.getCreatedAt()
            );
        }

        /** Redacts private NGO contact and registration documents for non-admin callers. */
        public NgoSummary publicView() {
            return new NgoSummary(
                    id, userId, null, null,
                    organizationName, organizationType,
                    null, null,
                    verificationStatus, preferredCategories,
                    dailyCapacityServings, acceptingDonations,
                    null, null, city,
                    verified, active, createdAt
            );
        }
    }

    public record UserSummary(
            Long id,
            Long profileId,
            String fullName,
            String email,
            Role role,
            String organizationName,
            String organizationType,
            String registrationNumber,
            String verificationDetails,
            VerificationStatus verificationStatus,
            AvailabilityStatus availabilityStatus,
            String preferredCategories,
            Integer dailyCapacityServings,
            boolean acceptingDonations,
            String vehicleType,
            String phone,
            String address,
            String city,
            boolean verified,
            boolean emailVerified,
            boolean phoneVerified,
            boolean active,
            LocalDateTime createdAt
    ) {
        public static UserSummary from(User user, Donor donor, NGO ngo, Volunteer volunteer) {
            Long profileId = null;
            String orgName = user.getFullName();
            String orgType = user.getRole().name();
            String regNo = null;
            String verDetails = null;
            VerificationStatus verStatus = VerificationStatus.VERIFIED;
            AvailabilityStatus avail = AvailabilityStatus.AVAILABLE;
            String prefs = null;
            Integer cap = null;
            boolean accepting = true;
            String vehicle = null;

            if (donor != null) {
                profileId = donor.getId();
                orgName = donor.getOrganizationName();
                orgType = donor.getDonorType();
                regNo = donor.getFssaiNumber();
                verDetails = donor.getBio();
                verStatus = donor.getVerificationStatus();
            } else if (ngo != null) {
                profileId = ngo.getId();
                orgName = ngo.getOrganizationName();
                orgType = ngo.getOrganizationType();
                regNo = ngo.getRegistrationNumber();
                verDetails = ngo.getVerificationDetails();
                verStatus = ngo.getVerificationStatus();
                prefs = ngo.getPreferredCategories();
                cap = ngo.getDailyCapacityServings();
                accepting = ngo.isAcceptingDonations();
            } else if (volunteer != null) {
                profileId = volunteer.getId();
                orgName = user.getFullName();
                orgType = "Volunteer Courier";
                regNo = volunteer.getLicenseNumber();
                verStatus = volunteer.getVerificationStatus();
                avail = volunteer.getAvailabilityStatus();
                vehicle = volunteer.getVehicleType();
            } else if (user.getRole() == Role.ADMIN) {
                orgName = "FoodBridge HQ";
                orgType = "Platform Administration";
            }

            return new UserSummary(
                    user.getId(), profileId, user.getFullName(), user.getEmail(), user.getRole(),
                    orgName, orgType, regNo, verDetails, verStatus, avail, prefs, cap, accepting,
                    vehicle, user.getPhone(), user.getAddress(), user.getCity(),
                    verStatus == VerificationStatus.VERIFIED, user.isEmailVerified(), user.isPhoneVerified(),
                    user.isActive(), user.getCreatedAt()
            );
        }
    }

    public record AuthResponse(
            String token,
            UserSummary user
    ) {}
}

