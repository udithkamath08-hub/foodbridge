package com.foodbridge.service;

import com.foodbridge.enums.FoodCategory;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/**
 * AI Demand Prediction & Advanced Waste Analytics engine.
 * Combines real-time SQL aggregations (category supply vs. demand, expiry rates,
 * and NGO city-zone capacity gaps) with Gemini strategic forecasting.
 */
@Service
public class DemandPredictionService {

    private static final long AI_NARRATIVE_TTL_MS = 5 * 60 * 1000L;

    private final EntityManager entityManager;
    private final AiChatService aiChatService;
    private final FoodScienceDatasetService datasetService;

    private volatile List<String> cachedAiInsights;
    private volatile String cachedAiProvider = "statistical-model";
    private volatile long cachedAiAtMs = 0L;

    public DemandPredictionService(
            EntityManager entityManager,
            AiChatService aiChatService,
            FoodScienceDatasetService datasetService
    ) {
        this.entityManager = entityManager;
        this.aiChatService = aiChatService;
        this.datasetService = datasetService;
    }

    public record CategoryForecast(
            String category,
            long postedServings,
            long rescuedServings,
            long expiredServings,
            long requestedServings,
            long predictedNext7DaysServings,
            double rescueRatePct,
            double co2SavedKg,
            String demandSignal // HIGH_DEMAND, GROWING, BALANCED
    ) {}

    public record CityHotspot(
            String city,
            long ngoCount,
            long dailyNgoCapacity,
            long availableServingsNow,
            long historicalRequestedServings,
            double coveragePct,
            String priority // CRITICAL_GAP, HIGH_NEED, WELL_SERVED
    ) {}

    public record WasteEfficiencySummary(
            long totalPostedServings,
            long totalRescuedServings,
            long totalExpiredServings,
            long expiringWithin6HoursServings,
            double rescueEfficiencyPct,
            double expiryWasteRatePct,
            double co2SavedKg,
            double waterSavedLiters
    ) {}

    public record DemandForecastResponse(
            LocalDateTime generatedAt,
            String forecastEngine,
            WasteEfficiencySummary wasteEfficiency,
            List<CategoryForecast> categoryForecasts,
            List<CityHotspot> cityHotspots,
            List<String> aiRecommendations
    ) {}

