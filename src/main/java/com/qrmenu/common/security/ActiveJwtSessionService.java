package com.qrmenu.common.security;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class ActiveJwtSessionService {

    private static final String ACTIVE_TOKEN_PREFIX = "token:";
    private static final String USER_TOKENS_PREFIX = "token:user:";
    private static final String USER_TOKENS_SUFFIX = ":active";
    private static final String TOKEN_BLACKLIST_PREFIX = "token:blacklist:";

    private final RedisTemplate<String, String> redisTemplate;
    private final JwtTokenProvider jwtTokenProvider;

    public void register(String token, Long userId) {
        long ttlSeconds = remainingLifetimeSeconds(token);
        if (ttlSeconds <= 0) {
            return;
        }

        String userTokensKey = userTokensKey(userId);
        redisTemplate.opsForValue().set(activeTokenKey(token), userId.toString(), ttlSeconds, TimeUnit.SECONDS);
        redisTemplate.opsForSet().add(userTokensKey, token);

        Long currentIndexTtl = redisTemplate.getExpire(userTokensKey, TimeUnit.SECONDS);
        if (currentIndexTtl == null || currentIndexTtl < ttlSeconds) {
            redisTemplate.expire(userTokensKey, ttlSeconds, TimeUnit.SECONDS);
        }
    }

    public void revoke(String token) {
        String userId = redisTemplate.opsForValue().get(activeTokenKey(token));
        redisTemplate.delete(activeTokenKey(token));

        long ttlSeconds = remainingLifetimeSecondsOrZero(token);
        if (ttlSeconds > 0) {
            redisTemplate.opsForValue()
                    .set(TOKEN_BLACKLIST_PREFIX + token, "true", ttlSeconds, TimeUnit.SECONDS);
        }

        if (userId != null && !userId.isBlank()) {
            try {
                removeFromUserIndex(Long.parseLong(userId), token);
            } catch (NumberFormatException ignored) {
                // A malformed index value must not prevent token revocation.
            }
        }
    }

    public void revokeAll(Long userId) {
        String userTokensKey = userTokensKey(userId);
        Set<String> tokens = redisTemplate.opsForSet().members(userTokensKey);
        if (tokens != null && !tokens.isEmpty()) {
            redisTemplate.delete(tokens.stream().map(this::activeTokenKey).toList());
        }
        redisTemplate.delete(userTokensKey);
    }

    private void removeFromUserIndex(Long userId, String token) {
        String userTokensKey = userTokensKey(userId);
        redisTemplate.opsForSet().remove(userTokensKey, token);
    }

    private long remainingLifetimeSeconds(String token) {
        Date expiration = jwtTokenProvider.getExpirationDateFromToken(token);
        long millis = expiration.getTime() - System.currentTimeMillis();
        if (millis <= 0) {
            return 0;
        }
        return Math.max(1, (millis + 999) / 1000);
    }

    private long remainingLifetimeSecondsOrZero(String token) {
        try {
            return remainingLifetimeSeconds(token);
        } catch (RuntimeException ignored) {
            return 0;
        }
    }

    private String activeTokenKey(String token) {
        return ACTIVE_TOKEN_PREFIX + token;
    }

    private String userTokensKey(Long userId) {
        return USER_TOKENS_PREFIX + userId + USER_TOKENS_SUFFIX;
    }
}
