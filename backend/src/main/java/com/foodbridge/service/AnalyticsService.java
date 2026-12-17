package com.foodbridge.service;

import com.foodbridge.enums.*;

import com.foodbridge.dto.AuthDtos.NgoSummary;
import com.foodbridge.dto.AuthDtos.UserSummary;
import com.foodbridge.dto.DashboardDtos.*;
import com.foodbridge.entity.*;
import com.foodbridge.exception.ApiException;
import com.foodbridge.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.*;

@Service
public class AnalyticsService {

    private final UserRepository userRepository;
    private final DonorRepository donorRepository;
    private final NgoRepository ngoRepository;
    private final VolunteerRepository volunteerRepository;
    private final FoodDonationRepository donationRepository;
    private final DonationRequestRepository requestRepository;
    private final DeliveryRepository deliveryRepository;
    private final FeedbackRepository feedbackRepository;
    private final AuthService authService;
    private final NotificationService notificationService;
    private final FoodScienceDatasetService datasetService;

    private static final long STATS_CACHE_TTL_MS = 20_000L;
    private volatile PlatformStats cachedStats;
    private volatile long cachedStatsAtMs;

    public AnalyticsService(
            UserRepository userRepository,
            DonorRepository donorRepository,
            NgoRepository ngoRepository,
            VolunteerRepository volunteerRepository,
            FoodDonationRepository donationRepository,
            DonationRequestRepository requestRepository,
            DeliveryRepository deliveryRepository,
            FeedbackRepository feedbackRepository,
            AuthService authService,
            NotificationService notificationService,
            FoodScienceDatasetService datasetService
    ) {
        this.userRepository = userRepository;
        this.donorRepository = donorRepository;
        this.ngoRepository = ngoRepository;
        this.volunteerRepository = volunteerRepository;
        this.donationRepository = donationRepository;
        this.requestRepository = requestRepository;
        this.deliveryRepository = deliveryRepository;
        this.feedbackRepository = feedbackRepository;
        this.authService = authService;
        this.notificationService = notificationService;
        this.datasetService = datasetService;
    }

    public PlatformStats getPlatformStats() {
        long nowMs = System.currentTimeMillis();
        PlatformStats snap = this.cachedStats;
        if (snap != null && (nowMs - this.cachedStatsAtMs) < STATS_CACHE_TTL_MS) {
            return snap;
        }
        long rescuedServings = Optional.ofNullable(donationRepository.sumRescuedServings()).orElse(0L);
        long deliveredServings = Optional.ofNullable(requestRepository.sumDeliveredServings()).orElse(0L);
        long totalMealsRescued = Math.max(rescuedServings, deliveredServings);

        List<FoodDonation> allDonations = donationRepository.findAll();
        double rescuedWeight = 0.0;
        double co2Prevented = 0.0;
        double waterSaved = 0.0;
        for (FoodDonation d : allDonations) {
            if (d.getTotalServings() != null && d.getTotalServings() > 0 && d.getRemainingServings() != null) {
                int claimed = Math.max(0, d.getTotalServings() - d.getRemainingServings());
                if (claimed > 0 && d.getEstimatedWeightKg() != null) {
                    double shareKg = d.getEstimatedWeightKg() * ((double) claimed / d.getTotalServings());
                    rescuedWeight += shareKg;
                    co2Prevented += datasetService.calculateCo2eKg(d.getCategory(), shareKg);
                    waterSaved += datasetService.calculateWaterLiters(d.getCategory(), shareKg);
                }
            }
        }
        if (rescuedWeight == 0.0 && totalMealsRescued > 0) {
            rescuedWeight = totalMealsRescued * 0.42;
            co2Prevented = datasetService.calculateCo2eKg(FoodCategory.COOKED_MEALS, rescuedWeight);
            waterSaved = datasetService.calculateWaterLiters(FoodCategory.COOKED_MEALS, rescuedWeight);
        }
        double roundedWeight = Math.round(rescuedWeight * 10.0) / 10.0;
        double roundedCo2 = Math.round(co2Prevented * 10.0) / 10.0;
        double roundedWater = Math.round(waterSaved);

        long activeListings = donationRepository.countByStatusIn(List.of(ListingStatus.AVAILABLE, ListingStatus.PARTIALLY_CLAIMED));
        long totalListings = donationRepository.count();
        long completedDeliveries = deliveryRepository.countByStatus(DeliveryStatus.DELIVERED);
        long openDeliveries = deliveryRepository.countByStatus(DeliveryStatus.OPEN);
        long totalDonors = donorRepository.count();
        long totalNgos = ngoRepository.count();
        long totalVolunteers = volunteerRepository.count();
        long activeVolunteers = volunteerRepository.countByUserActiveTrueAndAvailabilityStatus(AvailabilityStatus.AVAILABLE);
        long pendingRequests = requestRepository.countByStatus(RequestStatus.PENDING);
        long pendingNgos = ngoRepository.countByVerificationStatus(VerificationStatus.PENDING);
        long openComplaints = feedbackRepository.countByStatus(ComplaintStatus.OPEN);

        List<CategoryBreakdown> breakdown = donationRepository.countByCategorySummary().stream()
                .map(row -> new CategoryBreakdown(
                        row[0].toString(),
                        ((Number) row[1]).longValue(),
                        ((Number) row[2]).longValue()
                ))
                .toList();

        List<DonationRequest> allRequests = requestRepository.findAll();
        List<TrendPoint> trend = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            long dayMeals = allRequests.stream()
                    .filter(r -> r.getCreatedAt() != null && r.getCreatedAt().toLocalDate().equals(day))
                    .filter(r -> r.getStatus() != RequestStatus.REJECTED && r.getStatus() != RequestStatus.CANCELLED)
                    .mapToLong(DonationRequest::getRequestedServings)
                    .sum();
            long dayDeliveries = allRequests.stream()
                    .filter(r -> r.getCreatedAt() != null && r.getCreatedAt().toLocalDate().equals(day))
                    .filter(r -> r.getStatus() == RequestStatus.DELIVERED || r.getStatus() == RequestStatus.COMPLETED)
                    .count();
            String label = day.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            trend.add(new TrendPoint(label, dayMeals, dayDeliveries));
        }

