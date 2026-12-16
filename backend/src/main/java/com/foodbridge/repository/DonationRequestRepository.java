package com.foodbridge.repository;

import com.foodbridge.entity.DonationRequest;
import com.foodbridge.enums.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface DonationRequestRepository extends JpaRepository<DonationRequest, Long> {
    List<DonationRequest> findByNgoIdOrderByCreatedAtDesc(Long ngoId);
    List<DonationRequest> findByDonationDonorIdOrderByCreatedAtDesc(Long donorId);
    List<DonationRequest> findByDonationIdOrderByCreatedAtDesc(Long donationId);
    List<DonationRequest> findAllByOrderByCreatedAtDesc();
    long countByStatus(RequestStatus status);

    @Query("SELECT COALESCE(SUM(r.requestedServings), 0) FROM DonationRequest r WHERE r.status IN ('DELIVERED', 'COMPLETED')")
    Long sumDeliveredServings();
}

