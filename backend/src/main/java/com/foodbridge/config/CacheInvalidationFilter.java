package com.foodbridge.config;

import com.foodbridge.service.AnalyticsService;
import com.foodbridge.service.ReadCacheService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * Automatically invalidates shared read caches whenever any mutating API request succeeds,
 * keeping cached Admin and stats views fresh immediately after every write.
 */
@Component
public class CacheInvalidationFilter extends OncePerRequestFilter {

    private static final Set<String> MUTATING_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final ReadCacheService readCacheService;
    private final ObjectProvider<AnalyticsService> analyticsServiceProvider;

    public CacheInvalidationFilter(
            ReadCacheService readCacheService,
            ObjectProvider<AnalyticsService> analyticsServiceProvider
    ) {
        this.readCacheService = readCacheService;
        this.analyticsServiceProvider = analyticsServiceProvider;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        filterChain.doFilter(request, response);

        String method = request.getMethod();
        String uri = request.getRequestURI();
        if (MUTATING_METHODS.contains(method)
                && uri != null
                && uri.startsWith("/api/")
                && !uri.equals("/api/auth/login")
                && !uri.startsWith("/api/ai/")
                && !uri.startsWith("/api/public/datasets/")
                && !uri.endsWith("/location")
                && response.getStatus() >= 200
                && response.getStatus() < 400) {
            readCacheService.invalidateAll();
            AnalyticsService analytics = analyticsServiceProvider.getIfAvailable();
            if (analytics != null) {
                analytics.invalidateStatsCache();
            }
        }
    }
}
