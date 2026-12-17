package com.qrmenu.menu.repository;

import com.qrmenu.auth.entity.MenuUploadLimit;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MenuUploadLimitRepository extends JpaRepository<MenuUploadLimit, Long> {

    Optional<MenuUploadLimit> findByRestaurantId(Long restaurantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM MenuUploadLimit l WHERE l.restaurant.id = :restaurantId")
    Optional<MenuUploadLimit> findByRestaurantIdForUpdate(@Param("restaurantId") Long restaurantId);
}
