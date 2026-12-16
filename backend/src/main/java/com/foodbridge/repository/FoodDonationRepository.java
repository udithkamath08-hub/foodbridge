package com.foodbridge.repository;

import com.foodbridge.entity.FoodDonation;
import com.foodbridge.enums.ListingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface FoodDonationRepository extends JpaRepository<FoodDonation, Long> {

    /**
     * Acquires a row-level PESSIMISTIC_WRITE lock inside an active transaction
     * so concurrent NGO requests can never overbook remainingServings.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM FoodDonation d WHERE d.id = :id")
    Optional<FoodDonation> findByIdForUpdate(@Param("id") Long id);

    List<FoodDonation> findByDonorIdOrderByCreatedAtDesc(Long donorId);

    List<FoodDonation> findByStatusInOrderByExpiresAtAsc(List<ListingStatus> statuses);

    List<FoodDonation> findAllByOrderByCreatedAtDesc();

    List<FoodDonation> findByStatusInAndExpiresAtBefore(List<ListingStatus> statuses, LocalDateTime cutoff);

    List<FoodDonation> findByStatusInAndExpiryAlertSentFalseAndExpiresAtBetween(
            List<ListingStatus> statuses, LocalDateTime start, LocalDateTime end
    );

    long countByStatusIn(List<ListingStatus> statuses);

    @Query("SELECT COALESCE(SUM(f.totalServings - f.remainingServings), 0) FROM FoodDonation f")
    Long sumRescuedServings();

    @Query("SELECT COALESCE(SUM(f.estimatedWeightKg), 0) FROM FoodDonation f WHERE f.status IN ('CLAIMED', 'COMPLETED', 'PARTIALLY_CLAIMED')")
    Double sumRescuedWeightKg();

    @Query("SELECT f.category, COUNT(f), COALESCE(SUM(f.totalServings), 0) FROM FoodDonation f GROUP BY f.category")
    List<Object[]> countByCategorySummary();
}

