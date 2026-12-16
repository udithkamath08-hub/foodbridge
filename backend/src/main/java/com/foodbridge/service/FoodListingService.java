package com.foodbridge.service;

import com.foodbridge.enums.*;

import com.foodbridge.dto.FoodListingDtos.*;
import com.foodbridge.entity.*;
import com.foodbridge.exception.ApiException;
import com.foodbridge.repository.DonorRepository;
import com.foodbridge.repository.FoodDonationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
public class FoodListingService {

    private final FoodDonationRepository donationRepository;
    private final DonorRepository donorRepository;
    private final NotificationService notificationService;
    private final SmartMatchingService smartMatchingService;

    public FoodListingService(
            FoodDonationRepository donationRepository,
            DonorRepository donorRepository,
            NotificationService notificationService,
            SmartMatchingService smartMatchingService
    ) {
        this.donationRepository = donationRepository;
        this.donorRepository = donorRepository;
        this.notificationService = notificationService;
        this.smartMatchingService = smartMatchingService;
    }

    public List<ListingResponse> browseAvailable(
            String query,
            FoodCategory category,
            DietaryType dietaryType,
            String city,
            boolean includeAll
    ) {
        List<FoodDonation> list = includeAll
                ? donationRepository.findAllByOrderByCreatedAtDesc()
                : donationRepository.findByStatusInOrderByExpiresAtAsc(
                List.of(ListingStatus.AVAILABLE, ListingStatus.PARTIALLY_CLAIMED)
        );

        LocalDateTime now = LocalDateTime.now();
        return list.stream()
                .filter(f -> includeAll || (f.getExpiresAt().isAfter(now) && f.getRemainingServings() > 0))
                .filter(f -> category == null || f.getCategory() == category)
                .filter(f -> dietaryType == null || f.getDietaryType() == dietaryType)
                .filter(f -> city == null || city.isBlank() || f.getCity().equalsIgnoreCase(city.trim()))
                .filter(f -> {
                    if (query == null || query.isBlank()) return true;
                    String q = query.trim().toLowerCase();
                    return f.getTitle().toLowerCase().contains(q)
                            || f.getDescription().toLowerCase().contains(q)
                            || f.getCity().toLowerCase().contains(q)
                            || f.getPickupAddress().toLowerCase().contains(q)
                            || (f.getIngredients() != null && f.getIngredients().toLowerCase().contains(q))
                            || f.getDonor().getOrganizationName().toLowerCase().contains(q);
                })
                .sorted(includeAll
                        ? Comparator.comparing(FoodDonation::getCreatedAt).reversed()
                        : Comparator.comparing(FoodDonation::getExpiresAt))
                .map(ListingResponse::from)
                .toList();
    }

    public ListingResponse getById(Long id) {
        return ListingResponse.from(getEntityById(id));
    }

    public FoodDonation getEntityById(Long id) {
        return donationRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Food donation not found"));
    }

    public List<ListingResponse> getDonorListings(User user) {
        Donor donor = donorRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Donor profile not found"));
        return donationRepository.findByDonorIdOrderByCreatedAtDesc(donor.getId()).stream()
                .map(ListingResponse::from)
                .toList();
    }

    @Transactional
    public ListingResponse createListing(User actor, CreateListingRequest req) {
        if (actor.getRole() != Role.DONOR && actor.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only food donors can publish surplus food donations");
        }
        if (req.expiresAt().isBefore(LocalDateTime.now().plusMinutes(15))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Safe consumption deadline must be at least 15 minutes in the future");
        }

        Donor donor = donorRepository.findByUserId(actor.getId())
                .orElseGet(() -> {
                    Donor d = new Donor();
                    d.setUser(actor);
                    d.setOrganizationName(actor.getFullName());
                    d.setDonorType("Organization");
                    d.setVerificationStatus(VerificationStatus.VERIFIED);
                    return donorRepository.save(d);
                });

        FoodDonation donation = new FoodDonation();
        donation.setDonor(donor);
        donation.setTitle(req.title().trim());
        donation.setDescription(req.description().trim());
        donation.setCategory(req.category());
        donation.setDietaryType(req.dietaryType());
        donation.setIngredients(req.ingredients() != null ? req.ingredients().trim() : null);
        donation.setAllergens(req.allergens() != null && !req.allergens().isBlank() ? req.allergens().trim() : "None specified");
        donation.setTotalServings(req.totalServings());
        donation.setRemainingServings(req.totalServings());
        donation.setEstimatedWeightKg(req.estimatedWeightKg());
        donation.setQuantityLabel(req.quantityLabel() != null && !req.quantityLabel().isBlank()
                ? req.quantityLabel().trim()
                : req.totalServings() + " servings (~" + req.estimatedWeightKg() + " kg)");
        donation.setPickupAddress(req.pickupAddress().trim());
        donation.setCity(req.city().trim());
        donation.setLatitude(req.latitude());
        donation.setLongitude(req.longitude());
        donation.setPickupWindow(req.pickupWindow() != null && !req.pickupWindow().isBlank()
                ? req.pickupWindow().trim() : "Flexible pickup before deadline");
        donation.setStorageNotes(req.storageNotes());
        donation.setImageUrl(req.imageUrl());
        donation.setPreparedAt(req.preparedAt() != null ? req.preparedAt() : LocalDateTime.now().minusHours(1));
        donation.setExpiresAt(req.expiresAt());
        donation.setStatus(ListingStatus.AVAILABLE);

        FoodDonation saved = donationRepository.save(donation);
        notificationService.logActivity(actor, "DONATION_CREATED",
                "Posted \"" + saved.getTitle() + "\" (" + saved.getTotalServings() + " servings) in " + saved.getCity());

        smartMatchingService.notifyTopMatchedNgos(saved);
        return ListingResponse.from(saved);
    }

