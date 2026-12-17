package com.qrmenu.company.dto;

import com.qrmenu.restaurant.service.RestaurantPermission;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.Set;

@Data
public class UpdateRestaurantUserRequest {

    @NotEmpty
    private Set<RestaurantPermission> permissions;
}
