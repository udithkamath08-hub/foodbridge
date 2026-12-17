package com.foodbridge.repository;

import com.foodbridge.entity.Donor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface DonorRepository extends JpaRepository<Donor, Long> {
    @Query("SELECT d FROM Donor d JOIN FETCH d.user WHERE d.user.id = :userId")
    Optional<Donor> findByUserId(Long userId);

    @Query("SELECT d FROM Donor d JOIN FETCH d.user")
    List<Donor> findAllWithUser();
}
