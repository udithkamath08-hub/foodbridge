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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM FoodDonation d WHERE d.id = :id")
    Optional<FoodDonation> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT d FROM FoodDonation d JOIN FETCH d.donor dn JOIN FETCH dn.user WHERE d.donor.id = :donorId ORDER BY d.createdAt DESC")
    List<FoodDonation> findByDonorIdOrderByCreatedAtDesc(@Param("donorId") Long donorId);

    @Query("SELECT d FROM FoodDonation d JOIN FETCH d.donor dn JOIN FETCH dn.user WHERE d.status IN :statuses ORDER BY d.expiresAt ASC")
    List<FoodDonation> findByStatusInOrderByExpiresAtAsc(@Param("statuses") List<ListingStatus> statuses);

    @Query("SELECT d FROM FoodDonation d JOIN FETCH d.donor dn JOIN FETCH dn.user ORDER BY d.createdAt DESC")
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

    @Query("""
            SELECT f.category,
                   COUNT(f),
                   COALESCE(SUM(f.totalServings), 0),
                   COALESCE(SUM(CASE WHEN f.totalServings > 0
                        THEN f.estimatedWeightKg * (f.totalServings - f.remainingServings) * 1.0 / f.totalServings
                        ELSE 0.0 END), 0.0)
            FROM FoodDonation f
            GROUP BY f.category
            """)
    List<Object[]> countAndRescuedWeightByCategory();
}
