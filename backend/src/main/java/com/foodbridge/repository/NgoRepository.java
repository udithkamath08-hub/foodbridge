package com.foodbridge.repository;

import com.foodbridge.entity.NGO;
import com.foodbridge.enums.VerificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface NgoRepository extends JpaRepository<NGO, Long> {
    @Query("SELECT n FROM NGO n JOIN FETCH n.user WHERE n.user.id = :userId")
    Optional<NGO> findByUserId(Long userId);

    @Query("SELECT n FROM NGO n JOIN FETCH n.user WHERE n.user.active = true")
    List<NGO> findByUserActiveTrue();

    @Query("SELECT n FROM NGO n JOIN FETCH n.user ORDER BY n.createdAt DESC")
    List<NGO> findAllWithUserOrderByCreatedAtDesc();

    long countByVerificationStatus(VerificationStatus status);
}
