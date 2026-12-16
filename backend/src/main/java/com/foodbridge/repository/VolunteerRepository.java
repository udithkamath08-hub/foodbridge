package com.foodbridge.repository;

import com.foodbridge.enums.AvailabilityStatus;
import com.foodbridge.entity.Volunteer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VolunteerRepository extends JpaRepository<Volunteer, Long> {
    Optional<Volunteer> findByUserId(Long userId);
    List<Volunteer> findByUserActiveTrueAndAvailabilityStatus(AvailabilityStatus status);
    long countByUserActiveTrueAndAvailabilityStatus(AvailabilityStatus status);
}

