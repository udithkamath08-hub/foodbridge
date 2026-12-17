package com.foodbridge.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Multi-provider HTTPS Email & SMS alert dispatcher (Render Free tier compatible — no outbound SMTP required).
 * - Email: Brevo (BREVO_API_KEY) or Resend (RESEND_API_KEY)
 * - SMS: Twilio (TWILIO_ACCOUNT_SID + TWILIO_AUTH_TOKEN + TWILIO_PHONE_NUMBER) or Fast2SMS (FAST2SMS_API_KEY)
 */
@Service
public class AlertDispatchService {

    private static final Logger log = LoggerFactory.getLogger(AlertDispatchService.class);

    private final ObjectMapper objectMapper;
    private volatile HttpClient httpClient;

    private final String brevoApiKey;
    private final String resendApiKey;
    private final String fromEmail;
    private final String fromName;

    private final String twilioSid;
    private final String twilioToken;
    private final String twilioFrom;
    private final String fast2smsApiKey;

    public AlertDispatchService(
            ObjectMapper objectMapper,
            @Value("${foodbridge.alerts.brevo-api-key:}") String brevoApiKey,
            @Value("${foodbridge.alerts.resend-api-key:}") String resendApiKey,
            @Value("${foodbridge.alerts.from-email:noreply@foodbridge.org}") String fromEmail,
            @Value("${foodbridge.alerts.from-name:FoodBridge Alerts}") String fromName,
            @Value("${foodbridge.alerts.twilio-sid:}") String twilioSid,
            @Value("${foodbridge.alerts.twilio-token:}") String twilioToken,
            @Value("${foodbridge.alerts.twilio-from:}") String twilioFrom,
            @Value("${foodbridge.alerts.fast2sms-api-key:}") String fast2smsApiKey
    ) {
        this.objectMapper = objectMapper;
        this.brevoApiKey = trim(brevoApiKey);
        this.resendApiKey = trim(resendApiKey);
        this.fromEmail = trim(fromEmail).isEmpty() ? "noreply@foodbridge.org" : trim(fromEmail);
        this.fromName = trim(fromName).isEmpty() ? "FoodBridge Alerts" : trim(fromName);
        this.twilioSid = trim(twilioSid);
        this.twilioToken = trim(twilioToken);
        this.twilioFrom = trim(twilioFrom);
        this.fast2smsApiKey = trim(fast2smsApiKey);
    }

    private HttpClient client() {
        HttpClient c = this.httpClient;
        if (c == null) {
            synchronized (this) {
                c = this.httpClient;
                if (c == null) {
                    c = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
                    this.httpClient = c;
                }
            }
        }
        return c;
    }

    private String trim(String v) {
        return v == null ? "" : v.trim();
    }

    public boolean isEmailConfigured() {
        return !brevoApiKey.isEmpty() || !resendApiKey.isEmpty();
    }

    public boolean isSmsConfigured() {
        return (!twilioSid.isEmpty() && !twilioToken.isEmpty() && !twilioFrom.isEmpty())
                || !fast2smsApiKey.isEmpty();
    }

    public String getEmailProvider() {
        if (!brevoApiKey.isEmpty()) return "brevo";
        if (!resendApiKey.isEmpty()) return "resend";
        return "unconfigured";
    }

    public String getSmsProvider() {
        if (!twilioSid.isEmpty() && !twilioToken.isEmpty() && !twilioFrom.isEmpty()) return "twilio";
        if (!fast2smsApiKey.isEmpty()) return "fast2sms";
        return "unconfigured";
    }

    /** Fire-and-forget async email alert so API responses stay sub-second. */
    public void sendEmailAsync(String toEmail, String toName, String subject, String textBody) {
        if (!isEmailConfigured() || toEmail == null || toEmail.isBlank()) return;
        CompletableFuture.runAsync(() -> sendEmailNow(toEmail, toName, subject, textBody));
    }

    /** Fire-and-forget async SMS alert so API responses stay sub-second. */
    public void sendSmsAsync(String toPhone, String message) {
        if (!isSmsConfigured() || toPhone == null || toPhone.isBlank()) return;
        CompletableFuture.runAsync(() -> sendSmsNow(toPhone, message));
    }

    public boolean sendEmailNow(String toEmail, String toName, String subject, String textBody) {
        if (toEmail == null || toEmail.isBlank()) return false;
        if (!brevoApiKey.isEmpty()) {
            return sendViaBrevo(toEmail, toName, subject, textBody);
        }
        if (!resendApiKey.isEmpty()) {
            return sendViaResend(toEmail, subject, textBody);
        }
        return false;
    }

