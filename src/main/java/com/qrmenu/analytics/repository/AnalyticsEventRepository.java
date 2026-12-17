package com.qrmenu.analytics.repository;

import com.qrmenu.analytics.entity.AnalyticsEvent;
import com.qrmenu.auth.entity.MenuVersion;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AnalyticsEventRepository extends JpaRepository<AnalyticsEvent, Long> {

    @Query("""
            SELECT COUNT(e)
            FROM AnalyticsEvent e
            WHERE e.eventType = :eventType
              AND e.createdAt >= :start
              AND e.createdAt < :end
            """)
    long countEventsBetween(
            @Param("eventType") String eventType,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Query("""
            SELECT COUNT(DISTINCT e.visitId)
            FROM AnalyticsEvent e
            WHERE e.eventType = :eventType
              AND e.visitId IS NOT NULL
              AND e.visitId <> ''
              AND e.createdAt >= :start
              AND e.createdAt < :end
            """)
    long countDistinctVisitsBetween(
            @Param("eventType") String eventType,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Query("""
            SELECT COUNT(DISTINCT landing.visitId)
            FROM AnalyticsEvent landing
            WHERE landing.eventType = 'LANDING_VIEW'
              AND landing.visitId IS NOT NULL
              AND landing.visitId <> ''
              AND landing.createdAt >= :start
              AND landing.createdAt < :end
              AND EXISTS (
                  SELECT openEvent.id
                  FROM AnalyticsEvent openEvent
                  WHERE openEvent.eventType = 'MENU_OPEN'
                    AND openEvent.restaurantId = landing.restaurantId
                    AND openEvent.visitId = landing.visitId
                    AND openEvent.createdAt >= landing.createdAt
                    AND openEvent.createdAt < :end
              )
            """)
    long countConvertedVisitsBetween(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    @Query("""
            SELECT e.restaurantId AS restaurantId, r.name AS restaurantName, COUNT(e.id) AS eventCount
            FROM AnalyticsEvent e, Restaurant r
            WHERE r.id = e.restaurantId
              AND e.eventType = 'LANDING_VIEW'
              AND e.restaurantId IS NOT NULL
              AND e.createdAt >= :start
              AND e.createdAt < :end
            GROUP BY e.restaurantId, r.name
            ORDER BY COUNT(e.id) DESC, r.name ASC
            """)
    List<RestaurantEventCount> findTopRestaurantsBetween(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            Pageable pageable);

    @Query("""
            SELECT CASE WHEN COUNT(e) > 0 THEN true ELSE false END
            FROM AnalyticsEvent e
            WHERE e.eventType = :eventType
              AND e.restaurantId = :restaurantId
              AND e.visitId = :visitId
              AND e.createdAt >= :start
              AND e.createdAt < :end
              AND ((:language IS NULL AND e.language IS NULL) OR e.language = :language)
            """)
    boolean eventExistsForVisit(
            @Param("eventType") String eventType,
            @Param("restaurantId") Long restaurantId,
            @Param("visitId") String visitId,
            @Param("language") MenuVersion.Language language,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    interface RestaurantEventCount {
        Long getRestaurantId();
        String getRestaurantName();
        long getEventCount();
    }
}
