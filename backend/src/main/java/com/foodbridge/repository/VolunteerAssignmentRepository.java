package com.foodbridge.repository;

import com.foodbridge.enums.AssignmentStatus;
import com.foodbridge.entity.VolunteerAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VolunteerAssignmentRepository extends JpaRepository<VolunteerAssignment, Long> {
    Optional<VolunteerAssignment> findByRequestId(Long requestId);
    List<VolunteerAssignment> findByStatusOrderByCreatedAtDesc(AssignmentStatus status);
    List<VolunteerAssignment> findByVolunteerIdOrderByUpdatedAtDesc(Long volunteerId);
    List<VolunteerAssignment> findAllByOrderByCreatedAtDesc();
    long countByStatus(AssignmentStatus status);
}

