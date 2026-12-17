package com.qrmenu.company.dto;

import com.qrmenu.restaurant.service.RestaurantPermission;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Set;

@Data
public class AssignRestaurantUserRequest {

    @NotNull
    private Long restaurantId;

    @NotNull
    private Long userId;

    @NotEmpty
    private Set<RestaurantPermission> permissions;
}