    public boolean sendSmsNow(String toPhone, String message) {
        String normalized = normalizePhone(toPhone);
        if (normalized.isEmpty()) return false;
        if (!twilioSid.isEmpty() && !twilioToken.isEmpty() && !twilioFrom.isEmpty()) {
            return sendViaTwilio(normalized, message);
        }
        if (!fast2smsApiKey.isEmpty()) {
            return sendViaFast2Sms(normalized, message);
        }
        return false;
    }

    private boolean sendViaBrevo(String toEmail, String toName, String subject, String textBody) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sender", Map.of("name", fromName, "email", fromEmail));
            payload.put("to", List.of(Map.of("email", toEmail, "name", toName != null ? toName : toEmail)));
            payload.put("subject", subject);
            payload.put("textContent", textBody);
            payload.put("htmlContent", buildHtmlEmail(subject, textBody));

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.brevo.com/v3/smtp/email"))
                    .timeout(Duration.ofSeconds(10))
                    .header("api-key", brevoApiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> res = client().send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                return true;
            }
            log.warn("Brevo email API returned HTTP {}", res.statusCode());
        } catch (Exception ex) {
            log.warn("Brevo email dispatch failed: {}", ex.getMessage());
        }
        return false;
    }

    private boolean sendViaResend(String toEmail, String subject, String textBody) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("from", fromName + " <" + fromEmail + ">");
            payload.put("to", List.of(toEmail));
            payload.put("subject", subject);
            payload.put("text", textBody);
            payload.put("html", buildHtmlEmail(subject, textBody));

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.resend.com/emails"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + resendApiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> res = client().send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                return true;
            }
            log.warn("Resend email API returned HTTP {}", res.statusCode());
        } catch (Exception ex) {
            log.warn("Resend email dispatch failed: {}", ex.getMessage());
        }
        return false;
    }

    private boolean sendViaTwilio(String toPhone, String message) {
        try {
            String form = "To=" + urlEnc(toPhone)
                    + "&From=" + urlEnc(twilioFrom)
                    + "&Body=" + urlEnc(message);
            String basicAuth = Base64.getEncoder().encodeToString((twilioSid + ":" + twilioToken).getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.twilio.com/2010-04-01/Accounts/" + twilioSid + "/Messages.json"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Basic " + basicAuth)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> res = client().send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                return true;
            }
            log.warn("Twilio SMS API returned HTTP {}", res.statusCode());
        } catch (Exception ex) {
            log.warn("Twilio SMS dispatch failed: {}", ex.getMessage());
        }
        return false;
    }

    private boolean sendViaFast2Sms(String toPhone, String message) {
        try {
            String digits = toPhone.replaceAll("\\D+", "");
            if (digits.length() > 10 && digits.startsWith("91")) {
                digits = digits.substring(digits.length() - 10);
            }
            Map<String, Object> payload = Map.of(
                    "route", "q",
                    "message", message,
                    "language", "english",
                    "numbers", digits
            );
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://www.fast2sms.com/dev/bulkV2"))
                    .timeout(Duration.ofSeconds(10))
                    .header("authorization", fast2smsApiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                    .build();
            HttpResponse<String> res = client().send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                return true;
            }
            log.warn("Fast2SMS API returned HTTP {}", res.statusCode());
        } catch (Exception ex) {
            log.warn("Fast2SMS dispatch failed: {}", ex.getMessage());
        }
        return false;
    }

    private String normalizePhone(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim().replaceAll("[\\s\\-()]+", "");
        if (cleaned.isEmpty()) return "";
        if (!cleaned.startsWith("+") && cleaned.matches("\\d{10}")) {
            return "+91" + cleaned;
        }
        return cleaned;
    }

    private String urlEnc(String v) {
        return URLEncoder.encode(v, StandardCharsets.UTF_8);
    }

    private String buildHtmlEmail(String subject, String textBody) {
        String safeSubj = escapeHtml(subject);
        String safeBody = escapeHtml(textBody).replace("\n", "<br/>");
        return "<div style=\"font-family:system-ui,-apple-system,sans-serif;background:#070b14;color:#e2e8f0;padding:28px;border-radius:12px;max-width:560px;margin:auto;\">"
                + "<div style=\"color:#22c55e;font-weight:700;font-size:18px;margin-bottom:12px;\">FoodBridge · Zero-Waste Network</div>"
                + "<h2 style=\"color:#ffffff;font-size:16px;margin:0 0 12px;\">" + safeSubj + "</h2>"
                + "<p style=\"color:#cbd5e1;font-size:14px;line-height:1.6;\">" + safeBody + "</p>"
                + "<hr style=\"border:none;border-top:1px solid #1e293b;margin:20px 0;\"/>"
                + "<div style=\"color:#64748b;font-size:12px;\">Automated alert from FoodBridge Food Waste Redistribution Platform.</div>"
                + "</div>";
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
