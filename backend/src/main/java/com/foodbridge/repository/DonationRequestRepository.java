package com.foodbridge.repository;

import com.foodbridge.entity.DonationRequest;
import com.foodbridge.enums.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface DonationRequestRepository extends JpaRepository<DonationRequest, Long> {

    @Query("SELECT r FROM DonationRequest r JOIN FETCH r.donation d JOIN FETCH d.donor dn JOIN FETCH dn.user JOIN FETCH r.ngo n JOIN FETCH n.user WHERE r.ngo.id = :ngoId ORDER BY r.createdAt DESC")
    List<DonationRequest> findByNgoIdOrderByCreatedAtDesc(@Param("ngoId") Long ngoId);

    @Query("SELECT r FROM DonationRequest r JOIN FETCH r.donation d JOIN FETCH d.donor dn JOIN FETCH dn.user JOIN FETCH r.ngo n JOIN FETCH n.user WHERE d.donor.id = :donorId ORDER BY r.createdAt DESC")
    List<DonationRequest> findByDonationDonorIdOrderByCreatedAtDesc(@Param("donorId") Long donorId);

    @Query("SELECT r FROM DonationRequest r JOIN FETCH r.donation d JOIN FETCH d.donor dn JOIN FETCH dn.user JOIN FETCH r.ngo n JOIN FETCH n.user WHERE d.id = :donationId ORDER BY r.createdAt DESC")
    List<DonationRequest> findByDonationIdOrderByCreatedAtDesc(@Param("donationId") Long donationId);

    @Query("SELECT r FROM DonationRequest r JOIN FETCH r.donation d JOIN FETCH d.donor dn JOIN FETCH dn.user JOIN FETCH r.ngo n JOIN FETCH n.user ORDER BY r.createdAt DESC")
    List<DonationRequest> findAllByOrderByCreatedAtDesc();

    long countByStatus(RequestStatus status);

    @Query("SELECT COALESCE(SUM(r.requestedServings), 0) FROM DonationRequest r WHERE r.status IN ('DELIVERED', 'COMPLETED')")
    Long sumDeliveredServings();

    @Query("SELECT r.createdAt, r.status, r.requestedServings FROM DonationRequest r WHERE r.createdAt >= :since")
    List<Object[]> findRecentTrendRows(@Param("since") LocalDateTime since);
}
