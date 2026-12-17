package com.foodbridge.service;

import com.foodbridge.dto.AuthDtos.NgoSummary;
import com.foodbridge.dto.AuthDtos.UserSummary;
import com.foodbridge.dto.DashboardDtos.*;
import com.foodbridge.entity.*;
import com.foodbridge.enums.*;
import com.foodbridge.exception.ApiException;
import com.foodbridge.repository.*;
import com.foodbridge.security.CustomUserDetailsService;
import jakarta.persistence.EntityManager;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AnalyticsService {

    private static final long STATS_CACHE_TTL_MS = 60_000L;

    private final EntityManager entityManager;
    private final UserRepository userRepository;
    private final DonorRepository donorRepository;
    private final NgoRepository ngoRepository;
    private final VolunteerRepository volunteerRepository;
    private final FoodDonationRepository donationRepository;
    private final DonationRequestRepository requestRepository;
    private final AuthService authService;
    private final NotificationService notificationService;
    private final FoodScienceDatasetService datasetService;
    private final CustomUserDetailsService userDetailsService;

    private volatile PlatformStats cachedStats;
    private volatile long cachedStatsAtMs;
    private final AtomicBoolean refreshingStats = new AtomicBoolean(false);

    public AnalyticsService(
            EntityManager entityManager,
            UserRepository userRepository,
            DonorRepository donorRepository,
            NgoRepository ngoRepository,
            VolunteerRepository volunteerRepository,
            FoodDonationRepository donationRepository,
            DonationRequestRepository requestRepository,
            AuthService authService,
            NotificationService notificationService,
            FoodScienceDatasetService datasetService,
            CustomUserDetailsService userDetailsService
    ) {
        this.entityManager = entityManager;
        this.userRepository = userRepository;
        this.donorRepository = donorRepository;
        this.ngoRepository = ngoRepository;
        this.volunteerRepository = volunteerRepository;
        this.donationRepository = donationRepository;
        this.requestRepository = requestRepository;
        this.authService = authService;
        this.notificationService = notificationService;
        this.datasetService = datasetService;
        this.userDetailsService = userDetailsService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void warmStatsCacheAsync() {
        CompletableFuture.runAsync(() -> {
            try {
                computeAndStoreStats();
            } catch (Exception ignored) {
                // Non-fatal warmup
            }
        });
    }

    public void invalidateStatsCache() {
        this.cachedStatsAtMs = 0L;
    }

    public PlatformStats getPlatformStats() {
        long nowMs = System.currentTimeMillis();
        PlatformStats snap = this.cachedStats;
        if (snap != null) {
            if ((nowMs - this.cachedStatsAtMs) >= STATS_CACHE_TTL_MS && refreshingStats.compareAndSet(false, true)) {
                CompletableFuture.runAsync(() -> {
                    try {
                        computeAndStoreStats();
                    } finally {
                        refreshingStats.set(false);
                    }
                });
            }
            return snap;
        }
        return computeAndStoreStats();
    }

    private PlatformStats computeAndStoreStats() {
        // 1. Single aggregate SQL round-trip for all 13 platform counts & sums
        Object[] s = (Object[]) entityManager.createNativeQuery("""
                SELECT
                    (SELECT COALESCE(SUM(total_servings - remaining_servings), 0) FROM food_donations),
                    (SELECT COALESCE(SUM(requested_servings), 0) FROM donation_requests WHERE status IN ('DELIVERED', 'COMPLETED')),
                    (SELECT COUNT(*) FROM food_donations WHERE status IN ('AVAILABLE', 'PARTIALLY_CLAIMED')),
                    (SELECT COUNT(*) FROM food_donations),
                    (SELECT COUNT(*) FROM deliveries WHERE status = 'DELIVERED'),
                    (SELECT COUNT(*) FROM deliveries WHERE status = 'OPEN'),
                    (SELECT COUNT(*) FROM donors),
                    (SELECT COUNT(*) FROM ngos),
                    (SELECT COUNT(*) FROM volunteers),
                    (SELECT COUNT(*) FROM volunteers v JOIN users u ON v.user_id = u.id WHERE u.active = TRUE AND v.availability_status = 'AVAILABLE'),
                    (SELECT COUNT(*) FROM donation_requests WHERE status = 'PENDING'),
                    (SELECT COUNT(*) FROM ngos WHERE verification_status = 'PENDING'),
                    (SELECT COUNT(*) FROM feedbacks WHERE status = 'OPEN')
                """).getSingleResult();

        long rescuedServings = ((Number) s[0]).longValue();
        long deliveredServings = ((Number) s[1]).longValue();
        long totalMealsRescued = Math.max(rescuedServings, deliveredServings);
        long activeListings = ((Number) s[2]).longValue();
        long totalListings = ((Number) s[3]).longValue();
        long completedDeliveries = ((Number) s[4]).longValue();
        long openDeliveries = ((Number) s[5]).longValue();
        long totalDonors = ((Number) s[6]).longValue();
        long totalNgos = ((Number) s[7]).longValue();
        long totalVolunteers = ((Number) s[8]).longValue();
        long activeVolunteers = ((Number) s[9]).longValue();
        long pendingRequests = ((Number) s[10]).longValue();
        long pendingNgos = ((Number) s[11]).longValue();
        long openComplaints = ((Number) s[12]).longValue();

        // 2. Single GROUP BY query for category breakdown + FAO CO2e & freshwater footprint
        double rescuedWeight = 0.0;
        double co2Prevented = 0.0;
        double waterSaved = 0.0;
        List<CategoryBreakdown> breakdown = new ArrayList<>();
        for (Object[] row : donationRepository.countAndRescuedWeightByCategory()) {
            FoodCategory cat = row[0] instanceof FoodCategory fc ? fc : FoodCategory.valueOf(row[0].toString());
            long listingsCount = ((Number) row[1]).longValue();
            long servingsSum = ((Number) row[2]).longValue();
            double catRescuedKg = ((Number) row[3]).doubleValue();
            breakdown.add(new CategoryBreakdown(cat.name(), listingsCount, servingsSum));
            if (catRescuedKg > 0) {
                rescuedWeight += catRescuedKg;
                co2Prevented += datasetService.calculateCo2eKg(cat, catRescuedKg);
                waterSaved += datasetService.calculateWaterLiters(cat, catRescuedKg);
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

        // 3. Single scalar projection query for 7-day trend (no entity joins)
        LocalDate today = LocalDate.now();
        List<Object[]> recentRows = requestRepository.findRecentTrendRows(today.minusDays(6).atStartOfDay());
        Map<LocalDate, long[]> dayBuckets = new HashMap<>();
        for (Object[] row : recentRows) {
            LocalDateTime createdAt = (LocalDateTime) row[0];
            RequestStatus st = (RequestStatus) row[1];
            int servings = row[2] != null ? ((Number) row[2]).intValue() : 0;
            if (createdAt == null) continue;
            long[] bucket = dayBuckets.computeIfAbsent(createdAt.toLocalDate(), k -> new long[2]);
            if (st != RequestStatus.REJECTED && st != RequestStatus.CANCELLED) {
                bucket[0] += servings;
            }
            if (st == RequestStatus.DELIVERED || st == RequestStatus.COMPLETED) {
                bucket[1] += 1;
            }
        }
        List<TrendPoint> trend = new ArrayList<>(7);
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            long[] bucket = dayBuckets.getOrDefault(day, new long[2]);
            String label = day.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            trend.add(new TrendPoint(label, bucket[0], bucket[1]));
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

    /** Bulk-loads all user role profiles in 4 queries total (zero N+1 round-trips). */
    public List<UserSummary> getAllUsers() {
        List<User> users = userRepository.findAll();
        Map<Long, Donor> donorByUser = donorRepository.findAllWithUser().stream()
                .collect(Collectors.toMap(d -> d.getUser().getId(), Function.identity(), (a, b) -> a));
        Map<Long, NGO> ngoByUser = ngoRepository.findAllWithUserOrderByCreatedAtDesc().stream()
                .collect(Collectors.toMap(n -> n.getUser().getId(), Function.identity(), (a, b) -> a));
        Map<Long, Volunteer> volByUser = volunteerRepository.findAllWithUser().stream()
                .collect(Collectors.toMap(v -> v.getUser().getId(), Function.identity(), (a, b) -> a));

        return users.stream()
                .sorted(Comparator.comparing(User::getCreatedAt).reversed())
                .map(u -> UserSummary.from(u, donorByUser.get(u.getId()), ngoByUser.get(u.getId()), volByUser.get(u.getId())))
                .toList();
    }

    public List<NgoSummary> getAllNgos() {
        return ngoRepository.findAllWithUserOrderByCreatedAtDesc().stream()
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
        userDetailsService.evict(saved.getEmail());
        notificationService.logActivity(admin, "USER_STATUS_UPDATED",
                (saved.isActive() ? "Activated " : "Suspended ") + saved.getEmail());
        return authService.toUserSummary(saved);
    }
}
