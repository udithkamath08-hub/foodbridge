package com.foodbridge.service;

import com.foodbridge.dto.AuthDtos.UserSummary;
import com.foodbridge.entity.User;
import com.foodbridge.entity.VerificationCode;
import com.foodbridge.exception.ApiException;
import com.foodbridge.repository.UserRepository;
import com.foodbridge.repository.VerificationCodeRepository;
import com.foodbridge.security.AttemptLimiter;
import com.foodbridge.security.CustomUserDetailsService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class VerificationService {

    private static final int OTP_EXPIRY_MINUTES = 10;
    private static final int MAX_ATTEMPTS = 5;
    private static final Duration LIMIT_WINDOW = Duration.ofMinutes(15);

    private final VerificationCodeRepository codeRepository;
    private final UserRepository userRepository;
    private final AlertDispatchService alertDispatchService;
    private final NotificationService notificationService;
    private final AuthService authService;
    private final AttemptLimiter attemptLimiter;
    private final CustomUserDetailsService userDetailsService;
    private final boolean devOtpPreviewEnabled;
    private final SecureRandom secureRandom = new SecureRandom();

    public VerificationService(
            VerificationCodeRepository codeRepository,
            UserRepository userRepository,
            AlertDispatchService alertDispatchService,
            NotificationService notificationService,
            AuthService authService,
            AttemptLimiter attemptLimiter,
            CustomUserDetailsService userDetailsService,
            @Value("${foodbridge.alerts.dev-otp-preview:true}") boolean devOtpPreviewEnabled
    ) {
        this.codeRepository = codeRepository;
        this.userRepository = userRepository;
        this.alertDispatchService = alertDispatchService;
        this.notificationService = notificationService;
        this.authService = authService;
        this.attemptLimiter = attemptLimiter;
        this.userDetailsService = userDetailsService;
        this.devOtpPreviewEnabled = devOtpPreviewEnabled;
    }

    public record VerificationStatusDto(
            boolean emailVerified,
            boolean phoneVerified,
            String email,
            String phone,
            boolean emailProviderConfigured,
            boolean smsProviderConfigured,
            String emailProvider,
            String smsProvider
    ) {}

    public record SendOtpResponse(
            String channel,
            String maskedTarget,
            String deliveryStatus, // DELIVERED, PREVIEW_MODE
            String message,
            String demoPreviewCode, // Always null when a real email/SMS provider is configured
            LocalDateTime expiresAt
    ) {}

    public VerificationStatusDto getStatus(User user) {
        return new VerificationStatusDto(
                user.isEmailVerified(),
                user.isPhoneVerified(),
                user.getEmail(),
                user.getPhone(),
                alertDispatchService.isEmailConfigured(),
                alertDispatchService.isSmsConfigured(),
                alertDispatchService.getEmailProvider(),
                alertDispatchService.getSmsProvider()
        );
    }

    @Transactional
    public SendOtpResponse sendOtp(User user, String rawChannel) {
        String channel = normalizeChannel(rawChannel);
        String rateKey = "otp-send:" + user.getId() + ":" + channel;
        attemptLimiter.assertNotBlocked(rateKey, MAX_ATTEMPTS, LIMIT_WINDOW,
                "Too many verification codes requested. Please wait 15 minutes before retrying.");

        String target;
        if ("EMAIL".equals(channel)) {
            target = user.getEmail();
            if (target == null || target.isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "No email address found on your account.");
            }
        } else {
            target = user.getPhone();
            if (target == null || target.isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Please add a phone number to your profile first before requesting SMS verification.");
            }
        }

        attemptLimiter.recordFailure(rateKey, LIMIT_WINDOW);

        String otp = String.format("%06d", secureRandom.nextInt(1_000_000));
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES);

        VerificationCode entity = new VerificationCode();
        entity.setUserId(user.getId());
        entity.setChannel(channel);
        entity.setTarget(target);
        entity.setCodeHash(sha256Hex(otp + ":" + user.getId() + ":" + channel));
        entity.setExpiresAt(expiresAt);
        entity.setConsumed(false);
        codeRepository.save(entity);

        boolean providerConfigured = "EMAIL".equals(channel)
                ? alertDispatchService.isEmailConfigured()
                : alertDispatchService.isSmsConfigured();
        boolean sentLive = false;

        if (providerConfigured) {
            if ("EMAIL".equals(channel)) {
                sentLive = alertDispatchService.sendEmailNow(
                        target,
                        user.getFullName(),
                        "FoodBridge Email Verification Code: " + otp,
                        "Hello " + user.getFullName() + ",\n\nYour FoodBridge 6-digit verification code is: " + otp
                                + "\n\nThis code expires in " + OTP_EXPIRY_MINUTES + " minutes. Never share this code with anyone."
                );
            } else {
                sentLive = alertDispatchService.sendSmsNow(
                        target,
                        "FoodBridge verification code: " + otp + " (valid for " + OTP_EXPIRY_MINUTES + " mins)."
                );
            }
        }

        String deliveryStatus;
        String msg;
        String previewCode = null;
        if (sentLive) {
            deliveryStatus = "DELIVERED";
            msg = "Verification code sent to " + maskTarget(channel, target) + ".";
        } else if (!providerConfigured && devOtpPreviewEnabled) {
            deliveryStatus = "PREVIEW_MODE";
            previewCode = otp;
            msg = "Live " + channel + " provider keys are not configured yet — showing one-time preview code so you can complete verification.";
        } else {
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "Could not dispatch " + channel + " verification code right now. Please check provider API credentials.");
        }

        return new SendOtpResponse(channel, maskTarget(channel, target), deliveryStatus, msg, previewCode, expiresAt);
    }

    @Transactional
    public UserSummary verifyOtp(User user, String rawChannel, String rawCode) {
        String channel = normalizeChannel(rawChannel);
        String code = rawCode != null ? rawCode.trim() : "";
        if (!code.matches("\\d{6}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please enter a valid 6-digit verification code.");
        }

        String attemptKey = "otp-verify:" + user.getId() + ":" + channel;
        attemptLimiter.assertNotBlocked(attemptKey, MAX_ATTEMPTS, LIMIT_WINDOW,
                "Too many invalid OTP attempts. Please request a new code after 15 minutes.");

        VerificationCode latest = codeRepository
                .findTopByUserIdAndChannelAndConsumedFalseOrderByCreatedAtDesc(user.getId(), channel)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "No active verification code found. Please request a new code."));

        if (latest.getExpiresAt().isBefore(LocalDateTime.now())) {
            latest.setConsumed(true);
            codeRepository.save(latest);
            throw new ApiException(HttpStatus.BAD_REQUEST, "This verification code has expired. Please request a new one.");
        }

        String suppliedHash = sha256Hex(code + ":" + user.getId() + ":" + channel);
        boolean matches = MessageDigest.isEqual(
                suppliedHash.getBytes(StandardCharsets.UTF_8),
                latest.getCodeHash().getBytes(StandardCharsets.UTF_8)
        );
        if (!matches) {
            attemptLimiter.recordFailure(attemptKey, LIMIT_WINDOW);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid verification code. Please check and try again.");
        }

        latest.setConsumed(true);
        codeRepository.save(latest);
        attemptLimiter.reset(attemptKey);

        if ("EMAIL".equals(channel)) {
            user.setEmailVerified(true);
        } else {
            user.setPhoneVerified(true);
        }
        User saved = userRepository.save(user);
        userDetailsService.evict(saved.getEmail());

        notificationService.notifyUser(
                saved,
                channel + " Verified",
                "Your " + channel.toLowerCase(Locale.ROOT) + " (" + maskTarget(channel, latest.getTarget()) + ") is now verified on FoodBridge.",
                "SUCCESS"
        );
        notificationService.logActivity(saved, channel + "_VERIFIED",
                "Verified " + channel.toLowerCase(Locale.ROOT) + " for " + saved.getEmail());

        return authService.toUserSummary(saved);
    }

    private String normalizeChannel(String raw) {
        String c = raw == null ? "EMAIL" : raw.trim().toUpperCase(Locale.ROOT);
        if (!"EMAIL".equals(c) && !"SMS".equals(c)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Channel must be EMAIL or SMS");
        }
        return c;
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private String maskTarget(String channel, String target) {
        if (target == null) return "";
        if ("EMAIL".equals(channel) && target.contains("@")) {
            String[] parts = target.split("@", 2);
            String name = parts[0];
            String visible = name.length() <= 2 ? name.substring(0, 1) : name.substring(0, 2);
            return visible + "***@" + parts[1];
        }
        if (target.length() > 4) {
            return "***" + target.substring(target.length() - 4);
        }
        return "***";
    }
}
