package com.qrmenu.menu;

import com.qrmenu.audit.service.AuditService;
import com.qrmenu.auth.entity.Company;
import com.qrmenu.auth.entity.MenuVersion;
import com.qrmenu.auth.entity.Restaurant;
import com.qrmenu.auth.entity.User;
import com.qrmenu.auth.repository.CompanyUserRepository;
import com.qrmenu.auth.repository.PdfRejectionReasonRepository;
import com.qrmenu.auth.repository.UserRepository;
import com.qrmenu.common.exception.BadRequestException;
import com.qrmenu.common.exception.ForbiddenException;
import com.qrmenu.auth.entity.PdfRejectionReason;
import com.qrmenu.menu.dto.MenuVersionResponse;
import com.qrmenu.menu.dto.RejectMenuRequest;
import com.qrmenu.menu.repository.MenuVersionRepository;
import com.qrmenu.menu.repository.MenuUploadLimitRepository;
import com.qrmenu.auth.entity.MenuUploadLimit;
import com.qrmenu.menu.service.MenuService;
import com.qrmenu.restaurant.repository.RestaurantRepository;
import com.qrmenu.restaurant.service.RestaurantAccessValidator;
import com.qrmenu.storage.service.LocalFileStorageService;
import com.qrmenu.storage.service.PdfValidationService;
import com.qrmenu.storage.service.StoragePathValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MenuServiceTest {

    @Mock
    private MenuVersionRepository menuVersionRepository;

    @Mock
    private RestaurantRepository restaurantRepository;

    @Mock
    private CompanyUserRepository companyUserRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

        @Mock
        private PdfRejectionReasonRepository pdfRejectionReasonRepository;

        @Mock
        private RestaurantAccessValidator restaurantAccessValidator;

        @Mock
        private StoragePathValidator storagePathValidator;

        @Mock
        private PdfValidationService pdfValidationService;

        @Mock
        private LocalFileStorageService localFileStorageService;

        @Mock
        private MenuUploadLimitRepository menuUploadLimitRepository;

        private MenuUploadLimit uploadLimit;

        @BeforeEach
        void configureStorageMocks() {
                org.mockito.Mockito.lenient().when(storagePathValidator.resolveMenu(
                                any(String.class), any(Long.class), any(String.class)))
                        .thenAnswer(invocation -> Path.of("target", "secure-upload-tests",
                                invocation.getArgument(0, String.class)));
        }

    @InjectMocks
    private MenuService menuService;

    private User admin;
    private Restaurant restaurant;

    @BeforeEach
    void setUp() {
        admin = User.builder()
                .id(1L)
                .email("admin@example.com")
                .isActive(true)
                .emailVerified(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        restaurant = Restaurant.builder()
                .id(10L)
                .company(Company.builder().id(3L).name("Acme").slug("acme")
                        .status(Company.CompanyStatus.ACTIVE).build())
                .name("Sunset Cafe")
                .slug("sunset-cafe")
                .status(Restaurant.RestaurantStatus.ACTIVE)
                .createdBy(admin)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        org.mockito.Mockito.lenient().when(restaurantRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(restaurant));
        uploadLimit = MenuUploadLimit.builder()
                .id(5L)
                .restaurant(restaurant)
                .monthlyQuota(20)
                .uploadsUsedThisMonth(0)
                .periodStart(LocalDate.now().withDayOfMonth(1))
                .build();
        lenient().when(menuUploadLimitRepository.findByRestaurantIdForUpdate(10L))
                .thenReturn(Optional.of(uploadLimit));
        lenient().when(menuUploadLimitRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void shouldUploadMenuForCompanyAdmin() {
        MockMultipartFile file = pdfFile("menu.pdf");
        Path storageKey = Path.of("menus", "private", "10", "tr", "generated.pdf");

        when(userRepository.findActiveById(1L)).thenReturn(Optional.of(admin));
        when(localFileStorageService.savePrivatePdf(file, 10L, "TR")).thenReturn(storageKey);
        when(pdfValidationService.validate(any())).thenReturn(new PdfValidationService.ValidationResult(2048L, 3, "abc123"));
        when(menuVersionRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        MenuVersionResponse response = menuService.uploadMenu(file, 10L, "tr", 1L);

        assertEquals("PENDING_APPROVAL", response.getStatus());
        assertEquals(1, response.getVersionNumber());
        org.mockito.Mockito.verify(menuVersionRepository).saveAndFlush(
                org.mockito.ArgumentMatchers.argThat(menu ->
                        storageKey.toString().equals(menu.getFilePath())
                                && "abc123".equals(menu.getFileHash())));
    }

    @Test
    void shouldRejectNonAdminUpload() {
        when(userRepository.findActiveById(1L)).thenReturn(Optional.of(admin));
        org.mockito.Mockito.doThrow(new com.qrmenu.common.exception.ForbiddenException("permission required"))
                .when(restaurantAccessValidator).requirePermission(any(), any(), any());

        assertThrows(ForbiddenException.class,
                () -> menuService.uploadMenu(pdfFile("menu.pdf"), 10L, "en", 1L));
        org.mockito.Mockito.verifyNoInteractions(localFileStorageService);
    }

    @Test
    void shouldRejectDuplicatePdfHash() {
        MockMultipartFile file = pdfFile("duplicate.pdf");
        Path storageKey = Path.of("menus", "private", "10", "tr", "generated.pdf");

        when(userRepository.findActiveById(1L)).thenReturn(Optional.of(admin));
        when(localFileStorageService.savePrivatePdf(file, 10L, "TR")).thenReturn(storageKey);
        when(pdfValidationService.validate(any())).thenReturn(new PdfValidationService.ValidationResult(2048L, 1, "duplicate-hash"));
        when(menuVersionRepository.existsByRestaurantIdAndFileHash(10L, "duplicate-hash")).thenReturn(true);

        assertThrows(BadRequestException.class, () -> menuService.uploadMenu(file, 10L, "tr", 1L));
        org.mockito.Mockito.verify(localFileStorageService).deletePrivatePdf(storageKey, 10L, "TR");
    }

    @Test
    void shouldRejectWhenQuotaExceeded() {
        uploadLimit.setMonthlyQuota(1);
        uploadLimit.setUploadsUsedThisMonth(1);

        when(userRepository.findActiveById(1L)).thenReturn(Optional.of(admin));
        assertThrows(BadRequestException.class,
                () -> menuService.uploadMenu(pdfFile("menu.pdf"), 10L, "en", 1L));
        org.mockito.Mockito.verifyNoInteractions(localFileStorageService);
    }

        @Test
        void shouldArchivePreviousLiveMenuWhenPublishingApprovedMenu() {
                MenuVersion previousLive = MenuVersion.builder()
                                .id(20L)
                                .restaurant(restaurant)
                                .language(MenuVersion.Language.TR)
                                .status(MenuVersion.PdfStatus.LIVE)
                                .isLive(true)
                                .versionNumber(1)
                                .createdBy(admin)
                                .build();
                MenuVersion nextMenu = MenuVersion.builder()
                                .id(21L)
                                .restaurant(restaurant)
                                .language(MenuVersion.Language.TR)
                                .status(MenuVersion.PdfStatus.APPROVED)
                                .isLive(false)
                                .versionNumber(2)
                                .createdBy(admin)
                                .build();

                when(userRepository.findActiveById(1L)).thenReturn(Optional.of(admin));
                when(companyUserRepository.isAdminInCompany(1L, 3L)).thenReturn(true);
                when(menuVersionRepository.findByIdForUpdate(21L)).thenReturn(Optional.of(nextMenu));
                when(menuVersionRepository.findAllLiveByRestaurantAndLanguage(restaurant, MenuVersion.Language.TR))
                                .thenReturn(java.util.List.of(previousLive));
                when(menuVersionRepository.save(any(MenuVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));

                MenuVersionResponse response = menuService.publishMenu(21L, 1L);

                assertEquals(MenuVersion.PdfStatus.ARCHIVED, previousLive.getStatus());
                assertEquals(false, previousLive.getIsLive());
                assertEquals("LIVE", response.getStatus());
                assertEquals(true, nextMenu.getIsLive());
        }

        @Test
        void shouldRejectPublishingUnapprovedMenu() {
                MenuVersion pendingMenu = MenuVersion.builder()
                                .id(22L)
                                .restaurant(restaurant)
                                .language(MenuVersion.Language.EN)
                                .status(MenuVersion.PdfStatus.PENDING_APPROVAL)
                                .isLive(false)
                                .versionNumber(1)
                                .createdBy(admin)
                                .build();

                when(userRepository.findActiveById(1L)).thenReturn(Optional.of(admin));
                when(companyUserRepository.isAdminInCompany(1L, 3L)).thenReturn(true);
                when(menuVersionRepository.findByIdForUpdate(22L)).thenReturn(Optional.of(pendingMenu));

                assertThrows(BadRequestException.class, () -> menuService.publishMenu(22L, 1L));
        }

        @Test
        void shouldRejectCompanyAdminPublishingForInactiveCompany() {
                restaurant.getCompany().setStatus(Company.CompanyStatus.INACTIVE);
                MenuVersion approvedMenu = MenuVersion.builder()
                                .id(23L)
                                .restaurant(restaurant)
                                .language(MenuVersion.Language.EN)
                                .status(MenuVersion.PdfStatus.APPROVED)
                                .isLive(false)
                                .versionNumber(1)
                                .createdBy(admin)
                                .build();

                when(userRepository.findActiveById(1L)).thenReturn(Optional.of(admin));
                when(menuVersionRepository.findByIdForUpdate(23L)).thenReturn(Optional.of(approvedMenu));

                assertThrows(ForbiddenException.class, () -> menuService.publishMenu(23L, 1L));
        }

        @Test
        void shouldApproveOnlyPendingMenuAndRejectRepeatApproval() {
                admin.setGlobalRole(com.qrmenu.common.enums.UserRole.ADMIN);
                MenuVersion menu = pendingMenu(24L, MenuVersion.Language.EN);
                when(userRepository.findActiveById(1L)).thenReturn(Optional.of(admin));
                when(menuVersionRepository.findByIdForUpdate(24L)).thenReturn(Optional.of(menu));
                when(menuVersionRepository.save(any(MenuVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));

                MenuVersionResponse response = menuService.approveMenu(24L, 1L);

                assertEquals("APPROVED", response.getStatus());
                assertEquals(false, response.getIsLive());
                assertThrows(BadRequestException.class, () -> menuService.approveMenu(24L, 1L));
        }

        @Test
        void shouldRejectOnlyPendingMenuAndRejectLiveMenu() {
                admin.setGlobalRole(com.qrmenu.common.enums.UserRole.ADMIN);
                MenuVersion liveMenu = pendingMenu(25L, MenuVersion.Language.EN);
                liveMenu.setStatus(MenuVersion.PdfStatus.LIVE);
                liveMenu.setIsLive(true);
                when(userRepository.findActiveById(1L)).thenReturn(Optional.of(admin));
                when(menuVersionRepository.findByIdForUpdate(25L)).thenReturn(Optional.of(liveMenu));

                assertThrows(BadRequestException.class, () -> menuService.rejectMenu(
                        25L,
                        RejectMenuRequest.builder()
                                .category(PdfRejectionReason.Category.OTHER)
                                .reason("invalid transition")
                                .build(),
                        1L));
        }

        @Test
        void shouldRejectPendingMenuAndRejectRepeat() {
                admin.setGlobalRole(com.qrmenu.common.enums.UserRole.ADMIN);
                MenuVersion pendingMenu = pendingMenu(27L, MenuVersion.Language.FR);
                pendingMenu.setQuotaPeriodStart(uploadLimit.getPeriodStart());
                uploadLimit.setUploadsUsedThisMonth(1);
                when(userRepository.findActiveById(1L)).thenReturn(Optional.of(admin));
                when(menuVersionRepository.findByIdForUpdate(27L)).thenReturn(Optional.of(pendingMenu));
                when(menuVersionRepository.save(any(MenuVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));
                RejectMenuRequest request = RejectMenuRequest.builder()
                                .category(PdfRejectionReason.Category.POLICY_VIOLATION)
                                .reason("not allowed")
                                .build();

                MenuVersionResponse response = menuService.rejectMenu(27L, request, 1L);

                assertEquals("REJECTED", response.getStatus());
                assertEquals(false, response.getIsLive());
                assertEquals(0, uploadLimit.getUploadsUsedThisMonth());
                assertThrows(BadRequestException.class, () -> menuService.rejectMenu(27L, request, 1L));
                assertEquals(0, uploadLimit.getUploadsUsedThisMonth());
        }

        @Test
        void shouldRejectRepeatPublishAfterMenuBecomesLive() {
                admin.setGlobalRole(com.qrmenu.common.enums.UserRole.ADMIN);
                MenuVersion approvedMenu = pendingMenu(26L, MenuVersion.Language.DE);
                approvedMenu.setStatus(MenuVersion.PdfStatus.APPROVED);
                when(userRepository.findActiveById(1L)).thenReturn(Optional.of(admin));
                when(menuVersionRepository.findByIdForUpdate(26L)).thenReturn(Optional.of(approvedMenu));
                when(menuVersionRepository.save(any(MenuVersion.class))).thenAnswer(invocation -> invocation.getArgument(0));

                menuService.publishMenu(26L, 1L);

                assertThrows(BadRequestException.class, () -> menuService.publishMenu(26L, 1L));
        }

        @Test
        void shouldRejectAdminPreviewOfKnownForeignRestaurantPdfPath() {
                admin.setGlobalRole(com.qrmenu.common.enums.UserRole.ADMIN);
                String foreignPath = "menus/private/99/tr/foreign.pdf";
                MenuVersion menu = MenuVersion.builder()
                                .id(30L)
                                .restaurant(restaurant)
                                .language(MenuVersion.Language.TR)
                                .filePath(foreignPath)
                                .build();
                when(userRepository.findActiveById(1L)).thenReturn(Optional.of(admin));
                when(menuVersionRepository.findById(30L)).thenReturn(Optional.of(menu));
                when(storagePathValidator.resolveMenu(foreignPath, 10L, "TR"))
                                .thenThrow(new BadRequestException("foreign restaurant path"));

                assertThrows(BadRequestException.class, () -> menuService.getPreviewPath(30L, 1L));
        }

        private MenuVersion pendingMenu(Long id, MenuVersion.Language language) {
                return MenuVersion.builder()
                                .id(id)
                                .restaurant(restaurant)
                                .language(language)
                                .status(MenuVersion.PdfStatus.PENDING_APPROVAL)
                                .isLive(false)
                                .versionNumber(1)
                                .createdBy(admin)
                                .build();
        }

        private MockMultipartFile pdfFile(String name) {
                return new MockMultipartFile("file", name, "application/pdf", "%PDF-1.4\n".getBytes(
                        java.nio.charset.StandardCharsets.US_ASCII));
        }
}
