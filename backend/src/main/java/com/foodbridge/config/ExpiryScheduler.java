package com.foodbridge.config;

import com.foodbridge.service.FoodListingService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ExpiryScheduler {

    private final FoodListingService listingService;

    public ExpiryScheduler(FoodListingService listingService) {
        this.listingService = listingService;
    }

    // Runs every 3 minutes to issue 2-hour expiry alerts and expire past-deadline donations
    @Scheduled(fixedRate = 180_000)
    public void runAutomatedExpiryAndAlerts() {
        listingService.processExpiryAndAlerts();
    }
}
