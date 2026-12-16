package com.foodbridge.service;

import com.foodbridge.enums.*;

import com.foodbridge.dto.ComplaintDtos.*;
import com.foodbridge.entity.*;
import com.foodbridge.exception.ApiException;
import com.foodbridge.repository.DonationRequestRepository;
import com.foodbridge.repository.FeedbackRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ComplaintService {

    private final FeedbackRepository feedbackRepository;
    private final DonationRequestRepository requestRepository;
    private final NotificationService notificationService;

    public ComplaintService(
            FeedbackRepository feedbackRepository,
            DonationRequestRepository requestRepository,
            NotificationService notificationService
    ) {
        this.feedbackRepository = feedbackRepository;
        this.requestRepository = requestRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public ComplaintResponse submit(User user, CreateComplaintRequest dto) {
        Feedback f = new Feedback();
        f.setSubmittedBy(user);
        f.setCategory(dto.category().trim().toUpperCase());
        f.setSubject(dto.subject().trim());
        f.setMessage(dto.message().trim());
        f.setRating(dto.rating());
        if (dto.relatedRequestId() != null) {
            requestRepository.findById(dto.relatedRequestId()).ifPresent(req -> {
                f.setRequest(req);
                f.setDonation(req.getDonation());
            });
        }
        f.setStatus(ComplaintStatus.OPEN);

        Feedback saved = feedbackRepository.save(f);
        notificationService.logActivity(user, "FEEDBACK_SUBMITTED",
                "Submitted " + saved.getCategory() + ": \"" + saved.getSubject() + "\"");
        return ComplaintResponse.from(saved);
    }

    public List<ComplaintResponse> getMyComplaints(Long userId) {
        return feedbackRepository.findBySubmittedByIdOrderByCreatedAtDesc(userId).stream()
                .map(ComplaintResponse::from)
                .toList();
    }

    public List<ComplaintResponse> getAllComplaints() {
        return feedbackRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(ComplaintResponse::from)
                .toList();
    }

    @Transactional
    public ComplaintResponse resolve(Long id, User admin, ResolveComplaintRequest dto) {
        if (admin.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only administrators can manage feedback/complaints");
        }
        Feedback f = feedbackRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Feedback/complaint ticket not found"));

        f.setStatus(dto.status());
        if (dto.adminResponse() != null && !dto.adminResponse().isBlank()) {
            f.setAdminResponse(dto.adminResponse().trim());
        }
        Feedback saved = feedbackRepository.save(f);

        notificationService.notifyUser(
                saved.getSubmittedBy(),
                "Update on Ticket: " + saved.getSubject(),
                "Status changed to " + saved.getStatus().name()
                        + (saved.getAdminResponse() != null ? " â€” Admin note: " + saved.getAdminResponse() : ""),
                saved.getStatus() == ComplaintStatus.RESOLVED ? "SUCCESS" : "INFO"
        );
        notificationService.logActivity(admin, "FEEDBACK_UPDATED",
                "Marked ticket #" + saved.getId() + " as " + saved.getStatus().name());
        return ComplaintResponse.from(saved);
    }
}

