package com.foodbridge.repository;

import com.foodbridge.entity.VerificationCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VerificationCodeRepository extends JpaRepository<VerificationCode, Long> {
    Optional<VerificationCode> findTopByUserIdAndChannelAndConsumedFalseOrderByCreatedAtDesc(Long userId, String channel);
}
