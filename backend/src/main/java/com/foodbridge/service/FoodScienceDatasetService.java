package com.foodbridge.service;

import com.foodbridge.enums.FoodCategory;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Curated open-science datasets powering FoodBridge:
 *  1. FAO / Poore & Nemecek environmental footprint factors (CO2e kg & water liters per kg of food).
 *  2. USDA FoodKeeper shelf-life & storage advisory guidelines by food category.
 *  3. Major food allergen keyword detector (9 common allergen groups).
 *  4. Real Haversine geo-distance & neighborhood/city coordinate lookup for Smart NGO Matching and routing.
 */
@Service
public class FoodScienceDatasetService {

    public record CategoryProfile(
            FoodCategory category,
            double co2ePerKg,
            double waterLitersPerKg,
            int recommendedShelfLifeHours,
            String idealStorageTemp,
            String storageGuidance,
            String safetySource
    ) {}

    public record GeoPoint(double lat, double lng) {}

    public record FoodAnalysisResult(
            FoodCategory category,
            double estimatedWeightKg,
            double co2eSavedKg,
            double waterSavedLiters,
            int recommendedShelfLifeHours,
            String idealStorageTemp,
            String storageGuidance,
            List<String> detectedAllergens,
            String safetyDisclaimer
    ) {}

    private static final Map<FoodCategory, CategoryProfile> CATEGORY_PROFILES = Map.of(
            FoodCategory.COOKED_MEALS, new CategoryProfile(
                    FoodCategory.COOKED_MEALS, 3.2, 1850.0, 5,
                    "Hot > 60°C or Chilled ≤ 4°C",
                    "Keep sealed in food-grade thermal trays (> 60°C) or rapidly chill to ≤ 4°C within 2 hours of cooking.",
                    "FAO / Poore & Nemecek + USDA FoodKeeper"
            ),
            FoodCategory.BAKERY, new CategoryProfile(
                    FoodCategory.BAKERY, 1.6, 1600.0, 24,
                    "Ambient Dry (18–22°C)",
                    "Store in breathable food-grade cartons or sealed bakery bags away from direct moisture and heat.",
                    "FAO / Poore & Nemecek + USDA FoodKeeper"
            ),
            FoodCategory.PRODUCE, new CategoryProfile(
                    FoodCategory.PRODUCE, 0.9, 420.0, 36,
                    "Cool Dry / Chilled (4–15°C)",
                    "Keep in ventilated clean crates away from raw animal products; inspect for bruising before dispatch.",
                    "FAO / Poore & Nemecek + USDA FoodKeeper"
            ),
            FoodCategory.DAIRY, new CategoryProfile(
                    FoodCategory.DAIRY, 4.5, 1020.0, 12,
                    "Cold Chain (2–4°C)",
                    "Maintain continuous refrigeration at 2–4°C; transport strictly in insulated cooler bags with ice packs.",
                    "FAO / Poore & Nemecek + USDA FoodKeeper"
            ),
            FoodCategory.PACKAGED, new CategoryProfile(
                    FoodCategory.PACKAGED, 2.1, 950.0, 72,
                    "Cool Dry Pantry (< 25°C)",
                    "Verify factory seals are intact and check best-before / use-by dates on every sealed unit.",
                    "FAO / Poore & Nemecek + USDA FoodKeeper"
            ),
            FoodCategory.BEVERAGES, new CategoryProfile(
                    FoodCategory.BEVERAGES, 1.1, 580.0, 24,
                    "Chilled (2–6°C) or Sealed Ambient",
                    "Keep fresh juices/smoothies chilled at ≤ 4°C; unopened UHT/sealed cartons may stay ambient.",
                    "FAO / Poore & Nemecek + USDA FoodKeeper"
            )
    );

