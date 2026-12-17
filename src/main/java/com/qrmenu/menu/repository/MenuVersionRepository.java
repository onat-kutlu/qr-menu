package com.qrmenu.menu.repository;

import com.qrmenu.auth.entity.MenuVersion;
import com.qrmenu.auth.entity.Restaurant;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MenuVersionRepository extends JpaRepository<MenuVersion, Long>, JpaSpecificationExecutor<MenuVersion> {

    long countByStatusAndDeletedAtIsNull(MenuVersion.PdfStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT mv FROM MenuVersion mv WHERE mv.id = :id AND mv.deletedAt IS NULL")
    Optional<MenuVersion> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT mv FROM MenuVersion mv WHERE mv.restaurant.id = :restaurantId AND mv.deletedAt IS NULL ORDER BY mv.createdAt DESC")
    List<MenuVersion> findByRestaurantId(@Param("restaurantId") Long restaurantId);

    @Query("SELECT mv FROM MenuVersion mv WHERE mv.restaurant = :restaurant AND mv.language = :language AND mv.status = 'LIVE' AND mv.isLive = true AND mv.deletedAt IS NULL")
    Optional<MenuVersion> findLiveByRestaurantAndLanguage(@Param("restaurant") Restaurant restaurant, @Param("language") MenuVersion.Language language);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT mv FROM MenuVersion mv WHERE mv.restaurant = :restaurant AND mv.language = :language AND mv.status = 'LIVE' AND mv.isLive = true AND mv.deletedAt IS NULL")
    List<MenuVersion> findAllLiveByRestaurantAndLanguage(@Param("restaurant") Restaurant restaurant, @Param("language") MenuVersion.Language language);

    @Query(value = "SELECT DISTINCT lower(language::text) FROM menu_versions WHERE restaurant_id = :restaurantId AND status = 'LIVE' AND is_live = true AND deleted_at IS NULL ORDER BY lower(language::text)", nativeQuery = true)
    List<String> findLiveLanguagesByRestaurantId(@Param("restaurantId") Long restaurantId);

    boolean existsByRestaurantIdAndFileHash(Long restaurantId, String fileHash);

    @Query("""
            SELECT COALESCE(MAX(mv.versionNumber), 0)
            FROM MenuVersion mv
            WHERE mv.restaurant.id = :restaurantId
              AND mv.language = :language
            """)
    int findMaxVersionNumber(@Param("restaurantId") Long restaurantId,
                             @Param("language") MenuVersion.Language language);
}
