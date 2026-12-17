package com.foodbridge.repository;

import com.foodbridge.entity.Delivery;
import com.foodbridge.enums.DeliveryStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {
    Optional<Delivery> findByAssignmentId(Long assignmentId);
    Optional<Delivery> findByAssignmentRequestId(Long requestId);

    @Query("""
            SELECT del FROM Delivery del
            JOIN FETCH del.assignment va
            LEFT JOIN FETCH va.volunteer v
            LEFT JOIN FETCH v.user
            JOIN FETCH va.request r
            JOIN FETCH r.donation d
            JOIN FETCH d.donor dn
            JOIN FETCH dn.user
            JOIN FETCH r.ngo n
            JOIN FETCH n.user
            WHERE del.id = :id
            """)
    Optional<Delivery> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT del FROM Delivery del
            JOIN FETCH del.assignment va
            LEFT JOIN FETCH va.volunteer v
            LEFT JOIN FETCH v.user
            JOIN FETCH va.request r
            JOIN FETCH r.donation d
            JOIN FETCH d.donor dn
            JOIN FETCH dn.user
            JOIN FETCH r.ngo n
            JOIN FETCH n.user
            WHERE del.status = :status
            ORDER BY del.createdAt DESC
            """)
    List<Delivery> findByStatusOrderByCreatedAtDesc(@Param("status") DeliveryStatus status);

    @Query("""
            SELECT del FROM Delivery del
            JOIN FETCH del.assignment va
            LEFT JOIN FETCH va.volunteer v
            LEFT JOIN FETCH v.user
            JOIN FETCH va.request r
            JOIN FETCH r.donation d
            JOIN FETCH d.donor dn
            JOIN FETCH dn.user
            JOIN FETCH r.ngo n
            JOIN FETCH n.user
            WHERE va.volunteer.id = :volunteerId
            ORDER BY del.updatedAt DESC
            """)
    List<Delivery> findByAssignmentVolunteerIdOrderByUpdatedAtDesc(@Param("volunteerId") Long volunteerId);

    @Query("""
            SELECT del FROM Delivery del
            JOIN FETCH del.assignment va
            LEFT JOIN FETCH va.volunteer v
            LEFT JOIN FETCH v.user
            JOIN FETCH va.request r
            JOIN FETCH r.donation d
            JOIN FETCH d.donor dn
            JOIN FETCH dn.user
            JOIN FETCH r.ngo n
            JOIN FETCH n.user
            ORDER BY del.createdAt DESC
            """)
    List<Delivery> findAllByOrderByCreatedAtDesc();

    long countByStatus(DeliveryStatus status);
}
