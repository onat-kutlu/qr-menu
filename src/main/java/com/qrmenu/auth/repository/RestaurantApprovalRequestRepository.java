package com.qrmenu.auth.repository;

import com.qrmenu.auth.entity.RestaurantApprovalRequest;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RestaurantApprovalRequestRepository extends JpaRepository<RestaurantApprovalRequest, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RestaurantApprovalRequest r WHERE r.id = :id")
    Optional<RestaurantApprovalRequest> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT r FROM RestaurantApprovalRequest r WHERE r.status = 'PENDING' ORDER BY r.createdAt ASC")
    Page<RestaurantApprovalRequest> findPending(Pageable pageable);

}
