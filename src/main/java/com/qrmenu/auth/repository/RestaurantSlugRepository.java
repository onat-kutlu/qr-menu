package com.qrmenu.auth.repository;

import com.qrmenu.auth.entity.RestaurantSlug;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RestaurantSlugRepository extends JpaRepository<RestaurantSlug, Long> {

    @Query("SELECT CASE WHEN COUNT(s) > 0 THEN true ELSE false END FROM RestaurantSlug s WHERE LOWER(s.slug) = LOWER(:slug)")
    boolean existsBySlugIgnoreCase(@Param("slug") String slug);

    @Query("""
            SELECT s FROM RestaurantSlug s
            JOIN FETCH s.restaurant r
            JOIN FETCH r.company
            WHERE LOWER(s.slug) = LOWER(:slug)
              AND s.state <> com.qrmenu.auth.entity.RestaurantSlug.State.RESERVED
            """)
    Optional<RestaurantSlug> findPublicBySlugIgnoreCase(@Param("slug") String slug);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM RestaurantSlug s WHERE s.slugChangeRequest.id = :requestId")
    Optional<RestaurantSlug> findReservedByRequestIdForUpdate(@Param("requestId") Long requestId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM RestaurantSlug s WHERE s.restaurant.id = :restaurantId AND s.state = 'CURRENT'")
    Optional<RestaurantSlug> findCurrentByRestaurantIdForUpdate(@Param("restaurantId") Long restaurantId);
}
