package com.qrmenu.auth.repository;

import com.qrmenu.auth.entity.SlugHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;

public interface SlugHistoryRepository extends JpaRepository<SlugHistory, Long> {

    Optional<SlugHistory> findFirstByOldSlugIgnoreCaseOrderByCreatedAtDesc(String oldSlug);

    List<SlugHistory> findByRestaurantIdAndIsCurrentTrue(Long restaurantId);
}
