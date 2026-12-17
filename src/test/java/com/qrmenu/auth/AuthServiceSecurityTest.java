package com.qrmenu.auth;

import com.qrmenu.auth.repository.CompanyUserRepository;
import com.qrmenu.auth.repository.UserRepository;
import com.qrmenu.auth.service.AuthService;
import com.qrmenu.auth.entity.User;
import com.qrmenu.common.exception.UnauthorizedException;
import com.qrmenu.common.security.ActiveJwtSessionService;
import com.qrmenu.common.security.AuthRecoveryPolicy;
import com.qrmenu.common.security.JwtTokenProvider;
import com.qrmenu.audit.service.AuditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceSecurityTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyUserRepository companyUserRepository;
    @Mock
    private JwtTokenProvider jwtTokenProvider;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private RedisTemplate<String, String> redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;
    @Mock
    private ActiveJwtSessionService activeJwtSessionService;
    @Mock
    private AuthRecoveryPolicy authRecoveryPolicy;
    @Mock
    private AuditService auditService;

    @InjectMocks
    private AuthService authService;

    @Test
    void shouldRejectRefreshForJwtMissingActiveRedisSession() {
        when(jwtTokenProvider.validateToken("revoked-token")).thenReturn(true);
        when(redisTemplate.hasKey("token:blacklist:revoked-token")).thenReturn(false);
        when(redisTemplate.hasKey("token:revoked-token")).thenReturn(false);

        assertThrows(UnauthorizedException.class, () -> authService.refreshToken("revoked-token"));
    }

    @Test
    void shouldDelegateLogoutToServerSideSessionStore() {
        authService.logout("active-token");

        verify(activeJwtSessionService).revoke("active-token");
    }

    @Test
    void shouldProcessKnownAndUnknownRecoveryEmailsWithoutUserEnumeration() {
        when(userRepository.findActiveByEmail("known@example.com"))
                .thenReturn(Optional.of(User.builder().id(7L).build()));
        when(userRepository.findActiveByEmail("unknown@example.com"))
                .thenReturn(Optional.empty());
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        String knownToken = authService.generatePasswordResetToken("known@example.com");
        String unknownToken = authService.generatePasswordResetToken("unknown@example.com");

        assertNotNull(knownToken);
        assertNotNull(unknownToken);
        verify(valueOperations, org.mockito.Mockito.times(2))
                .set(org.mockito.ArgumentMatchers.startsWith("reset:"), org.mockito.ArgumentMatchers.anyString(),
                        eq(1L), eq(java.util.concurrent.TimeUnit.HOURS));
    }

    @Test
    void shouldRevokeAllSessionsAfterPasswordReset() {
        User user = User.builder().id(9L).passwordHash("old").build();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("reset:code")).thenReturn("9");
        when(userRepository.findActiveById(9L)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("new-password")).thenReturn("encoded");

        org.junit.jupiter.api.Assertions.assertTrue(authService.resetPassword("code", "new-password"));

        verify(activeJwtSessionService).revokeAll(9L);
        verify(redisTemplate).delete("reset:code");
    }
}
