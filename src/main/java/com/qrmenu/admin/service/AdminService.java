package com.qrmenu.admin.service;

import com.qrmenu.admin.dto.DashboardSummaryResponse;
import com.qrmenu.analytics.repository.AnalyticsEventRepository;
import com.qrmenu.audit.entity.AuditLog;
import com.qrmenu.audit.repository.AuditLogRepository;
import com.qrmenu.auth.entity.MenuVersion;
import com.qrmenu.auth.entity.Restaurant;
import com.qrmenu.auth.repository.CompanyRepository;
import com.qrmenu.auth.repository.UserRepository;
import com.qrmenu.common.exception.ForbiddenException;
import com.qrmenu.menu.repository.MenuVersionRepository;
import com.qrmenu.restaurant.repository.RestaurantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminService {

    private final CompanyRepository companyRepository;
    private final RestaurantRepository restaurantRepository;
    private final MenuVersionRepository menuVersionRepository;
    private final AuditLogRepository auditLogRepository;
    private final AnalyticsEventRepository analyticsEventRepository;
    private final UserRepository userRepository;

    public DashboardSummaryResponse getDashboardSummary() {
        LocalDate today = LocalDate.now();
        LocalDateTime start = today.atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay();

        long todayLandingViews = analyticsEventRepository.countEventsBetween("LANDING_VIEW", start, end);
        long todayMenuOpens = analyticsEventRepository.countEventsBetween("MENU_OPEN", start, end);
        long distinctLandings = analyticsEventRepository.countDistinctVisitsBetween("LANDING_VIEW", start, end);
        long convertedVisits = analyticsEventRepository.countConvertedVisitsBetween(start, end);
        double todayMenuOpenRate = conversionRate(
                distinctLandings > 0 ? distinctLandings : todayLandingViews,
                distinctLandings > 0 ? convertedVisits : todayMenuOpens);

        List<DashboardSummaryResponse.TopRestaurantStat> topRestaurants =
                analyticsEventRepository.findTopRestaurantsBetween(start, end, PageRequest.of(0, 5)).stream()
                    .map(stat -> DashboardSummaryResponse.TopRestaurantStat.builder()
                            .restaurantId(stat.getRestaurantId())
                            .restaurantName(stat.getRestaurantName())
                            .views(stat.getEventCount())
                            .build())
                    .toList();

        List<DashboardSummaryResponse.AuditLogSummary> auditLogSummaries =
                auditLogRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, 10)).stream()
                .map(log -> DashboardSummaryResponse.AuditLogSummary.builder()
                        .id(Long.valueOf(log.getId()))
                        .userEmail(log.getUserEmail())
                        .action(log.getAction())
                        .status(log.getStatus())
                        .description(log.getDescription())
                        .createdAt(log.getCreatedAt())
                        .build())
                .toList();

        return DashboardSummaryResponse.builder()
                .totalCompanies(companyRepository.countByDeletedAtIsNull())
                .totalRestaurants(restaurantRepository.countByDeletedAtIsNull())
                .activeRestaurants(restaurantRepository.countByStatusAndDeletedAtIsNull(Restaurant.RestaurantStatus.ACTIVE))
                .pendingRestaurants(restaurantRepository.countByStatusAndDeletedAtIsNull(Restaurant.RestaurantStatus.PENDING_APPROVAL))
                .pendingMenus(menuVersionRepository.countByStatusAndDeletedAtIsNull(MenuVersion.PdfStatus.PENDING_APPROVAL))
                .todayLandingViews(todayLandingViews)
                .todayMenuOpens(todayMenuOpens)
                .todayMenuOpenRate(todayMenuOpenRate)
                .topRestaurants(topRestaurants)
                .auditLogs(auditLogSummaries)
                .build();
    }

    public static double conversionRate(long landingVisits, long menuOpens) {
        if (landingVisits <= 0) {
            return 0;
        }
        long convertedVisits = Math.min(landingVisits, Math.max(0, menuOpens));
        return Math.round((convertedVisits * 100.0d / landingVisits) * 10.0d) / 10.0d;
    }

    public void assertAdminAccess(Long currentUserId) {
        boolean isAdmin = userRepository.findActiveById(currentUserId)
                .map(user -> user.getHighestRole().isAdmin())
                .orElse(false);

        if (!isAdmin) {
            throw new ForbiddenException("Only platform admins can access the admin panel");
        }
    }
}
