package com.foodbridge.repository;

import com.foodbridge.entity.Delivery;
import com.foodbridge.enums.DeliveryStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {
    Optional<Delivery> findByAssignmentId(Long assignmentId);
    Optional<Delivery> findByAssignmentRequestId(Long requestId);
    List<Delivery> findByStatusOrderByCreatedAtDesc(DeliveryStatus status);
    List<Delivery> findByAssignmentVolunteerIdOrderByUpdatedAtDesc(Long volunteerId);
    List<Delivery> findAllByOrderByCreatedAtDesc();
    long countByStatus(DeliveryStatus status);
}

