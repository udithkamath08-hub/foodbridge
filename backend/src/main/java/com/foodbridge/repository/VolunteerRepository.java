package com.foodbridge.repository;

import com.foodbridge.entity.Volunteer;
import com.foodbridge.enums.AvailabilityStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface VolunteerRepository extends JpaRepository<Volunteer, Long> {
    @Query("SELECT v FROM Volunteer v JOIN FETCH v.user WHERE v.user.id = :userId")
    Optional<Volunteer> findByUserId(Long userId);

    @Query("SELECT v FROM Volunteer v JOIN FETCH v.user WHERE v.user.active = true AND v.availabilityStatus = :status")
    List<Volunteer> findByUserActiveTrueAndAvailabilityStatus(AvailabilityStatus status);

    @Query("SELECT v FROM Volunteer v JOIN FETCH v.user")
    List<Volunteer> findAllWithUser();

    long countByUserActiveTrueAndAvailabilityStatus(AvailabilityStatus status);
}
