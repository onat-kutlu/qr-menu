package com.qrmenu.security;

import com.qrmenu.admin.controller.AdminCompanyController;
import com.qrmenu.admin.controller.AdminMenuController;
import com.qrmenu.admin.controller.AdminRestaurantController;
import com.qrmenu.admin.controller.AdminUserController;
import com.qrmenu.admin.service.AdminManagementService;
import com.qrmenu.company.controller.CompanyController;
import com.qrmenu.company.service.CompanyService;
import com.qrmenu.menu.controller.MenuController;
import com.qrmenu.menu.service.MenuService;
import com.qrmenu.restaurant.service.RestaurantService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitConfig
@WebAppConfiguration
@ContextConfiguration(classes = ApiAuthorizationRoleMatrixTest.MethodSecurityConfiguration.class)
class ApiAuthorizationRoleMatrixTest {

    private static final List<String> ROLES = List.of(
            "SUPER_ADMIN", "ADMIN", "COMPANY_ADMIN", "COMPANY_USER");

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUpMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @TestFactory
    Stream<DynamicTest> completeFourRoleCapabilityMatrix() {
        return ROLES.stream().flatMap(role -> CASES.stream().map(capability -> DynamicTest.dynamicTest(
                role + " / " + capability.name(),
                () -> {
                    try {
                        mockMvc.perform(capability.request().get()
                                        .with(actor(role)))
                                .andExpect(capability.allowedRoles().contains(role)
                                        ? status().isOk()
                                        : status().isForbidden());
                    } finally {
                        SecurityContextHolder.clearContext();
                    }
                })));
    }

    private static RequestPostProcessor actor(String role) {
        return request -> {
            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    "101", "test", List.of(new SimpleGrantedAuthority("ROLE_" + role)));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            request.setUserPrincipal(authentication);
            return request;
        };
    }

    private static final List<Capability> CASES = List.of(
            capability("platform company list", Set.of("SUPER_ADMIN", "ADMIN"),
                    () -> get("/api/admin/companies")),
            capability("platform company creation", Set.of("SUPER_ADMIN"),
                    () -> post("/api/admin/companies")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name":"Matrix Company","slug":"matrix-company"}
                                    """)),
            capability("platform company deactivation", Set.of("SUPER_ADMIN"),
                    () -> delete("/api/admin/companies/7")),
            capability("platform user list", Set.of("SUPER_ADMIN", "ADMIN"),
                    () -> get("/api/admin/users")),
            capability("platform user creation", Set.of("SUPER_ADMIN"),
                    () -> post("/api/admin/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"matrix@example.test","password":"password123",
                                     "companyId":7,"role":"COMPANY_ADMIN"}
                                    """)),
            capability("restaurant approval list", Set.of("SUPER_ADMIN", "ADMIN"),
                    () -> get("/api/admin/restaurants/approvals")),
            capability("restaurant approval transition", Set.of("SUPER_ADMIN", "ADMIN"),
                    () -> post("/api/admin/restaurants/approvals/7/approve")),
            capability("PDF approval list", Set.of("SUPER_ADMIN", "ADMIN"),
                    () -> get("/api/admin/pdf-approvals")),
            capability("PDF approval transition", Set.of("SUPER_ADMIN", "ADMIN"),
                    () -> post("/api/admin/pdf-approvals/7/approve")),
            capability("company creation route", Set.of("SUPER_ADMIN"),
                    () -> post("/api/companies")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name":"Direct Company","slug":"direct-company"}
                                    """)),
            capability("company-user creation", Set.of("COMPANY_ADMIN"),
                    () -> post("/api/companies/7/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"employee@example.test","password":"password123"}
                                    """)),
            capability("platform menu approval", Set.of("SUPER_ADMIN", "ADMIN"),
                    () -> post("/api/menus/7/approve"))
    );

    private static Capability capability(String name, Set<String> allowedRoles,
                                         Supplier<MockHttpServletRequestBuilder> request) {
        return new Capability(name, allowedRoles, request);
    }

    private record Capability(String name, Set<String> allowedRoles,
                              Supplier<MockHttpServletRequestBuilder> request) {
    }

    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    @EnableWebMvc
    static class MethodSecurityConfiguration {

        @Bean
        AdminManagementService adminManagementService() {
            return mock(AdminManagementService.class);
        }

        @Bean
        CompanyService companyService() {
            return mock(CompanyService.class);
        }

        @Bean
        RestaurantService restaurantService() {
            return mock(RestaurantService.class);
        }

        @Bean
        MenuService menuService() {
            return mock(MenuService.class);
        }

        @Bean
        AdminCompanyController adminCompanyController() {
            return new AdminCompanyController(adminManagementService(), companyService());
        }

        @Bean
        AdminMenuController adminMenuController() {
            return new AdminMenuController(adminManagementService(), menuService());
        }

        @Bean
        AdminRestaurantController adminRestaurantController() {
            return new AdminRestaurantController(adminManagementService(), restaurantService());
        }

        @Bean
        AdminUserController adminUserController() {
            return new AdminUserController(adminManagementService());
        }

        @Bean
        CompanyController companyController() {
            return new CompanyController(companyService());
        }

        @Bean
        MenuController menuController() {
            return new MenuController(menuService());
        }

        @Bean
        AccessDeniedAdvice accessDeniedAdvice() {
            return new AccessDeniedAdvice();
        }
    }

    @RestControllerAdvice
    static class AccessDeniedAdvice {

        @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
        org.springframework.http.ResponseEntity<Void> accessDenied() {
            return org.springframework.http.ResponseEntity.status(403).build();
        }
    }
}
