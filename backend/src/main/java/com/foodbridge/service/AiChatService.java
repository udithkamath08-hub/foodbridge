package com.foodbridge.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodbridge.dto.DashboardDtos.PlatformStats;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * FoodBridge AI Assistant powered by Google Gemini Interactions API (gemini-4-hydrogen).
 * Grounded in live platform impact metrics, USDA FoodKeeper / FAO food safety datasets,
 * and FoodBridge workflows. Gracefully falls back to a local assistant if GEMINI_API_KEY
 * is not configured or temporarily unreachable.
 */
@Service
public class AiChatService {

    private static final Logger log = LoggerFactory.getLogger(AiChatService.class);
    private static final String INTERACTIONS_ENDPOINT = "https://generativelanguage.googleapis.com/v1/interactions";

    private final AnalyticsService analyticsService;
    private final ObjectMapper objectMapper;
    private volatile HttpClient httpClient;
    private final String apiKey;
    private final String model;

    public AiChatService(
            AnalyticsService analyticsService,
            ObjectMapper objectMapper,
            @Value("${foodbridge.gemini.api-key:}") String apiKey,
            @Value("${foodbridge.gemini.model:gemini-3.5-flash-lite}") String model
    ) {
        this.analyticsService = analyticsService;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey != null ? apiKey.trim() : "";
        this.model = (model != null && !model.isBlank()) ? model.trim() : "gemini-3.5-flash-lite";
    }

    private HttpClient client() {
        HttpClient c = this.httpClient;
        if (c == null) {
            synchronized (this) {
                c = this.httpClient;
                if (c == null) {
                    c = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
                    this.httpClient = c;
                }
            }
        }
        return c;
    }

    public record ChatReply(
            String reply,
            String interactionId,
            String provider,
            String model
    ) {}

    public ChatReply chat(String userMessage, String previousInteractionId, String actorRole, String actorIdentity) {
        return chat(userMessage, previousInteractionId, actorRole, actorIdentity, "en");
    }

