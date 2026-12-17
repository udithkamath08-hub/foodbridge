package com.foodbridge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:foodbridge_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class FoodBridgeIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String loginAndGetToken(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void testAllRequiredRestEndpointsAndNormalizedEntities() throws Exception {
        String donorToken = loginAndGetToken("donor@foodbridge.org", "Donor@123");
        String ngoToken = loginAndGetToken("ngo@foodbridge.org", "Ngo@123");
        String volToken = loginAndGetToken("volunteer@foodbridge.org", "Volunteer@123");
        String adminToken = loginAndGetToken("admin@foodbridge.org", "Admin@123");

        // 0. Static organized frontend assets (/pages/*, /css/*, /js/*, /images/*) & root forwarder
        mockMvc.perform(get("/")).andExpect(status().isOk());
        mockMvc.perform(get("/pages/index.html")).andExpect(status().isOk());
        mockMvc.perform(get("/css/style.css")).andExpect(status().isOk());
        mockMvc.perform(get("/js/api.js")).andExpect(status().isOk());
        mockMvc.perform(get("/images/logo-leaf.svg")).andExpect(status().isOk());

        // 1. Donations CRUD: POST / GET / PUT / DELETE /api/donations
        Map<String, Object> payload = Map.ofEntries(
                Map.entry("title", "Corporate Summit Rice & Curry"),
                Map.entry("description", "Fresh untouched trays"),
                Map.entry("category", "COOKED_MEALS"),
                Map.entry("dietaryType", "VEGETARIAN"),
                Map.entry("ingredients", "Rice, lentils, paneer"),
                Map.entry("allergens", "Dairy"),
                Map.entry("totalServings", 60),
                Map.entry("estimatedWeightKg", 24.0),
                Map.entry("pickupAddress", "42 Indiranagar Main Rd"),
                Map.entry("city", "Bengaluru"),
                Map.entry("storageNotes", "Keep hot > 60C"),
                Map.entry("preparedAt", LocalDateTime.now().minusHours(1).toString()),
                Map.entry("expiresAt", LocalDateTime.now().plusHours(7).toString())
        );

        MvcResult createdRes = mockMvc.perform(post("/api/donations")
                        .header("Authorization", "Bearer " + donorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.remainingServings").value(60))
                .andReturn();
        long donationId = objectMapper.readTree(createdRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(get("/api/donations")).andExpect(status().isOk());
        mockMvc.perform(get("/api/donations/" + donationId)).andExpect(status().isOk());
        mockMvc.perform(put("/api/donations/" + donationId)
                        .header("Authorization", "Bearer " + donorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("pickupWindow", "Tonight 7-9 PM"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pickupWindow").value("Tonight 7-9 PM"));

        // Smart Matching + ZXing QR
        mockMvc.perform(get("/api/donations/" + donationId + "/matches")
                        .header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].matchScore").isNumber());
        mockMvc.perform(get("/api/qr/listing/" + donationId))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));

        // 2. NGOs: GET /api/ngos, GET /api/ngos/{id}, PUT /api/ngos/{id}/verify
        MvcResult ngosRes = mockMvc.perform(get("/api/ngos")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode ngosArr = objectMapper.readTree(ngosRes.getResponse().getContentAsString());
        assertThat(ngosArr.size()).isGreaterThanOrEqualTo(3);
        long firstNgoId = ngosArr.get(0).get("id").asLong();

        mockMvc.perform(get("/api/ngos/" + firstNgoId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/ngos/" + firstNgoId + "/verify")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "VERIFIED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));

        // 3. Requests: POST /api/requests, GET /api/requests, PUT /api/requests/{id}/accept
        MvcResult reqRes = mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + ngoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "listingId", donationId,
                                "requestedServings", 25,
                                "needsVolunteer", true,
                                "dropoffAddress", "210 Koramangala 4th Block",
                                "dropoffCity", "Bengaluru"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode reqJson = objectMapper.readTree(reqRes.getResponse().getContentAsString());
        long requestId = reqJson.get("id").asLong();
        String pin = reqJson.get("handoverCode").asText();

        mockMvc.perform(get("/api/qr/request/" + requestId)
                        .header("Authorization", "Bearer " + ngoToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));

        mockMvc.perform(get("/api/requests").header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/requests/" + requestId + "/accept")
                        .header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trackingStatus").value("ACCEPTED"));

        // 4. Assignments & Deliveries: GET /api/assignments, PUT /api/assignments/{id}/accept, PUT /api/deliveries/{id}/pickup & /confirm
        MvcResult asgRes = mockMvc.perform(get("/api/assignments").header("Authorization", "Bearer " + volToken))
                .andExpect(status().isOk())
                .andReturn();
        Long assignmentId = null;
        Long deliveryId = null;
        for (JsonNode n : objectMapper.readTree(asgRes.getResponse().getContentAsString())) {
            if (n.get("requestId").asLong() == requestId) {
                assignmentId = n.get("assignmentId").asLong();
                deliveryId = n.get("id").asLong();
                break;
            }
        }
        assertThat(assignmentId).isNotNull();

        mockMvc.perform(put("/api/assignments/" + assignmentId + "/accept")
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"));

        mockMvc.perform(put("/api/deliveries/" + deliveryId + "/pickup")
                        .header("Authorization", "Bearer " + volToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("handoverCode", pin, "deliveryNotes", "Hot trays collected"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PICKED_UP"));

        mockMvc.perform(put("/api/deliveries/" + deliveryId + "/confirm")
                        .header("Authorization", "Bearer " + volToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("deliveryNotes", "Confirmed by shelter"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"));

        // 5. Role Dashboards: GET /api/dashboard/{donor|ngo|volunteer|admin}
        mockMvc.perform(get("/api/dashboard/donor").header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servingsShared").isNumber());
        mockMvc.perform(get("/api/dashboard/ngo").header("Authorization", "Bearer " + ngoToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servingsSecured").isNumber());
        mockMvc.perform(get("/api/dashboard/volunteer").header("Authorization", "Bearer " + volToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mealsDelivered").isNumber());
        mockMvc.perform(get("/api/dashboard/admin").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stats.totalListings").isNumber());

        // 6. DELETE /api/donations/{id}
        mockMvc.perform(delete("/api/donations/" + donationId)
                        .header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void testSecurityRbacOwnershipAndPasswordNonExposure() throws Exception {
        String donor1Token = loginAndGetToken("donor@foodbridge.org", "Donor@123");
        String donor2Token = loginAndGetToken("bakery@foodbridge.org", "Donor@123");
        String ngo1Token = loginAndGetToken("ngo@foodbridge.org", "Ngo@123");
        String ngo2Token = loginAndGetToken("shelter@foodbridge.org", "Ngo@123");
        String adminToken = loginAndGetToken("admin@foodbridge.org", "Admin@123");

        // 1. Unauthenticated access to protected endpoints -> 401 JSON
        mockMvc.perform(get("/api/dashboard/donor"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        mockMvc.perform(get("/api/donations/my"))
                .andExpect(status().isUnauthorized());

        // 2. Role-based access control -> 403 Forbidden
        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + ngo1Token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        mockMvc.perform(post("/api/donations").header("Authorization", "Bearer " + ngo1Token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/requests").header("Authorization", "Bearer " + donor1Token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());

        // 3. Record ownership: Donor 2 cannot edit or delete Donor 1's donation (#1)
        mockMvc.perform(put("/api/donations/1")
                        .header("Authorization", "Bearer " + donor2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "Unauthorized Edit"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/donations/1")
                        .header("Authorization", "Bearer " + donor2Token))
                .andExpect(status().isForbidden());

        // Record ownership: NGO 2 cannot access NGO 1's private completed delivery (#2 belongs to NGO 1)
        MvcResult delListRes = mockMvc.perform(get("/api/admin/deliveries")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        Long ngo1AssignedDeliveryId = null;
        for (JsonNode d : objectMapper.readTree(delListRes.getResponse().getContentAsString())) {
            if ("HopeHarvest Community Kitchen".equals(d.get("ngoOrganization").asText())
                    && !"OPEN".equals(d.get("status").asText())) {
                ngo1AssignedDeliveryId = d.get("id").asLong();
                break;
            }
        }
        assertThat(ngo1AssignedDeliveryId).isNotNull();
        mockMvc.perform(get("/api/deliveries/" + ngo1AssignedDeliveryId)
                        .header("Authorization", "Bearer " + ngo2Token))
                .andExpect(status().isForbidden());

        // 4. Sensitive data check: never expose password or passwordHash in user APIs
        String meBody = mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + donor1Token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(meBody).doesNotContain("passwordHash").doesNotContain("Donor@123");

        String usersBody = mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(usersBody).doesNotContain("passwordHash");
    }

    @Test
    void testConcurrentRequestsNeverOverbookDonation() throws Exception {
        String donorToken = loginAndGetToken("donor@foodbridge.org", "Donor@123");
        String ngo1Token = loginAndGetToken("ngo@foodbridge.org", "Ngo@123");
        String ngo2Token = loginAndGetToken("shelter@foodbridge.org", "Ngo@123");

        MvcResult createdRes = mockMvc.perform(post("/api/donations")
                        .header("Authorization", "Bearer " + donorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("title", "Limited 50-Serving Fresh Meals"),
                                Map.entry("description", "Concurrency lock test batch"),
                                Map.entry("category", "COOKED_MEALS"),
                                Map.entry("dietaryType", "VEGETARIAN"),
                                Map.entry("totalServings", 50),
                                Map.entry("estimatedWeightKg", 20.0),
                                Map.entry("pickupAddress", "Indiranagar"),
                                Map.entry("city", "Bengaluru"),
                                Map.entry("expiresAt", LocalDateTime.now().plusHours(6).toString())
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long donationId = objectMapper.readTree(createdRes.getResponse().getContentAsString()).get("id").asLong();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch gate = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        for (String token : List.of(ngo1Token, ngo2Token)) {
            futures.add(pool.submit(() -> {
                gate.await();
                return mockMvc.perform(post("/api/requests")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                        "listingId", donationId,
                                        "requestedServings", 35,
                                        "needsVolunteer", false,
                                        "dropoffAddress", "Shelter Rd",
                                        "dropoffCity", "Bengaluru"
                                ))))
                        .andReturn().getResponse().getStatus();
            }));
        }

        gate.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> f : futures) statuses.add(f.get(10, TimeUnit.SECONDS));
        pool.shutdown();

        long succeeded = statuses.stream().filter(s -> s == 201).count();
        long rejected = statuses.stream().filter(s -> s == 409 || s == 400).count();
        assertThat(succeeded).isEqualTo(1);
        assertThat(rejected).isEqualTo(1);

        mockMvc.perform(get("/api/donations/" + donationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingServings").value(15));
    }

    @Test
    void testSection9SecurityHardeningAndRateLimiting() throws Exception {
        String donorToken = loginAndGetToken("donor@foodbridge.org", "Donor@123");
        String ngo1Token = loginAndGetToken("ngo@foodbridge.org", "Ngo@123");
        String ngo2Token = loginAndGetToken("shelter@foodbridge.org", "Ngo@123");
        String volToken = loginAndGetToken("volunteer@foodbridge.org", "Volunteer@123");
        String adminToken = loginAndGetToken("admin@foodbridge.org", "Admin@123");

        // 1. Auth required for NGO directory, smart matches, and request QR
        mockMvc.perform(get("/api/ngos")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/donations/1/matches")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/qr/request/1")).andExpect(status().isUnauthorized());

        // 2. Non-admin receives redacted NgoSummary.publicView(); Admin receives full details
        MvcResult ngoView = mockMvc.perform(get("/api/ngos")
                        .header("Authorization", "Bearer " + ngo1Token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode ngoFirstPublic = objectMapper.readTree(ngoView.getResponse().getContentAsString()).get(0);
        assertThat(ngoFirstPublic.get("email").isNull()).isTrue();
        assertThat(ngoFirstPublic.get("registrationNumber").isNull()).isTrue();
        assertThat(ngoFirstPublic.get("phone").isNull()).isTrue();

        MvcResult adminView = mockMvc.perform(get("/api/ngos")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode ngoFirstAdmin = objectMapper.readTree(adminView.getResponse().getContentAsString()).get(0);
        assertThat(ngoFirstAdmin.get("email").asText()).isNotBlank();

        // 3. Create donation & request to verify distribution redaction, QR RBAC, and handover PIN throttling
        MvcResult createdRes = mockMvc.perform(post("/api/donations")
                        .header("Authorization", "Bearer " + donorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("title", "Security Audit Fresh Meal Batch"),
                                Map.entry("description", "Balanced cooked meal boxes"),
                                Map.entry("category", "COOKED_MEALS"),
                                Map.entry("dietaryType", "VEGAN"),
                                Map.entry("totalServings", 20),
                                Map.entry("estimatedWeightKg", 8.0),
                                Map.entry("pickupAddress", "100 MG Road"),
                                Map.entry("city", "Bengaluru"),
                                Map.entry("expiresAt", LocalDateTime.now().plusHours(6).toString())
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long donationId = objectMapper.readTree(createdRes.getResponse().getContentAsString()).get("id").asLong();

        // Donor cannot forge COMPLETED status via PUT /api/donations/{id}
        mockMvc.perform(put("/api/donations/" + donationId)
                        .header("Authorization", "Bearer " + donorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isForbidden());

        MvcResult reqRes = mockMvc.perform(post("/api/requests")
                        .header("Authorization", "Bearer " + ngo1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "listingId", donationId,
                                "requestedServings", 10,
                                "needsVolunteer", true,
                                "dropoffAddress", "77 Koramangala 6th Block",
                                "dropoffCity", "Bengaluru"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long requestId = objectMapper.readTree(reqRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(put("/api/requests/" + requestId + "/accept")
                        .header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isOk());

        // Public GET /api/donations/{id}/requests strips handoverCode & qrVerificationToken & private PII
        MvcResult publicDist = mockMvc.perform(get("/api/donations/" + donationId + "/requests"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode distNode = objectMapper.readTree(publicDist.getResponse().getContentAsString()).get(0);
        assertThat(distNode.get("handoverCode").isNull()).isTrue();
        assertThat(distNode.get("qrVerificationToken").isNull()).isTrue();
        assertThat(distNode.get("ngoPhone").isNull()).isTrue();
        assertThat(distNode.get("dropoffAddress").isNull()).isTrue();

        // QR access restricted to Admin, Donor owner, Receiving NGO (Volunteer & other NGO rejected with 403)
        mockMvc.perform(get("/api/qr/request/" + requestId).header("Authorization", "Bearer " + volToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/qr/request/" + requestId).header("Authorization", "Bearer " + ngo2Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/qr/request/" + requestId).header("Authorization", "Bearer " + ngo1Token))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));

        // Claim assignment as volunteer and confirm volunteer NEVER receives handoverCodeHint or qrVerificationToken
        MvcResult asgRes = mockMvc.perform(get("/api/assignments").header("Authorization", "Bearer " + volToken))
                .andExpect(status().isOk()).andReturn();
        Long assignmentId = null;
        Long deliveryId = null;
        for (JsonNode n : objectMapper.readTree(asgRes.getResponse().getContentAsString())) {
            if (n.get("requestId").asLong() == requestId) {
                assignmentId = n.get("assignmentId").asLong();
                deliveryId = n.get("id").asLong();
                break;
            }
        }
        assertThat(assignmentId).isNotNull();

        MvcResult claimed = mockMvc.perform(put("/api/assignments/" + assignmentId + "/accept")
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isOk()).andReturn();
        JsonNode claimedJson = objectMapper.readTree(claimed.getResponse().getContentAsString());
        assertThat(claimedJson.get("handoverCodeHint").isNull()).isTrue();
        assertThat(claimedJson.get("qrVerificationToken").isNull()).isTrue();

        // Missing PIN/QR on pickup is rejected with 400
        mockMvc.perform(put("/api/deliveries/" + deliveryId + "/pickup")
                        .header("Authorization", "Bearer " + volToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        // 5 invalid handover PIN attempts -> 400, 6th attempt -> 429 Too Many Requests
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(put("/api/deliveries/" + deliveryId + "/pickup")
                            .header("Authorization", "Bearer " + volToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("handoverCode", "0000"))))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(put("/api/deliveries/" + deliveryId + "/pickup")
                        .header("Authorization", "Bearer " + volToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("handoverCode", "0000"))))
                .andExpect(status().isTooManyRequests());

        // 4. Upload validation: NGO gets 403, fake text disguised as .jpg gets 400, valid PNG magic bytes succeed for Donor
        MockMultipartFile fakeImg = new MockMultipartFile(
                "file", "evil.jpg", "image/jpeg", "<html>not-an-image</html>".getBytes());
        mockMvc.perform(multipart("/api/uploads").file(fakeImg)
                        .header("Authorization", "Bearer " + ngo1Token))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/uploads").file(fakeImg)
                        .header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isBadRequest());

        byte[] pngMagic = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D};
        MockMultipartFile validPng = new MockMultipartFile("file", "meal.png", "image/png", pngMagic);
        mockMvc.perform(multipart("/api/uploads").file(validPng)
                        .header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").isNotEmpty());

        // 5. Login brute-force limiter -> 5 bad logins yield 401, 6th yields 429
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Lockout Target",
                                "email", "lockout-target@foodbridge.org",
                                "password", "ValidPass@123",
                                "role", "DONOR",
                                "city", "Bengaluru"
                        ))))
                .andExpect(status().isCreated());

        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "email", "lockout-target@foodbridge.org",
                                    "password", "WrongPass" + i))))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "lockout-target@foodbridge.org",
                                "password", "ValidPass@123"))))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void testDatasetsDistancePdfCsvAndAiChat() throws Exception {
        String donorToken = loginAndGetToken("donor@foodbridge.org", "Donor@123");
        String ngoToken = loginAndGetToken("ngo@foodbridge.org", "Ngo@123");
        String adminToken = loginAndGetToken("admin@foodbridge.org", "Admin@123");

        // 1. Lightweight health endpoint & food science datasets
        mockMvc.perform(get("/api/public/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/public/datasets/food-safety"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6));

        mockMvc.perform(post("/api/public/datasets/analyze")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "category", "DAIRY",
                                "weightKg", 10.0,
                                "ingredients", "Fresh milk, paneer, wheat bread, roasted cashews"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.co2eSavedKg").value(45.0))
                .andExpect(jsonPath("$.waterSavedLiters").value(10200.0))
                .andExpect(jsonPath("$.recommendedShelfLifeHours").value(12))
                .andExpect(jsonPath("$.detectedAllergens", org.hamcrest.Matchers.hasItems("Dairy", "Gluten (Wheat)", "Tree Nuts")));

        // 2. Real Haversine distance on Smart NGO Matches + waterSavedLiters in stats
        mockMvc.perform(get("/api/donations/1/matches").header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].distanceKm").isNumber())
                .andExpect(jsonPath("$[0].latitude").isNumber());

        mockMvc.perform(get("/api/public/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.waterSavedLiters").isNumber());

        // 3. OpenPDF Donor Impact Certificate (Donor/Admin allowed, NGO forbidden)
        mockMvc.perform(get("/api/reports/donor/certificate.pdf").header("Authorization", "Bearer " + ngoToken))
                .andExpect(status().isForbidden());

        byte[] pdfBytes = mockMvc.perform(get("/api/reports/donor/certificate.pdf").header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdfBytes, 0, 5)).isEqualTo("%PDF-");

        // 4. Admin CSV exports (Admin allowed, Donor forbidden)
        mockMvc.perform(get("/api/reports/export/donations.csv").header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isForbidden());

        String csv = mockMvc.perform(get("/api/reports/export/donations.csv").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(csv).startsWith("ID,Title,Donor,Category");

        mockMvc.perform(get("/api/reports/export/users.csv").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/reports/export/deliveries.csv").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        // 5. AI Chat endpoint (returns grounded reply; rejects blank prompt with 400)
        mockMvc.perform(post("/api/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("message", ""))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + donorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("message", "What is our live CO2 and water impact?", "language", "hi"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").isNotEmpty());
    }

    @Test
    void testRoadmapFeaturesDemandForecastOtpAndLiveGps() throws Exception {
        String adminToken = loginAndGetToken("admin@foodbridge.org", "Admin@123");
        String donorToken = loginAndGetToken("donor@foodbridge.org", "Donor@123");
        String volToken = loginAndGetToken("volunteer@foodbridge.org", "Volunteer@123");

        // 1. AI Demand Prediction & Advanced Waste Analytics
        mockMvc.perform(get("/api/analytics/demand-forecast").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wasteEfficiency.rescueEfficiencyPct").isNumber())
                .andExpect(jsonPath("$.categoryForecasts").isArray())
                .andExpect(jsonPath("$.cityHotspots").isArray())
                .andExpect(jsonPath("$.aiRecommendations").isArray());

        // Volunteer cannot access admin/donor/ngo demand forecast
        mockMvc.perform(get("/api/analytics/demand-forecast").header("Authorization", "Bearer " + volToken))
                .andExpect(status().isForbidden());

        // 2. Email & SMS OTP Verification flow
        mockMvc.perform(get("/api/auth/verification/status").header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("donor@foodbridge.org"));

        MvcResult sendRes = mockMvc.perform(post("/api/auth/verification/send")
                        .header("Authorization", "Bearer " + donorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("channel", "SMS"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.channel").value("SMS"))
                .andReturn();
        String previewCode = objectMapper.readTree(sendRes.getResponse().getContentAsString()).path("demoPreviewCode").asText();
        assertThat(previewCode).matches("\\d{6}");

        mockMvc.perform(post("/api/auth/verification/verify")
                        .header("Authorization", "Bearer " + donorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("channel", "SMS", "code", previewCode))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phoneVerified").value(true));

        // 3. Live Volunteer GPS & Multi-Stop Route Optimization
        mockMvc.perform(get("/api/deliveries/my/optimized-route")
                        .header("Authorization", "Bearer " + volToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stops").isArray());

        MvcResult myDelRes = mockMvc.perform(get("/api/deliveries/my").header("Authorization", "Bearer " + volToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode myDeliveries = objectMapper.readTree(myDelRes.getResponse().getContentAsString());
        if (myDeliveries.isArray() && !myDeliveries.isEmpty()) {
            long delId = myDeliveries.get(0).get("id").asLong();
            mockMvc.perform(put("/api/deliveries/" + delId + "/location")
                            .header("Authorization", "Bearer " + volToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("latitude", 12.9611, "longitude", 77.6387))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.currentLatitude").value(12.9611))
                    .andExpect(jsonPath("$.currentLongitude").value(77.6387));
        }
    }
}
