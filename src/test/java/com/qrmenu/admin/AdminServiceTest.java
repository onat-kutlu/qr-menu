package com.qrmenu.admin;

import com.qrmenu.admin.dto.DashboardSummaryResponse;
import com.qrmenu.admin.service.AdminService;
import com.qrmenu.analytics.repository.AnalyticsEventRepository;
import com.qrmenu.audit.entity.AuditLog;
import com.qrmenu.audit.repository.AuditLogRepository;
import com.qrmenu.auth.entity.MenuVersion;
import com.qrmenu.auth.entity.Restaurant;
import com.qrmenu.auth.repository.CompanyRepository;
import com.qrmenu.auth.repository.UserRepository;
import com.qrmenu.common.enums.UserRole;
import com.qrmenu.menu.repository.MenuVersionRepository;
import com.qrmenu.restaurant.repository.RestaurantRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private RestaurantRepository restaurantRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private MenuVersionRepository menuVersionRepository;

    @Mock
    private AuditLogRepository auditLogRepository;

    @Mock
    private AnalyticsEventRepository analyticsEventRepository;

    @InjectMocks
    private AdminService adminService;

    @Test
    void shouldBuildDashboardSummaryWithCountsAndAuditLogs() {
        when(companyRepository.countByDeletedAtIsNull()).thenReturn(1L);
        when(restaurantRepository.countByDeletedAtIsNull()).thenReturn(2L);
        when(restaurantRepository.countByStatusAndDeletedAtIsNull(Restaurant.RestaurantStatus.ACTIVE)).thenReturn(1L);
        when(restaurantRepository.countByStatusAndDeletedAtIsNull(Restaurant.RestaurantStatus.PENDING_APPROVAL)).thenReturn(1L);
        when(menuVersionRepository.countByStatusAndDeletedAtIsNull(MenuVersion.PdfStatus.PENDING_APPROVAL)).thenReturn(1L);
        when(auditLogRepository.findAllByOrderByCreatedAtDesc(any())).thenReturn(List.of(
                AuditLog.builder().id(1L).userEmail("owner@example.com").action("LOGIN").status("SUCCESS").createdAt(LocalDateTime.now()).build()
        ));
        when(analyticsEventRepository.countEventsBetween(eq("LANDING_VIEW"), any(), any())).thenReturn(1L);
        when(analyticsEventRepository.countEventsBetween(eq("MENU_OPEN"), any(), any())).thenReturn(2L);
        when(analyticsEventRepository.countDistinctVisitsBetween(eq("LANDING_VIEW"), any(), any())).thenReturn(1L);
        when(analyticsEventRepository.countConvertedVisitsBetween(any(), any())).thenReturn(1L);
        AnalyticsEventRepository.RestaurantEventCount top = org.mockito.Mockito.mock(
                AnalyticsEventRepository.RestaurantEventCount.class);
        when(top.getRestaurantId()).thenReturn(5L);
        when(top.getRestaurantName()).thenReturn("Test Restaurant");
        when(top.getEventCount()).thenReturn(1L);
        when(analyticsEventRepository.findTopRestaurantsBetween(any(), any(), any())).thenReturn(List.of(top));

        DashboardSummaryResponse summary = adminService.getDashboardSummary();

        assertEquals(1, summary.getTotalCompanies());
        assertEquals(2, summary.getTotalRestaurants());
        assertEquals(1, summary.getActiveRestaurants());
        assertEquals(1, summary.getPendingRestaurants());
        assertEquals(1, summary.getPendingMenus());
        assertEquals(1, summary.getTodayLandingViews());
        assertEquals(2, summary.getTodayMenuOpens());
        assertEquals(100.0, summary.getTodayMenuOpenRate());
        assertEquals(1, summary.getAuditLogs().size());
        verify(companyRepository, never()).findAll();
        verify(restaurantRepository, never()).findAll();
        verify(restaurantRepository, never()).findById(anyLong());
        verify(menuVersionRepository, never()).findAll();
        verify(auditLogRepository, never()).findAll();
        verify(analyticsEventRepository, never()).findAll();
    }

    @Test
    void shouldClampConversionRate() {
        assertEquals(100.0, AdminService.conversionRate(5, 12));
        assertEquals(25.0, AdminService.conversionRate(20, 5));
        assertEquals(0.0, AdminService.conversionRate(0, 5));
    }
}
