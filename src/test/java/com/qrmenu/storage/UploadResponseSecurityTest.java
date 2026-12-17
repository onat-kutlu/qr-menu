package com.qrmenu.storage;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qrmenu.menu.dto.MenuVersionResponse;
import com.qrmenu.restaurant.dto.PublicRestaurantResponse;
import com.qrmenu.restaurant.dto.RestaurantResponse;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UploadResponseSecurityTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldNotLeakPhysicalStoragePathsInApiDtos() throws Exception {
        String menuJson = objectMapper.writeValueAsString(MenuVersionResponse.builder()
                .id(1L).restaurantId(2L).language("TR").fileHash("hash").build());
        String restaurantJson = objectMapper.writeValueAsString(RestaurantResponse.builder()
                .id(2L).companyId(3L).name("Cafe").slug("cafe").status("ACTIVE").build());
        String publicJson = objectMapper.writeValueAsString(PublicRestaurantResponse.builder()
                .id(2L).name("Cafe").slug("cafe")
                .logoUrl("/api/public/menus/cafe/logo").status("ACTIVE").build());

        assertFalse(menuJson.contains("filePath"));
        assertFalse(restaurantJson.contains("logoPath"));
        assertFalse(publicJson.contains("logoPath"));
        assertTrue(publicJson.contains("/api/public/menus/cafe/logo"));
        assertFalse(publicJson.contains("storage"));
    }
}
