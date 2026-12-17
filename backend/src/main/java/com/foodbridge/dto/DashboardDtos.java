package com.foodbridge.dto;

import java.time.LocalDateTime;
import java.util.List;

public class DashboardDtos {

    public record CategoryBreakdown(String category, long listings, long servings) {}

    public record TrendPoint(String day, long mealsRescued, long deliveries) {}

    public record NgoMatchDto(
            Long ngoId,
            String ngoOrganization,
            String city,
            String address,
            String phone,
            String preferredCategories,
            Integer dailyCapacityServings,
            boolean verified,
            boolean acceptingDonations,
            int matchScore,
            Double distanceKm,
            Double latitude,
            Double longitude,
            List<String> matchReasons
    ) {}

    public record PlatformStats(
            long totalMealsRescued,
            double totalFoodWeightKg,
            double co2PreventedKg,
            double waterSavedLiters,
            long activeListings,
            long totalListings,
            long completedDeliveries,
            long openDeliveries,
            long totalDonors,
            long totalNgos,
            long totalVolunteers,
            long activeVolunteers,
            long pendingRequests,
            long pendingNgoVerifications,
            long openComplaints,
            List<CategoryBreakdown> categoryBreakdown,
            List<TrendPoint> weeklyTrend
    ) {}

    public record NotificationDto(
            Long id,
            String title,
            String message,
            String type,
            boolean read,
            LocalDateTime createdAt
    ) {}

    public record ActivityLogDto(
            Long id,
            String actorName,
            String actorRole,
            String action,
            String details,
            LocalDateTime createdAt
    ) {}

    public record VolunteerLeaderboardEntry(
            Long volunteerId,
            String volunteerName,
            String city,
            String availabilityStatus,
            String vehicleType,
            long completedDeliveries,
            long mealsDelivered
    ) {}
}
