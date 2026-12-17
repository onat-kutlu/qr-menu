package com.qrmenu.restaurant;

import com.qrmenu.analytics.service.AnalyticsService;
import com.qrmenu.auth.entity.Company;
import com.qrmenu.auth.entity.MenuVersion;
import com.qrmenu.auth.entity.Restaurant;
import com.qrmenu.auth.entity.User;
import com.qrmenu.auth.entity.RestaurantSlug;
import com.qrmenu.common.exception.BadRequestException;
import com.qrmenu.common.exception.ResourceNotFoundException;
import com.qrmenu.menu.repository.MenuVersionRepository;
import com.qrmenu.auth.repository.SlugHistoryRepository;
import com.qrmenu.auth.repository.RestaurantSlugRepository;
import com.qrmenu.restaurant.dto.PublicMenuOpenResponse;
import com.qrmenu.restaurant.dto.PublicRestaurantResponse;
import com.qrmenu.restaurant.repository.RestaurantRepository;
import com.qrmenu.restaurant.service.PublicRestaurantService;
import com.qrmenu.storage.service.StoragePathValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicRestaurantServiceTest {

    @Mock
    private RestaurantRepository restaurantRepository;

    @Mock
    private MenuVersionRepository menuVersionRepository;

    @Mock
    private AnalyticsService analyticsService;

        @Mock
        private SlugHistoryRepository slugHistoryRepository;

    @Mock
    private RestaurantSlugRepository restaurantSlugRepository;

        @Mock
        private StoragePathValidator storagePathValidator;

    @InjectMocks
    private PublicRestaurantService publicRestaurantService;

    @Test
    void shouldReturnPublicRestaurantInfoForActiveRestaurant() {
        Restaurant restaurant = Restaurant.builder()
                .id(7L)
                .company(Company.builder().id(3L).name("Acme").slug("acme").build())
                .name("Sunset Cafe")
                .slug("sunset-cafe")
                .address("Istanbul")
                .phone("123456")
                .logoPath("/logos/sunset.png")
                .status(Restaurant.RestaurantStatus.ACTIVE)
                .createdBy(User.builder().id(10L).build())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        givenSlug(restaurant, RestaurantSlug.State.CURRENT);
        when(menuVersionRepository.findLiveLanguagesByRestaurantId(7L)).thenReturn(java.util.List.of("tr", "en"));

        PublicRestaurantResponse response = publicRestaurantService.getPublicRestaurantInfo("sunset-cafe", "visit-1", "127.0.0.1", "JUnit");

        assertEquals("Sunset Cafe", response.getName());
        assertEquals("sunset-cafe", response.getSlug());
        assertEquals("/api/public/menus/sunset-cafe/pdf?lang=tr", response.getOpenUrl());
        assertEquals("/api/public/menus/sunset-cafe/pdf?lang=en", response.getOpenUrls().get("en"));
        assertTrue(response.getLanguages().contains("tr"));
        assertTrue(response.getLanguages().contains("en"));
        assertEquals("/api/public/menus/sunset-cafe/logo", response.getLogoUrl());
    }

    @Test
    void shouldThrowWhenRestaurantIsNotActive() {
        Restaurant restaurant = Restaurant.builder()
                .id(8L)
                .company(Company.builder().id(4L).name("Acme").slug("acme").build())
                .name("Hidden Cafe")
                .slug("hidden-cafe")
                .status(Restaurant.RestaurantStatus.PENDING_APPROVAL)
                .createdBy(User.builder().id(11L).build())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        givenSlug(restaurant, RestaurantSlug.State.CURRENT);

        assertThrows(ResourceNotFoundException.class, () -> publicRestaurantService.getPublicRestaurantInfo("hidden-cafe", "visit-2", "127.0.0.1", "JUnit"));
    }

    @Test
    void shouldBuildOpenResponseForRequestedLanguage() {
        Restaurant restaurant = Restaurant.builder()
                .id(9L)
                .company(Company.builder().id(5L).name("Acme").slug("acme").build())
                .name("Ocean Bistro")
                .slug("ocean-bistro")
                .status(Restaurant.RestaurantStatus.ACTIVE)
                .createdBy(User.builder().id(12L).build())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        givenSlug(restaurant, RestaurantSlug.State.CURRENT);
        when(menuVersionRepository.findLiveByRestaurantAndLanguage(restaurant, MenuVersion.Language.EN))
                .thenReturn(Optional.of(MenuVersion.builder().id(11L).restaurant(restaurant).language(MenuVersion.Language.EN)
                        .filePath("menus/private/9/en/menu.pdf").isLive(true).status(MenuVersion.PdfStatus.LIVE).build()));
        when(storagePathValidator.resolveMenu("menus/private/9/en/menu.pdf", 9L, "EN"))
                .thenReturn(java.nio.file.Path.of("pom.xml"));

        PublicMenuOpenResponse response = publicRestaurantService.openMenu("ocean-bistro", "en", "visit-3", "127.0.0.1", "JUnit");

        assertEquals("ocean-bistro", response.getRestaurantSlug());
        assertEquals("en", response.getLanguage());
        assertEquals("/api/public/menus/ocean-bistro/pdf?lang=en", response.getPdfUrl());
    }

    @Test
    void shouldRejectUnsupportedLanguage() {
        Restaurant restaurant = Restaurant.builder()
                .id(10L)
                .company(Company.builder().id(6L).name("Acme").slug("acme").build())
                .name("Harbor Bistro")
                .slug("harbor-bistro")
                .status(Restaurant.RestaurantStatus.ACTIVE)
                .createdBy(User.builder().id(13L).build())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        givenSlug(restaurant, RestaurantSlug.State.CURRENT);

        assertThrows(com.qrmenu.common.exception.BadRequestException.class,
                () -> publicRestaurantService.openMenu("harbor-bistro", "pt", "visit-4", "127.0.0.1", "JUnit"));
    }

    @Test
    void shouldRejectKnownForeignPdfPath() {
        Restaurant restaurant = activeRestaurant(30L, "foreign-pdf");
        String foreignPath = "menus/private/99/tr/foreign.pdf";
        MenuVersion liveMenu = MenuVersion.builder()
                .id(31L).restaurant(restaurant).language(MenuVersion.Language.TR)
                .filePath(foreignPath).status(MenuVersion.PdfStatus.LIVE).isLive(true).build();
        givenSlug(restaurant, RestaurantSlug.State.CURRENT);
        when(menuVersionRepository.findLiveByRestaurantAndLanguage(restaurant, MenuVersion.Language.TR))
                .thenReturn(Optional.of(liveMenu));
        when(storagePathValidator.resolveMenu(foreignPath, 30L, "TR"))
                .thenThrow(new BadRequestException("foreign restaurant path"));

        assertThrows(BadRequestException.class, () -> publicRestaurantService.getLivePdfPath(
                "foreign-pdf", "tr", null, null, null));
    }

    @Test
    void shouldRejectKnownForeignLogoPath() {
        Restaurant restaurant = activeRestaurant(32L, "foreign-logo");
        String foreignPath = "logos/99/foreign.png";
        restaurant.setLogoPath(foreignPath);
        givenSlug(restaurant, RestaurantSlug.State.CURRENT);
        when(storagePathValidator.resolveLogo(foreignPath, 32L))
                .thenThrow(new BadRequestException("foreign restaurant path"));

        assertThrows(BadRequestException.class,
                () -> publicRestaurantService.getLogoPath("foreign-logo"));
    }

    @ParameterizedTest
    @MethodSource("unavailableCompanies")
    void shouldRejectAllPublicDeliveryWhenCompanyIsUnavailable(Company company) {
        Restaurant restaurant = Restaurant.builder()
                .id(15L)
                .company(company)
                .name("Unavailable Cafe")
                .slug("unavailable-cafe")
                .logoPath("logo.png")
                .status(Restaurant.RestaurantStatus.ACTIVE)
                .createdBy(User.builder().id(20L).build())
                .build();

        givenSlug(restaurant, RestaurantSlug.State.CURRENT);

        assertThrows(ResourceNotFoundException.class,
                () -> publicRestaurantService.getPublicRestaurantInfo("unavailable-cafe"));
        assertThrows(ResourceNotFoundException.class,
                () -> publicRestaurantService.openMenu("unavailable-cafe", "tr"));
        assertThrows(ResourceNotFoundException.class,
                () -> publicRestaurantService.getLivePdfPath("unavailable-cafe", "tr", null, null, null));
        assertThrows(ResourceNotFoundException.class,
                () -> publicRestaurantService.getLogoPath("unavailable-cafe"));
    }

    private static Stream<Company> unavailableCompanies() {
        return Stream.of(
                company(Company.CompanyStatus.INACTIVE, false),
                company(Company.CompanyStatus.SUSPENDED, false),
                company(Company.CompanyStatus.ACTIVE, true)
        );
    }

    private void givenSlug(Restaurant restaurant, RestaurantSlug.State state) {
        when(restaurantSlugRepository.findPublicBySlugIgnoreCase(restaurant.getSlug()))
                .thenReturn(Optional.of(RestaurantSlug.builder()
                        .restaurant(restaurant)
                        .slug(restaurant.getSlug())
                        .state(state)
                        .build()));
    }

    private static Company company(Company.CompanyStatus status, boolean deleted) {
        return Company.builder()
                .id(21L)
                .name("Unavailable")
                .slug("unavailable")
                .status(status)
                .deletedAt(deleted ? LocalDateTime.now() : null)
                .build();
    }

    private static Restaurant activeRestaurant(Long id, String slug) {
        return Restaurant.builder()
                .id(id)
                .company(Company.builder().id(id + 100).name("Active").slug("active-" + id)
                        .status(Company.CompanyStatus.ACTIVE).build())
                .name("Active Restaurant")
                .slug(slug)
                .status(Restaurant.RestaurantStatus.ACTIVE)
                .createdBy(User.builder().id(id + 200).build())
                .build();
    }
}
