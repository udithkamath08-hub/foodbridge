package com.foodbridge.controller;

import com.foodbridge.service.DemandPredictionService;
import com.foodbridge.service.DemandPredictionService.DemandForecastResponse;
import com.foodbridge.service.ReadCacheService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class DemandAnalyticsController {

    private final DemandPredictionService demandPredictionService;
    private final ReadCacheService readCacheService;

    public DemandAnalyticsController(
            DemandPredictionService demandPredictionService,
            ReadCacheService readCacheService
    ) {
        this.demandPredictionService = demandPredictionService;
        this.readCacheService = readCacheService;
    }

    @GetMapping("/demand-forecast")
    public ResponseEntity<DemandForecastResponse> demandForecast(
            @RequestParam(defaultValue = "false") boolean refresh
    ) {
        if (refresh) {
            readCacheService.invalidateAll();
            return ResponseEntity.ok(demandPredictionService.generateForecast(true));
        }
        return ResponseEntity.ok(readCacheService.getOrLoad(
                "analytics:demand-forecast",
                () -> demandPredictionService.generateForecast(false)
        ));
    }
}
