package com.qrmenu.company.dto;

import com.qrmenu.restaurant.service.RestaurantPermission;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RestaurantUserResponse {
    private Long id;
    private Long companyId;
    private Long restaurantId;
    private String restaurantName;
    private String restaurantSlug;
    private Long userId;
    private String userEmail;
    private String userFirstName;
    private String userLastName;
    private Set<RestaurantPermission> permissions;
    private Boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
