package com.qrmenu.admin;

import com.qrmenu.admin.dto.PageResponse;
import com.qrmenu.admin.dto.CreateAdminUserRequest;
import com.qrmenu.admin.dto.UpdateUserRoleRequest;
import com.qrmenu.admin.dto.UpdateCompanyStatusRequest;
import com.qrmenu.admin.dto.UpdateRestaurantRequest;
import com.qrmenu.admin.service.AdminManagementService;
import com.qrmenu.audit.repository.AuditLogRepository;
import com.qrmenu.audit.service.AuditService;
import com.qrmenu.auth.entity.Company;
import com.qrmenu.auth.entity.CompanyUser;
import com.qrmenu.auth.entity.Restaurant;
import com.qrmenu.auth.entity.User;
import com.qrmenu.auth.repository.CompanyRepository;
import com.qrmenu.auth.repository.CompanyUserRepository;
import com.qrmenu.auth.repository.RestaurantUserRepository;
import com.qrmenu.auth.repository.UserRepository;
import com.qrmenu.common.enums.UserRole;
import com.qrmenu.common.exception.BadRequestException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import com.qrmenu.menu.repository.MenuVersionRepository;
import com.qrmenu.menu.repository.MenuUploadLimitRepository;
import com.qrmenu.auth.entity.MenuUploadLimit;
import com.qrmenu.restaurant.repository.RestaurantRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class AdminManagementServiceTest {

    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyUserRepository companyUserRepository;
    @Mock
    private RestaurantUserRepository restaurantUserRepository;
    @Mock
    private RestaurantRepository restaurantRepository;
    @Mock
    private MenuVersionRepository menuVersionRepository;
    @Mock
    private AuditLogRepository auditLogRepository;
    @Mock
    private AuditService auditService;
    @Mock
    private MenuUploadLimitRepository menuUploadLimitRepository;

    @InjectMocks
    private AdminManagementService service;

    @BeforeEach
    void configureUploadLimit() {
        lenient().when(menuUploadLimitRepository.findByRestaurantId(any())).thenReturn(Optional.of(
                MenuUploadLimit.builder().monthlyQuota(20).uploadsUsedThisMonth(0).build()));
    }

    @Test
    void shouldReturnPagedCompaniesWithSafePageSize() {
        Company company = Company.builder().id(1L).name("Acme").slug("acme")
                .status(Company.CompanyStatus.ACTIVE).createdAt(LocalDateTime.now()).build();
        when(companyRepository.searchByStatusAndTerm(any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(company), PageRequest.of(0, 100), 1));

        PageResponse<?> response = service.listCompanies("ACTIVE", "acme", 0, 500, "unsafe");

        assertEquals(1, response.getTotalElements());
        assertEquals(100, response.getSize());
        assertEquals("Acme", ((com.qrmenu.company.dto.CompanyResponse) response.getItems().get(0)).getName());
    }

    @Test
    void shouldUpdateRestaurantQuotaAndAuditChange() {
        User admin = User.builder().id(7L).email("admin@example.com").isActive(true).build();
        Company company = Company.builder().id(3L).name("Acme").slug("acme").build();
        Restaurant restaurant = Restaurant.builder().id(10L).company(company).name("Cafe")
                .slug("cafe").status(Restaurant.RestaurantStatus.ACTIVE).monthlyUploadQuota(20)
                .createdBy(admin).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build();
        UpdateRestaurantRequest request = new UpdateRestaurantRequest();
        request.setMonthlyUploadQuota(50);

        when(restaurantRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(restaurant));
        MenuUploadLimit uploadLimit = MenuUploadLimit.builder()
                .restaurant(restaurant).monthlyQuota(20).uploadsUsedThisMonth(0).build();
        when(menuUploadLimitRepository.findByRestaurantIdForUpdate(10L)).thenReturn(Optional.of(uploadLimit));
        when(restaurantRepository.save(any(Restaurant.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userRepository.findById(7L)).thenReturn(Optional.of(admin));

        service.updateRestaurant(10L, request, 7L);

        assertEquals(50, uploadLimit.getMonthlyQuota());
        verify(auditService).logTransition(7L, "admin@example.com", "UPDATE_RESTAURANT",
                "Updated restaurant Cafe", "Restaurant", 10L,
                Map.of("status", "ACTIVE", "monthlyUploadQuota", 20),
                Map.of("status", Restaurant.RestaurantStatus.ACTIVE, "monthlyUploadQuota", 50),
                Map.of(), null, null);
    }

    @Test
    void shouldRejectDirectLifecycleTransitionForPendingRestaurant() {
        Company company = Company.builder().id(3L).name("Acme").slug("acme").build();
        Restaurant restaurant = Restaurant.builder().id(10L).company(company).name("Cafe")
                .slug("cafe").status(Restaurant.RestaurantStatus.PENDING_APPROVAL).build();
        UpdateRestaurantRequest request = new UpdateRestaurantRequest();
        request.setStatus("ACTIVE");

        when(restaurantRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(restaurant));

        assertThrows(BadRequestException.class, () -> service.updateRestaurant(10L, request, 7L));
        assertEquals(Restaurant.RestaurantStatus.PENDING_APPROVAL, restaurant.getStatus());
        verify(restaurantRepository, never()).save(any());
    }

    @Test
    void shouldRejectPlatformRolesWhenCreatingOrPromotingCompanyMembership() {
        CreateAdminUserRequest createRequest = new CreateAdminUserRequest();
        createRequest.setEmail("user@example.com");
        createRequest.setPassword("password");
        createRequest.setCompanyId(1L);
        createRequest.setRole(UserRole.ADMIN);

        UpdateUserRoleRequest updateRequest = new UpdateUserRoleRequest();
        updateRequest.setCompanyId(1L);
        updateRequest.setRole(UserRole.SUPER_ADMIN);

        assertThrows(BadRequestException.class, () -> service.createUser(createRequest, 7L));
        assertThrows(BadRequestException.class, () -> service.updateUserRole(5L, updateRequest, 7L));

        verifyNoInteractions(companyUserRepository);
        verify(userRepository, never()).save(any());
    }

    @Test
    void shouldRejectPlatformRolesAtDtoValidationBoundary() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        CreateAdminUserRequest createRequest = new CreateAdminUserRequest();
        createRequest.setEmail("user@example.com");
        createRequest.setPassword("password");
        createRequest.setCompanyId(1L);
        createRequest.setRole(UserRole.ADMIN);
        UpdateUserRoleRequest updateRequest = new UpdateUserRoleRequest();
        updateRequest.setCompanyId(1L);
        updateRequest.setRole(UserRole.SUPER_ADMIN);

        assertTrue(validator.validate(createRequest).stream()
                .anyMatch(violation -> "role".equals(violation.getPropertyPath().toString())));
        assertTrue(validator.validate(updateRequest).stream()
                .anyMatch(violation -> "role".equals(violation.getPropertyPath().toString())));
    }

    @Test
    void shouldAllowGlobalAdminServiceToUpdateMembershipInInactiveCompany() {
        Company company = Company.builder().id(4L).name("Paused").slug("paused")
                .status(Company.CompanyStatus.SUSPENDED).build();
        User user = User.builder().id(5L).email("member@example.com").isActive(false).build();
        CompanyUser membership = CompanyUser.builder().company(company).user(user)
                .role(UserRole.COMPANY_USER).isActive(false).build();
        UpdateUserRoleRequest request = new UpdateUserRoleRequest();
        request.setCompanyId(4L);
        request.setRole(UserRole.COMPANY_ADMIN);

        when(companyUserRepository.findByCompanyIdAndUserId(4L, 5L)).thenReturn(Optional.of(membership));
        when(companyUserRepository.save(membership)).thenReturn(membership);
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(userRepository.findById(7L)).thenReturn(Optional.of(
                User.builder().id(7L).email("admin@example.com").isActive(true).build()));
        doReturn(List.of(membership)).when(companyUserRepository).findAllByUserId(5L);

        service.updateUserRole(5L, request, 7L);

        assertEquals(UserRole.COMPANY_ADMIN, membership.getRole());
        verify(companyUserRepository).findByCompanyIdAndUserId(4L, 5L);
    }
}
