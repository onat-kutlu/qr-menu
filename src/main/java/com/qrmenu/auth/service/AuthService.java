package com.qrmenu.auth.service;

import com.qrmenu.auth.dto.LoginRequest;
import com.qrmenu.auth.dto.LoginResponse;
import com.qrmenu.auth.entity.CompanyUser;
import com.qrmenu.auth.entity.User;
import com.qrmenu.auth.repository.CompanyUserRepository;
import com.qrmenu.auth.repository.UserRepository;
import com.qrmenu.audit.service.AuditService;
import com.qrmenu.common.exception.UnauthorizedException;
import com.qrmenu.common.security.ActiveJwtSessionService;
import com.qrmenu.common.security.AuthRecoveryPolicy;
import com.qrmenu.common.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Authentication service handling login, logout, and token management.
 *
 * Features:
 * - User login with email and password
 * - JWT token generation
 * - Token validation via Redis
 * - Logout with token invalidation
 * - Token refresh
 * - Profile-gated MVP verification and safe password recovery
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final CompanyUserRepository companyUserRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordEncoder passwordEncoder;
    private final RedisTemplate<String, String> redisTemplate;
    private final ActiveJwtSessionService activeJwtSessionService;
    private final AuthRecoveryPolicy authRecoveryPolicy;
    private final AuditService auditService;

    private static final String TOKEN_BLACKLIST_PREFIX = "token:blacklist:";
    private static final String VERIFICATION_CODE_PREFIX = "verification:";
    private static final String RESET_TOKEN_PREFIX = "reset:";
    private static final String UNKNOWN_RESET_USER = "unknown";

    /**
     * Authenticate user with email and password.
     * Returns JWT token and user information.
     *
     * @param request Login request with email and password
     * @return LoginResponse with token and user details
     * @throws UnauthorizedException if credentials are invalid
     */
    public LoginResponse login(LoginRequest request) {
        return login(request, null, null);
    }

    public LoginResponse login(LoginRequest request, String ipAddress, String userAgent) {
        log.debug("Login attempt for email: {}", request.getEmail());

        // Find user by email
        User user = userRepository.findActiveByEmail(request.getEmail())
                .orElseThrow(() -> {
                    log.warn("Login failed: user not found or inactive - {}", request.getEmail());
                    auditService.logFailure(null, request.getEmail(), "LOGIN",
                            "Invalid credentials", "User", null, ipAddress, userAgent);
                    return new UnauthorizedException("Invalid email or password");
                });

        // Verify password
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            log.warn("Login failed: invalid password - {}", request.getEmail());
            auditService.logFailure(user.getId(), user.getEmail(), "LOGIN",
                    "Invalid credentials", "User", user.getId(), ipAddress, userAgent);
            throw new UnauthorizedException("Invalid email or password");
        }

        // Get user's companies
        List<CompanyUser> companyUsers = companyUserRepository.findActiveByUserId(user.getId());

        // Generate JWT token
        String token = jwtTokenProvider.generateToken(user, companyUsers);

        activeJwtSessionService.register(token, user.getId());

        // Update last login
        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        log.info("Successful login for user: {} (ID: {})", request.getEmail(), user.getId());
        auditService.logLogin(user.getId(), user.getEmail(), ipAddress, userAgent, true);

        return LoginResponse.builder()
                .token(token)
                .userId(user.getId())
                .email(user.getEmail())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .highestRole(user.getHighestRole().name())
                .companies(companyUsers.stream()
                        .map(cu -> new LoginResponse.CompanyInfo(
                                cu.getCompany().getId(),
                                cu.getCompany().getName(),
                                cu.getRole().name()
                        ))
                        .toList())
                .expiresIn(Math.max(0, jwtTokenProvider.getExpirationDateFromToken(token).getTime() - System.currentTimeMillis()))
                .build();
    }

    /**
     * Logout user by invalidating their token.
     *
     * @param token JWT token to invalidate
     */
    public void logout(String token) {
        logout(token, null, null);
    }

    public void logout(String token, String ipAddress, String userAgent) {
        log.debug("Logout: invalidating token");

        Long userId = null;
        String email = "unknown";
        try {
            userId = jwtTokenProvider.getUserIdFromToken(token);
            email = userRepository.findById(userId).map(User::getEmail).orElse("unknown");
        } catch (RuntimeException ignored) {
            log.debug("Could not resolve logout actor");
        }
        activeJwtSessionService.revoke(token);
        auditService.logLogout(userId, email, ipAddress, userAgent);

        log.info("Token invalidated successfully");
    }

    /**
     * Validate if a token is still valid (not blacklisted and in Redis).
     *
     * @param token JWT token to validate
     * @return true if token is valid
     */
    public boolean isTokenValid(String token) {
        // Check if token is in blacklist
        String blacklistKey = TOKEN_BLACKLIST_PREFIX + token;
        if (Boolean.TRUE.equals(redisTemplate.hasKey(blacklistKey))) {
            log.debug("Token is blacklisted");
            return false;
        }

        // Check if token exists in Redis (active tokens)
        String tokenKey = "token:" + token;
        return Boolean.TRUE.equals(redisTemplate.hasKey(tokenKey));
    }

    /**
     * Generate a verification code.
     *
     * @param userId User ID to generate code for
     * @return Verification code
     */
    public String generateVerificationCode(Long userId) {
        log.debug("Generating verification code for user: {}", userId);
        String key = VERIFICATION_CODE_PREFIX + userId;
        String code = authRecoveryPolicy.newVerificationCode();
        redisTemplate.opsForValue().set(key, code, 1, TimeUnit.HOURS);
        return code;
    }

    /**
     * Verify email with verification code.
     *
     * @param userId User ID
     * @param code Verification code
     * @return true if verification successful
     */
    public boolean verifyEmail(Long userId, String code) {
        log.debug("Verifying email for user: {}", userId);

        String key = VERIFICATION_CODE_PREFIX + userId;
        String storedCode = redisTemplate.opsForValue().get(key);

        if (storedCode == null || !storedCode.equals(code)) {
            log.warn("Email verification failed: invalid code for user {}", userId);
            return false;
        }

        User user = userRepository.findActiveById(userId)
                .orElseThrow(() -> new UnauthorizedException("User not found"));

        user.setEmailVerified(true);
        user.setEmailVerifiedAt(LocalDateTime.now());
        userRepository.save(user);

        redisTemplate.delete(key);
        log.info("Email verified for user: {}", userId);
        auditService.logTransition(userId, user.getEmail(), "VERIFY_EMAIL",
                "Verified email address", "User", userId,
                java.util.Map.of("emailVerified", false),
                java.util.Map.of("emailVerified", true), java.util.Map.of(), null, null);

        return true;
    }

    /**
     * Generate a password reset token without revealing account existence.
     *
     * @param email User email
     * @return Password reset token
     */
    public String generatePasswordResetToken(String email) {
        log.debug("Generating password reset token for email: {}", email);

        String resetToken = generateRandomToken();
        String key = RESET_TOKEN_PREFIX + resetToken;
        String resetUser = userRepository.findActiveByEmail(email.trim())
                .map(user -> user.getId().toString())
                .orElse(UNKNOWN_RESET_USER);
        redisTemplate.opsForValue().set(key, resetUser, 1, TimeUnit.HOURS);

        log.debug("Password reset request processed for email: {}", email);
        return resetToken;
    }

    /**
     * Reset password with reset token.
     *
     * @param resetToken Password reset token
     * @param newPassword New password
     * @return true if password reset successful
     */
    public boolean resetPassword(String resetToken, String newPassword) {
        log.debug("Attempting password reset with token: {}", resetToken);

        String key = RESET_TOKEN_PREFIX + resetToken;
        String userIdStr = redisTemplate.opsForValue().get(key);

        if (userIdStr == null) {
            log.warn("Password reset failed: invalid or expired token");
            return false;
        }

        if (UNKNOWN_RESET_USER.equals(userIdStr)) {
            redisTemplate.delete(key);
            return false;
        }

        Long userId;
        try {
            userId = Long.parseLong(userIdStr);
        } catch (NumberFormatException ex) {
            redisTemplate.delete(key);
            return false;
        }
        User user = userRepository.findActiveById(userId)
                .orElseThrow(() -> new UnauthorizedException("User not found"));

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        activeJwtSessionService.revokeAll(userId);
        redisTemplate.delete(key);
        log.info("Password reset successful for user: {}", userId);
        auditService.logTransition(userId, user.getEmail(), "RESET_PASSWORD",
                "Reset password and revoked sessions", "User", userId,
                java.util.Map.of("credentialVersion", "previous"),
                java.util.Map.of("credentialVersion", "new"),
                java.util.Map.of("sessionsRevoked", true), null, null);

        return true;
    }

    /**
     * Refresh an existing token.
     *
     * @param oldToken Existing JWT token
     * @return New JWT token
     */
    public String refreshToken(String oldToken) {
        if (!jwtTokenProvider.validateToken(oldToken) || !isTokenValid(oldToken)) {
            throw new UnauthorizedException("Invalid token");
        }

        Long userId = jwtTokenProvider.getUserIdFromToken(oldToken);
        User user = userRepository.findActiveById(userId)
                .orElseThrow(() -> new UnauthorizedException("User not found"));

        List<CompanyUser> companyUsers = companyUserRepository.findActiveByUserId(userId);
        String newToken = jwtTokenProvider.generateToken(user, companyUsers);

        activeJwtSessionService.register(newToken, user.getId());

        // Invalidate old token
        activeJwtSessionService.revoke(oldToken);

        log.info("Token refreshed for user: {}", userId);
        return newToken;
    }

    /**
     * Generate a random token string.
     */
    private String generateRandomToken() {
        return java.util.UUID.randomUUID().toString();
    }
}