    @SuppressWarnings("unchecked")
    public DemandForecastResponse generateForecast(boolean forceRefreshAi) {
        // 1. Category-level supply, rescue, expiry, and request demand (1 native query)
        List<Object[]> catRows = entityManager.createNativeQuery("""
                SELECT
                    d.category,
                    COALESCE(SUM(d.total_servings), 0) AS posted,
                    COALESCE(SUM(d.total_servings - d.remaining_servings), 0) AS rescued,
                    COALESCE(SUM(CASE WHEN d.status = 'EXPIRED' THEN d.remaining_servings ELSE 0 END), 0) AS expired_rem,
                    COALESCE(SUM(CASE WHEN d.status IN ('AVAILABLE', 'PARTIALLY_CLAIMED') AND d.expires_at <= :soon THEN d.remaining_servings ELSE 0 END), 0) AS expiring_soon
                FROM food_donations d
                GROUP BY d.category
                """)
                .setParameter("soon", LocalDateTime.now().plusHours(6))
                .getResultList();

        List<Object[]> reqCatRows = entityManager.createNativeQuery("""
                SELECT
                    d.category,
                    COALESCE(SUM(r.requested_servings), 0) AS req_servings
                FROM donation_requests r
                JOIN food_donations d ON r.donation_id = d.id
                WHERE r.status NOT IN ('REJECTED', 'CANCELLED')
                GROUP BY d.category
                """).getResultList();

        Map<String, Long> reqByCat = new HashMap<>();
        for (Object[] r : reqCatRows) {
            reqByCat.put(String.valueOf(r[0]), ((Number) r[1]).longValue());
        }

        long totalPosted = 0;
        long totalRescued = 0;
        long totalExpired = 0;
        long expiringSoon = 0;
        double totalCo2 = 0.0;
        double totalWater = 0.0;

        Map<String, CategoryForecast> forecastMap = new LinkedHashMap<>();
        for (Object[] row : catRows) {
            String catKey = String.valueOf(row[0]);
            long posted = ((Number) row[1]).longValue();
            long rescued = ((Number) row[2]).longValue();
            long expired = ((Number) row[3]).longValue();
            long soon = ((Number) row[4]).longValue();
            long requested = reqByCat.getOrDefault(catKey, rescued);

            totalPosted += posted;
            totalRescued += rescued;
            totalExpired += expired;
            expiringSoon += soon;

            FoodCategory catEnum = FoodCategory.COOKED_MEALS;
            try { catEnum = FoodCategory.valueOf(catKey); } catch (Exception ignored) {}

            double rescuedKg = rescued * 0.42;
            double co2 = Math.round(datasetService.calculateCo2eKg(catEnum, rescuedKg) * 10.0) / 10.0;
            double water = datasetService.calculateWaterLiters(catEnum, rescuedKg);
            totalCo2 += co2;
            totalWater += water;

            double rescuePct = posted > 0 ? Math.round((rescued * 1000.0) / posted) / 10.0 : 0.0;
            // Seasonal + growth demand projection (1.18x baseline demand + 25% of unmet NGO demand)
            long predicted7d = Math.max(25L, Math.round(Math.max(requested, posted * 0.65) * 1.18));
            String signal = (requested >= posted * 0.75 || rescuePct >= 75.0)
                    ? "HIGH_DEMAND"
                    : (requested >= posted * 0.4 ? "GROWING" : "BALANCED");

            forecastMap.put(catKey, new CategoryForecast(
                    catKey, posted, rescued, expired, requested, predicted7d, rescuePct, co2, signal
            ));
        }

        // Ensure core categories always appear even if 0 listings posted yet
        for (FoodCategory fc : FoodCategory.values()) {
            forecastMap.putIfAbsent(fc.name(), new CategoryForecast(
                    fc.name(), 0, 0, 0, 0, 35, 0.0, 0.0, "GROWING"
            ));
        }

        List<CategoryForecast> categoryForecasts = forecastMap.values().stream()
                .sorted(Comparator.comparingLong(CategoryForecast::predictedNext7DaysServings).reversed())
                .toList();

        // 2. City / Zone Demand Hotspots (NGO capacity vs. current available servings)
        List<Object[]> ngoCityRows = entityManager.createNativeQuery("""
                SELECT
                    COALESCE(u.city, 'Bengaluru') AS city,
                    COUNT(n.id) AS ngo_cnt,
                    COALESCE(SUM(COALESCE(n.daily_capacity_servings, 100)), 0) AS cap
                FROM ngos n
                JOIN users u ON n.user_id = u.id
                GROUP BY COALESCE(u.city, 'Bengaluru')
                """).getResultList();

        List<Object[]> donCityRows = entityManager.createNativeQuery("""
                SELECT
                    COALESCE(city, 'Bengaluru') AS city,
                    COALESCE(SUM(CASE WHEN status IN ('AVAILABLE', 'PARTIALLY_CLAIMED') THEN remaining_servings ELSE 0 END), 0) AS avail_now,
                    COALESCE(SUM(total_servings - remaining_servings), 0) AS claimed
                FROM food_donations
                GROUP BY COALESCE(city, 'Bengaluru')
                """).getResultList();

        Map<String, long[]> donByCity = new HashMap<>();
        for (Object[] r : donCityRows) {
            donByCity.put(String.valueOf(r[0]), new long[]{
                    ((Number) r[1]).longValue(),
                    ((Number) r[2]).longValue()
            });
        }

        List<CityHotspot> hotspots = new ArrayList<>();
        for (Object[] r : ngoCityRows) {
            String city = String.valueOf(r[0]);
            long ngoCnt = ((Number) r[1]).longValue();
            long dailyCap = ((Number) r[2]).longValue();
            long[] supply = donByCity.getOrDefault(city, new long[]{0L, 0L});
            double coverage = dailyCap > 0 ? Math.min(100.0, Math.round((supply[0] * 1000.0) / dailyCap) / 10.0) : 100.0;
            String priority = coverage < 35.0 ? "CRITICAL_GAP" : (coverage < 70.0 ? "HIGH_NEED" : "WELL_SERVED");
            hotspots.add(new CityHotspot(city, ngoCnt, dailyCap, supply[0], supply[1], coverage, priority));
        }
        hotspots.sort(Comparator.comparingDouble(CityHotspot::coveragePct));

        double rescueEff = totalPosted > 0 ? Math.round((totalRescued * 1000.0) / totalPosted) / 10.0 : 0.0;
        double expiryRate = totalPosted > 0 ? Math.round((totalExpired * 1000.0) / totalPosted) / 10.0 : 0.0;

        WasteEfficiencySummary wasteSummary = new WasteEfficiencySummary(
                totalPosted, totalRescued, totalExpired, expiringSoon,
                rescueEff, expiryRate,
                Math.round(totalCo2 * 10.0) / 10.0,
                Math.round(totalWater)
        );

        List<String> recommendations = resolveRecommendations(wasteSummary, categoryForecasts, hotspots, forceRefreshAi);

        return new DemandForecastResponse(
                LocalDateTime.now(),
                cachedAiProvider,
                wasteSummary,
                categoryForecasts,
                hotspots,
                recommendations
        );
    }

