package com.foodbridge.repository;

import com.foodbridge.entity.NGO;
import com.foodbridge.enums.VerificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NgoRepository extends JpaRepository<NGO, Long> {
    Optional<NGO> findByUserId(Long userId);
    List<NGO> findByUserActiveTrue();
    long countByVerificationStatus(VerificationStatus status);
}

