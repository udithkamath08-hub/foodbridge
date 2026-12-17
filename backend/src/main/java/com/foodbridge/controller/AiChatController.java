package com.foodbridge.controller;

import com.foodbridge.security.AttemptLimiter;
import com.foodbridge.service.AiChatService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

@RestController
@RequestMapping("/api/ai")
public class AiChatController {

    private static final int MAX_CHATS_PER_WINDOW = 25;
    private static final Duration CHAT_WINDOW = Duration.ofMinutes(5);

    private final AiChatService aiChatService;
    private final AttemptLimiter attemptLimiter;

    public AiChatController(
            AiChatService aiChatService,
            AttemptLimiter attemptLimiter
    ) {
        this.aiChatService = aiChatService;
        this.attemptLimiter = attemptLimiter;
    }

    public record ChatRequest(
            @NotBlank(message = "Message cannot be empty")
            @Size(max = 1000, message = "Message must be at most 1000 characters")
            String message,
            @Size(max = 200)
            String previousInteractionId,
            @Size(max = 12)
            String language
    ) {}

    @PostMapping("/chat")
    public ResponseEntity<AiChatService.ChatReply> chat(
            @Valid @RequestBody ChatRequest dto,
            Authentication auth,
            HttpServletRequest httpReq
    ) {
        String callerKey = "ai-chat:" + (auth != null ? auth.getName() : resolveClientIp(httpReq));
        attemptLimiter.assertNotBlocked(
                callerKey,
                MAX_CHATS_PER_WINDOW,
                CHAT_WINDOW,
                "Too many AI chat requests. Please wait a few minutes before sending another message."
        );
        attemptLimiter.recordFailure(callerKey, CHAT_WINDOW);

        String actorRole = null;
        String actorIdentity = null;
        if (auth != null) {
            actorIdentity = auth.getName();
            actorRole = auth.getAuthorities().stream()
                    .findFirst()
                    .map(a -> a.getAuthority().replace("ROLE_", ""))
                    .orElse(null);
        }
        return ResponseEntity.ok(aiChatService.chat(
                dto.message().trim(),
                dto.previousInteractionId(),
                actorRole,
                actorIdentity,
                dto.language()
        ));
    }

    private String resolveClientIp(HttpServletRequest req) {
        String forwarded = req.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return req.getRemoteAddr() != null ? req.getRemoteAddr() : "unknown";
    }
}
