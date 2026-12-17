package com.foodbridge.config;

import com.foodbridge.enums.*;

import com.foodbridge.entity.*;
import com.foodbridge.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@ConditionalOnProperty(name = "foodbridge.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final DonorRepository donorRepository;
    private final NgoRepository ngoRepository;
    private final VolunteerRepository volunteerRepository;
    private final FoodDonationRepository donationRepository;
    private final DonationRequestRepository requestRepository;
    private final VolunteerAssignmentRepository assignmentRepository;
    private final DeliveryRepository deliveryRepository;
    private final FeedbackRepository feedbackRepository;
    private final NotificationRepository notificationRepository;
    private final ActivityLogRepository activityLogRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(
            UserRepository userRepository,
            DonorRepository donorRepository,
            NgoRepository ngoRepository,
            VolunteerRepository volunteerRepository,
            FoodDonationRepository donationRepository,
            DonationRequestRepository requestRepository,
            VolunteerAssignmentRepository assignmentRepository,
            DeliveryRepository deliveryRepository,
            FeedbackRepository feedbackRepository,
            NotificationRepository notificationRepository,
            ActivityLogRepository activityLogRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.donorRepository = donorRepository;
        this.ngoRepository = ngoRepository;
        this.volunteerRepository = volunteerRepository;
        this.donationRepository = donationRepository;
        this.requestRepository = requestRepository;
        this.assignmentRepository = assignmentRepository;
        this.deliveryRepository = deliveryRepository;
        this.feedbackRepository = feedbackRepository;
        this.notificationRepository = notificationRepository;
        this.activityLogRepository = activityLogRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) return;

        // 1. Users + Normalized Role Profiles (Donor, NGO, Volunteer)
        User admin = createUser("Meera Nair", "admin@foodbridge.org", "Admin@123", Role.ADMIN,
                "+91-98000-00001", "100 Residency Road, Indiranagar", "Bengaluru");

        User d1User = createUser("Rohan Kapoor", "donor@foodbridge.org", "Donor@123", Role.DONOR,
                "+91-98450-11223", "42 12th Main Road, Indiranagar", "Bengaluru");
        Donor donor1 = createDonor(d1User, "Saffron Courtyard Kitchen", "Restaurant", "FSSAI-KA-2026-4410");

        User d2User = createUser("Elena Rossi", "bakery@foodbridge.org", "Donor@123", Role.DONOR,
                "+91-98450-22334", "18 Church Street, MG Road", "Bengaluru");
        Donor donor2 = createDonor(d2User, "Hearth & Grain Artisan Bakery", "Bakery", "FSSAI-KA-2026-7721");

        User d3User = createUser("Vikram Deshmukh", "hotel@foodbridge.org", "Donor@123", Role.DONOR,
                "+91-98450-33445", "75 Outer Ring Road, Whitefield", "Bengaluru");
        Donor donor3 = createDonor(d3User, "Grand Banyan Hotel & Banquets", "Hotel & Events", "FSSAI-KA-2026-8890");

        User n1User = createUser("Ananya Sharma", "ngo@foodbridge.org", "Ngo@123", Role.NGO,
                "+91-99001-44556", "210 Koramangala 4th Block", "Bengaluru");
        NGO ngo1 = createNgo(n1User, "HopeHarvest Community Kitchen", "NGO / Shelter", "NGO-BLR-80G-9941",
                "Registered charitable trust serving 450 daily meals in Koramangala & BTM.",
                VerificationStatus.VERIFIED, "COOKED_MEALS,BAKERY,DAIRY", 200);

        User n2User = createUser("Samuel Thomas", "shelter@foodbridge.org", "Ngo@123", Role.NGO,
                "+91-99001-55667", "14 Jayanagar 3rd Block", "Bengaluru");
        NGO ngo2 = createNgo(n2User, "Sunrise Youth & Elder Shelter", "Charitable Trust", "NGO-BLR-12A-5512",
                "Residential shelter for 120 youth and elderly citizens in Jayanagar.",
                VerificationStatus.VERIFIED, "COOKED_MEALS,PRODUCE,PACKAGED", 140);

        User n3User = createUser("Farah Qureshi", "caretrust@foodbridge.org", "Ngo@123", Role.NGO,
                "+91-99001-88990", "Phase 1, Electronic City", "Bengaluru");
        createNgo(n3User, "NourishAll Foundation", "Community Food Bank", "NGO-KA-2026-PENDING-309",
                "Newly registered community pantry serving migrant families in Electronic City. 80G & Trust deed submitted.",
                VerificationStatus.PENDING, "PRODUCE,BAKERY,PACKAGED,BEVERAGES", 180);

        User v1User = createUser("Aarav Menon", "volunteer@foodbridge.org", "Volunteer@123", Role.VOLUNTEER,
                "+91-97400-66778", "HSR Layout Sector 2", "Bengaluru");
        Volunteer vol1 = createVolunteer(v1User, "EV Scooter + Thermal Box", "DL-KA01-9918");

        User v2User = createUser("Priya Kulkarni", "priya.vol@foodbridge.org", "Volunteer@123", Role.VOLUNTEER,
                "+91-97400-77889", "Malleshwaram 8th Cross", "Bengaluru");
        Volunteer vol2 = createVolunteer(v2User, "Hatchback Car", "DL-KA03-4412");

        LocalDateTime now = LocalDateTime.now();

        // 2. FoodDonations
        FoodDonation l1 = createDonation(donor1,
                "Fresh Vegetable Dum Biryani & Raita Trays",
                "Prepared for a corporate lunch buffet that ended early. Hygienically packed in sealed foil catering trays, kept hot above 65Â°C. Includes cucumber mint raita.",
                FoodCategory.COOKED_MEALS, DietaryType.VEGETARIAN,
                "Basmati rice, seasonal vegetables, saffron, whole spices, yogurt, cucumber, mint",
                "Dairy (yogurt raita), traces of cashews",
                65, 40, 28.0, "65 meal portions (4 trays)", "42 12th Main Road, Indiranagar", "Bengaluru",
                12.9718, 77.6412, "Today 6:00 PM â€“ 9:30 PM", "Keep hot above 60Â°C or refrigerate within 2 hrs",
                "https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?auto=format&fit=crop&w=900&q=80",
                now.minusHours(2), now.plusHours(6), ListingStatus.PARTIALLY_CLAIMED);

        FoodDonation l2 = createDonation(donor2,
                "Artisan Sourdough Loaves, Croissants & Multigrain Rolls",
                "Same-day morning bake surplus from our artisan bakery. Soft whole-wheat boules, multigrain dinner rolls, and butter croissants neatly boxed in food-grade cartons.",
                FoodCategory.BAKERY, DietaryType.VEGETARIAN,
                "Organic wheat flour, sourdough starter, butter, oats, flax seeds, sea salt",
                "Gluten (Wheat), Dairy (Butter in croissants)",
                90, 60, 22.5, "30 loaves + 60 pastries", "18 Church Street, MG Road", "Bengaluru",
                12.9752, 77.6045, "Today 5:30 PM â€“ 9:00 PM", "Ambient dry storage; best consumed within 24 hrs",
                "https://images.unsplash.com/photo-1509440159596-0249088772ff?auto=format&fit=crop&w=900&q=80",
                now.minusHours(5), now.plusHours(14), ListingStatus.PARTIALLY_CLAIMED);

        createDonation(donor3,
                "Conference Gala Buffet: Herb Rice, Dal Makhani & Paneer Tikka",
                "Untouched backup chafing trays from an afternoon summit at Grand Banyan Hotel. Sealed in food-safe thermal boxes with temperature logs verified by Executive Chef.",
                FoodCategory.COOKED_MEALS, DietaryType.VEGETARIAN,
                "Rice, black lentils, cottage cheese (paneer), tomatoes, cream, herbs, spices",
                "Dairy (Paneer, Cream)",
                120, 120, 52.0, "120 full plates (8 sealed boxes)", "75 Outer Ring Road, Whitefield", "Bengaluru",
                12.9698, 77.7499, "Today 7:00 PM â€“ 10:30 PM", "Thermal containers provided; consume within 5 hrs",
                "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?auto=format&fit=crop&w=900&q=80",
                now.minusHours(1), now.plusHours(5), ListingStatus.AVAILABLE);

        createDonation(donor3,
                "Organic Seasonal Farm Produce Crates (Tomatoes, Spinach, Apples)",
                "Fresh kitchen overstock of Grade-A seasonal vegetables and fruits from our morning farm delivery.",
                FoodCategory.PRODUCE, DietaryType.VEGAN,
                "Vine tomatoes, baby spinach, Shimla apples, carrots, bell peppers", "None",
                150, 150, 48.0, "4 crates (~48 kg)", "75 Outer Ring Road, Whitefield", "Bengaluru",
                12.9698, 77.7499, "Tomorrow 8:00 AM â€“ 2:00 PM", "Cool dry storage at 12â€“18Â°C",
                "https://images.unsplash.com/photo-1542838132-92c53300491e?auto=format&fit=crop&w=900&q=80",
                now.minusHours(3), now.plusHours(30), ListingStatus.AVAILABLE);

        createDonation(donor1,
                "Grilled Chicken Wraps & Lentil Soup Combos",
                "Individually wrapped nutritious lunch combos with protein wraps and hearty red lentil soup cups.",
                FoodCategory.COOKED_MEALS, DietaryType.HALAL,
                "Whole wheat tortilla, halal grilled chicken, red lentils, garlic, lettuce, olive oil",
                "Gluten (Wheat tortilla)",
                45, 45, 18.0, "45 sealed combo boxes", "42 12th Main Road, Indiranagar", "Bengaluru",
                12.9718, 77.6412, "Today 6:30 PM â€“ 8:30 PM", "Refrigerated at 4Â°C; insulated transport required",
                "https://images.unsplash.com/photo-1540189549336-e6e99c3679fe?auto=format&fit=crop&w=900&q=80",
                now.minusHours(3), now.plusHours(4), ListingStatus.AVAILABLE);

        FoodDonation l6 = createDonation(donor2,
                "Sealed Milk Cartons, Yogurt Cups & Fresh Fruit Smoothies",
                "Surplus chilled dairy and cold-pressed beverages from cafe inventory.",
                FoodCategory.DAIRY, DietaryType.GLUTEN_FREE,
                "Pasteurized toned milk, plain probiotic yogurt, mango & berry smoothies",
                "Dairy (Milk, Yogurt)",
                70, 0, 26.0, "70 chilled packs", "18 Church Street, MG Road", "Bengaluru",
                12.9752, 77.6045, "Completed earlier today", "Chilled insulated bags at 2â€“4Â°C",
                "https://images.unsplash.com/photo-1550583724-b2692b85b150?auto=format&fit=crop&w=900&q=80",
                now.minusHours(10), now.plusHours(20), ListingStatus.COMPLETED);

        FoodDonation l7 = createDonation(donor1,
                "Corporate Breakfast Box Surplus (Idli, Sambar & Fruit Bowls)",
                "Delivered earlier this week to Sunrise Youth & Elder Shelter.",
                FoodCategory.COOKED_MEALS, DietaryType.VEGETARIAN,
                "Steamed rice cakes (idli), lentil vegetable sambar, coconut chutney, papaya & melon",
                "Mustard seeds, Coconut",
                80, 0, 32.0, "80 breakfast packs", "42 12th Main Road, Indiranagar", "Bengaluru",
                12.9718, 77.6412, "Completed", "Hot boxes",
                "https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=900&q=80",
                now.minusDays(1), now.minusHours(12), ListingStatus.COMPLETED);

        // 3. DonationRequests + VolunteerAssignments + Deliveries
        DonationRequest reqOpen = createRequest(l2, ngo1, 30, true, "Evening meal support for 30 shelter residents.", RequestStatus.APPROVED, "4821", null, null);
        createAssignmentAndDelivery(reqOpen, null, AssignmentStatus.OPEN, DeliveryStatus.OPEN, 5.4, null, null, null, null);

        createRequest(l1, ngo2, 25, true, "Serving dinner at 8 PM for 25 elderly residents.", RequestStatus.PENDING, "7392", null, null);

        DonationRequest reqDone1 = createRequest(l6, ngo1, 70, true, "Chilled dairy packs received in great condition.", RequestStatus.DELIVERED, "5104", 5, "Super fresh and delivered right on time!");
        createAssignmentAndDelivery(reqDone1, vol1, AssignmentStatus.COMPLETED, DeliveryStatus.DELIVERED, 4.8,
                "Delivered in insulated cooler bags to kitchen supervisor.", now.minusHours(5), now.minusHours(4), now.minusHours(3));

        DonationRequest reqDone2 = createRequest(l7, ngo2, 80, true, "Breakfast packs served to children and elders.", RequestStatus.COMPLETED, "9042", 5, "Warm, hygienic, and deeply appreciated.");
        createAssignmentAndDelivery(reqDone2, vol2, AssignmentStatus.COMPLETED, DeliveryStatus.DELIVERED, 6.2,
                "Handed over cleanly at shelter reception.", now.minusDays(1).minusHours(3), now.minusDays(1).minusHours(2), now.minusDays(1).minusHours(1));

        // 4. Feedback / Complaints
        Feedback f1 = new Feedback();
        f1.setSubmittedBy(n1User);
        f1.setDonation(l6);
        f1.setRequest(reqDone1);
        f1.setCategory("PLATFORM_FEEDBACK");
        f1.setSubject("QR Code handover makes shelter intake super fast");
        f1.setMessage("Our kitchen coordinators love scanning the handover QR code. Could we also add a thermal-bag indicator on chilled dairy donations?");
        f1.setRating(5);
        f1.setStatus(ComplaintStatus.OPEN);
        feedbackRepository.save(f1);

        Feedback f2 = new Feedback();
        f2.setSubmittedBy(d1User);
        f2.setDonation(l7);
        f2.setRequest(reqDone2);
        f2.setCategory("DELIVERY_DELAY");
        f2.setSubject("Slight traffic delay on evening pickup");
        f2.setMessage("Yesterday's pickup was delayed by 15 minutes due to Indiranagar rain. Volunteer communicated well and food stayed warm.");
        f2.setStatus(ComplaintStatus.RESOLVED);
        f2.setAdminResponse("Thank you for flagging! Added 15-minute rain buffer alerts for evening volunteer dispatches.");
        feedbackRepository.save(f2);

        // 5. Notifications & Audit Logs
        seedNotification(d1User, "New NGO Food Request", "Sunrise Youth & Elder Shelter requested 25 servings of \"Fresh Vegetable Dum Biryani & Raita Trays\".", "ACTION");
        seedNotification(n1User, "Smart Match (100%): Conference Gala Buffet", "Grand Banyan Hotel posted 120 servings in Bengaluru matching your Cooked Meals preference!", "ACTION");
        seedNotification(n1User, "Bakery Request Accepted", "Hearth & Grain accepted your 30-serving bakery request. Handover PIN: 4821.", "SUCCESS");
        seedNotification(v1User, "Open Delivery Nearby", "New 5.4 km delivery from Hearth & Grain Artisan Bakery to HopeHarvest Community Kitchen is open!", "ACTION");
        seedNotification(admin, "1 NGO Verification Pending", "NourishAll Foundation submitted NGO registration details awaiting admin review.", "ACTION");

        seedLog(n3User, "NGO_VERIFICATION_SUBMITTED", "NourishAll Foundation submitted registration NGO-KA-2026-PENDING-309");
        seedLog(d1User, "DONATION_CREATED", "Posted 65 servings of Fresh Vegetable Dum Biryani & Raita Trays");
        seedLog(n2User, "FOOD_REQUESTED", "Requested 25 servings of Fresh Vegetable Dum Biryani & Raita Trays");
        seedLog(d2User, "REQUEST_ACCEPTED", "Accepted 30 servings bakery request for HopeHarvest Community Kitchen");
        seedLog(v1User, "DELIVERY_CONFIRMED", "Delivered 70 chilled dairy packs to HopeHarvest Community Kitchen");
    }

    private User createUser(String name, String email, String rawPass, Role role, String phone, String address, String city) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode(rawPass));
        u.setRole(role);
        u.setPhone(phone);
        u.setAddress(address);
        u.setCity(city);
        u.setActive(true);
        u.setEmailVerified(true);
        return userRepository.save(u);
    }

    private Donor createDonor(User user, String org, String type, String fssai) {
        Donor d = new Donor();
        d.setUser(user);
        d.setOrganizationName(org);
        d.setDonorType(type);
        d.setFssaiNumber(fssai);
        d.setVerificationStatus(VerificationStatus.VERIFIED);
        return donorRepository.save(d);
    }

    private NGO createNgo(User user, String org, String type, String regNo, String details, VerificationStatus status, String prefs, int cap) {
        NGO n = new NGO();
        n.setUser(user);
        n.setOrganizationName(org);
        n.setOrganizationType(type);
        n.setRegistrationNumber(regNo);
        n.setVerificationDetails(details);
        n.setVerificationStatus(status);
        n.setPreferredCategories(prefs);
        n.setDailyCapacityServings(cap);
        n.setAcceptingDonations(true);
        return ngoRepository.save(n);
    }

    private Volunteer createVolunteer(User user, String vehicle, String license) {
        Volunteer v = new Volunteer();
        v.setUser(user);
        v.setVehicleType(vehicle);
        v.setLicenseNumber(license);
        v.setAvailabilityStatus(AvailabilityStatus.AVAILABLE);
        v.setVerificationStatus(VerificationStatus.VERIFIED);
        return volunteerRepository.save(v);
    }

    private FoodDonation createDonation(Donor donor, String title, String desc, FoodCategory cat, DietaryType diet,
                                        String ingredients, String allergens, int total, int remaining, double weightKg,
                                        String qtyLabel, String addr, String city, Double lat, Double lng,
                                        String window, String storage, String img, LocalDateTime preparedAt,
                                        LocalDateTime expiresAt, ListingStatus status) {
        FoodDonation f = new FoodDonation();
        f.setDonor(donor);
        f.setTitle(title);
        f.setDescription(desc);
        f.setCategory(cat);
        f.setDietaryType(diet);
        f.setIngredients(ingredients);
        f.setAllergens(allergens);
        f.setTotalServings(total);
        f.setRemainingServings(remaining);
        f.setEstimatedWeightKg(weightKg);
        f.setQuantityLabel(qtyLabel);
        f.setPickupAddress(addr);
        f.setCity(city);
        f.setLatitude(lat);
        f.setLongitude(lng);
        f.setPickupWindow(window);
        f.setStorageNotes(storage);
        f.setImageUrl(img);
        f.setPreparedAt(preparedAt);
        f.setExpiresAt(expiresAt);
        f.setStatus(status);
        return donationRepository.save(f);
    }

    private DonationRequest createRequest(FoodDonation donation, NGO ngo, int servings, boolean needsVol,
                                          String notes, RequestStatus status, String pin, Integer rating, String feedback) {
        DonationRequest r = new DonationRequest();
        r.setDonation(donation);
        r.setNgo(ngo);
        r.setRequestedServings(servings);
        r.setNeedsVolunteer(needsVol);
        r.setDropoffAddress(ngo.getUser().getAddress());
        r.setDropoffCity(ngo.getUser().getCity());
        r.setNotes(notes);
        r.setStatus(status);
        r.setHandoverCode(pin);
        r.setRating(rating);
        r.setFeedbackComment(feedback);
        return requestRepository.save(r);
    }

    private void createAssignmentAndDelivery(DonationRequest req, Volunteer vol, AssignmentStatus aStatus,
                                             DeliveryStatus dStatus, double km, String notes,
                                             LocalDateTime assignedAt, LocalDateTime pickedUpAt, LocalDateTime deliveredAt) {
        VolunteerAssignment va = new VolunteerAssignment();
        va.setRequest(req);
        va.setVolunteer(vol);
        va.setStatus(aStatus);
        va.setAssignedAt(assignedAt);
        va.setAcceptedAt(assignedAt);
        va = assignmentRepository.save(va);

        Delivery del = new Delivery();
        del.setAssignment(va);
        del.setStatus(dStatus);
        del.setPickupAddress(req.getDonation().getPickupAddress());
        del.setDropoffAddress(req.getDropoffAddress());
        del.setCity(req.getDonation().getCity());
        del.setEstimatedDistanceKm(km);
        del.setQrVerificationToken("FB-REQ-" + req.getId() + "-" + req.getHandoverCode());
        del.setDeliveryNotes(notes);
        del.setPickedUpAt(pickedUpAt);
        del.setDeliveredAt(deliveredAt);
        del.setConfirmedAt(deliveredAt);
        deliveryRepository.save(del);
    }

    private void seedNotification(User user, String title, String msg, String type) {
        Notification n = new Notification();
        n.setUser(user);
        n.setTitle(title);
        n.setMessage(msg);
        n.setType(type);
        notificationRepository.save(n);
    }

    private void seedLog(User actor, String action, String details) {
        ActivityLog log = new ActivityLog();
        log.setActorName(actor.getFullName());
        log.setActorRole(actor.getRole().name());
        log.setAction(action);
        log.setDetails(details);
        activityLogRepository.save(log);
    }
}

