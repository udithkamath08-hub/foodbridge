package com.foodbridge.config;

import com.foodbridge.service.FoodListingService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Lazy(false)
public class ExpiryScheduler {

    private final ObjectProvider<FoodListingService> listingServiceProvider;

    public ExpiryScheduler(ObjectProvider<FoodListingService> listingServiceProvider) {
        this.listingServiceProvider = listingServiceProvider;
    }

    // Wait 60s after boot before first run so cloud cold-starts bind port immediately
    @Scheduled(fixedRate = 180_000, initialDelay = 60_000)
    public void runAutomatedExpiryAndAlerts() {
        listingServiceProvider.getObject().processExpiryAndAlerts();
    }
}
