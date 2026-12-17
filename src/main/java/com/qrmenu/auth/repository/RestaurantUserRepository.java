package com.qrmenu.auth.repository;

import com.qrmenu.auth.entity.RestaurantUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RestaurantUserRepository extends JpaRepository<RestaurantUser, Long> {

    @Query("SELECT ru FROM RestaurantUser ru WHERE ru.restaurant.id = :restaurantId AND ru.user.id = :userId AND ru.isActive = true")
    Optional<RestaurantUser> findActiveByRestaurantIdAndUserId(@Param("restaurantId") Long restaurantId, @Param("userId") Long userId);

    @Query("SELECT ru FROM RestaurantUser ru WHERE ru.restaurant.company.id = :companyId AND ru.user.id = :userId AND ru.isActive = true")
    List<RestaurantUser> findActiveByCompanyIdAndUserId(@Param("companyId") Long companyId, @Param("userId") Long userId);

    Optional<RestaurantUser> findByRestaurantIdAndUserId(Long restaurantId, Long userId);

    @Query("""
            SELECT ru FROM RestaurantUser ru
            WHERE ru.restaurant.company.id = :companyId
            ORDER BY ru.restaurant.name ASC, ru.user.email ASC
            """)
    List<RestaurantUser> findByCompanyId(@Param("companyId") Long companyId);

    @Query("""
            SELECT ru FROM RestaurantUser ru
            WHERE ru.restaurant.company.id = :companyId
              AND ru.isActive = :active
            ORDER BY ru.restaurant.name ASC, ru.user.email ASC
            """)
    List<RestaurantUser> findByCompanyIdAndActive(@Param("companyId") Long companyId, @Param("active") boolean active);

    @Query("""
            SELECT ru FROM RestaurantUser ru
            WHERE ru.restaurant.company.id = :companyId
               AND ru.user.id = :userId
               AND ru.isActive = true
            """)
    List<RestaurantUser> findActiveAssignmentsByCompanyIdAndUserId(
            @Param("companyId") Long companyId, @Param("userId") Long userId);

    @Query("""
            SELECT ru FROM RestaurantUser ru
            WHERE ru.restaurant.company.id = :companyId AND ru.isActive = true
            """)
    List<RestaurantUser> findActiveAssignmentsByCompanyId(@Param("companyId") Long companyId);

    @Query("""
            SELECT ru FROM RestaurantUser ru
            WHERE ru.user.id = :userId AND ru.isActive = true
            """)
    List<RestaurantUser> findActiveAssignmentsByUserId(@Param("userId") Long userId);

    default int deactivateActiveByCompanyIdAndUserId(Long companyId, Long userId) {
        List<RestaurantUser> assignments = findActiveAssignmentsByCompanyIdAndUserId(companyId, userId);
        assignments.forEach(RestaurantUser::deactivate);
        saveAll(assignments);
        return assignments.size();
    }

    default int deactivateActiveByCompanyId(Long companyId) {
        List<RestaurantUser> assignments = findActiveAssignmentsByCompanyId(companyId);
        assignments.forEach(RestaurantUser::deactivate);
        saveAll(assignments);
        return assignments.size();
    }

    default int deactivateActiveByUserId(Long userId) {
        List<RestaurantUser> assignments = findActiveAssignmentsByUserId(userId);
        assignments.forEach(RestaurantUser::deactivate);
        saveAll(assignments);
        return assignments.size();
    }
}