    private static final Map<String, List<String>> ALLERGEN_KEYWORDS = new LinkedHashMap<>();
    static {
        ALLERGEN_KEYWORDS.put("Dairy", List.of("milk", "paneer", "cheese", "butter", "cream", "yogurt", "curd", "ghee", "whey", "raita", "lactose", "ice cream"));
        ALLERGEN_KEYWORDS.put("Gluten (Wheat)", List.of("wheat", "flour", "maida", "bread", "croissant", "sourdough", "pasta", "noodle", "tortilla", "naan", "roti", "chapati", "barley", "rye", "semolina", "gluten"));
        ALLERGEN_KEYWORDS.put("Tree Nuts", List.of("cashew", "almond", "walnut", "pistachio", "hazelnut", "pecan", "macadamia", "pine nut", "nut"));
        ALLERGEN_KEYWORDS.put("Peanuts", List.of("peanut", "groundnut"));
        ALLERGEN_KEYWORDS.put("Soy", List.of("soy", "soya", "tofu", "edamame", "miso", "tempeh"));
        ALLERGEN_KEYWORDS.put("Eggs", List.of("egg", "mayonnaise", "mayo", "meringue", "omelette"));
        ALLERGEN_KEYWORDS.put("Fish / Shellfish", List.of("fish", "prawn", "shrimp", "crab", "lobster", "salmon", "tuna", "anchovy", "seafood"));
        ALLERGEN_KEYWORDS.put("Sesame", List.of("sesame", "tahini", "til"));
        ALLERGEN_KEYWORDS.put("Mustard", List.of("mustard", "rai", "sarson"));
    }

    private static final Map<String, GeoPoint> KNOWN_LOCATIONS = new LinkedHashMap<>();
    static {
        // Bengaluru neighborhoods & hubs (primary seeded metro)
        KNOWN_LOCATIONS.put("indiranagar", new GeoPoint(12.9718, 77.6412));
        KNOWN_LOCATIONS.put("church street", new GeoPoint(12.9752, 77.6045));
        KNOWN_LOCATIONS.put("mg road", new GeoPoint(12.9756, 77.6066));
        KNOWN_LOCATIONS.put("residency road", new GeoPoint(12.9714, 77.6050));
        KNOWN_LOCATIONS.put("whitefield", new GeoPoint(12.9698, 77.7499));
        KNOWN_LOCATIONS.put("koramangala", new GeoPoint(12.9352, 77.6245));
        KNOWN_LOCATIONS.put("jayanagar", new GeoPoint(12.9299, 77.5838));
        KNOWN_LOCATIONS.put("electronic city", new GeoPoint(12.8452, 77.6602));
        KNOWN_LOCATIONS.put("hsr layout", new GeoPoint(12.9116, 77.6389));
        KNOWN_LOCATIONS.put("malleshwaram", new GeoPoint(13.0031, 77.5643));
        KNOWN_LOCATIONS.put("btm", new GeoPoint(12.9166, 77.6101));
        KNOWN_LOCATIONS.put("marathahalli", new GeoPoint(12.9591, 77.6974));
        KNOWN_LOCATIONS.put("hebbal", new GeoPoint(13.0358, 77.5970));
        KNOWN_LOCATIONS.put("yelahanka", new GeoPoint(13.1007, 77.5963));
        KNOWN_LOCATIONS.put("jp nagar", new GeoPoint(12.9063, 77.5857));
        KNOWN_LOCATIONS.put("banashankari", new GeoPoint(12.9255, 77.5468));
        KNOWN_LOCATIONS.put("rajajinagar", new GeoPoint(12.9982, 77.5530));
        // Major Indian & global city centroids
        KNOWN_LOCATIONS.put("bengaluru", new GeoPoint(12.9716, 77.5946));
        KNOWN_LOCATIONS.put("bangalore", new GeoPoint(12.9716, 77.5946));
        KNOWN_LOCATIONS.put("mumbai", new GeoPoint(19.0760, 72.8777));
        KNOWN_LOCATIONS.put("delhi", new GeoPoint(28.6139, 77.2090));
        KNOWN_LOCATIONS.put("new delhi", new GeoPoint(28.6139, 77.2090));
        KNOWN_LOCATIONS.put("hyderabad", new GeoPoint(17.3850, 78.4867));
        KNOWN_LOCATIONS.put("chennai", new GeoPoint(13.0827, 80.2707));
        KNOWN_LOCATIONS.put("pune", new GeoPoint(18.5204, 73.8567));
        KNOWN_LOCATIONS.put("kolkata", new GeoPoint(22.5726, 88.3639));
        KNOWN_LOCATIONS.put("ahmedabad", new GeoPoint(23.0225, 72.5714));
        KNOWN_LOCATIONS.put("jaipur", new GeoPoint(26.9124, 75.7873));
        KNOWN_LOCATIONS.put("kochi", new GeoPoint(9.9312, 76.2673));
        KNOWN_LOCATIONS.put("mangalore", new GeoPoint(12.9141, 74.8560));
        KNOWN_LOCATIONS.put("mangaluru", new GeoPoint(12.9141, 74.8560));
        KNOWN_LOCATIONS.put("mysuru", new GeoPoint(12.2958, 76.6394));
        KNOWN_LOCATIONS.put("mysore", new GeoPoint(12.2958, 76.6394));
        KNOWN_LOCATIONS.put("london", new GeoPoint(51.5072, -0.1276));
        KNOWN_LOCATIONS.put("new york", new GeoPoint(40.7128, -74.0060));
        KNOWN_LOCATIONS.put("san francisco", new GeoPoint(37.7749, -122.4194));
    }

