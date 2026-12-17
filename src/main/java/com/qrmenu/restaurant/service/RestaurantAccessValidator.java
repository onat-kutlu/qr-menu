package com.qrmenu.restaurant.service;

import com.qrmenu.auth.entity.Restaurant;
import com.qrmenu.auth.entity.CompanyUser;
import com.qrmenu.auth.repository.CompanyUserRepository;
import com.qrmenu.auth.repository.RestaurantUserRepository;
import com.qrmenu.common.exception.ForbiddenException;
import com.qrmenu.company.service.CompanyAccessValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Centralizes company membership and restaurant-level authorization checks.
 */
@Service
@RequiredArgsConstructor
public class RestaurantAccessValidator {

    private final CompanyAccessValidator companyAccessValidator;
    private final CompanyUserRepository companyUserRepository;
    private final RestaurantUserRepository restaurantUserRepository;

    public void requireRead(Long userId, Restaurant restaurant) {
        requirePermission(userId, restaurant, RestaurantPermission.VIEW_RESTAURANT);
    }

    public void requireCompanyRead(Long userId, Long companyId) {
        companyAccessValidator.requireCompanyRead(userId, companyId);
    }

    public boolean isPlatformAdmin(Long userId) {
        return companyAccessValidator.isPlatformAdmin(userId);
    }

    public void requirePermission(Long userId, Restaurant restaurant, RestaurantPermission permission) {
        if (companyAccessValidator.isPlatformAdmin(userId)) {
            return;
        }
        if (restaurant.getCompany() == null || !restaurant.getCompany().isActive()) {
            throw new ForbiddenException("You do not have access to this restaurant");
        }
        CompanyUser membership = companyUserRepository.findActiveByCompanyIdAndUserId(
                        restaurant.getCompany().getId(), userId)
                .filter(CompanyUser::isActive)
                .orElseThrow(() -> new ForbiddenException("You do not have access to this restaurant"));
        if (membership.getRole() != null && membership.getRole().isCompanyAdmin()) {
            return;
        }
        if (restaurantUserRepository.findActiveByRestaurantIdAndUserId(restaurant.getId(), userId)
                .map(assignment -> assignment.hasPermission(permission))
                .orElse(false)) {
            return;
        }
        throw new ForbiddenException("Restaurant permission is required: " + permission.name());
    }
}