    @Transactional
    public ListingResponse updateListing(Long id, User actor, UpdateListingRequest req) {
        FoodDonation donation = donationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Food donation not found"));

        if (!donation.getDonor().getUser().getId().equals(actor.getId()) && actor.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only edit your own food donations");
        }

        if (req.title() != null && !req.title().isBlank()) donation.setTitle(req.title().trim());
        if (req.description() != null && !req.description().isBlank()) donation.setDescription(req.description().trim());
        if (req.category() != null) donation.setCategory(req.category());
        if (req.dietaryType() != null) donation.setDietaryType(req.dietaryType());
        if (req.ingredients() != null) donation.setIngredients(req.ingredients().trim());
        if (req.allergens() != null) donation.setAllergens(req.allergens().trim());
        if (req.estimatedWeightKg() != null && req.estimatedWeightKg() > 0) donation.setEstimatedWeightKg(req.estimatedWeightKg());
        if (req.quantityLabel() != null) donation.setQuantityLabel(req.quantityLabel());
        if (req.pickupAddress() != null && !req.pickupAddress().isBlank()) donation.setPickupAddress(req.pickupAddress().trim());
        if (req.city() != null && !req.city().isBlank()) donation.setCity(req.city().trim());
        if (req.latitude() != null) donation.setLatitude(req.latitude());
        if (req.longitude() != null) donation.setLongitude(req.longitude());
        if (req.pickupWindow() != null) donation.setPickupWindow(req.pickupWindow());
        if (req.storageNotes() != null) donation.setStorageNotes(req.storageNotes());
        if (req.imageUrl() != null) donation.setImageUrl(req.imageUrl());
        if (req.preparedAt() != null) donation.setPreparedAt(req.preparedAt());
        if (req.expiresAt() != null) donation.setExpiresAt(req.expiresAt());
        if (req.status() != null && req.status() != donation.getStatus()) {
            boolean allowedForDonor = req.status() == ListingStatus.CANCELLED
                    || (req.status() == ListingStatus.AVAILABLE && donation.getRemainingServings() > 0);
            if (actor.getRole() != Role.ADMIN && !allowedForDonor) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Status transition not permitted for your role");
            }
            donation.setStatus(req.status());
        }

        FoodDonation saved = donationRepository.save(donation);
        notificationService.logActivity(actor, "DONATION_UPDATED", "Updated donation \"" + saved.getTitle() + "\"");
        return ListingResponse.from(saved);
    }

    @Transactional
    public ListingResponse cancelListing(Long id, User actor) {
        FoodDonation donation = donationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Food donation not found"));
        if (!donation.getDonor().getUser().getId().equals(actor.getId()) && actor.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only delete/cancel your own food donations");
        }
        donation.setStatus(ListingStatus.CANCELLED);
        donation.setRemainingServings(0);
        FoodDonation saved = donationRepository.save(donation);
        notificationService.logActivity(actor, "DONATION_CANCELLED", "Cancelled donation \"" + saved.getTitle() + "\"");
        return ListingResponse.from(saved);
    }

    @Transactional
    public void processExpiryAndAlerts() {
        LocalDateTime now = LocalDateTime.now();
        List<ListingStatus> activeStatuses = List.of(ListingStatus.AVAILABLE, ListingStatus.PARTIALLY_CLAIMED);

        List<FoodDonation> expiringSoon = donationRepository.findByStatusInAndExpiryAlertSentFalseAndExpiresAtBetween(
                activeStatuses, now, now.plusHours(2)
        );
        for (FoodDonation f : expiringSoon) {
            f.setExpiryAlertSent(true);
            notificationService.notifyUser(
                    f.getDonor().getUser(),
                    "Expiry Alert: Safe Deadline Approaching",
                    "\"" + f.getTitle() + "\" has " + f.getRemainingServings()
                            + " unclaimed servings and approaches its advisory deadline in < 2 hrs. Perform physical safety inspection before handover.",
                    "WARNING"
            );
        }
        if (!expiringSoon.isEmpty()) donationRepository.saveAll(expiringSoon);

        List<FoodDonation> expired = donationRepository.findByStatusInAndExpiresAtBefore(activeStatuses, now);
        for (FoodDonation f : expired) {
            f.setStatus(ListingStatus.EXPIRED);
            notificationService.notifyUser(
                    f.getDonor().getUser(),
                    "Donation Marked Expired",
                    "\"" + f.getTitle() + "\" passed its safe consumption deadline and was removed from the live feed.",
                    "WARNING"
            );
        }
        if (!expired.isEmpty()) donationRepository.saveAll(expired);
    }
}

