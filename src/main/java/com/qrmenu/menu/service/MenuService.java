package com.qrmenu.menu.service;

import com.qrmenu.audit.service.AuditService;
import com.qrmenu.auth.entity.MenuVersion;
import com.qrmenu.auth.entity.PdfRejectionReason;
import com.qrmenu.auth.entity.Restaurant;
import com.qrmenu.auth.entity.User;
import com.qrmenu.auth.entity.MenuUploadLimit;
import com.qrmenu.auth.repository.CompanyUserRepository;
import com.qrmenu.auth.repository.UserRepository;
import com.qrmenu.auth.repository.PdfRejectionReasonRepository;
import com.qrmenu.common.exception.BadRequestException;
import com.qrmenu.common.exception.ForbiddenException;
import com.qrmenu.common.exception.ResourceNotFoundException;
import com.qrmenu.menu.dto.MenuVersionResponse;
import com.qrmenu.menu.dto.RejectMenuRequest;
import com.qrmenu.menu.repository.MenuVersionRepository;
import com.qrmenu.menu.repository.MenuUploadLimitRepository;
import com.qrmenu.restaurant.repository.RestaurantRepository;
import com.qrmenu.restaurant.service.RestaurantAccessValidator;
import com.qrmenu.restaurant.service.RestaurantPermission;
import com.qrmenu.storage.service.PdfValidationService;
import com.qrmenu.storage.service.StoragePathValidator;
import com.qrmenu.storage.service.LocalFileStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.dao.DataIntegrityViolationException;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class MenuService {

    private final MenuVersionRepository menuVersionRepository;
    private final RestaurantRepository restaurantRepository;
    private final CompanyUserRepository companyUserRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final RestaurantAccessValidator restaurantAccessValidator;
    private final PdfRejectionReasonRepository pdfRejectionReasonRepository;
    private final StoragePathValidator storagePathValidator;
    private final PdfValidationService pdfValidationService;
    private final LocalFileStorageService localFileStorageService;
    private final MenuUploadLimitRepository menuUploadLimitRepository;

    public MenuVersionResponse uploadMenu(MultipartFile file, Long restaurantId, String language, Long currentUserId) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("PDF file is required");
        }
        String originalName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!originalName.endsWith(".pdf")) {
            throw new BadRequestException("Only PDF files are allowed");
        }
        Restaurant restaurant = restaurantRepository.findByIdForUpdate(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found"));
        User uploader = userRepository.findActiveById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        restaurantAccessValidator.requirePermission(currentUserId, restaurant, RestaurantPermission.UPLOAD_MENU);
        MenuUploadLimit uploadLimit = getOrCreateUploadLimit(restaurant);
        uploadLimit.rollToPeriod(LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1));
        if (uploadLimit.getUploadsUsedThisMonth() >= uploadLimit.getMonthlyQuota()) {
            throw new BadRequestException("Monthly upload quota exceeded");
        }
        MenuVersion.Language menuLanguage = parseLanguage(language);
        Path storedPath = localFileStorageService.savePrivatePdf(file, restaurantId, menuLanguage.name());
        try {
            Path physicalPath = storagePathValidator.resolveMenu(
                    storedPath.toString(), restaurantId, menuLanguage.name());
            PdfValidationService.ValidationResult validation = pdfValidationService.validate(physicalPath);
            if (menuVersionRepository.existsByRestaurantIdAndFileHash(restaurant.getId(), validation.sha256())) {
                throw new BadRequestException("A menu with the same file hash already exists for this restaurant");
            }

            int versionNumber = menuVersionRepository.findMaxVersionNumber(restaurant.getId(), menuLanguage) + 1;
            MenuVersion menuVersion = MenuVersion.builder()
                    .restaurant(restaurant)
                    .language(menuLanguage)
                    .filePath(storedPath.toString())
                    .fileSizeBytes(validation.fileSizeBytes())
                    .fileHash(validation.sha256())
                    .pageCount(validation.pageCount())
                    .status(MenuVersion.PdfStatus.PENDING_APPROVAL)
                    .versionNumber(versionNumber)
                    .quotaPeriodStart(uploadLimit.getPeriodStart())
                    .isLive(false)
                    .createdBy(uploader)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            uploadLimit.setUploadsUsedThisMonth(uploadLimit.getUploadsUsedThisMonth() + 1);
            uploadLimit.setUpdatedAt(LocalDateTime.now());
            menuUploadLimitRepository.save(uploadLimit);
            MenuVersion saved;
            try {
                saved = menuVersionRepository.saveAndFlush(menuVersion);
            } catch (DataIntegrityViolationException ex) {
                throw new BadRequestException("A menu with the same file hash or version already exists");
            }
            auditService.logTransition(currentUserId, uploader.getEmail(), "UPLOAD_MENU",
                    "Uploaded menu for restaurant " + restaurant.getName(), "MenuVersion",
                    saved.getId(), null, Map.of("status", saved.getStatus(),
                            "language", saved.getLanguage(), "versionNumber", saved.getVersionNumber(),
                            "pageCount", saved.getPageCount() == null ? 0 : saved.getPageCount()),
                    Map.of("restaurantId", restaurant.getId()), null, null);
            return mapToResponse(saved);
        } catch (RuntimeException ex) {
            try {
                localFileStorageService.deletePrivatePdf(storedPath, restaurantId, menuLanguage.name());
            } catch (RuntimeException ignored) {
                log.warn("Could not clean failed PDF upload: {}", storedPath);
            }
            throw ex;
        }
    }

    public List<MenuVersionResponse> getMenusForRestaurant(Long restaurantId) {
        return menuVersionRepository.findByRestaurantId(restaurantId).stream()
                .map(this::mapToResponse)
                .toList();
    }

    public List<MenuVersionResponse> getMenusForRestaurant(Long restaurantId, Long currentUserId) {
        Restaurant restaurant = restaurantRepository.findById(restaurantId)
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found"));
        restaurantAccessValidator.requirePermission(currentUserId, restaurant, RestaurantPermission.VIEW_MENU);
        return getMenusForRestaurant(restaurantId);
    }

    public MenuVersionResponse approveMenu(Long menuVersionId, Long currentUserId) {
        User currentUser = userRepository.findActiveById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        MenuVersion menuVersion = menuVersionRepository.findByIdForUpdate(menuVersionId)
                .orElseThrow(() -> new ResourceNotFoundException("Menu version not found"));

        if (!currentUser.getHighestRole().isAdmin()) {
            throw new ForbiddenException("Only admins can approve menus");
        }
        if (menuVersion.getStatus() != MenuVersion.PdfStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Only pending menus can be approved");
        }

        menuVersion.setStatus(MenuVersion.PdfStatus.APPROVED);
        menuVersion.setIsLive(false);
        menuVersion.setUpdatedAt(LocalDateTime.now());
        auditService.logTransition(currentUserId, currentUser.getEmail(), "APPROVE_MENU",
                "Approved menu version " + menuVersionId, "MenuVersion", menuVersionId,
                Map.of("status", "PENDING_APPROVAL"), Map.of("status", "APPROVED"),
                Map.of("restaurantId", menuVersion.getRestaurant().getId()), null, null);
        return mapToResponse(menuVersionRepository.save(menuVersion));
    }

    public MenuVersionResponse publishMenu(Long menuVersionId, Long currentUserId) {
        User currentUser = userRepository.findActiveById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        MenuVersion menuVersion = menuVersionRepository.findByIdForUpdate(menuVersionId)
                .orElseThrow(() -> new ResourceNotFoundException("Menu version not found"));

        boolean isPlatformAdmin = currentUser.getHighestRole().isAdmin();
        if (!isPlatformAdmin && (!menuVersion.getRestaurant().getCompany().isActive()
                || !companyUserRepository.isAdminInCompany(currentUserId, menuVersion.getRestaurant().getCompany().getId()))) {
            throw new ForbiddenException("Only admins can publish menus");
        }

        if (menuVersion.getStatus() != MenuVersion.PdfStatus.APPROVED || Boolean.TRUE.equals(menuVersion.getIsLive())) {
            throw new BadRequestException("Only approved menus can be published");
        }

        restaurantRepository.findByIdForUpdate(menuVersion.getRestaurant().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found"));

        menuVersionRepository.findAllLiveByRestaurantAndLanguage(
                        menuVersion.getRestaurant(), menuVersion.getLanguage())
                .stream()
                .filter(liveMenu -> !liveMenu.getId().equals(menuVersion.getId()))
                .forEach(liveMenu -> {
                    liveMenu.setStatus(MenuVersion.PdfStatus.ARCHIVED);
                    liveMenu.setIsLive(false);
                    liveMenu.setUpdatedAt(LocalDateTime.now());
                    menuVersionRepository.save(liveMenu);
                });

        menuVersion.setStatus(MenuVersion.PdfStatus.LIVE);
        menuVersion.setIsLive(true);
        menuVersion.setUpdatedAt(LocalDateTime.now());
        auditService.logTransition(currentUserId, currentUser.getEmail(), "PUBLISH_MENU",
                "Published menu version " + menuVersionId, "MenuVersion", menuVersionId,
                Map.of("status", "APPROVED", "isLive", false),
                Map.of("status", "LIVE", "isLive", true),
                Map.of("restaurantId", menuVersion.getRestaurant().getId(),
                        "language", menuVersion.getLanguage()), null, null);
        return mapToResponse(menuVersionRepository.save(menuVersion));
    }

    @Transactional(readOnly = true)
    public Path getPreviewPath(Long menuVersionId, Long currentUserId) {
        User currentUser = userRepository.findActiveById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!currentUser.getHighestRole().isAdmin()) {
            throw new ForbiddenException("Only platform admins can preview menus");
        }

        MenuVersion menuVersion = menuVersionRepository.findById(menuVersionId)
                .orElseThrow(() -> new ResourceNotFoundException("Menu version not found"));
        Path previewPath = storagePathValidator.resolveMenu(
                menuVersion.getFilePath(), menuVersion.getRestaurant().getId(),
                menuVersion.getLanguage().name());
        if (!java.nio.file.Files.isRegularFile(previewPath)) {
            throw new ResourceNotFoundException("Menu file not found");
        }
        return previewPath;
    }

    public MenuVersionResponse rejectMenu(Long menuVersionId, RejectMenuRequest request, Long currentUserId) {
        User currentUser = userRepository.findActiveById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!currentUser.getHighestRole().isAdmin()) {
            throw new ForbiddenException("Only admins can reject menus");
        }
        MenuVersion menuVersion = menuVersionRepository.findByIdForUpdate(menuVersionId)
                .orElseThrow(() -> new ResourceNotFoundException("Menu version not found"));
        restaurantRepository.findByIdForUpdate(menuVersion.getRestaurant().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant not found"));
        if (menuVersion.getStatus() != MenuVersion.PdfStatus.PENDING_APPROVAL) {
            throw new BadRequestException("Only pending menus can be rejected");
        }

        menuVersion.setStatus(MenuVersion.PdfStatus.REJECTED);
        menuVersion.setIsLive(false);
        MenuUploadLimit uploadLimit = menuUploadLimitRepository
                .findByRestaurantIdForUpdate(menuVersion.getRestaurant().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Upload limit record not found"));
        if (uploadLimit.getPeriodStart().equals(menuVersion.getQuotaPeriodStart())
                && uploadLimit.getUploadsUsedThisMonth() > 0) {
            uploadLimit.setUploadsUsedThisMonth(uploadLimit.getUploadsUsedThisMonth() - 1);
            uploadLimit.setUpdatedAt(LocalDateTime.now());
            menuUploadLimitRepository.save(uploadLimit);
        }
        PdfRejectionReason.Category category = request.getCategory();
        pdfRejectionReasonRepository.save(PdfRejectionReason.builder()
            .menuVersion(menuVersion)
            .category(category)
            .description(request.getReason())
            .rejectedBy(currentUser)
            .build());
        menuVersion.setUpdatedAt(LocalDateTime.now());
        auditService.logTransition(currentUserId, currentUser.getEmail(), "REJECT_MENU",
                "Rejected menu version " + menuVersionId, "MenuVersion", menuVersionId,
                Map.of("status", "PENDING_APPROVAL"), Map.of("status", "REJECTED"),
                Map.of("restaurantId", menuVersion.getRestaurant().getId(),
                        "category", category), null, null);
        return mapToResponse(menuVersionRepository.save(menuVersion));
    }

    private MenuUploadLimit getOrCreateUploadLimit(Restaurant restaurant) {
        LocalDate periodStart = LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1);
        return menuUploadLimitRepository.findByRestaurantIdForUpdate(restaurant.getId())
                .orElseGet(() -> menuUploadLimitRepository.save(MenuUploadLimit.builder()
                        .restaurant(restaurant)
                        .monthlyQuota(20)
                        .uploadsUsedThisMonth(0)
                        .periodStart(periodStart)
                        .build()));
    }

    private MenuVersionResponse mapToResponse(MenuVersion menuVersion) {
        return MenuVersionResponse.builder()
                .id(menuVersion.getId())
                .restaurantId(menuVersion.getRestaurant().getId())
                .language(menuVersion.getLanguage().name())
                .fileSizeBytes(menuVersion.getFileSizeBytes())
                .fileHash(menuVersion.getFileHash())
                .pageCount(menuVersion.getPageCount())
                .status(menuVersion.getStatus().name())
                .versionNumber(menuVersion.getVersionNumber())
                .isLive(menuVersion.getIsLive())
                .createdAt(menuVersion.getCreatedAt())
                .updatedAt(menuVersion.getUpdatedAt())
                .build();
    }

    private MenuVersion.Language parseLanguage(String language) {
        if (language == null || language.isBlank()) {
            throw new BadRequestException("Language is required");
        }
        try {
            return MenuVersion.Language.valueOf(language.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unsupported menu language: " + language);
        }
    }
}
