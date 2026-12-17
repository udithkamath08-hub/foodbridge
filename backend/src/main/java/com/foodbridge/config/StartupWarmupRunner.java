package com.foodbridge.config;

import com.foodbridge.service.AnalyticsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

/**
 * Triggers JPA/Hibernate schema warmup and platform stats caching asynchronously
 * AFTER Tomcat has already bound its HTTP port (critical for fast Render cold starts).
 */
@Component
@Lazy(false)
public class StartupWarmupRunner {

    private static final Logger log = LoggerFactory.getLogger(StartupWarmupRunner.class);

    private final ObjectProvider<AnalyticsService> analyticsServiceProvider;

    public StartupWarmupRunner(ObjectProvider<AnalyticsService> analyticsServiceProvider) {
        this.analyticsServiceProvider = analyticsServiceProvider;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        CompletableFuture.runAsync(() -> {
            try {
                analyticsServiceProvider.getObject().getPlatformStats();
                log.info("Background JPA + platform stats warmup completed.");
            } catch (Exception ex) {
                log.warn("Background startup warmup skipped: {}", ex.getMessage());
            }
        });
    }
}
