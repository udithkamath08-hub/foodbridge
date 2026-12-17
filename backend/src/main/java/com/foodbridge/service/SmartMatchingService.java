package com.foodbridge.service;

import com.foodbridge.dto.DashboardDtos.NgoMatchDto;
import com.foodbridge.entity.FoodDonation;
import com.foodbridge.entity.NGO;
import com.foodbridge.exception.ApiException;
import com.foodbridge.repository.FoodDonationRepository;
import com.foodbridge.repository.NgoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class SmartMatchingService {

    private final NgoRepository ngoRepository;
    private final FoodDonationRepository donationRepository;
    private final NotificationService notificationService;
    private final FoodScienceDatasetService datasetService;

    public SmartMatchingService(
            NgoRepository ngoRepository,
            FoodDonationRepository donationRepository,
            NotificationService notificationService,
            FoodScienceDatasetService datasetService
    ) {
        this.ngoRepository = ngoRepository;
        this.donationRepository = donationRepository;
        this.notificationService = notificationService;
        this.datasetService = datasetService;
    }

    public List<NgoMatchDto> matchNgosForListing(Long donationId) {
        FoodDonation donation = donationRepository.findById(donationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Donation not found"));
        return computeMatches(donation);
    }

    public List<NgoMatchDto> computeMatches(FoodDonation donation) {
        List<NGO> ngos = ngoRepository.findByUserActiveTrue();
        List<NgoMatchDto> results = new ArrayList<>();

        FoodScienceDatasetService.GeoPoint donationPoint = datasetService.resolveCoordinates(
                donation.getLatitude(), donation.getLongitude(), donation.getPickupAddress(), donation.getCity()
        );

        for (NGO ngo : ngos) {
            int score = 0;
            List<String> reasons = new ArrayList<>();

            FoodScienceDatasetService.GeoPoint ngoPoint = datasetService.resolveCoordinates(
                    null, null, ngo.getUser().getAddress(), ngo.getUser().getCity()
            );
            double distanceKm = datasetService.haversineKm(donationPoint, ngoPoint);

            if (distanceKm <= 4.0) {
                score += 40;
                reasons.add("Very close (" + distanceKm + " km away)");
            } else if (distanceKm <= 10.0) {
                score += 32;
                reasons.add("Nearby (" + distanceKm + " km away)");
            } else if (ngo.getUser().getCity() != null && donation.getCity() != null
                    && ngo.getUser().getCity().equalsIgnoreCase(donation.getCity())) {
                score += 24;
                reasons.add("Same city (" + distanceKm + " km away)");
            } else {
                score += 10;
                reasons.add(distanceKm + " km away");
            }

            String prefs = ngo.getPreferredCategories() != null ? ngo.getPreferredCategories().toUpperCase() : "";
            if (prefs.isBlank() || prefs.contains(donation.getCategory().name())) {
                score += 25;
                reasons.add("Matches category (" + donation.getCategory().name().replace('_', ' ') + ")");
            }

            int cap = ngo.getDailyCapacityServings() != null ? ngo.getDailyCapacityServings() : 100;
            if (cap >= donation.getRemainingServings()) {
                score += 20;
                reasons.add("Capacity (" + cap + " srv/day) fits batch");
            } else if (cap >= Math.max(10, donation.getRemainingServings() / 3)) {
                score += 12;
                reasons.add("Multi-NGO partial share (" + cap + " srv/day)");
            }

            if (ngo.isAcceptingDonations()) {
                score += 8;
                reasons.add("Accepting food");
            }
            if (ngo.isVerified()) {
                score += 7;
                reasons.add("Verified NGO");
            }

            results.add(new NgoMatchDto(
                    ngo.getId(),
                    ngo.getOrganizationName(),
                    ngo.getUser().getCity(),
                    ngo.getUser().getAddress(),
                    ngo.getUser().getPhone(),
                    ngo.getPreferredCategories(),
                    cap,
                    ngo.isVerified(),
                    ngo.isAcceptingDonations(),
                    Math.min(100, score),
                    distanceKm,
                    ngoPoint.lat(),
                    ngoPoint.lng(),
                    reasons
            ));
        }

        return results.stream()
                .sorted(Comparator.comparingInt(NgoMatchDto::matchScore).reversed())
                .toList();
    }

    public void notifyTopMatchedNgos(FoodDonation donation) {
        computeMatches(donation).stream()
                .filter(m -> m.matchScore() >= 70 && m.acceptingDonations())
                .limit(3)
                .forEach(m -> ngoRepository.findById(m.ngoId()).ifPresent(ngo ->
                        notificationService.notifyUser(
                                ngo.getUser(),
                                "Smart Match (" + m.matchScore() + "%): " + donation.getTitle(),
                                donation.getDonor().getOrganizationName() + " posted " + donation.getTotalServings()
                                        + " servings in " + donation.getCity() + ". Reasons: " + String.join(", ", m.matchReasons()),
                                "ACTION"
                        )
                ));
    }
}
