package com.qrmenu.common.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Date;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActiveJwtSessionServiceTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;
    @Mock
    private SetOperations<String, String> setOperations;
    @Mock
    private JwtTokenProvider jwtTokenProvider;

    private ActiveJwtSessionService sessionService;

    @BeforeEach
    void setUp() {
        sessionService = new ActiveJwtSessionService(redisTemplate, jwtTokenProvider);
    }

    @Test
    void shouldRegisterTokenAndExtendUserIndexExpiry() {
        when(jwtTokenProvider.getExpirationDateFromToken("jwt"))
                .thenReturn(new Date(System.currentTimeMillis() + 120_000));
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(redisTemplate.getExpire("token:user:7:active", TimeUnit.SECONDS)).thenReturn(10L);

        sessionService.register("jwt", 7L);

        verify(valueOperations).set(eq("token:jwt"), eq("7"), anyLong(), eq(TimeUnit.SECONDS));
        verify(setOperations).add("token:user:7:active", "jwt");
        verify(redisTemplate).expire(eq("token:user:7:active"), anyLong(), eq(TimeUnit.SECONDS));
    }

    @Test
    void shouldNeverShortenAnExistingUserIndexExpiry() {
        when(jwtTokenProvider.getExpirationDateFromToken("jwt"))
                .thenReturn(new Date(System.currentTimeMillis() + 10_000));
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(redisTemplate.getExpire("token:user:7:active", TimeUnit.SECONDS)).thenReturn(1000L);

        sessionService.register("jwt", 7L);

        verify(redisTemplate, never()).expire(eq("token:user:7:active"), anyLong(), eq(TimeUnit.SECONDS));
    }

    @Test
    void shouldRemoveTokenFromActiveKeyAndUserIndexOnLogout() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("token:jwt")).thenReturn("7");
        when(jwtTokenProvider.getExpirationDateFromToken("jwt"))
                .thenReturn(new Date(System.currentTimeMillis() + 120_000));
        when(redisTemplate.opsForSet()).thenReturn(setOperations);

        sessionService.revoke("jwt");

        verify(redisTemplate).delete("token:jwt");
        verify(setOperations).remove("token:user:7:active", "jwt");
        verify(valueOperations).set(startsWith("token:blacklist:"), eq("true"), anyLong(), eq(TimeUnit.SECONDS));
    }

    @Test
    void shouldRevokeEveryActiveTokenForUser() {
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(setOperations.members("token:user:7:active")).thenReturn(Set.of("first", "second"));

        sessionService.revokeAll(7L);

        verify(redisTemplate).delete(org.mockito.ArgumentMatchers.<java.util.Collection<String>>argThat(keys ->
                keys.containsAll(Set.of("token:first", "token:second"))));
        verify(redisTemplate).delete("token:user:7:active");
    }
}
