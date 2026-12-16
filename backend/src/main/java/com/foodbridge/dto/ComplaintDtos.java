package com.foodbridge.dto;

import com.foodbridge.enums.ComplaintStatus;
import com.foodbridge.entity.Feedback;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public class ComplaintDtos {

    public record CreateComplaintRequest(
            @NotBlank(message = "Category is required") String category,
            @NotBlank(message = "Subject is required") String subject,
            @NotBlank(message = "Message is required") String message,
            Long relatedRequestId,
            Integer rating
    ) {}

    public record ResolveComplaintRequest(
            @NotNull(message = "Status is required") ComplaintStatus status,
            String adminResponse
    ) {}

    public record ComplaintResponse(
            Long id,
            Long submittedById,
            String submittedByName,
            String submittedByRole,
            String category,
            String subject,
            String message,
            Long relatedRequestId,
            Integer rating,
            ComplaintStatus status,
            String adminResponse,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public static ComplaintResponse from(Feedback f) {
            return new ComplaintResponse(
                    f.getId(),
                    f.getSubmittedBy().getId(),
                    f.getSubmittedBy().getFullName(),
                    f.getSubmittedBy().getRole().name(),
                    f.getCategory(),
                    f.getSubject(),
                    f.getMessage(),
                    f.getRequest() != null ? f.getRequest().getId() : null,
                    f.getRating(),
                    f.getStatus(),
                    f.getAdminResponse(),
                    f.getCreatedAt(),
                    f.getUpdatedAt()
            );
        }
    }
}

