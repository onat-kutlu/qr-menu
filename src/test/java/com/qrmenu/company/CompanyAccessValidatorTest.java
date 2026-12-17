package com.qrmenu.company;

import com.qrmenu.auth.entity.Company;
import com.qrmenu.auth.entity.CompanyUser;
import com.qrmenu.auth.entity.User;
import com.qrmenu.auth.repository.CompanyUserRepository;
import com.qrmenu.auth.repository.UserRepository;
import com.qrmenu.common.enums.UserRole;
import com.qrmenu.common.exception.ForbiddenException;
import com.qrmenu.company.service.CompanyAccessValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyAccessValidatorTest {

    @Mock
    private CompanyUserRepository companyUserRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CompanyAccessValidator validator;

    @Test
    void shouldAllowCompanyMemberToReadOwnCompany() {
        when(companyUserRepository.findActiveByCompanyIdAndUserId(11L, 7L))
                .thenReturn(Optional.of(membership(7L, 11L, UserRole.COMPANY_ADMIN)));

        assertDoesNotThrow(() -> validator.requireCompanyRead(7L, 11L));
    }

    @Test
    void shouldRejectCompanyMemberFromReadingAnotherCompany() {
        when(companyUserRepository.findActiveByCompanyIdAndUserId(22L, 7L))
                .thenReturn(Optional.empty());

        assertThrows(ForbiddenException.class, () -> validator.requireCompanyRead(7L, 22L));
    }

    @Test
    void shouldAllowPlatformAdminToReadAnyCompany() {
        when(userRepository.findActiveById(1L)).thenReturn(Optional.of(
                User.builder().id(1L).globalRole(UserRole.ADMIN).isActive(true).build()));

        assertDoesNotThrow(() -> validator.requireCompanyRead(1L, 999L));
        verify(companyUserRepository, never()).findActiveByCompanyIdAndUserId(999L, 1L);
    }

    @Test
    void shouldNotTreatPlatformRoleInMembershipAsPlatformAuthority() {
        CompanyUser invalidMembership = membership(7L, 11L, UserRole.ADMIN);
        when(userRepository.findActiveById(7L)).thenReturn(Optional.of(invalidMembership.getUser()));
        lenient().when(companyUserRepository.findActiveByUserId(7L))
                .thenReturn(List.of(invalidMembership));
        when(companyUserRepository.findActiveByCompanyIdAndUserId(22L, 7L))
                .thenReturn(Optional.empty());

        assertFalse(validator.isPlatformAdmin(7L));
        assertThrows(ForbiddenException.class, () -> validator.requireCompanyRead(7L, 22L));
        verify(companyUserRepository, never()).findActiveByUserId(7L);
    }

    @ParameterizedTest
    @MethodSource("unavailableMemberships")
    void shouldRejectMembershipWhenCompanyIsUnavailable(CompanyUser membership) {
        when(companyUserRepository.findActiveByCompanyIdAndUserId(11L, 7L))
                .thenReturn(Optional.of(membership));

        assertThrows(ForbiddenException.class, () -> validator.requireCompanyRead(7L, 11L));
    }

    @Test
    void shouldAllowPlatformAdminToReadUnavailableCompany() {
        when(userRepository.findActiveById(1L)).thenReturn(Optional.of(
                User.builder().id(1L).globalRole(UserRole.SUPER_ADMIN).isActive(true).build()));

        assertDoesNotThrow(() -> validator.requireCompanyRead(1L, 11L));
        verify(companyUserRepository, never()).findActiveByCompanyIdAndUserId(11L, 1L);
    }

    private static Stream<CompanyUser> unavailableMemberships() {
        return Stream.of(
                membership(7L, 11L, UserRole.COMPANY_USER, Company.CompanyStatus.INACTIVE, false),
                membership(7L, 11L, UserRole.COMPANY_USER, Company.CompanyStatus.SUSPENDED, false),
                membership(7L, 11L, UserRole.COMPANY_USER, Company.CompanyStatus.ACTIVE, true)
        );
    }

    private CompanyUser membership(Long userId, Long companyId, UserRole role) {
        return membership(userId, companyId, role, Company.CompanyStatus.ACTIVE, false);
    }

    private static CompanyUser membership(Long userId, Long companyId, UserRole role,
                                          Company.CompanyStatus status, boolean deleted) {
        User user = User.builder().id(userId).email("user@example.com").isActive(true).build();
        Company company = Company.builder().id(companyId).name("Company " + companyId)
                .slug("company-" + companyId).status(status)
                .deletedAt(deleted ? java.time.LocalDateTime.now() : null)
                .build();
        return CompanyUser.builder().user(user).company(company).role(role).isActive(true).build();
    }
}
