package com.foodbridge.repository;

import com.foodbridge.entity.Feedback;
import com.foodbridge.enums.ComplaintStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {
    @Query("SELECT f FROM Feedback f JOIN FETCH f.submittedBy LEFT JOIN FETCH f.donation LEFT JOIN FETCH f.request ORDER BY f.createdAt DESC")
    List<Feedback> findAllByOrderByCreatedAtDesc();

    @Query("SELECT f FROM Feedback f JOIN FETCH f.submittedBy LEFT JOIN FETCH f.donation LEFT JOIN FETCH f.request WHERE f.submittedBy.id = :userId ORDER BY f.createdAt DESC")
    List<Feedback> findBySubmittedByIdOrderByCreatedAtDesc(@Param("userId") Long userId);

    long countByStatus(ComplaintStatus status);
}
