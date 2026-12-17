package com.qrmenu.auth.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "menu_upload_limits")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MenuUploadLimit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "restaurant_id", nullable = false, unique = true)
    private Restaurant restaurant;

    @Column(name = "monthly_quota", nullable = false)
    @Builder.Default
    private Integer monthlyQuota = 20;

    @Column(name = "uploads_used_this_month", nullable = false)
    @Builder.Default
    private Integer uploadsUsedThisMonth = 0;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    public void rollToPeriod(LocalDate period) {
        if (!period.equals(periodStart)) {
            periodStart = period;
            uploadsUsedThisMonth = 0;
            updatedAt = LocalDateTime.now();
        }
    }
}
