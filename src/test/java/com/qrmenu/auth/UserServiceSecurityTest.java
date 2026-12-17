package com.qrmenu.auth;

import com.qrmenu.auth.entity.User;
import com.qrmenu.auth.repository.CompanyUserRepository;
import com.qrmenu.auth.repository.RestaurantUserRepository;
import com.qrmenu.auth.repository.UserRepository;
import com.qrmenu.auth.service.UserService;
import com.qrmenu.common.security.ActiveJwtSessionService;
import com.qrmenu.audit.service.AuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceSecurityTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyUserRepository companyUserRepository;
    @Mock
    private RestaurantUserRepository restaurantUserRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private ActiveJwtSessionService activeJwtSessionService;
    @Mock
    private AuditService auditService;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(
                userRepository, companyUserRepository, restaurantUserRepository, passwordEncoder,
                activeJwtSessionService, auditService);
    }

    @Test
    void shouldRevokeAllSessionsAfterPasswordChange() {
        User user = User.builder().id(11L).passwordHash("encoded-old").build();
        when(userRepository.findActiveById(11L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("old-password", "encoded-old")).thenReturn(true);
        when(passwordEncoder.encode("new-password")).thenReturn("encoded-new");

        userService.changePassword(11L, "old-password", "new-password");

        verify(userRepository).save(user);
        verify(activeJwtSessionService).revokeAll(11L);
    }
}