    public CategoryProfile getProfile(FoodCategory category) {
        return CATEGORY_PROFILES.getOrDefault(
                category != null ? category : FoodCategory.COOKED_MEALS,
                CATEGORY_PROFILES.get(FoodCategory.COOKED_MEALS)
        );
    }

    public List<CategoryProfile> getAllProfiles() {
        return Arrays.stream(FoodCategory.values())
                .map(this::getProfile)
                .toList();
    }

    public double calculateCo2eKg(FoodCategory category, double weightKg) {
        double safeWeight = Math.max(0.0, weightKg);
        return Math.round(safeWeight * getProfile(category).co2ePerKg() * 10.0) / 10.0;
    }

    public double calculateWaterLiters(FoodCategory category, double weightKg) {
        double safeWeight = Math.max(0.0, weightKg);
        return Math.round(safeWeight * getProfile(category).waterLitersPerKg());
    }

    public List<String> detectAllergens(String ingredientsText) {
        if (ingredientsText == null || ingredientsText.isBlank()) {
            return List.of();
        }
        String lower = ingredientsText.toLowerCase(Locale.ROOT);
        List<String> found = new ArrayList<>();
        for (var entry : ALLERGEN_KEYWORDS.entrySet()) {
            for (String kw : entry.getValue()) {
                if (lower.contains(kw)) {
                    found.add(entry.getKey());
                    break;
                }
            }
        }
        return found;
    }

    public FoodAnalysisResult analyzeFood(FoodCategory category, double weightKg, String ingredients) {
        CategoryProfile p = getProfile(category);
        return new FoodAnalysisResult(
                p.category(),
                weightKg,
                calculateCo2eKg(p.category(), weightKg),
                calculateWaterLiters(p.category(), weightKg),
                p.recommendedShelfLifeHours(),
                p.idealStorageTemp(),
                p.storageGuidance(),
                detectAllergens(ingredients),
                "Advisory reference based on USDA FoodKeeper & FAO datasets — always verify freshness physically before serving."
        );
    }

    public GeoPoint resolveCoordinates(Double explicitLat, Double explicitLng, String address, String city) {
        if (explicitLat != null && explicitLng != null
                && explicitLat >= -90 && explicitLat <= 90
                && explicitLng >= -180 && explicitLng <= 180) {
            return new GeoPoint(explicitLat, explicitLng);
        }
        String combined = ((address != null ? address : "") + " " + (city != null ? city : "")).toLowerCase(Locale.ROOT);
        for (var entry : KNOWN_LOCATIONS.entrySet()) {
            if (combined.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        // Deterministic tiny offset around Bengaluru center if unknown address so markers never overlap identically
        int hash = Math.abs(combined.hashCode());
        double latOffset = ((hash % 100) - 50) * 0.0008;
        double lngOffset = (((hash / 100) % 100) - 50) * 0.0008;
        return new GeoPoint(12.9716 + latOffset, 77.5946 + lngOffset);
    }

    /**
     * Real Haversine great-circle distance in kilometers, rounded to 1 decimal place.
     */
    public double haversineKm(GeoPoint a, GeoPoint b) {
        final double R = 6371.0;
        double dLat = Math.toRadians(b.lat() - a.lat());
        double dLng = Math.toRadians(b.lng() - a.lng());
        double sinLat = Math.sin(dLat / 2.0);
        double sinLng = Math.sin(dLng / 2.0);
        double h = sinLat * sinLat + Math.cos(Math.toRadians(a.lat())) * Math.cos(Math.toRadians(b.lat())) * sinLng * sinLng;
        double c = 2.0 * Math.atan2(Math.sqrt(h), Math.sqrt(1.0 - h));
        double km = R * c;
        return Math.max(0.4, Math.round(km * 10.0) / 10.0);
    }
}
