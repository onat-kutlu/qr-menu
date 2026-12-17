package com.qrmenu.company.controller;

import com.qrmenu.common.response.ApiResponse;
import com.qrmenu.company.dto.AssignRestaurantUserRequest;
import com.qrmenu.company.dto.RestaurantUserResponse;
import com.qrmenu.company.dto.UpdateRestaurantUserRequest;
import com.qrmenu.company.service.RestaurantUserService;
import com.qrmenu.restaurant.service.RestaurantPermission;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/companies/{companyId}/restaurant-users")
@RequiredArgsConstructor
@Validated
public class CompanyRestaurantUserController {

    private final RestaurantUserService restaurantUserService;

    @GetMapping
    public ApiResponse<List<RestaurantUserResponse>> list(
            @PathVariable Long companyId,
            @RequestParam(required = false) Boolean active,
            Authentication authentication) {
        return ApiResponse.success("Restaurant assignments retrieved",
                restaurantUserService.listAssignments(companyId, active, actorId(authentication)));
    }

    @GetMapping("/permissions")
    public ApiResponse<List<RestaurantPermission>> permissions(
            @PathVariable Long companyId, Authentication authentication) {
        return ApiResponse.success("Restaurant permissions retrieved",
                restaurantUserService.listPermissions(companyId, actorId(authentication)));
    }

    @PostMapping
    public ApiResponse<RestaurantUserResponse> assign(
            @PathVariable Long companyId,
            @Valid @RequestBody AssignRestaurantUserRequest request,
            Authentication authentication) {
        return ApiResponse.success("Restaurant assignment created",
                restaurantUserService.assign(companyId, request, actorId(authentication)));
    }

    @PutMapping("/{assignmentId}")
    public ApiResponse<RestaurantUserResponse> replace(
            @PathVariable Long companyId,
            @PathVariable Long assignmentId,
            @Valid @RequestBody UpdateRestaurantUserRequest request,
            Authentication authentication) {
        return update(companyId, assignmentId, request, authentication);
    }

    @PatchMapping("/{assignmentId}")
    public ApiResponse<RestaurantUserResponse> update(
            @PathVariable Long companyId,
            @PathVariable Long assignmentId,
            @Valid @RequestBody UpdateRestaurantUserRequest request,
            Authentication authentication) {
        return ApiResponse.success("Restaurant assignment updated",
                restaurantUserService.update(companyId, assignmentId, request, actorId(authentication)));
    }

    @PatchMapping("/{assignmentId}/deactivate")
    public ApiResponse<RestaurantUserResponse> deactivate(
            @PathVariable Long companyId,
            @PathVariable Long assignmentId,
            Authentication authentication) {
        return ApiResponse.success("Restaurant assignment deactivated",
                restaurantUserService.deactivate(companyId, assignmentId, actorId(authentication)));
    }

    @DeleteMapping("/{assignmentId}")
    public ApiResponse<RestaurantUserResponse> delete(
            @PathVariable Long companyId,
            @PathVariable Long assignmentId,
            Authentication authentication) {
        return deactivate(companyId, assignmentId, authentication);
    }

    private Long actorId(Authentication authentication) {
        return Long.parseLong(authentication.getName());
    }
}