        PlatformStats computed = new PlatformStats(
                totalMealsRescued, roundedWeight, roundedCo2, roundedWater, activeListings, totalListings,
                completedDeliveries, openDeliveries, totalDonors, totalNgos, totalVolunteers,
                activeVolunteers, pendingRequests, pendingNgos, openComplaints, breakdown, trend
        );
        this.cachedStats = computed;
        this.cachedStatsAtMs = System.currentTimeMillis();
        return computed;
    }

    public List<UserSummary> getAllUsers() {
        return userRepository.findAll().stream()
                .sorted(Comparator.comparing(User::getCreatedAt).reversed())
                .map(authService::toUserSummary)
                .toList();
    }

    public List<NgoSummary> getAllNgos() {
        return ngoRepository.findAll().stream()
                .sorted(Comparator.comparing(NGO::getCreatedAt).reversed())
                .map(NgoSummary::from)
                .toList();
    }

    public NgoSummary getNgoById(Long ngoId) {
        NGO ngo = ngoRepository.findById(ngoId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NGO not found"));
        return NgoSummary.from(ngo);
    }

    @Transactional
    public NgoSummary verifyNgo(Long ngoId, VerificationStatus status, User admin) {
        NGO ngo = ngoRepository.findById(ngoId)
                .or(() -> ngoRepository.findByUserId(ngoId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NGO not found"));
        ngo.setVerificationStatus(status);
        NGO saved = ngoRepository.save(ngo);

        notifyVerification(saved.getUser(), saved.getOrganizationName(), status, admin);
        return NgoSummary.from(saved);
    }

    @Transactional
    public UserSummary updateUserVerificationStatus(Long userId, VerificationStatus status, User admin) {
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        if (target.getRole() == Role.NGO) {
            NGO ngo = ngoRepository.findByUserId(userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NGO profile not found"));
            ngo.setVerificationStatus(status);
            ngoRepository.save(ngo);
            notifyVerification(target, ngo.getOrganizationName(), status, admin);
        } else if (target.getRole() == Role.DONOR) {
            Donor d = donorRepository.findByUserId(userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Donor profile not found"));
            d.setVerificationStatus(status);
            donorRepository.save(d);
            notifyVerification(target, d.getOrganizationName(), status, admin);
        } else if (target.getRole() == Role.VOLUNTEER) {
            Volunteer v = volunteerRepository.findByUserId(userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Volunteer profile not found"));
            v.setVerificationStatus(status);
            volunteerRepository.save(v);
            notifyVerification(target, target.getFullName(), status, admin);
        }
        return authService.toUserSummary(target);
    }

    private void notifyVerification(User target, String orgName, VerificationStatus status, User admin) {
        String title = switch (status) {
            case VERIFIED -> "Organization Verified!";
            case REJECTED -> "Verification Rejected";
            case PENDING -> "Verification Pending";
        };
        String msg = switch (status) {
            case VERIFIED -> "Congratulations! " + orgName + " is now a Verified FoodBridge partner.";
            case REJECTED -> "Your verification was rejected. Please update your details and resubmit.";
            case PENDING -> "Your verification status is under admin review.";
        };
        notificationService.notifyUser(target, title, msg, status == VerificationStatus.VERIFIED ? "SUCCESS" : "WARNING");
        notificationService.logActivity(admin, "VERIFICATION_" + status.name(),
                "Set verification for " + orgName + " to " + status.name());
    }

    @Transactional
    public UserSummary toggleActiveUser(Long userId, User admin) {
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        if (target.getId().equals(admin.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot suspend your own admin account");
        }
        target.setActive(!target.isActive());
        User saved = userRepository.save(target);
        notificationService.logActivity(admin, "USER_STATUS_UPDATED",
                (saved.isActive() ? "Activated " : "Suspended ") + saved.getEmail());
        return authService.toUserSummary(saved);
    }
}

