package com.foodbridge.repository;

import com.foodbridge.enums.ComplaintStatus;
import com.foodbridge.entity.Feedback;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {
    List<Feedback> findAllByOrderByCreatedAtDesc();
    List<Feedback> findBySubmittedByIdOrderByCreatedAtDesc(Long userId);
    long countByStatus(ComplaintStatus status);
}

