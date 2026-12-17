package com.qrmenu.company.service;

import com.qrmenu.audit.service.AuditService;
import com.qrmenu.auth.entity.CompanyUser;
import com.qrmenu.auth.entity.Restaurant;
import com.qrmenu.auth.entity.RestaurantUser;
import com.qrmenu.auth.repository.CompanyUserRepository;
import com.qrmenu.auth.repository.RestaurantUserRepository;
import com.qrmenu.auth.repository.UserRepository;
import com.qrmenu.common.enums.UserRole;
import com.qrmenu.common.exception.BadRequestException;
import com.qrmenu.common.exception.ForbiddenException;
import com.qrmenu.common.exception.ResourceNotFoundException;
import com.qrmenu.company.dto.AssignRestaurantUserRequest;
import com.qrmenu.company.dto.RestaurantUserResponse;
import com.qrmenu.company.dto.UpdateRestaurantUserRequest;
import com.qrmenu.restaurant.repository.RestaurantRepository;
import com.qrmenu.restaurant.service.RestaurantPermission;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class RestaurantUserService {

    private final CompanyAccessValidator companyAccessValidator;
    private final CompanyUserRepository companyUserRepository;
    private final RestaurantRepository restaurantRepository;
    private final RestaurantUserRepository restaurantUserRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<RestaurantUserResponse> listAssignments(Long companyId, Boolean active, Long currentUserId) {
        companyAccessValidator.requireCompanyAdmin(currentUserId, companyId);
        List<RestaurantUser> assignments = active == null
                ? restaurantUserRepository.findByCompanyId(companyId)
                : restaurantUserRepository.findByCompanyIdAndActive(companyId, active);
        return assignments.stream().map(this::mapToResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<RestaurantPermission> listPermissions(Long companyId, Long currentUserId) {
        companyAccessValidator.requireCompanyAdmin(currentUserId, companyId);
        return Arrays.asList(RestaurantPermission.values());
    }

    public RestaurantUserResponse assign(Long companyId, AssignRestaurantUserRequest request, Long currentUserId) {
        companyAccessValidator.requireCompanyAdmin(currentUserId, companyId);

        CompanyUser membership = activeCompanyUserMembership(companyId, request.getUserId());
        Restaurant restaurant = restaurantInsideCompany(companyId, request.getRestaurantId());
        Set<RestaurantPermission> permissions = validatedPermissions(request.getPermissions());

        RestaurantUser assignment = restaurantUserRepository
                .findByRestaurantIdAndUserId(restaurant.getId(), membership.getUser().getId())
                .orElseGet(() -> RestaurantUser.builder()
                        .restaurant(restaurant)
                        .user(membership.getUser())
                        .isActive(false)
                        .createdAt(LocalDateTime.now())
                        .updatedAt(LocalDateTime.now())
                        .build());
        if (Boolean.TRUE.equals(assignment.getIsActive())) {
            throw new BadRequestException("User already has an active assignment for this restaurant");
        }

        assignment.replacePermissions(permissions);
        assignment.activate();
        RestaurantUser saved = restaurantUserRepository.save(assignment);
        auditService.logTransition(currentUserId, actorEmail(currentUserId), "ASSIGN_RESTAURANT_USER",
                "Assigned user to restaurant", "RestaurantUser", saved.getId(),
                Map.of("active", false), Map.of("active", true, "permissions", permissions),
                Map.of("restaurantId", restaurant.getId(),
                        "subjectUserId", membership.getUser().getId()), null, null);
        return mapToResponse(saved);
    }

    public RestaurantUserResponse update(Long companyId, Long assignmentId,
                                         UpdateRestaurantUserRequest request, Long currentUserId) {
        companyAccessValidator.requireCompanyAdmin(currentUserId, companyId);
        RestaurantUser assignment = assignmentInsideCompany(companyId, assignmentId);
        activeCompanyUserMembership(companyId, assignment.getUser().getId());
        if (!Boolean.TRUE.equals(assignment.getIsActive())) {
            throw new BadRequestException("Restaurant assignment is inactive");
        }

        Set<RestaurantPermission> previousPermissions = Set.copyOf(assignment.getPermissionSet());
        Set<RestaurantPermission> nextPermissions = validatedPermissions(request.getPermissions());
        assignment.replacePermissions(nextPermissions);
        RestaurantUser updated = restaurantUserRepository.save(assignment);
        auditService.logTransition(currentUserId, actorEmail(currentUserId), "UPDATE_RESTAURANT_USER",
                "Updated restaurant assignment " + assignmentId,
                "RestaurantUser", assignmentId,
                Map.of("permissions", previousPermissions),
                Map.of("permissions", nextPermissions),
                Map.of("restaurantId", assignment.getRestaurant().getId()), null, null);
        return mapToResponse(updated);
    }

    public RestaurantUserResponse deactivate(Long companyId, Long assignmentId, Long currentUserId) {
        companyAccessValidator.requireCompanyAdmin(currentUserId, companyId);
        RestaurantUser assignment = assignmentInsideCompany(companyId, assignmentId);
        assignment.deactivate();
        RestaurantUser saved = restaurantUserRepository.save(assignment);
        auditService.logTransition(currentUserId, actorEmail(currentUserId), "DEACTIVATE_RESTAURANT_USER",
                "Deactivated restaurant assignment " + assignmentId,
                "RestaurantUser", assignmentId, Map.of("active", true), Map.of("active", false),
                Map.of("restaurantId", assignment.getRestaurant().getId()), null, null);
        return mapToResponse(saved);
    }

    private CompanyUser activeCompanyUserMembership(Long companyId, Long userId) {
        CompanyUser membership = companyUserRepository.findActiveByCompanyIdAndUserId(companyId, userId)
                .orElseThrow(() -> new ForbiddenException("User does not belong to this company"));
        if (!membership.isActive() || membership.getRole() != UserRole.COMPANY_USER) {
            throw new ForbiddenException("Restaurant assignments are available only for active company users");
        }
        return membership;
    }

    private Restaurant restaurantInsideCompany(Long companyId, Long restaurantId) {
        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found"));
        if (restaurant.getDeletedAt() != null
                || restaurant.getCompany() == null
                || !companyId.equals(restaurant.getCompany().getId())
                || !restaurant.getCompany().isActive()) {
            throw new ForbiddenException("Restaurant does not belong to this company");
        }
        return restaurant;
    }

    private RestaurantUser assignmentInsideCompany(Long companyId, Long assignmentId) {
        RestaurantUser assignment = restaurantUserRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant assignment not found"));
        if (assignment.getRestaurant() == null
                || assignment.getRestaurant().getCompany() == null
                || !companyId.equals(assignment.getRestaurant().getCompany().getId())) {
            throw new ForbiddenException("Restaurant assignment does not belong to this company");
        }
        return assignment;
    }

    private Set<RestaurantPermission> validatedPermissions(Set<RestaurantPermission> permissions) {
        if (permissions == null || permissions.isEmpty() || permissions.stream().anyMatch(Objects::isNull)) {
            throw new BadRequestException("At least one restaurant permission is required");
        }
        return Set.copyOf(permissions);
    }

    private String actorEmail(Long userId) {
        return userRepository.findById(userId).map(user -> user.getEmail()).orElse("unknown");
    }

    private RestaurantUserResponse mapToResponse(RestaurantUser assignment) {
        return RestaurantUserResponse.builder()
                .id(assignment.getId())
                .companyId(assignment.getRestaurant().getCompany().getId())
                .restaurantId(assignment.getRestaurant().getId())
                .restaurantName(assignment.getRestaurant().getName())
                .restaurantSlug(assignment.getRestaurant().getSlug())
                .userId(assignment.getUser().getId())
                .userEmail(assignment.getUser().getEmail())
                .userFirstName(assignment.getUser().getFirstName())
                .userLastName(assignment.getUser().getLastName())
                .permissions(assignment.getPermissionSet())
                .active(assignment.getIsActive())
                .createdAt(assignment.getCreatedAt())
                .updatedAt(assignment.getUpdatedAt())
                .build();
    }
}
