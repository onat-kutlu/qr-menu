package com.qrmenu.restaurant;

import com.qrmenu.audit.service.AuditService;
import com.qrmenu.auth.entity.Company;
import com.qrmenu.auth.entity.CompanyUser;
import com.qrmenu.auth.entity.Restaurant;
import com.qrmenu.auth.entity.RestaurantApprovalRequest;
import com.qrmenu.auth.entity.RestaurantSlug;
import com.qrmenu.auth.entity.SlugChangeRequest;
import com.qrmenu.auth.entity.User;
import com.qrmenu.auth.repository.CompanyRepository;
import com.qrmenu.auth.repository.CompanyUserRepository;
import com.qrmenu.auth.repository.RestaurantApprovalRequestRepository;
import com.qrmenu.auth.repository.SlugHistoryRepository;
import com.qrmenu.auth.repository.RestaurantSlugRepository;
import com.qrmenu.auth.repository.UserRepository;
import com.qrmenu.common.enums.UserRole;
import com.qrmenu.common.exception.BadRequestException;
import com.qrmenu.common.exception.ForbiddenException;
import com.qrmenu.common.exception.ResourceNotFoundException;
import com.qrmenu.restaurant.dto.CreateRestaurantRequest;
import com.qrmenu.restaurant.dto.RestaurantResponse;
import com.qrmenu.restaurant.dto.RestaurantApprovalResponse;
import com.qrmenu.restaurant.repository.RestaurantRepository;
import com.qrmenu.restaurant.repository.SlugChangeRequestRepository;
import com.qrmenu.auth.entity.MenuUploadLimit;
import com.qrmenu.menu.repository.MenuUploadLimitRepository;
import com.qrmenu.restaurant.service.RestaurantService;
import com.qrmenu.storage.service.LocalFileStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RestaurantServiceTest {

    @Mock
    private RestaurantRepository restaurantRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyUserRepository companyUserRepository;

        @Mock
        private RestaurantApprovalRequestRepository restaurantApprovalRequestRepository;

        @Mock
        private SlugHistoryRepository slugHistoryRepository;

        @Mock
        private LocalFileStorageService localFileStorageService;

    @Mock
    private RestaurantSlugRepository restaurantSlugRepository;

    @Mock
    private MenuUploadLimitRepository menuUploadLimitRepository;

    @Mock
    private SlugChangeRequestRepository slugChangeRequestRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private RestaurantService restaurantService;

    private User companyAdmin;
    private Company company;

    @BeforeEach
    void setUp() {
        companyAdmin = User.builder()
                .id(1L)
                .email("admin@example.com")
                .passwordHash("hash")
                .isActive(true)
                .emailVerified(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        companyAdmin.setCompanies(new java.util.HashSet<>());

        company = Company.builder()
                .id(10L)
                .name("Test Company")
                .slug("test-company")
                .status(Company.CompanyStatus.ACTIVE)
                .createdBy(companyAdmin)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        lenient().when(menuUploadLimitRepository.findByRestaurantId(any())).thenReturn(Optional.of(
                MenuUploadLimit.builder().monthlyQuota(20).uploadsUsedThisMonth(0).build()));
    }

    @Test
    void shouldCreateRestaurantWhenCompanyAdminIsAuthorized() {
        CreateRestaurantRequest request = CreateRestaurantRequest.builder()
                .companyId(10L)
                .name("Test Restaurant")
                .slug("test-restaurant")
                .address("Test Address")
                .phone("123456")
                .description("Test Description")
                .build();

        when(companyRepository.findById(10L)).thenReturn(Optional.of(company));
        when(companyUserRepository.findActiveByCompanyIdAndUserId(10L, 1L)).thenReturn(Optional.of(CompanyUser.builder()
                .company(company)
                .user(companyAdmin)
                .role(UserRole.COMPANY_ADMIN)
                .isActive(true)
                .build()));
        when(userRepository.findActiveById(1L)).thenReturn(Optional.of(companyAdmin));
        when(restaurantRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        RestaurantResponse response = restaurantService.createRestaurant(request, 1L);

        assertNotNull(response);
        assertEquals("Test Restaurant", response.getName());
        assertEquals("test-restaurant", response.getSlug());
        assertEquals("PENDING_APPROVAL", response.getStatus());
    }

    @Test
    void shouldRejectCreationWhenSlugAlreadyExists() {
        CreateRestaurantRequest request = CreateRestaurantRequest.builder()
                .companyId(10L)
                .name("Test Restaurant")
                .slug("existing-slug")
                .build();

        when(companyRepository.findById(10L)).thenReturn(Optional.of(company));
        when(companyUserRepository.findActiveByCompanyIdAndUserId(10L, 1L)).thenReturn(Optional.of(CompanyUser.builder()
                .company(company)
                .user(companyAdmin)
                .role(UserRole.COMPANY_ADMIN)
                .isActive(true)
                .build()));
        when(restaurantSlugRepository.existsBySlugIgnoreCase("existing-slug")).thenReturn(true);

        assertThrows(BadRequestException.class, () -> restaurantService.createRestaurant(request, 1L));
    }

    @Test
    void shouldApprovePendingRequestAndPendingRestaurant() {
        companyAdmin.setGlobalRole(UserRole.ADMIN);
        Restaurant restaurant = Restaurant.builder()
                .id(100L)
                .company(company)
                .name("Pending Restaurant")
                .slug("pending-restaurant")
                .status(Restaurant.RestaurantStatus.PENDING_APPROVAL)
                .monthlyUploadQuota(20)
                .monthlyUploadsUsed(0)
                .createdBy(companyAdmin)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        RestaurantApprovalRequest approvalRequest = RestaurantApprovalRequest.builder()
                .id(7L)
                .restaurant(restaurant)
                .company(company)
                .requestedBy(companyAdmin)
                .status(RestaurantApprovalRequest.ApprovalStatus.PENDING)
                .build();

        when(userRepository.findActiveById(1L)).thenReturn(Optional.of(companyAdmin));
        when(restaurantApprovalRequestRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(approvalRequest));
        when(restaurantRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(restaurant));
        when(restaurantRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(restaurantApprovalRequestRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        RestaurantApprovalResponse response = restaurantService.approveRestaurantByRequest(7L, 1L);

        assertNotNull(response);
        assertEquals(7L, response.getRequestId());
        assertEquals(100L, response.getRestaurantId());
        assertEquals("ACTIVE", response.getRestaurant().getStatus());
        assertEquals(RestaurantApprovalRequest.ApprovalStatus.APPROVED, approvalRequest.getStatus());
        assertThrows(BadRequestException.class, () -> restaurantService.approveRestaurantByRequest(7L, 1L));
    }

    @Test
    void shouldRejectApprovalWhenRestaurantIsNoLongerPending() {
        companyAdmin.setGlobalRole(UserRole.ADMIN);
        Restaurant activeRestaurant = Restaurant.builder()
                .id(101L).company(company).name("Active").slug("active")
                .status(Restaurant.RestaurantStatus.ACTIVE).createdBy(companyAdmin).build();
        RestaurantApprovalRequest request = RestaurantApprovalRequest.builder()
                .id(8L).restaurant(activeRestaurant).company(company).requestedBy(companyAdmin)
                .status(RestaurantApprovalRequest.ApprovalStatus.PENDING).build();

        when(userRepository.findActiveById(1L)).thenReturn(Optional.of(companyAdmin));
        when(restaurantApprovalRequestRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(request));
        when(restaurantRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(activeRestaurant));

        assertThrows(BadRequestException.class,
                () -> restaurantService.approveRestaurantByRequest(8L, 1L));
        verify(restaurantRepository, never()).save(any());
    }

    @Test
    void shouldRejectOnlyPendingRestaurantApprovalRequest() {
        companyAdmin.setGlobalRole(UserRole.ADMIN);
        Restaurant restaurant = Restaurant.builder()
                .id(102L).company(company).name("Pending").slug("pending")
                .status(Restaurant.RestaurantStatus.PENDING_APPROVAL).createdBy(companyAdmin).build();
        RestaurantApprovalRequest request = RestaurantApprovalRequest.builder()
                .id(9L).restaurant(restaurant).company(company).requestedBy(companyAdmin)
                .status(RestaurantApprovalRequest.ApprovalStatus.APPROVED).build();

        when(userRepository.findActiveById(1L)).thenReturn(Optional.of(companyAdmin));
        when(restaurantApprovalRequestRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(request));

        assertThrows(BadRequestException.class,
                () -> restaurantService.rejectRestaurantApproval(9L, "duplicate", 1L));
        verify(restaurantRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void shouldRejectPendingRestaurantRequestAndRejectRepeat() {
        companyAdmin.setGlobalRole(UserRole.ADMIN);
        Restaurant restaurant = Restaurant.builder()
                .id(103L).company(company).name("Pending").slug("pending-reject")
                .status(Restaurant.RestaurantStatus.PENDING_APPROVAL).createdBy(companyAdmin).build();
        RestaurantApprovalRequest request = RestaurantApprovalRequest.builder()
                .id(10L).restaurant(restaurant).company(company).requestedBy(companyAdmin)
                .status(RestaurantApprovalRequest.ApprovalStatus.PENDING).build();

        when(userRepository.findActiveById(1L)).thenReturn(Optional.of(companyAdmin));
        when(restaurantApprovalRequestRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(request));
        when(restaurantRepository.findByIdForUpdate(103L)).thenReturn(Optional.of(restaurant));
        when(restaurantRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(restaurantApprovalRequestRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        RestaurantApprovalResponse response =
                restaurantService.rejectRestaurantApproval(10L, "Incomplete details", 1L);

        assertEquals(10L, response.getRequestId());
        assertEquals("INACTIVE", response.getRestaurant().getStatus());
        assertEquals(RestaurantApprovalRequest.ApprovalStatus.REJECTED, request.getStatus());
        assertThrows(BadRequestException.class,
                () -> restaurantService.rejectRestaurantApproval(10L, "duplicate", 1L));
    }

    @Test
    void shouldUploadLogoWhenCompanyAdminIsAuthorized() {
        MockMultipartFile logo = new MockMultipartFile(
                "logo", "logo.png", "image/png", new byte[] { 1, 2, 3 });
        Path storageKey = Path.of("logos", "100", "generated.png");
        com.qrmenu.auth.entity.Restaurant restaurant = com.qrmenu.auth.entity.Restaurant.builder()
                .id(100L)
                .company(company)
                .name("Pending Restaurant")
                .slug("pending-restaurant")
                .status(com.qrmenu.auth.entity.Restaurant.RestaurantStatus.ACTIVE)
                .monthlyUploadQuota(20)
                .monthlyUploadsUsed(0)
                .createdBy(companyAdmin)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(restaurantRepository.findById(100L)).thenReturn(Optional.of(restaurant));
        when(companyUserRepository.findActiveByCompanyIdAndUserId(10L, 1L)).thenReturn(Optional.of(CompanyUser.builder()
                .company(company)
                .user(companyAdmin)
                .role(UserRole.COMPANY_ADMIN)
                .isActive(true)
                .build()));
        when(localFileStorageService.saveLogo(logo, 100L)).thenReturn(storageKey);
        when(restaurantRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        RestaurantResponse response = restaurantService.uploadLogo(100L, logo, 1L);

        assertNotNull(response);
        assertEquals(storageKey.toString(), restaurant.getLogoPath());
    }

    @Test
    void shouldRejectLogoUploadWhenUserIsNotAdmin() {
        MockMultipartFile logo = new MockMultipartFile(
                "logo", "logo.png", "image/png", new byte[] { 1, 2, 3 });
        com.qrmenu.auth.entity.Restaurant restaurant = com.qrmenu.auth.entity.Restaurant.builder()
                .id(100L)
                .company(company)
                .name("Pending Restaurant")
                .slug("pending-restaurant")
                .status(com.qrmenu.auth.entity.Restaurant.RestaurantStatus.ACTIVE)
                .monthlyUploadQuota(20)
                .monthlyUploadsUsed(0)
                .createdBy(companyAdmin)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        when(restaurantRepository.findById(100L)).thenReturn(Optional.of(restaurant));
        when(companyUserRepository.findActiveByCompanyIdAndUserId(10L, 1L)).thenReturn(Optional.of(CompanyUser.builder()
                .company(company)
                .user(companyAdmin)
                .role(UserRole.COMPANY_USER)
                .isActive(true)
                .build()));

        assertThrows(ForbiddenException.class, () -> restaurantService.uploadLogo(100L, logo, 1L));
        verifyNoInteractions(localFileStorageService);
    }

    @Test
    void shouldThrowWhenRestaurantNotFound() {
        assertThrows(ResourceNotFoundException.class, () -> restaurantService.getRestaurantById(999L));
    }

    @Test
    void shouldApproveSlugOnlyOnceUsingLockedRequestAndRegistryRows() {
        companyAdmin.setGlobalRole(UserRole.ADMIN);
        Restaurant restaurant = Restaurant.builder()
                .id(110L).company(company).name("Rename Cafe").slug("old-cafe")
                .status(Restaurant.RestaurantStatus.ACTIVE).createdBy(companyAdmin)
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build();
        SlugChangeRequest request = SlugChangeRequest.builder()
                .id(40L).restaurant(restaurant).currentSlug("old-cafe")
                .requestedSlug("new-cafe").requestedBy(companyAdmin)
                .status(SlugChangeRequest.ApprovalStatus.PENDING).build();
        RestaurantSlug current = RestaurantSlug.builder()
                .id(50L).restaurant(restaurant).slug("old-cafe")
                .state(RestaurantSlug.State.CURRENT).build();
        RestaurantSlug reserved = RestaurantSlug.builder()
                .id(51L).restaurant(restaurant).slug("new-cafe")
                .state(RestaurantSlug.State.RESERVED).slugChangeRequest(request).build();

        when(userRepository.findActiveById(1L)).thenReturn(Optional.of(companyAdmin));
        when(slugChangeRequestRepository.findByIdForUpdate(40L)).thenReturn(Optional.of(request));
        when(restaurantRepository.findByIdForUpdate(110L)).thenReturn(Optional.of(restaurant));
        when(restaurantSlugRepository.findReservedByRequestIdForUpdate(40L))
                .thenReturn(Optional.of(reserved));
        when(restaurantSlugRepository.findCurrentByRestaurantIdForUpdate(110L))
                .thenReturn(Optional.of(current));

        restaurantService.approveSlugChange(40L, 1L);

        assertEquals("new-cafe", restaurant.getSlug());
        assertEquals(RestaurantSlug.State.HISTORICAL, current.getState());
        assertEquals(RestaurantSlug.State.CURRENT, reserved.getState());
        assertNull(reserved.getSlugChangeRequest());
        assertThrows(BadRequestException.class,
                () -> restaurantService.approveSlugChange(40L, 1L));
        verify(slugChangeRequestRepository, times(2)).findByIdForUpdate(40L);
    }
}
