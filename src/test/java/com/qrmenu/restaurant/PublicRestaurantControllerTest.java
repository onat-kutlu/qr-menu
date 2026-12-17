package com.qrmenu.restaurant;

import com.qrmenu.restaurant.controller.PublicRestaurantController;
import com.qrmenu.restaurant.service.PublicRestaurantService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PublicRestaurantControllerTest {

    @Test
    void shouldPermanentlyRedirectHistoricalGetWithoutServingLegacyResponse() throws Exception {
        PublicRestaurantService service = mock(PublicRestaurantService.class);
        when(service.getCanonicalSlug("old-cafe")).thenReturn("new-cafe");
        PublicRestaurantController controller = new PublicRestaurantController(service);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/public/menus/old-cafe/open");
        request.setQueryString("lang=tr&visitId=abc");

        var response = controller.openMenu("old-cafe", "tr", "abc", request);

        assertEquals(HttpStatus.PERMANENT_REDIRECT, response.getStatusCode());
        assertEquals("/api/public/menus/new-cafe/open?lang=tr&visitId=abc",
                response.getHeaders().getLocation().toString());
        verifyCanonicalOnly(service);
    }

    @Test
    void shouldPreserveGetMethodForLandingRedirect() {
        PublicRestaurantService service = mock(PublicRestaurantService.class);
        when(service.getCanonicalSlug("old-cafe")).thenReturn("new-cafe");
        PublicRestaurantController controller = new PublicRestaurantController(service);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/public/menus/old-cafe");

        var response = controller.getPublicRestaurantInfo("old-cafe", null, request);

        assertEquals(HttpStatus.MOVED_PERMANENTLY, response.getStatusCode());
        assertEquals("/api/public/menus/new-cafe", response.getHeaders().getLocation().toString());
    }

    private static void verifyCanonicalOnly(PublicRestaurantService service) {
        org.mockito.Mockito.verify(service).getCanonicalSlug("old-cafe");
    }
}
