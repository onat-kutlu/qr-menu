package com.qrmenu.company;

import com.qrmenu.audit.service.AuditService;
import com.qrmenu.auth.entity.Company;
import com.qrmenu.auth.entity.CompanyUser;
import com.qrmenu.auth.entity.Restaurant;
import com.qrmenu.auth.entity.RestaurantUser;
import com.qrmenu.auth.entity.User;
import com.qrmenu.auth.repository.CompanyUserRepository;
import com.qrmenu.auth.repository.RestaurantUserRepository;
import com.qrmenu.auth.repository.UserRepository;
import com.qrmenu.common.enums.UserRole;
import com.qrmenu.common.exception.BadRequestException;
import com.qrmenu.common.exception.ForbiddenException;
import com.qrmenu.company.dto.AssignRestaurantUserRequest;
import com.qrmenu.company.dto.RestaurantUserResponse;
import com.qrmenu.company.dto.UpdateRestaurantUserRequest;
import com.qrmenu.company.service.CompanyAccessValidator;
import com.qrmenu.company.service.RestaurantUserService;
import com.qrmenu.restaurant.repository.RestaurantRepository;
import com.qrmenu.restaurant.service.RestaurantPermission;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RestaurantUserServiceTest {

    private static final Long COMPANY_ID = 10L;
    private static final Long ACTOR_ID = 1L;
    private static final Long TARGET_ID = 2L;
    private static final Long RESTAURANT_ID = 20L;

    @Mock private CompanyAccessValidator companyAccessValidator;
    @Mock private CompanyUserRepository companyUserRepository;
    @Mock private RestaurantRepository restaurantRepository;
    @Mock private RestaurantUserRepository restaurantUserRepository;
    @Mock private UserRepository userRepository;
    @Mock private AuditService auditService;

    private RestaurantUserService service;
    private Company company;
    private Restaurant restaurant;
    private User target;

    @BeforeEach
    void setUp() {
        service = new RestaurantUserService(companyAccessValidator, companyUserRepository,
                restaurantRepository, restaurantUserRepository, userRepository, auditService);
        company = Company.builder().id(COMPANY_ID).name("Acme").slug("acme")
                .status(Company.CompanyStatus.ACTIVE).build();
        restaurant = Restaurant.builder().id(RESTAURANT_ID).company(company).name("Cafe")
                .slug("cafe").build();
        target = User.builder().id(TARGET_ID).email("member@example.com")
                .firstName("Mina").lastName("User").isActive(true).build();
    }

    @Test
    void shouldAssignClosedPermissionsToCompanyUser() {
        allowCompanyUserMembership();
        AssignRestaurantUserRequest request = assignRequest();
        when(restaurantRepository.findById(RESTAURANT_ID)).thenReturn(Optional.of(restaurant));
        when(restaurantUserRepository.findByRestaurantIdAndUserId(RESTAURANT_ID, TARGET_ID))
                .thenReturn(Optional.empty());
        when(restaurantUserRepository.save(any())).thenAnswer(invocation -> {
            RestaurantUser assignment = invocation.getArgument(0);
            assignment.setId(30L);
            return assignment;
        });
        when(userRepository.findById(ACTOR_ID)).thenReturn(Optional.of(
                User.builder().id(ACTOR_ID).email("admin@example.com").build()));

        RestaurantUserResponse response = service.assign(COMPANY_ID, request, ACTOR_ID);

        assertEquals(Set.of(RestaurantPermission.VIEW_RESTAURANT, RestaurantPermission.UPLOAD_MENU),
                response.getPermissions());
        assertTrue(response.getActive());
        assertEquals("Cafe", response.getRestaurantName());
        assertEquals("member@example.com", response.getUserEmail());
        verify(restaurantUserRepository).save(any(RestaurantUser.class));
    }

    @Test
    void shouldRejectActorWhoIsNotAdminForCompany() {
        doThrow(new ForbiddenException("Company administrator access is required"))
                .when(companyAccessValidator).requireCompanyAdmin(ACTOR_ID, COMPANY_ID);

        assertThrows(ForbiddenException.class,
                () -> service.assign(COMPANY_ID, assignRequest(), ACTOR_ID));

        verify(restaurantUserRepository, never()).save(any());
    }

    @Test
    void shouldRejectRestaurantFromAnotherCompany() {
        allowCompanyUserMembership();
        Company otherCompany = Company.builder().id(11L).name("Other").slug("other")
                .status(Company.CompanyStatus.ACTIVE).build();
        restaurant.setCompany(otherCompany);
        when(restaurantRepository.findById(RESTAURANT_ID)).thenReturn(Optional.of(restaurant));

        assertThrows(ForbiddenException.class,
                () -> service.assign(COMPANY_ID, assignRequest(), ACTOR_ID));

        verify(restaurantUserRepository, never()).save(any());
    }

    @Test
    void shouldRejectUserWithoutActiveMembershipInRequestedCompany() {
        when(companyUserRepository.findActiveByCompanyIdAndUserId(COMPANY_ID, TARGET_ID))
                .thenReturn(Optional.empty());

        assertThrows(ForbiddenException.class,
                () -> service.assign(COMPANY_ID, assignRequest(), ACTOR_ID));

        verify(restaurantRepository, never()).findById(any());
        verify(restaurantUserRepository, never()).save(any());
    }

    @Test
    void shouldRejectAssignmentForCompanyAdmin() {
        CompanyUser membership = CompanyUser.builder().company(company).user(target)
                .role(UserRole.COMPANY_ADMIN).isActive(true).build();
        when(companyUserRepository.findActiveByCompanyIdAndUserId(COMPANY_ID, TARGET_ID))
                .thenReturn(Optional.of(membership));

        assertThrows(ForbiddenException.class,
                () -> service.assign(COMPANY_ID, assignRequest(), ACTOR_ID));

        verify(restaurantUserRepository, never()).save(any());
    }

    @Test
    void shouldRejectCrossCompanyAssignmentUpdate() {
        Company otherCompany = Company.builder().id(11L).name("Other").slug("other")
                .status(Company.CompanyStatus.ACTIVE).build();
        RestaurantUser assignment = assignment(restaurantWithCompany(otherCompany), target);
        when(restaurantUserRepository.findById(30L)).thenReturn(Optional.of(assignment));

        assertThrows(ForbiddenException.class,
                () -> service.update(COMPANY_ID, 30L, updateRequest(), ACTOR_ID));

        verify(restaurantUserRepository, never()).save(any());
    }

    @Test
    void shouldRejectActiveAssignmentDuplicate() {
        allowCompanyUserMembership();
        when(restaurantRepository.findById(RESTAURANT_ID)).thenReturn(Optional.of(restaurant));
        when(restaurantUserRepository.findByRestaurantIdAndUserId(RESTAURANT_ID, TARGET_ID))
                .thenReturn(Optional.of(assignment(restaurant, target)));

        assertThrows(BadRequestException.class,
                () -> service.assign(COMPANY_ID, assignRequest(), ACTOR_ID));

        verify(restaurantUserRepository, never()).save(any());
    }

    @Test
    void shouldReactivateExistingInactiveAssignment() {
        allowCompanyUserMembership();
        RestaurantUser existing = assignment(restaurant, target);
        existing.deactivate();
        when(restaurantRepository.findById(RESTAURANT_ID)).thenReturn(Optional.of(restaurant));
        when(restaurantUserRepository.findByRestaurantIdAndUserId(RESTAURANT_ID, TARGET_ID))
                .thenReturn(Optional.of(existing));
        when(restaurantUserRepository.save(existing)).thenReturn(existing);
        when(userRepository.findById(ACTOR_ID)).thenReturn(Optional.empty());

        RestaurantUserResponse response = service.assign(COMPANY_ID, assignRequest(), ACTOR_ID);

        assertTrue(response.getActive());
        assertEquals("VIEW_RESTAURANT,UPLOAD_MENU", existing.getPermissions());
    }

    @Test
    void shouldReturnNoPhysicalPathFields() {
        RestaurantUser assignment = assignment(restaurant, target);
        when(restaurantUserRepository.findByCompanyId(COMPANY_ID)).thenReturn(List.of(assignment));

        RestaurantUserResponse response = service.listAssignments(COMPANY_ID, null, ACTOR_ID).getFirst();

        assertTrue(java.util.Arrays.stream(response.getClass().getDeclaredFields())
                .map(field -> field.getName().toLowerCase())
                .noneMatch(name -> name.contains("path")));
    }

    private void allowCompanyUserMembership() {
        when(companyUserRepository.findActiveByCompanyIdAndUserId(COMPANY_ID, TARGET_ID))
                .thenReturn(Optional.of(CompanyUser.builder()
                        .company(company).user(target).role(UserRole.COMPANY_USER).isActive(true).build()));
    }

    private AssignRestaurantUserRequest assignRequest() {
        AssignRestaurantUserRequest request = new AssignRestaurantUserRequest();
        request.setRestaurantId(RESTAURANT_ID);
        request.setUserId(TARGET_ID);
        request.setPermissions(Set.of(RestaurantPermission.VIEW_RESTAURANT, RestaurantPermission.UPLOAD_MENU));
        return request;
    }

    private UpdateRestaurantUserRequest updateRequest() {
        UpdateRestaurantUserRequest request = new UpdateRestaurantUserRequest();
        request.setPermissions(Set.of(RestaurantPermission.VIEW_MENU));
        return request;
    }

    private RestaurantUser assignment(Restaurant restaurant, User user) {
        return RestaurantUser.builder()
                .id(30L).restaurant(restaurant).user(user).permissions("VIEW_RESTAURANT")
                .isActive(true).createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now()).build();
    }

    private Restaurant restaurantWithCompany(Company otherCompany) {
        return Restaurant.builder().id(RESTAURANT_ID).company(otherCompany)
                .name("Other cafe").slug("other-cafe").build();
    }
}
