package com.qrmenu.auth.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import com.qrmenu.restaurant.service.RestaurantPermission;

@Entity
@Table(name = "restaurant_users", indexes = {
        @Index(name = "idx_restaurant_users_restaurant_id", columnList = "restaurant_id"),
        @Index(name = "idx_restaurant_users_user_id", columnList = "user_id")
}, uniqueConstraints = @UniqueConstraint(name = "uk_restaurant_user", columnNames = {"restaurant_id", "user_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RestaurantUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "restaurant_id", nullable = false)
    private Restaurant restaurant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(length = 500)
    private String permissions;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    public boolean hasPermission(String permission) {
        if (permission == null) {
            return false;
        }
        try {
            return hasPermission(RestaurantPermission.valueOf(permission.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    public boolean hasPermission(RestaurantPermission permission) {
        return permission != null && getPermissionSet().contains(permission);
    }

    public Set<RestaurantPermission> getPermissionSet() {
        if (permissions == null || permissions.isBlank()) {
            return Set.of();
        }
        EnumSet<RestaurantPermission> values = EnumSet.noneOf(RestaurantPermission.class);
        Arrays.stream(permissions.split(","))
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .forEach(value -> {
                    try {
                        values.add(RestaurantPermission.valueOf(value));
                    } catch (IllegalArgumentException ignored) {
                        // Ignore persisted values outside the closed permission set.
                    }
                });
        return values;
    }

    public void replacePermissions(Set<RestaurantPermission> permissionSet) {
        if (permissionSet == null || permissionSet.isEmpty()) {
            throw new IllegalArgumentException("At least one restaurant permission is required");
        }
        EnumSet<RestaurantPermission> values = EnumSet.copyOf(permissionSet);
        permissions = Arrays.stream(RestaurantPermission.values())
                .filter(values::contains)
                .map(Enum::name)
                .collect(Collectors.joining(","));
        updatedAt = LocalDateTime.now();
    }

    public void deactivate() {
        isActive = false;
        updatedAt = LocalDateTime.now();
    }

    public void activate() {
        isActive = true;
        updatedAt = LocalDateTime.now();
    }
}