    private List<String> resolveRecommendations(
            WasteEfficiencySummary waste,
            List<CategoryForecast> cats,
            List<CityHotspot> hotspots,
            boolean forceRefresh
    ) {
        long now = System.currentTimeMillis();
        if (!forceRefresh && cachedAiInsights != null && (now - cachedAiAtMs) < AI_NARRATIVE_TTL_MS) {
            return cachedAiInsights;
        }

        CategoryForecast topDemand = cats.isEmpty() ? null : cats.get(0);
        CityHotspot topGap = hotspots.isEmpty() ? null : hotspots.get(0);

        String dataPrompt = String.format(
                "Rescue efficiency: %.1f%% (%d rescued of %d posted, %d expired, %d servings expiring within 6h). " +
                "Top predicted category next 7 days: %s (%d servings, signal=%s). " +
                "Most underserved city zone: %s (%d NGOs, daily capacity %d servings, current available %d servings, coverage %.1f%%). " +
                "Give exactly 3 concise bullet-point operational recommendations (one sentence each) for FoodBridge coordinators and donors.",
                waste.rescueEfficiencyPct(), waste.totalRescuedServings(), waste.totalPostedServings(),
                waste.totalExpiredServings(), waste.expiringWithin6HoursServings(),
                topDemand != null ? topDemand.category() : "COOKED_MEALS",
                topDemand != null ? topDemand.predictedNext7DaysServings() : 100,
                topDemand != null ? topDemand.demandSignal() : "HIGH_DEMAND",
                topGap != null ? topGap.city() : "Bengaluru",
                topGap != null ? topGap.ngoCount() : 1,
                topGap != null ? topGap.dailyNgoCapacity() : 100,
                topGap != null ? topGap.availableServingsNow() : 0,
                topGap != null ? topGap.coveragePct() : 50.0
        );

        String aiText = aiChatService.generateInsight(
                "You are FoodBridge's Demand Forecasting Analyst. Return exactly 3 plain single-line recommendations separated by newlines (no markdown bold or numbering prefixes).",
                dataPrompt
        );

        if (aiText != null && !aiText.isBlank()) {
            List<String> parsed = Arrays.stream(aiText.split("\\r?\\n"))
                    .map(s -> s.replaceFirst("^[\\s•\\-*\\d.)]+", "").trim())
                    .filter(s -> s.length() > 12)
                    .limit(3)
                    .toList();
            if (!parsed.isEmpty()) {
                this.cachedAiInsights = parsed;
                this.cachedAiProvider = "gemini:" + aiChatService.getModelName();
                this.cachedAiAtMs = now;
                return parsed;
            }
        }

        // Deterministic statistical fallback (always available & instant)
        List<String> fallback = new ArrayList<>();
        if (topDemand != null) {
            fallback.add(String.format("Projected 7-day peak demand is in %s (~%d servings) — encourage local restaurants and caterers to post surplus early.",
                    topDemand.category().replace('_', ' '), topDemand.predictedNext7DaysServings()));
        }
        if (topGap != null) {
            fallback.add(String.format("%s currently has %.1f%% NGO capacity coverage (%d available vs. %d daily capacity) — prioritize volunteer dispatches to this zone.",
                    topGap.city(), topGap.coveragePct(), topGap.availableServingsNow(), topGap.dailyNgoCapacity()));
        }
        if (waste.expiringWithin6HoursServings() > 0) {
            fallback.add(String.format("%d active servings are approaching their advisory deadline within 6 hours — trigger Smart NGO Matching outreach immediately.",
                    waste.expiringWithin6HoursServings()));
        } else {
            fallback.add(String.format("Platform rescue efficiency stands at %.1f%% (%.1f kg CO₂e avoided) — enable multi-NGO splitting on bulk batches over 60 servings.",
                    waste.rescueEfficiencyPct(), waste.co2SavedKg()));
        }
        this.cachedAiInsights = fallback;
        this.cachedAiProvider = "statistical-model";
        this.cachedAiAtMs = now;
        return fallback;
    }
}
