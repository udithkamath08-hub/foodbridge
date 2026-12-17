package com.foodbridge.config;

import com.foodbridge.security.JwtAuthFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * Stateless JWT (Bearer) security. Authentication is appropriate for this architecture:
 * a same-origin static frontend calling a REST API. CSRF protection is disabled because
 * credentials are sent in the Authorization header (never in cookies), so browsers cannot
 * attach them automatically to cross-site requests.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final String allowedOrigins;
    private final boolean h2ConsoleEnabled;

    public SecurityConfig(
            JwtAuthFilter jwtAuthFilter,
            @Value("${foodbridge.cors.allowed-origins:http://localhost:8080}") String allowedOrigins,
            @Value("${spring.h2.console.enabled:false}") boolean h2ConsoleEnabled
    ) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.allowedOrigins = allowedOrigins;
        this.h2ConsoleEnabled = h2ConsoleEnabled;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .headers(headers -> headers
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin)
                        .addHeaderWriter((req, res) -> {
                            res.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
                            res.setHeader("Permissions-Policy", "geolocation=(self), camera=(self), microphone=(), payment=()");
                        })
                )
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authEx) -> {
                            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            res.getWriter().write("{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Authentication required. Please sign in.\",\"timestamp\":\"" + LocalDateTime.now() + "\"}");
                        })
                        .accessDeniedHandler((req, res, accessEx) -> {
                            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            res.getWriter().write("{\"status\":403,\"error\":\"Forbidden\",\"message\":\"You do not have permission to access this resource.\",\"timestamp\":\"" + LocalDateTime.now() + "\"}");
                        })
                )
                .authorizeHttpRequests(auth -> {
                    // H2 console is only reachable when explicitly enabled for local development.
                    if (h2ConsoleEnabled) {
                        auth.requestMatchers("/h2-console/**").permitAll();
                    }
                    auth
                            // ---- Public: auth + non-sensitive marketing/browse data ----
                            .requestMatchers("/api/auth/login", "/api/auth/register").permitAll()
                            .requestMatchers("/api/public/**").permitAll()
                            .requestMatchers(HttpMethod.POST, "/api/ai/chat").permitAll()
                            .requestMatchers(HttpMethod.GET, "/api/uploads/**", "/api/qr/listing/**").permitAll()
                            // ---- Admin only ----
                            .requestMatchers("/api/admin/**", "/api/dashboard/admin", "/api/reports/export/**").hasRole("ADMIN")
                            .requestMatchers(HttpMethod.PUT, "/api/ngos/*/verify").hasRole("ADMIN")
                            // ---- AI Demand Prediction & Waste Analytics ----
                            .requestMatchers(HttpMethod.GET, "/api/analytics/demand-forecast").hasAnyRole("ADMIN", "DONOR", "NGO")
                            // ---- Donor ----
                            .requestMatchers(HttpMethod.GET, "/api/reports/donor/certificate.pdf").hasAnyRole("DONOR", "ADMIN")
                            .requestMatchers(HttpMethod.POST, "/api/uploads").hasAnyRole("DONOR", "ADMIN")
                            .requestMatchers("/api/donations/my", "/api/listings/my", "/api/requests/incoming", "/api/dashboard/donor").hasAnyRole("DONOR", "ADMIN")
                            .requestMatchers(HttpMethod.GET, "/api/donations/*/matches", "/api/listings/*/matches").hasAnyRole("DONOR", "ADMIN")
                            .requestMatchers(HttpMethod.POST, "/api/donations", "/api/listings").hasAnyRole("DONOR", "ADMIN")
                            .requestMatchers(HttpMethod.PUT, "/api/donations/*", "/api/listings/*").hasAnyRole("DONOR", "ADMIN")
                            .requestMatchers(HttpMethod.DELETE, "/api/donations/*", "/api/listings/*").hasAnyRole("DONOR", "ADMIN")
                            .requestMatchers(HttpMethod.POST, "/api/listings/*/cancel").hasAnyRole("DONOR", "ADMIN")
                            // ---- NGO ----
                            .requestMatchers(HttpMethod.POST, "/api/requests").hasAnyRole("NGO", "ADMIN")
                            .requestMatchers("/api/requests/my", "/api/dashboard/ngo").hasAnyRole("NGO", "ADMIN")
                            // ---- Volunteer / delivery ----
                            .requestMatchers("/api/deliveries/my", "/api/deliveries/my/optimized-route", "/api/dashboard/volunteer").hasAnyRole("VOLUNTEER", "ADMIN")
                            .requestMatchers(HttpMethod.PUT, "/api/assignments/*/accept", "/api/deliveries/*/pickup", "/api/deliveries/*/location").hasAnyRole("VOLUNTEER", "ADMIN")
                            .requestMatchers(HttpMethod.PUT, "/api/deliveries/*/confirm").hasAnyRole("VOLUNTEER", "NGO", "ADMIN")
                            // ---- Public numeric-ID read endpoints (must come after /my and role-specific rules) ----
                            .requestMatchers(HttpMethod.GET,
                                    "/api/donations", "/api/donations/{id:\\d+}", "/api/donations/{id:\\d+}/requests",
                                    "/api/listings", "/api/listings/{id:\\d+}", "/api/listings/{id:\\d+}/requests"
                            ).permitAll()
                            // ---- Everything else under /api requires a valid token ----
                            .requestMatchers("/api/**").authenticated()
                            .anyRequest().permitAll();
                })
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(Arrays.stream(allowedOrigins.split(",")).map(String::trim).toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setAllowCredentials(false);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
