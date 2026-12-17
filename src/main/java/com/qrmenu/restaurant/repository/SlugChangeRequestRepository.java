package com.qrmenu.restaurant.repository;

import com.qrmenu.auth.entity.SlugChangeRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

@Repository
public interface SlugChangeRequestRepository extends JpaRepository<SlugChangeRequest, Long> {

	Page<SlugChangeRequest> findByStatus(SlugChangeRequest.ApprovalStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM SlugChangeRequest r WHERE r.id = :id")
    Optional<SlugChangeRequest> findByIdForUpdate(@Param("id") Long id);
}