    public ChatReply chat(String userMessage, String previousInteractionId, String actorRole, String actorIdentity, String language) {
        PlatformStats stats = analyticsService.getPlatformStats();
        String systemPrompt = buildSystemInstruction(stats, actorRole, actorIdentity, language);

        if (apiKey.isBlank()) {
            return new ChatReply(localFallbackReply(userMessage, stats), null, "local-fallback", "rule-based");
        }

        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("system_instruction", systemPrompt);
            body.put("input", userMessage);
            if (previousInteractionId != null && !previousInteractionId.isBlank()) {
                body.put("previous_interaction_id", previousInteractionId.trim());
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(INTERACTIONS_ENDPOINT))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();

            HttpResponse<String> response = client().send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                JsonNode root = objectMapper.readTree(response.body());
                String text = extractReplyText(root);
                String nextId = root.hasNonNull("id") ? root.get("id").asText() : null;
                if (text != null && !text.isBlank()) {
                    return new ChatReply(text.trim(), nextId, "gemini", model);
                }
            } else {
                log.warn("Gemini Interactions API returned HTTP {}: {}", response.statusCode(),
                        response.body() != null ? response.body().substring(0, Math.min(240, response.body().length())) : "");
            }
        } catch (Exception ex) {
            log.warn("Gemini chat request failed, falling back to local FoodBridge assistant: {}", ex.getMessage());
        }

        return new ChatReply(localFallbackReply(userMessage, stats), null, "local-fallback", "rule-based");
    }

    /** Reusable Gemini single-turn generation helper for demand forecasting & analytics summaries. */
    public String generateInsight(String systemPrompt, String prompt) {
        if (apiKey.isBlank()) return null;
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("system_instruction", systemPrompt);
            body.put("input", prompt);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(INTERACTIONS_ENDPOINT))
                    .timeout(Duration.ofSeconds(12))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();

            HttpResponse<String> response = client().send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                JsonNode root = objectMapper.readTree(response.body());
                String text = extractReplyText(root);
                if (text != null && !text.isBlank()) return text.trim();
            }
        } catch (Exception ex) {
            log.warn("Gemini insight request failed: {}", ex.getMessage());
        }
        return null;
    }

    public String getModelName() {
        return apiKey.isBlank() ? "statistical-model" : model;
    }

    private String extractReplyText(JsonNode root) {
        // Interactions API returns steps[] (model_output / model_turn -> content[] -> text)
        JsonNode steps = root.path("steps");
        if (steps.isArray()) {
            StringBuilder lastModelText = new StringBuilder();
            for (JsonNode step : steps) {
                String type = step.path("type").asText("");
                if ("model_output".equals(type) || "model_turn".equals(type)) {
                    StringBuilder turnText = new StringBuilder();
                    JsonNode content = step.path("content");
                    if (content.isArray()) {
                        for (JsonNode part : content) {
                            if (part.hasNonNull("text")) {
                                if (!turnText.isEmpty()) turnText.append('\n');
                                turnText.append(part.get("text").asText());
                            }
                        }
                    }
                    if (!turnText.isEmpty()) {
                        lastModelText = turnText;
                    }
                }
            }
            if (!lastModelText.isEmpty()) {
                return lastModelText.toString();
            }
        }
        // Fallback: outputs[] array if returned by preview/v1beta variant
        JsonNode outputs = root.path("outputs");
        if (outputs.isArray()) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode out : outputs) {
                if (out.hasNonNull("text")) {
                    if (!sb.isEmpty()) sb.append('\n');
                    sb.append(out.get("text").asText());
                }
            }
            if (!sb.isEmpty()) return sb.toString();
        }
        return null;
    }

    private String buildSystemInstruction(PlatformStats stats, String actorRole, String actorIdentity, String language) {
        String roleContext = actorRole != null
                ? "The user is currently signed in as " + actorRole + (actorIdentity != null ? " (" + actorIdentity + ")" : "") + "."
                : "The user is browsing as a guest.";
        String langName = switch (language != null ? language.toLowerCase(Locale.ROOT) : "en") {
            case "hi" -> "Hindi (हिन्दी)";
            case "kn" -> "Kannada (ಕನ್ನಡ)";
            case "ta" -> "Tamil (தமிழ்)";
            case "es" -> "Spanish (Español)";
            default -> "English";
        };
        String langRule = "English".equals(langName)
                ? "Reply in clear English."
                : "IMPORTANT: Reply naturally in " + langName + " (matching the user's selected UI language), while keeping FoodBridge feature names clear.";
        return """
                You are BridgeBot, the friendly, concise AI assistant for FoodBridge — a Food Waste Redistribution Platform connecting food donors, verified NGOs, and volunteer couriers.
                %s
                %s
                Live Platform Snapshot:
                - Estimated meals rescued: %d
                - Surplus food redistributed: %.1f kg
                - CO2e emissions prevented: %.1f kg (FAO / Poore & Nemecek category footprint)
                - Freshwater saved: %,.0f liters
                - Active surplus listings right now: %d
                - Registered NGOs: %d | Active Volunteers: %d | Completed Deliveries: %d

                Key FoodBridge Guidelines:
                - Donors post surplus food under Donor Portal -> Add Food Donation, upload food photos, set preparation time & safe deadline, and can download PDF Sustainability Impact Certificates from their dashboard.
                - NGOs browse Available Food (Grid or Map view), request partial or full servings safely (concurrency-locked against overbooking), and track deliveries in real time.
                - Volunteers claim assignments, inspect pickup-to-dropoff routes on the interactive map, share live GPS, optimize multi-stop routes, and verify handover using the Donor's 4-digit PIN or Camera QR Scanner.
                - CRITICAL FOOD SAFETY RULE: Automated countdown timers and USDA FoodKeeper estimates are strictly advisory — NEVER tell a user food is safe based only on a timer; always emphasize physical sensory and temperature verification (> 60°C hot or <= 4°C chilled).
                - Keep replies concise (3–6 short sentences or bullet points), warm, practical, and directly actionable.
                """.formatted(
                roleContext,
                langRule,
                stats.totalMealsRescued(),
                stats.totalFoodWeightKg(),
                stats.co2PreventedKg(),
                stats.waterSavedLiters(),
                stats.activeListings(),
                stats.totalNgos(),
                stats.activeVolunteers(),
                stats.completedDeliveries()
        );
    }

    private String localFallbackReply(String msg, PlatformStats stats) {
        String q = msg != null ? msg.toLowerCase(Locale.ROOT) : "";
        if (q.contains("safe") || q.contains("expire") || q.contains("storage") || q.contains("allergen") || q.contains("shelf")) {
            return "FoodBridge uses USDA FoodKeeper guidelines as an advisory reference: keep cooked meals hot above 60°C or chilled at ≤ 4°C (4–6h window), dairy strictly chilled at 2–4°C, and bakery in clean dry cartons. Always declare allergens and perform a physical sensory & temperature check before serving — never rely solely on an automated countdown timer.";
        }
        if (q.contains("qr") || q.contains("pin") || q.contains("deliver") || q.contains("volunteer")) {
            return "Volunteers can accept open tasks in Available Assignments, view the live pickup-to-dropoff route map on Delivery Details, and tap 'Scan QR with Camera' (or enter the Donor's 4-digit Handover PIN) to verify pickup and delivery securely.";
        }
        if (q.contains("impact") || q.contains("stat") || q.contains("co2") || q.contains("water") || q.contains("certificate")) {
            return String.format(
                    "Right now FoodBridge has rescued %,d estimated meals (%.1f kg of food), preventing %.1f kg of CO₂e and saving %,.0f liters of freshwater across %d completed deliveries! Donors can download their branded PDF Sustainability Impact Certificate right from the Donor Dashboard.",
                    stats.totalMealsRescued(), stats.totalFoodWeightKg(), stats.co2PreventedKg(), stats.waterSavedLiters(), stats.completedDeliveries()
            );
        }
        if (q.contains("post") || q.contains("donor") || q.contains("donate")) {
            return "To share surplus food, sign in as a Donor and open 'Add Food Donation'. Pick your food category to auto-fill USDA FoodKeeper shelf-life tips, enter ingredients to auto-detect allergens, pin your pickup location, and publish — top Smart-Matched NGOs are alerted immediately.";
        }
        if (q.contains("ngo") || q.contains("request") || q.contains("claim")) {
            return "NGOs can explore Available Food in Grid or Map view, filter by category/dietary type/city, and request partial or full servings. Once the Donor accepts, you'll receive a 4-digit Handover PIN and verification QR code in My Requests.";
        }
        return String.format(
                "Hi! I'm BridgeBot, your FoodBridge assistant. There are currently %d active surplus listings and %,d meals rescued across our network. Ask me about posting donations, food safety & allergens, QR/PIN verification, NGO requests, or impact certificates!",
                stats.activeListings(), stats.totalMealsRescued()
        );
    }
}
